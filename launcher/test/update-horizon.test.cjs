'use strict';
// Проверки на тестовых данных. Установщик не запускается, обращения к GitHub нет.
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs'),path=require('node:path'),os=require('node:os');
const {createHash}=require('node:crypto');
const updater=require('../src/launcher/updater');
const session=require('../src/launcher/update-session');
const current=require('../package.json').version;
const data=Buffer.from('hit-download-test-26'),owner='gladilinarsenij2-creator/mog';
const manifest={version:'9.0.0',url:'https://raw.githubusercontent.com/'+owner+'/updates/test.exe',
  mirrors:['https://github.com/'+owner+'/raw/refs/heads/updates/test.exe'],
  size:data.length,sha256:createHash('sha256').update(data).digest('hex')};
function dir(t){
 const p=fs.mkdtempSync(path.join(os.tmpdir(),'Второй ПК Hit '));
 t.after(()=>fs.rmSync(p,{recursive:true,force:true}));return p;
}
test('Проверяет резервный источник и пропускает понижение версии',async()=>{
 const requests=[];
 const latest=await updater.check(current,async url=>{
   requests.push(url);
   if(requests.length===1)throw Error('offline');
   return Response.json(manifest);
 });
 assert.equal(latest.version,manifest.version);
 assert.equal(requests.length,2);
 assert.equal(await updater.check(current,async()=>Response.json({...manifest,version:'2.87.1'})),null);
});
test('Докачивает с зеркала после обрыва, проверяет кэш и отклоняет повреждение перед установкой', async t=>{
 const folder=dir(t),calls=[];
 const download=updater.downloader(async(url,opts)=>{
   calls.push([url,opts.headers.Range]);
   if(calls.length===1)return new Response(data.subarray(0,7),{headers:{'content-length':String(data.length)}});
   return new Response(data.subarray(7),{status:206,headers:{'content-range':'bytes 7-'+(data.length-1)+'/'+data.length}});
 },async()=>{});
 const p=await updater.prepare(manifest,folder,null,download);
 assert.deepEqual(calls,[[manifest.url,undefined],[manifest.mirrors[0],'bytes=7-']]);
 assert.deepEqual(fs.readFileSync(p),data);
 assert.equal(await updater.prepare(manifest,folder,null,download),p);
 assert.equal(calls.length,2);
 fs.writeFileSync(p,Buffer.alloc(data.length));
 let tried=false;
 await assert.rejects(updater.install(manifest,p,folder,()=>{tried=true;}),/проверка/i);
 assert.ok(!tried);
});
test('После восстановления сети запускает одну проверку и ждёт выхода из игры',async()=>{
 let online=false,prepares=0,timeout=0,playing=true,installs=0;
 const job=session({current,busy:()=>playing,log(){},notify(){},progress(){},quit(){},clearTimer(){},
 setTimer:(_,delay)=>{timeout=delay;},
 updater:{...updater,check:async()=>{if(!online)throw Error('offline');return manifest;},
 prepare:async()=>{prepares++;return 'fixture';},install:async()=>{installs++;}}});
 await assert.rejects(job.check(),/offline/);
 assert.equal(timeout,30000);
 online=true;const r=await Promise.all([job.check(),job.check(),job.check()]);
 assert.equal(prepares,1);assert.ok(r.every(x=>x.phase==='ready'));
 await assert.rejects(job.install(manifest.version),/закрой Minecraft/);
 assert.equal(installs,0);
 playing=false;await job.install(manifest.version);assert.equal(installs,1);
});
