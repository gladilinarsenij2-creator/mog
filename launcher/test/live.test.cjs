'use strict';
const test=require('node:test');
const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path'),os=require('node:os');
const {randomUUID}=require('node:crypto');
const {register,pack,parse,patch}=require('../src/launcher/live');
const {defaults}=require('../src/ui/glass-config');
const v={id:'fabric-26.2',mc:'26.2',visuals:true};
function mock(t){
 let running=false;
 const home=fs.mkdtempSync(path.join(os.tmpdir(),'Игровой профиль '));
 const api=register({ipcMain:{handle(){}},instDir:()=>home,db:{settings:{visuals:true}},selVersion:()=>v,running:()=>running});
 const file=name=>path.join(home,'config/hit-glass/live',name+'.txt');
 t.after(()=>{api.stop();fs.rmSync(home,{force:true,recursive:true});});
 return {home,file,api,start:()=>{running=true;return api.start(home,v);}};
}
test('Профиль без игры — запись только подтверждённых полей и резервная копия',async t=>{
 const {home,api,start}=mock(t);
 const first=await api.handle('read');
 const update={id:first.id,before:first.values,changes:{opacity:80,accent:0}};
 assert.equal((await api.handle('apply',update)).values.opacity,80);
 await assert.rejects(api.handle('apply',update),/изменились/);
 await api.handle('apply',{...update,before:{...first.values,opacity:80,accent:0},changes:{size:110}});
 assert.match(fs.readFileSync(path.join(home,'config/hit-glass/style.properties.bak'),'utf8'),/opacity=80/);
 start();await assert.rejects(api.handle('apply',update),/сменился/);
});
test('Живые настройки — неверные диапазоны и неизвестные имена отклоняются целиком',()=>{
 assert.deepEqual(parse(pack(defaults)),defaults);
 for(const d of [{speed:170},{motion:-1},{accent:1,cmd:0},{map:1,unknown:1},{range:0},{menu:'1'},null,[]])
  assert.throws(()=>patch(defaults,d,defaults));
 assert.throws(()=>parse(pack(defaults)+',opacity=83'));
});
test('Применение в работающей игре — только новый снимок с правильным кодом сессии',async t=>{
 const {file,start,api}=mock(t),sid=start();
 const snap=(session,ts)=>fs.writeFileSync(file('snapshot'),[session,randomUUID(),ts,pack(defaults)].join('\n'));
 snap(randomUUID(),Date.now());assert.equal((await api.handle('read')).ready,false);
 snap(sid,Date.now()-1e5);assert.equal((await api.handle('read')).ready,false);
 snap(sid,Date.now());assert.ok((await api.handle('read')).ready);
 const update={id:sid,before:defaults,changes:{size:95,trail:0}};
 const completion=api.handle('apply',update);
 await assert.rejects(api.handle('apply',update),/Дождись/);
 const fields=fs.readFileSync(file('apply'),'utf8').split('\n');
 assert.equal(fields[3],'size=100,trail=1');assert.equal(fields[4],'size=95,trail=0');
 fs.writeFileSync(file('ack'),[sid,fields[1],Date.now(),'ok',Buffer.from('Применено').toString('base64url')].join('\n'));
 assert.equal((await completion).message,'Применено');
 assert.equal(fs.existsSync(file('apply')),false);
});
test('Запросы из локального чата не меняют профиль без подтверждения',async t=>{
 const {start,file,home}=mock(t),sid=start(),id=randomUUID();
 const ask=Buffer.from('Сделай мини-карту внизу слева и отключи след').toString('base64url');
 fs.writeFileSync(file('ask'),[sid,id,Date.now(),ask,pack(defaults)].join('\n'));
 for(let i=0;i<80&&!fs.existsSync(file('reply'));i++)await new Promise(r=>setTimeout(r,60));
 const r=fs.readFileSync(file('reply'),'utf8').split('\n');
 assert.equal(r[0],sid);assert.equal(r[1],id);assert.match(r[4],/trail=0/);assert.match(r[4],/corner=/);
 assert.equal(fs.existsSync(file('apply')),false);assert.equal(fs.existsSync(path.join(home,'config/hit-glass/style.properties')),false);
});
