'use strict';
// Two independent Node processes on the loopback multicast interface. No GitHub traffic.
const {fork}=require('node:child_process');
const path=require('node:path');
const assert=require('node:assert/strict');
const delay=ms=>new Promise(r=>setTimeout(r,ms));
if(process.argv[2]==='--worker'){
  const [base,name,peer,port]=process.argv.slice(3);
  const {Friends}=require(path.join(base,'src/launcher/friends.js'));
  const {index}=require(path.join(base,'src/ui/friend-state.js'));
  const {createSession}=require(path.join(base,'src/launcher/game-session.js'));
  const db={account:{name},friends:[{name:peer}],servers:[{name:'Мир',ip:'play.example.test'}]};
  const f=new Friends({options:{localAddress:'127.0.0.1',port:Number(port)},emit:net=>{
    const row=index({...db,info:{},net,now:Date.now()})[0];
    process.send({name,mode:row.mode,place:row.ip,time:Date.now()});
  }});
  const session=createSession({friends:f,servers:()=>db.servers,board:{async check(){},save(){}},publish(){}});
  f.start(db);
  let id;
  process.on('message',async op=>{
    if(op==='prepare')id=session.start(db.account);
    if(op==='play'){
      session.watch(id,'.',db.servers[0].ip,false);
      session.bridge({inGame:true,server:'play.example.test'});
    }
    if(op==='exit')session.stop(id);
    if(op==='leave'){await f.stop();setTimeout(()=>process.exit(0),160);}
  });
  process.once('disconnect',()=>process.exit(0));
}else{
  const base=path.resolve(process.argv[2]||path.join(__dirname,'..'));
  const port=String(48000+Math.floor(Math.random()*14000));
  const rows={};
  function user(me,peer){
    const c=fork(__filename,['--worker',base,me,peer,port]);
    c.on('message',msg=>{rows[msg.name]=msg;});
    return c;
  }
  async function until(match,timeout=9600){
    const deadline=Date.now()+timeout;
    while(!match()&&Date.now()<deadline)await delay(60);
    assert.ok(match(),JSON.stringify(rows));
  }
  async function check(){
    const a=user('Alice','Bob'),b=user('Bob','Alice');
    let c;
    try{
      await until(()=>rows.Bob?.mode==='online'&&rows.Alice?.mode==='online');
      console.log('Два процесса видят друг друга в сети');
      a.send('prepare');await delay(200);assert.equal(rows.Bob.mode,'online');
      a.send('play');await until(()=>rows.Bob.mode==='playing'&&rows.Bob.place==='play.example.test');
      console.log('Переданы состояние игры и совпадающий сервер');
      a.send('exit');await until(()=>rows.Bob.mode==='online');
      a.send('leave');await until(()=>rows.Bob.mode==='offline');
      console.log('Возврат в лаунчер и штатный выход прошли проверку');
      c=user('Alice','Bob');await until(()=>rows.Bob.mode==='online');await delay(100);
      c.kill();
      const last=rows.Bob.time;await until(()=>rows.Bob.mode==='offline',18000);
      assert.ok(rows.Bob.time-last>=12500);
      console.log('PEER PASS, после обрыва через',rows.Bob.time-last,'мс');
    }finally{for(const child of [a,b,c])if(child?.connected)child.kill();}
  }
  check().catch(e=>{console.error(e);process.exitCode=1;});
}
