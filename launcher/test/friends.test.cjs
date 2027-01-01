'use strict';
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs'),path=require('node:path'),os=require('node:os');
const {Friends,normalize,lanTransport,payload,decode,LAN_TTL,GIT_TTL}=require('../src/launcher/friends');
const git=require('../src/launcher/friends-github');
const {createSession}=require('../src/launcher/game-session');
const db=(a,b,on=true)=>({account:{name:a},friends:b?[{name:b}]:[],servers:[{ip:'example.test:25565'}],friendsLAN:on});
const wait=ms=>new Promise(r=>setTimeout(r,ms));
const mockToken='github_pat_'+'x'.repeat(65);
function backend(){
  const rows=new Map(),calls=[];
  let time=1800000000000;
  const server={clock:()=>time,elapse:ms=>time+=ms,online:true,private:true,rows,calls};
  server.request=async(url,o)=>{
    assert.equal(o.redirect,'error');assert.equal(o.headers.Authorization,'Bearer '+mockToken);
    assert.ok(url.startsWith('https://api.github.com/repos/team/club'));
    assert.ok(!url.includes(mockToken));
    const key=url.split('/').pop();
    calls.push(o.method);
    function reply(data,status=200){return new Response(data===null?null:JSON.stringify(data),{status,headers:{date:new Date(time).toUTCString()}});}
    if(!server.online)throw Error('offline');
    if(server.limit)return reply({},429);
    if(o.method==='GET'){
      if(key==='club')return reply({private:server.private,full_name:'team/club'});
      return reply({total_count:rows.size,variables:[...rows.values()]});
    }
    if(o.method==='DELETE'){rows.delete(key);return reply(null,204);}
    const {name,value}=JSON.parse(o.body);
    assert.ok(!/alice|bob|example.test|github_pat/i.test(value));
    assert.equal(rows.has(name),o.method==='PATCH');
    rows.set(name,{name,value,updated_at:new Date(time).toISOString()});
    return reply(null,o.method==='POST'?201:204);
  };
  return server;
}
function make(s){
  const sync=new Friends({automatic:false,request:s.request,now:s.clock,store:{save(){},remove(){}}});
  return sync;
}
test('Друзья · формат, исключение дубликатов, взаимное добавление и собственный список адресов',()=>{
  assert.deepEqual(normalize([{name:'Bob'},{name:'bOB'},{name:'x'},{name:'<script>'}]),[{name:'Bob'}]);
  const p=payload('abcdef1234567890',1,'Alice',[{name:'Bob'}],true,'example.test');
  assert.equal(decode(p,'Bob',[{name:'Alice'}],[])[0].ip,undefined);
  assert.equal(decode(p,'Bob',[{name:'Alice'}],db().servers)[0].ip,'example.test:25565');
  assert.deepEqual(decode(p,'Eve',[{name:'Alice'}],[]),[]);
  assert.deepEqual(decode(p,'Bob',[],[]),[]);
});
test('Друзья · реальный UDP, два клиента, онлайн → играет → в лаунчере → отключён',async t=>{
  const options={localAddress:'127.0.0.1',port:49000+Math.floor(Math.random()*13000)};
  const a=new Friends({options,automatic:false}),b=new Friends({options,automatic:false});
  t.after(async()=>{await a.stop();await b.stop();});
  a.start(db('Alice','Bob'));b.start(db('Bob','Alice'));
  async function check(mode){
    for(let i=0;i<35;i++){
      a.announce();b.announce();await wait(50);
      if(b.snapshot().rows.alice?.mode===mode)return;
    }
    assert.equal(b.snapshot().rows.alice?.mode,mode);
  }
  await check('online');assert.equal(a.snapshot().rows.bob.mode,'online');
  a.stage('preparing');await check('online');a.stage('playing');a.world({inGame:true,server:'EXAMPLE.TEST'});await check('playing');
  assert.equal(b.snapshot().rows.alice.ip,'example.test:25565');
  a.stage('idle');await check('online');await a.stop();await check(undefined);
});
test('Друзья · устаревшие пакеты, удаление друга и потеря связи',()=>{
  let t=1000;
  const b=new Friends({now:()=>t,automatic:false,transport:()=>({send(){},close(){}})});
  b.start(db('Bob','Alice'));
  const p=payload('abcdef1234567890',5,'Alice',[{name:'Bob'}],true,'');
  b.receive(p);b.receive({...p,mode:'online',seq:4});assert.equal(b.snapshot().rows.alice.mode,'playing');
  t+=LAN_TTL+1;b.tick();assert.deepEqual(b.snapshot().rows,{});
  b.receive({...p,seq:6});b.configure(db('Bob',null));assert.deepEqual(b.snapshot().rows,{});
});
test('Группа GitHub · два клиента, вход, игра, срок действия, восстановление, отключение',async t=>{
  const s=backend(),a=make(s),b=make(s);
  a.start(db('Alice','Bob',false));b.start(db('Bob','Alice',false));
  t.after(async()=>{await a.stop();await b.stop();});
  for(const f of [a,b])await f.connect('team/club',mockToken);
  s.elapse(5000);await a.kick();await b.kick();s.elapse(16000);await a.kick();
  assert.equal(a.snapshot().rows.bob.mode,'online');
  b.stage('playing');await b.kick();s.elapse(16000);await a.kick();
  assert.equal(a.snapshot().rows.bob.mode,'playing');
  s.online=false;s.elapse(GIT_TTL+1);await a.kick();a.tick();
  assert.ok(a.snapshot().error);assert.deepEqual(a.snapshot().rows,{});
  s.online=true;s.elapse(16000);await b.kick();await a.kick();
  assert.equal(a.snapshot().rows.bob.mode,'playing');
  assert.ok(!JSON.stringify(a.snapshot()).includes(mockToken));
  await b.disconnect();s.elapse(16000);await a.kick();
  assert.deepEqual(a.snapshot().rows,{});await a.stop();assert.equal(s.rows.size,0);
});
test('Группа GitHub · запрет публичных, чужих переменных, непроверенных URL и частых повторов',async()=>{
  const s=backend(),a=make(s);a.start(db('Alice','Bob',false));
  for(const r of ['a/../b','https://evil.test/repo','gladilinarsenij2-creator/mog'])await assert.rejects(a.connect(r,mockToken));
  assert.equal(s.calls.length,0);
  s.private=false;await assert.rejects(a.connect('team/club',mockToken),/закрытый/);s.private=true;
  s.rows.set('PATH',{name:'PATH'});await assert.rejects(a.connect('team/club',mockToken),/посторонних/);s.rows.clear();
  await a.connect('team/club',mockToken);
  s.limit=true;await a.kick();const n=s.calls.length;
  s.elapse(30000);await a.kick();assert.equal(n,s.calls.length);
  s.limit=false;s.elapse(30001);await a.kick();assert.ok(s.calls.length>n);await a.disconnect();
});
test('Группа GitHub · без защищённого хранилища токен не записывается',t=>{
  const root=fs.mkdtempSync(path.join(os.tmpdir(),'hit-friends-'));
  t.after(()=>fs.rmSync(root,{recursive:true,force:true}));
  const store=git.storage(root,{isEncryptionAvailable:()=>false});
  assert.throws(()=>store.save('team/club',mockToken,git.device()),/хранилище/);
  assert.deepEqual(fs.readdirSync(root),[]);
});
test('Игра · событие только после признаков работающего клиента, сбой, Vanilla и устаревшие события',async()=>{
  const events=[],updates=[];
  const game=createSession({friends:{stage:x=>events.push(x),world(){}},board:{check:async ip=>ip,save:(d,s,ip)=>updates.push(ip)},servers:()=>db().servers,publish(){}});
  const first=game.start({name:'Alice'});game.watch(first,'work','example.test:25565',false);
  game.line(first,'Downloading LWJGL');assert.ok(!game.playing());game.stop(first);
  const two=game.start({name:'Alice'});game.watch(two,'work','example.test:25565',false);
  game.line(first,'Setting user: Bob');assert.ok(!game.playing());
  game.line(two,'Backend libra');game.line(two,'ry: LWJGL');await wait(0);
  assert.ok(game.playing());assert.equal(updates.length,1);game.stop(two);assert.ok(!game.playing());
  const third=game.start({name:'Alice'});game.watch(third,'work','',true);
  assert.equal(game.bridge({inGame:true}),false);game.line(third,'Setting user: Alice');assert.ok(game.playing());
  game.stop(third);
  assert.deepEqual(events,['preparing','idle','preparing','playing','idle','preparing','playing','idle']);
});
test('Выход по LAN перекрывает задержавшийся статус того же устройства на GitHub',async()=>{
  const s=backend(),b=make(s);
  b.start(db('Bob','Alice'));
  const id='cafecafecafecafe',p=payload(id,3,'Alice',db('Alice','Bob').friends,true,'example.test');
  b.remote.set('alice/'+id,{name:'Alice',mode:'playing',expires:s.clock()+GIT_TTL});
  assert.equal(b.snapshot().rows.alice.mode,'playing');
  b.receive({...p,mode:'offline',seq:4});s.elapse(LAN_TTL+10);b.tick();
  assert.deepEqual(b.snapshot().rows,{});
  b.receive({...p,mode:'online',seq:5});assert.equal(b.snapshot().rows.alice.mode,'online');
  await b.stop();
});
