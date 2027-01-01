'use strict';
// Один цикл на все источники событий — запуск, таймер, восстановление сети и кнопка.
module.exports=function session({updater,current,dir,appDir,notify,progress,busy,quit,log,setTimer=setTimeout,clearTimer=clearTimeout}){
  let pending,file,job,installing=false,timer,stopped=false,failures=0,phase='idle',last=-1,message='';
  const snapshot=()=>pending?{version:pending.version,notes:pending.notes,phase,message,percent:Math.max(last,0)}:null;
  function schedule(ms){
    clearTimer(timer);
    if(!stopped&&!installing)timer=setTimer(()=>check().catch(()=>{}),ms);
  }
  function state(next,msg=''){
    phase=next;message=msg;
    notify(snapshot());
  }
  async function refresh(){
    let next;
    try{next=await updater.check(current);}
    catch(e){if(!pending||file)throw e;next=pending;}
    if(!next&&!pending)return null;
    if(next&&(!pending||updater.newer(next.version,pending.version)||next.version===pending.version&&next.sha256!==pending.sha256)){
      file=null;pending=next;last=-1;
    }
    if(!file){
      state('downloading');
      file=await updater.prepare(pending,dir,p=>{
        const pct=Math.min(100,Math.max(0,Math.round(p*100)));
        if(last!==pct){last=pct;progress(pct/100);}
      });
    }
    state('ready');return snapshot();
  }
  function check(){
    if(job)return job;
    if(installing||stopped)return Promise.resolve(snapshot());
    clearTimer(timer);
    job=refresh().then(v=>{failures=0;return v;}).catch(e=>{
      log(e.message+(e.cause?.message?' ('+e.cause.message+')':''));
      failures++;
      if(pending&&!file)state('error',e.message);
      throw e;
    }).finally(()=>{
      job=null;
      schedule(failures?Math.min(600000,30000*2**Math.min(5,failures-1)):1800000);
    });
    return job;
  }
  async function install(version){
    if(installing)throw Error('Обновление уже устанавливается');
    if(busy())throw Error('Сначала закрой Minecraft');
    if(!pending||!file||job||phase!=='ready'||pending.version!==version)throw Error('Подожди завершения проверки обновления');
    installing=true;clearTimer(timer);state('installing');
    try{
      await updater.install(pending,file,appDir);
      quit();
    }catch(e){installing=false;file=null;state('error',e.message);schedule(30000);throw e;}
  }
  return {check,install,snapshot,schedule,installing:()=>installing,stop(){stopped=true;clearTimer(timer);}};
};
