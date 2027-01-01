'use strict';
const fs=require('node:fs'),path=require('node:path');
const count=value=>Number.isSafeInteger(value)&&value>=0?value:0;
const {atomicFile}=require('./resource-packs');
function statusBoard(probe,now=()=>Date.now()){
  const cache=new Map(),active=new Map();
  function remember(key,result){
    const value={...result,at:now()};
    cache.delete(key);cache.set(key,value);
    if(cache.size>96)cache.delete(cache.keys().next().value);
    return value;
  }
  async function check(ip){
    const key=String(ip||'').trim();
    if(!key||key.length>260||/[\s/\\]/.test(key))return {online:false,error:'Неверный адрес'};
    const prev=cache.get(key);
    if(prev&&now()-prev.at<(prev.online?15000:6500))return prev;
    if(active.has(key))return active.get(key);
    const task=Promise.resolve().then(async()=>{
      const pair=/^\[([^\]]+)\](?::(\d+))?$/.exec(key)||/^([^:]+)(?::(\d+))?$/.exec(key);
      const host=pair?pair[1]:key,port=Number(pair?.[2]||25565);
      if(!Number.isInteger(port)||port<1||port>65535)throw Error('Неверный порт');
      const r=await probe(host,port,{timeout:3500});
      const icon=String(r.favicon||'');
      return remember(key,{online:true,players:count(r.players?.online),max:count(r.players?.max),
        sample:(Array.isArray(r.players?.sample)?r.players.sample:[]).slice(0,200).map(p=>p?.name).filter(s=>typeof s==='string'&&s.length<=64),
        motd:String(r.motd?.clean||'').slice(0,400),version:r.version?.name||'',
        ping:Number.isFinite(r.roundTripLatency)?Math.max(0,Math.round(r.roundTripLatency)):null,
        favicon:icon.length<175000 && /^data:image\/png;base64,[A-Za-z0-9+/=]+$/.test(icon)?icon:''});
    }).catch(e=>remember(key,{online:false,error:e.message})).finally(()=>active.delete(key));
    active.set(key,task);return task;
  }
  function save(game,servers,target){
    const dir=path.join(game,'config','hit-glass'),file=path.join(dir,'server.txt');
    const chosen=servers.find(s=>s.ip===target)||servers[0];
    if(!chosen){fs.rmSync(file,{force:true});return;}
    const name=String(chosen.name||chosen.ip).replace(/[\x00-\x1f§]/g,' ').trim().slice(0,60);
    const r=cache.get(chosen.ip.trim()),fresh=r&&now()-r.at<90000;
    fs.mkdirSync(dir,{recursive:true});
    atomicFile(file,[name,fresh?(r.online?'online':'offline'):'unknown',fresh&&r.online?(r.ping??-1):-1,fresh?r.at:now()].join('\n')+'\n');
  }
  return {check,save,recent:()=>Object.fromEntries(cache)};
}
module.exports={statusBoard};
