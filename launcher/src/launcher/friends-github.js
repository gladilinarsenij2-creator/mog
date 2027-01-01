'use strict';
// Optional private group. No repository files, commits or issue messages.
// Only a device-scoped variable is created. Never return credentials to the renderer.
const {randomBytes}=require('node:crypto');
const path=require('node:path'),fs=require('node:fs');
const {atomicFile}=require('./resource-packs');
const MAX=100, VAR=/^HIT_STATUS_[A-F0-9]{24}$/;
const repoPattern=/^[A-Za-z0-9][A-Za-z0-9-]{0,38}\/[A-Za-z0-9_-][A-Za-z0-9._-]{0,99}$/;
const prefix='https://api.github.com/repos/';
function client(repo,secret,request=fetch) {
  if(!repoPattern.test(repo)||repo.toLowerCase()==='gladilinarsenij2-creator/mog')throw Error('Выбери отдельный закрытый репозиторий группы в формате владелец/имя.');
  if(!/^github_pat_[A-Za-z0-9_]{20,250}$/.test(secret))throw Error('Нужен персональный токен GitHub с точечным доступом к переменным группы.');
  async function call(part='',method='GET',data){
    let res;
    try{
      res=await request(prefix+repo+part,{
        method,redirect:'error',cache:'no-store',credentials:'omit',
        headers:{Accept:'application/vnd.github+json','X-GitHub-Api-Version':'2022-11-28',
          Authorization:'Bearer '+secret,'User-Agent':'Hit-Launcher-Presence','Content-Type':'application/json'},
        body:data?JSON.stringify(data):undefined,signal:AbortSignal.timeout(6000)
      });
    }catch{throw Error('Нет соединения с GitHub');}
    if(!res.ok){
      const err=Error(({
        401:'Токен не принят',403:'Проверь доступ к переменным группы или лимит GitHub',
        404:'Репозиторий или переменные недоступны',429:'Достигнут лимит GitHub',
        422:'GitHub отклонил изменение переменной'
      })[res.status]||'GitHub временно недоступен');
      err.status=res.status;
      const after=Number(res.headers.get('retry-after'))*1000;
      const reset=res.headers.get('x-ratelimit-remaining')==='0'?Number(res.headers.get('x-ratelimit-reset'))*1000-Date.now():0;
      err.delay=Math.max(after||0,reset||0,res.status===429||res.status===403?60000:0);
      throw err;
    }
    if(method==='GET')return {data:await res.json(),time:Date.parse(res.headers.get('date'))||Date.now()};
  }
  async function verify(){
    const {data:r}=await call();
    if(r.private!==true||r.archived||r.disabled||String(r.full_name).toLowerCase()!==repo.toLowerCase())throw Error('Подходит только активный закрытый репозиторий группы.');
  }
  const base='/actions/variables';
  async function list(){
    const {data,time}=await call(base+'?per_page=100');
    if(!Array.isArray(data.variables)||data.total_count>MAX||data.variables.some(v=>!VAR.test(v.name)))
      throw Error('Нужен отдельный репозиторий без посторонних переменных, до 100 устройств.');
    return {time,rows:data.variables};
  }
  async function write(name,value,exists){
    if(!VAR.test(name))throw Error('Недопустимое имя переменной');
    if(value===null){
      try{await call(base+'/'+name,'DELETE');}catch(e){if(e.status!==404)throw e;}
      return;
    }
    if(value.length>44000)throw Error('Список слишком велик для GitHub');
    await call(base+(exists?'/'+name:''),exists?'PATCH':'POST',{name,value});
  }
  return {verify,list,write};
}
function storage(root,safe) {
  const file=path.join(root,'friends-github.json');
  function ready(){
    if(!safe.isEncryptionAvailable()||(process.platform==='linux'&&safe.getSelectedStorageBackend?.()==='basic_text'))throw Error('Защищённое хранилище системы недоступно.');
  }
  function load(){
    if(!fs.existsSync(file))return null;
    ready();
    const c=JSON.parse(fs.readFileSync(file,'utf8'));
    if(!VAR.test(c.name))throw Error('Повреждена конфигурация группы');
    return {...c,token:safe.decryptString(Buffer.from(c.sealed,'base64'))};
  }
  function save(repo,token,name){
    ready();
    const sealed=safe.encryptString(token).toString('base64');
    atomicFile(file,JSON.stringify({repo,name,sealed}));
  }
  return {load,save,remove:()=>fs.rmSync(file,{force:true})};
}
const device=()=>'HIT_STATUS_'+randomBytes(12).toString('hex').toUpperCase();
module.exports={client,storage,device,MAX};
