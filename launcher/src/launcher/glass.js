'use strict';
const {defaults,validate}=require('../ui/glass-config');
const fs=require('node:fs'),path=require('node:path');
const {atomicFile}=require('./resource-packs');
const supported=new Set(['fabric-26.2','fabric-26.3','fabric-1.21.11']);
function handle(env,action,input){
  const v=env.selVersion();
  if(!v||!supported.has(v.id))throw Error('Выбери встроенный профиль Fabric 1.21.11, 26.2 или 26.3');
  const dir=env.instDir(v),id=path.basename(dir);
  const home=path.join(dir,'config','hit-glass'),file=path.join(home,'style.properties');
  let old=null,values={...defaults};
  if(fs.existsSync(file)){
    const info=fs.lstatSync(file);
    if(!info.isFile()||info.size>4096)throw Error('Повреждён файл настроек оформления');
    old=fs.readFileSync(file,'utf8');
    for(const line of old.split(/\r?\n/)){
      if(!line)continue;
      const m=/^([a-z]+)=(\d{1,4})$/.exec(line);
      if(!m||!Object.hasOwn(defaults,m[1]))throw Error('Неизвестный формат настроек оформления');
      values[m[1]]=Number(m[2]);
    }
    values=validate(values);
  }
  if(action==='save'){
    if(env.running())throw Error('Перед применением закрой игру. В игре можно менять оформление правым Shift.');
    if(input?.id!==id||input?.stamp!==old)throw Error('Настройки изменились. Открой раздел заново.');
    values=validate(input.values);
    const data=Object.entries(values).map(([k,n])=>k+'='+n+'\n').join('');
    fs.mkdirSync(home,{recursive:true});
    if(old!==null)atomicFile(file+'.bak',old);
    atomicFile(file,data);old=data;
  }else if(action!=='read')throw Error('Неизвестная команда');
  return {values,id,stamp:old,mc:v.mc,running:env.running()};
}
function register(env){env.ipcMain.handle('hit:glass',(_,action,input)=>handle(env,action,input));}
module.exports={register,handle};
