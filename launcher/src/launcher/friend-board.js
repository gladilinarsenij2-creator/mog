'use strict';
// Local snapshot shared with the bundled game mod. The same policy drives both UIs.
const fs=require('node:fs'),path=require('node:path');
const {index}=require('../ui/friend-state');
const {atomicFile}=require('./resource-packs');
const safe=s=>String(s).replace(/[\x00-\x1f\x7f\u202a-\u202e\u2066-\u2069]/g,' ').slice(0,100);
function create({data,now=Date.now,warn=()=>{}}){
  let file,roster,timer,last,known,stamp=0,local,failure;
  function refresh(){
    if(!file)return;
    try{
      const ctx=data(),t=now(),names=ctx.friends.map(p=>p.name).join('\n');
      if(known!==names){atomicFile(roster,names);known=names;}
      const rows=index({...ctx,now:t,local}).map(r=>[r.f.name,r.mode,safe(r.text)].join('\t')).join('\n');
      if(rows===last&&t-stamp<10000&&t>=stamp)return;
      atomicFile(file,t+'\n'+rows);last=rows;stamp=t;failure=false;
    }catch{
      if(!failure)warn('Не удалось передать список друзей в игру. Проверь доступ к папке config.');
      failure=true;
    }
  }
  function stop(){
    clearInterval(timer);
    try{if(file)fs.rmSync(file,{force:true});}catch{}
    file=roster=timer=last=known=local=null;failure=false;
  }
  function start(dir){
    stop();
    const config=path.join(dir,'config'),target=path.join(config,'hit-glass');
    try{fs.mkdirSync(target,{recursive:true});}catch{warn('Не удалось открыть папку списка друзей.');return;}
    file=path.join(target,'friends.tsv');roster=path.join(config,'moglauncher-friends.txt');
    refresh();timer=setInterval(refresh,1000);timer.unref?.();
  }
  function world(g){
    if(!file)return;
    if(!g?.inGame||!g.server){local=null;return;}
    // A mod sends data five times a second. Avoid rebuilding a large TAB list on every packet.
    const t=now();
    if(local?.server!==g.server||t-local.at>=800)
      local={inGame:true,server:g.server,me:g.me,online:Array.isArray(g.online)?g.online:[],at:t};
  }
  return {start,world,stop,refresh};
}
module.exports={create};
