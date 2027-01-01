'use strict';
(function(root,make){
  const api=make();
  if(typeof module!=='undefined'&&module.exports)module.exports=api;
  else root.HitFriends=api;
})(globalThis,()=>{
  const lower=n=>String(n||'').toLowerCase();
  const ip=s=>lower(s).trim().replace(/:25565$/,'').replace(/\.$/,'');
  function index({friends,servers,local,net={},info,now}){
    const same=new Map(),sample=new Map(),byIp=new Map(servers.map(s=>[ip(s.ip),s]));
    for(const s of servers){
      const r=info[s.ip];
      if(r?.online&&r.at<=now&&now-r.at<65000&&Array.isArray(r.sample))
        for(const n of r.sample)sample.set(lower(n),s);
    }
    const here=ip(local?.server);
    if(local?.inGame&&now-local.at<5000&&here){
      for(const name of local.online)if(lower(name)!==lower(local.me))same.set(lower(name),byIp.get(here)||{name:local.server});
    }
    return friends.map((f,i)=>{
      const k=lower(f.name),remote=Object.hasOwn(net.rows||{},k)?net.rows[k]:null;
      // The local tab list and a direct heartbeat take precedence over a stale sample.
      const place=same.get(k)||(remote?.mode==='playing'?byIp.get(ip(remote.ip)):!remote?sample.get(k):null);
      const mode=place?'playing':remote?.mode||(net.error||(!net.connected&&(!net.lan||!net.lanReady))?'unknown':'offline');
      const text=place?'Играет на '+place.name:({playing:'Играет в Minecraft',online:'В сети',offline:'Не в сети',unknown:'Нет данных'})[mode];
      return {i,f,mode,text,ip:place?.ip,on:mode==='online'||mode==='playing'};
    }).sort((a,b)=>Number(b.on)-Number(a.on)||Number(b.mode==='playing')-Number(a.mode==='playing')||a.i-b.i);
  }
  return {index};
});
