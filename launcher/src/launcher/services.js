'use strict';
const fs=require('node:fs'),path=require('node:path'),net=require('node:net');
const {randomUUID}=require('node:crypto');
const {download}=require('./net');
async function curse(endpoint){
  const key=process.env.HIT_CURSEFORGE_KEY;
  if(!key)throw Error('Для CurseForge нужен HIT_CURSEFORGE_KEY');
  const res=await fetch('https://api.curseforge.com/v1/'+endpoint,{headers:{'x-api-key':key,Accept:'application/json'},redirect:'error',signal:AbortSignal.timeout(18000)});
  if(!res.ok)throw Error('CurseForge · HTTP '+res.status);
  return (await res.json()).data;
}
function catalog({ipcMain,selVersion,instDir,running}){
  ipcMain.handle('hit:curse',async(e,op,arg)=>{
    const v=selVersion();
    if(v?.loader!=='fabric')throw Error('Выбери Fabric');
    const filter='modLoaderType=4&gameVersion='+encodeURIComponent(v.mc);
    if(op==='search'||op==='packs'){
      const data=await curse('mods/search?gameId=432&classId='+(op==='packs'?4471:6)+'&pageSize=12&'+filter+'&searchFilter='+encodeURIComponent(String(arg).slice(0,90)));
      return data.map(m=>({id:m.id,name:m.name,url:m.links?.websiteUrl}));
    }
    if(op!=='install'||!Number.isSafeInteger(arg)||arg<=0||running())throw Error('Закрой игру перед установкой');
    const data=await curse('mods/'+arg+'/files?'+filter);
    const file=data.find(f=>f.releaseType===1&&f.downloadUrl&&f.fileName.endsWith('.jar'));
    if(!file || /[\\/:]/.test(file.fileName)||!/^https:\/\//.test(file.downloadUrl))throw Error('Нет подходящего доступного релиза Fabric');
    const hash=file.hashes.find(h=>h.algo===1)?.value;
    if(!hash)throw Error('Нет SHA-1 релиза');
    if(running()||v.id!==selVersion()?.id)throw Error('Состояние игры изменилось');
    const dest=path.join(instDir(v),'mods',file.fileName);
    if(fs.existsSync(dest))throw Error('Уже установлен');
    await download(file.downloadUrl,dest,null,hash);
    return file.fileName;
  });
}

/** Discord IPC. В статус попадают только версия и загрузчик. */
class Presence {
  constructor(clientId){this.clientId=clientId;}
  stop(){
    this.generation=(this.generation||0)+1;
    this.socket?.destroy();this.socket=null;
  }
  async start(version){
    this.stop();
    const generation=this.generation;
    if(!/^\d{15,22}$/.test(this.clientId||''))throw Error('Для Discord нужен HIT_DISCORD_ID');
    for(let i=0;i<10&&this.generation===generation;i++){
      const name='discord-ipc-'+i;
      const endpoint=process.platform==='win32'?'\\\\?\\pipe\\'+name:path.join(process.env.XDG_RUNTIME_DIR||require('node:os').tmpdir(),name);
      try{await this.connect(endpoint,version);return;}catch{this.socket?.destroy();}
    }
    throw Error('Discord не ответил');
  }
  connect(endpoint,version){
    return new Promise((resolve,reject)=>{
      const s=this.socket=net.createConnection(endpoint);
      const deadline=setTimeout(()=>s.destroy(),3500);
      const nonce=randomUUID();
      let bytes=Buffer.alloc(0);
      function send(op,obj){
        const body=Buffer.from(JSON.stringify(obj)),h=Buffer.alloc(8);
        h.writeUInt32LE(op);h.writeUInt32LE(body.length,4);s.write(Buffer.concat([h,body]));
      }
      s.on('connect',()=>send(0,{v:1,client_id:this.clientId}));
      s.on('error',reject);s.on('close',()=>{clearTimeout(deadline);reject(Error('IPC закрыт'));});
      s.on('data',chunk=>{
        bytes=Buffer.concat([bytes,chunk]);
        while(bytes.length>=8){
          const n=bytes.readUInt32LE(4),op=bytes.readUInt32LE();
          if(n>1048576){s.destroy();return;}
          if(bytes.length<8+n)return;
          let msg;
          try{msg=JSON.parse(bytes.subarray(8,8+n));}catch{s.destroy();return;}
          bytes=bytes.subarray(8+n);
          if(op===3)send(4,msg);
          if(op===2||msg.evt==='ERROR'){s.destroy();return;}
          if(msg.evt==='READY')send(1,{cmd:'SET_ACTIVITY',nonce,args:{pid:process.pid,activity:{
            details:'Minecraft '+version.mc,state:version.loader==='fabric'?'Fabric':'Vanilla',timestamps:{start:Math.floor(Date.now()/1000)}}}});
          if(msg.nonce===nonce){clearTimeout(deadline);resolve();}
        }
      });
    });
  }
}
module.exports={catalog,Presence};
