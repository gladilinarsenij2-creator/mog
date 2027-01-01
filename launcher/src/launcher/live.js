'use strict';
// Подтверждённые операции со стеклом в текущем профиле. У игрового чата
// отдельный канал от общего чата Minecraft и обмена с игровым сервером.
const fs=require('node:fs'),path=require('node:path');
const {randomUUID}=require('node:crypto');
const {setTimeout:delay}=require('node:timers/promises');
const {atomicFile}=require('./resource-packs');
const glass=require('./glass');
const {defaults,validate}=require('../ui/glass-config');
const keys=Object.keys(defaults);
const encode=s=>Buffer.from(String(s),'utf8').toString('base64url');
function read(file,max=16384) {
 try{
  const stat=fs.lstatSync(file);
  if(!stat.isFile()||stat.size>max)return null;
  return fs.readFileSync(file,'utf8').split(/\r?\n/);
 }catch{return null;}
}
function parse(line) {
 const values={};
 for(const item of String(line).split(',')){
  const part=/^([a-z]+)=(\d{1,4})$/.exec(item);
  if(!part || !Object.hasOwn(defaults,part[1]) || Object.hasOwn(values,part[1]))throw Error('Неверные данные профиля');
  values[part[1]]=Number(part[2]);
 }
 return validate(values);
}
const pack=values=>Object.entries(values).map(([k,v])=>k+'='+v).join(',');
function patch(values,changes,before) {
 if(!changes||typeof changes!=='object'||Array.isArray(changes)||!Object.keys(changes).length)throw Error('Нет изменений для применения');
 const old={},next={};
 for(const [key,n] of Object.entries(changes)){
  if(!keys.includes(key)||!Number.isSafeInteger(n))throw Error('Такую настройку изменить нельзя');
  if(!before||values[key]!==before[key])throw Error('Настройки изменились. Запроси новый предпросмотр.');
  if(n!==values[key]){old[key]=values[key];next[key]=n;}
 }
 const merged=validate({...values,...next});
 return {old,next,merged};
}
function register(env,logic){
 let active=null;
 const profile=()=>{const v=env.selVersion(),{ram,visuals,fpsBoost,shaders,fullscreen}=env.db.settings;
  return {version:{id:v.id,title:v.title,mc:v.mc,loader:v.loader,java:v.java},settings:{ram,visuals,fpsBoost,shaders,fullscreen},appVersion:env.appVersion,nick:env.db.account?.name};};
 function file(a,name){return path.join(a.dir,name+'.txt');}
 function session(a){return a&&active===a&&read(file(a,'session'),128)?.[0]===a.sid;}
 function packet(a,name,age=6500){
  const r=read(file(a,name));
  if(!r||r[0]!==a.sid||!(/^[a-f0-9-]{36}$/i.test(r[1]))||!/^\d{12,14}$/.test(r[2])||Math.abs(Date.now()-Number(r[2]))>age)return null;
  return r;
 }
 function output(a,name,id,...fields){atomicFile(file(a,name),[a.sid,id,Date.now(),...fields,''].join('\n'));}
 function poll(a){
  const q=packet(a,'ask',15000);
  if(!q||a.handled.has(q[1])||!session(a))return;
  a.handled.add(q[1]);if(a.handled.size>128)a.handled.delete(a.handled.values().next().value);
  let reply,changes='',preview='';
  try{
   if(!/^[a-zA-Z0-9_-]{1,6200}={0,2}$/.test(q[3]||''))throw Error();
   const values=parse(q[4]),question=Buffer.from(q[3],'base64url').toString('utf8').trim();
   if(!question||question.length>1536)throw Error();
   const plan=(logic||require('../ui/game-intent')).plan(question,values,a.context);
   reply=String(plan.answer||'Задай вопрос об игре, профиле или мини-карте.').slice(0,2000);
   if(plan.changes && Object.keys(plan.changes).length && plan.preview){
    changes=pack(patch(values,plan.changes,values).next);preview=String(plan.preview).slice(0,1750);
   }
  }catch{reply='Не удалось разобрать запрос. Попробуй написать короче.';}
  if(session(a))output(a,'reply',q[1],encode(reply),changes,encode(preview));
 }
 function stop(){
  const a=active;if(!a)return;
  clearInterval(a.timer);
  if(session(a))for(const name of ['session','apply','ask','reply','ack','snapshot'])try{fs.rmSync(file(a,name),{force:true});}catch{}
  active=null;
 }
 function start(home,v){
  stop();
  if(!v.visuals||!env.db.settings.visuals||!['fabric-26.2','fabric-26.3','fabric-1.21.11'].includes(v.id))return;
  const dir=path.join(home,'config','hit-glass','live');
  fs.mkdirSync(dir,{recursive:true});
  if(!fs.lstatSync(dir).isDirectory())throw Error('Проверь каталог помощника.');
  const a={dir,sid:randomUUID(),id:v.id,context:{profile:profile()},handled:new Set(),busy:false};
  for(const name of ['ask','ack','apply','snapshot','reply'])fs.rmSync(file(a,name),{force:true});
  atomicFile(file(a,'session'),a.sid+'\n');active=a;
  a.timer=setInterval(()=>{try{poll(a);}catch{}},220);a.timer.unref?.();
  return a.sid;
 }
 function state(){
  const g=glass.handle(env,'read'),a=active;
  if(!env.running())return {...g,id:'profile:'+g.id,running:false,ready:true};
  if(a&&a.id===env.selVersion().id&&session(a)){
   const r=packet(a,'snapshot',7500);
   if(r)return {...g,id:a.sid,values:parse(r[3]),running:true,ready:true};
  }
  return {...g,id:'waiting',running:true,ready:false};
 }
 async function handle(action,input){
  const curr=state();
  if(action==='read')return curr;
  if(action!=='apply'||!input||input.id!==curr.id)throw Error('Профиль сменился. Запроси предпросмотр ещё раз.');
  if(!curr.ready)throw Error('Дождись входа в мир с включёнными визуалами Hit.');
  const {next,old,merged}=patch(curr.values,input.changes,input.before);
  if(!Object.keys(next).length)return {...curr,message:'Уже настроено.'};
  if(!curr.running){
   glass.handle(env,'save',{values:merged,stamp:curr.stamp,id:curr.id.slice(8)});
   return {...state(),message:'Сохранено в профиле. Изменения появятся при запуске игры.'};
  }
  const a=active,id=randomUUID();
  if(a.busy)throw Error('Дождись предыдущего изменения.');
  a.busy=true;
  try{
   output(a,'apply',id,pack(old),pack(next));
   const until=Date.now()+5200;
   while(Date.now()<until&&session(a)){
    await delay(85);
    const ack=packet(a,'ack');
    if(!ack||ack[1]!==id||!session(a))continue;
    const message=Buffer.from(ack[4]||'','base64url').toString('utf8').slice(0,350);
    if(ack[3]!=='ok')throw Error(message||'Игра отклонила изменения. Обнови предпросмотр.');
    return {...curr,values:merged,message:message||'Применено в игре.'};
   }
   throw Error('Нет подтверждения от игры. Проверь настройки в меню правого Shift.');
  }finally{
   a.busy=false;
   for(const name of ['apply','ack'])if(session(a)&&read(file(a,name))?.[1]===id)try{fs.rmSync(file(a,name),{force:true});}catch{}
  }
 }
 env.ipcMain.handle('hit:live',(_,action,input)=>handle(action,input));
 return {start,stop,handle};
}
module.exports={register,parse,patch,pack};
