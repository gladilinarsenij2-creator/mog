'use strict';
const test=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs'),path=require('node:path'),os=require('node:os');
const {statusBoard}=require('../src/launcher/status-board');
test('Сервер — дубли запроса, задержка и кэш',async()=>{
 let time=12,calls=0;
 const board=statusBoard(async(host,port,options)=>{
   assert.equal(host,'::1');assert.equal(port,25571);assert.equal(options.timeout,3500);calls++;
   return {roundTripLatency:28.8,players:{online:6,max:65,sample:[{name:'Orion'},{}]},favicon:'https://test.invalid/'};
 },()=>time);
 const hit=()=>board.check('[::1]:25571');
 const a=await Promise.all([hit(),hit(),hit()]);
 assert.equal(calls,1);assert.equal(a[0].ping,29);assert.equal(a[1].players,6);
 assert.deepEqual(a[1].sample,['Orion']);assert.equal(a[2].favicon,'');
 time+=14999;await hit();assert.equal(calls,1);
 time++;await hit();assert.equal(calls,2);
});
test('Сервер — нет ответа, повторный запрос и проверка входных данных',async()=>{
 let time=0,calls=0;
 const board=statusBoard(async()=>{calls++;if(calls===1)throw Error('timeout');return {players:{online:'<bad>',sample:'bad'}};},()=>time);
 for (const ip of ['','bad/ip','box:66000','bad host','a'.repeat(261)])assert.equal((await board.check(ip)).online,false);
 assert.equal(calls,0);
 const hit=()=>board.check('example.invalid');
 assert.equal((await hit()).online,false);time=6499;
 assert.equal((await hit()).online,false);time++;
 const r=await hit();assert.equal(calls,2);assert.equal(r.online,true);
 assert.equal(r.players,0);assert.equal(r.ping,null);assert.deepEqual(r.sample,[]);
});
test('Сервер — снимок для главного меню игры, имя и устаревшие данные',async t=>{
 let time=60;
 const home=fs.mkdtempSync(path.join(os.tmpdir(),'Hit проверка '));
 t.after(()=>fs.rmSync(home,{force:true,recursive:true}));
 const file=path.join(home,'config/hit-glass/server.txt');
 const setup=[{name:'Другой',ip:'b.test'},{name:'Тест\n1',ip:'a.test'}];
 const board=statusBoard(async()=>({roundTripLatency:27.2}),()=>time);
 await board.check('a.test');
 const save=()=>{board.save(home,setup,'a.test');return fs.readFileSync(file,'utf8').trim().split('\n');};
 assert.deepEqual(save(),['Тест 1','online','27','60']);
 time+=90000;assert.deepEqual(save(),['Тест 1','unknown','-1','90060']);
 board.save(home,[]);assert.ok(!fs.existsSync(file));
});
