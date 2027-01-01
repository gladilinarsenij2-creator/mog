'use strict';
// "Preparing" is intentionally distinct from a running Minecraft client.
function createSession({friends,board,servers,publish,notifyStarted}){
  let active,info,refresh,bootLine='',ver=0;
  function changed(phase){
    friends.stage(phase);
    publish({phase,serial:ver});
  }
  function stop(token){
    if(token!==active||!active)return;
    clearInterval(refresh);refresh=null;active=null;info=null;bootLine='';
    changed('idle');
  }
  function start(account){
    if(active)throw Error('Игра уже запущена');
    active=++ver;info={account,started:false};changed('preparing');
    return active;
  }
  function identify(token,account){
    if(token!==active||!info||info.started||info.account===account)return;
    info.account=account;changed('preparing');
  }
  function watch(token,dir,ip,clean,onStarted){
    if(token!==active)return;
    Object.assign(info,{dir,ip,clean,onStarted});
  }
  async function update(token){
    if(token!==active||!info?.started||info.clean||!info.dir)return;
    const target=info.current||info.ip||servers()[0]?.ip;
    if(!target||!servers().some(s=>s.ip===target))return;
    try{
      await board.check(target);
      if(token===active&&info?.started&&target===(info.current||info.ip||servers()[0]?.ip))
        board.save(info.dir,servers(),target);
    }catch{}
  }
  function confirm(token){
    if(token!==active||!info||info.started)return;
    info.started=true;changed('playing');
    if(!info.clean){update(token);refresh=setInterval(()=>update(token),30000);refresh.unref?.();}
    info.onStarted?.();
    notifyStarted?.();
  }
  function line(token,chunk){
    if(token!==active||!info||info.started)return;
    const line=bootLine+String(chunk);
    bootLine=line.slice(-140);
    if(/Setting user:\s*\S|Backend library:|OpenGL version|Reloading ResourceManager|LWJGL [23]\./i.test(line))confirm(token);
  }
  function bridge(g){
    if(!info||info.clean||!info.dir)return false;
    if(g?.inGame===true)confirm(active);
    if(!info.started)return false;
    friends.world(g);
    const target=g?.inGame&&typeof g.server==='string'?servers().find(s=>s.ip.toLowerCase()===g.server.toLowerCase())?.ip:null;
    if(target!==info.current){info.current=target;update(active);}
    return true;
  }
  return {start,line,bridge,stop,watch,identify,playing:()=>!!info?.started,account:()=>info?.account,
    snapshot:()=>({phase:info?info.started?'playing':'preparing':'idle',serial:ver})};
}
module.exports={createSession};
