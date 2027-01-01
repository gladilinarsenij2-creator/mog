'use strict';
const fs=require('node:fs'),path=require('node:path');
const {randomUUID}=require('node:crypto');
const cfg=require('../ui/studio-config');
const defaults=require('../ui/toast.json');
const {resolveManualJava}=require('./java');

function atomic(file,data) {
  fs.mkdirSync(path.dirname(file),{recursive:true});
  const tmp=file+'.'+randomUUID()+'.tmp';
  try {
    fs.writeFileSync(tmp,JSON.stringify(data,null,2),{flag:'wx',mode:0o600});
    fs.renameSync(tmp,file);
  } finally { fs.rmSync(tmp,{force:true}); }
}
function read(file,max=2e6) {
  const stat=fs.lstatSync(file);
  if(!stat.isFile() || stat.size>max)throw Error('Размер или формат файла не подходит');
  return JSON.parse(fs.readFileSync(file,'utf8').replace(/^\uFEFF/,''));
}
function scanProfiles(root) {
  const names=new Set(),versions=new Map();
  const addName=n=>{if(typeof n==='string' && /^[a-z0-9_]{3,16}$/i.test(n))names.add(n);};
  function version(raw,loader='vanilla') {
    if(typeof raw!=='string')return;
    if(/^(fabric|quilt)-loader-/.test(raw)){loader=raw.split('-')[0];raw=raw.split('-').at(-1);}
    if(!['vanilla','fabric','quilt'].includes(loader) || !/^(?:1\.(?:1[6-9]|2[01])(?:\.\d{1,2})?|26\.[1-3](?:\.\d+)?)$/.test(raw))return;
    const [,minor,fix=0]=raw.split('.').map(Number);
    const java=raw.startsWith('26.')?25:minor>=21 || (minor===20 && fix>=5)?21:minor>=18?17:minor===17?16:8;
    const id=loader+'-'+raw;
    versions.set(id,{id,mc:raw,loader,java,title:({fabric:'Fabric ',quilt:'Quilt ',vanilla:'Vanilla '})[loader]+raw,
      subtitle:'Импорт',desc:'Профиль версии',custom:true,visuals:false});
  }
  const json=(d,f)=>{try{return read(path.join(d,f));}catch{return {};}};
  const dirs=p=>{
    try{if(fs.lstatSync(p).isSymbolicLink())return [];
      return fs.readdirSync(p,{withFileTypes:true}).filter(e=>e.isDirectory()&&!e.isSymbolicLink()).slice(0,200).map(e=>path.join(p,e.name));
    }catch{return [];}
  };
  for(const file of ['launcher_profiles.json','launcher_accounts.json','accounts.json','TlauncherProfiles.json','tlauncher_profiles.json','hmcl.json','config.json']){
    const o=json(root,file);
    for(const a of Object.values(o?.accounts||o?.authenticationDatabase||o?.authentication?.accounts||{})){
      addName(a?.minecraftProfile?.name||a?.profile?.name||a?.displayName||a?.mcProfile?.name||a?.username);
      for(const p of Object.values(a?.profiles||{}))addName(p?.displayName);
    }
    for(const p of Object.values(o?.profiles||{}))version(p?.lastVersionId);
  }
  for(const dir of dirs(path.join(root,'versions')))version(path.basename(dir));
  const instances=[root,...dirs(path.join(root,'instances')),...dirs(path.join(root,'profiles'))];
  for(const dir of instances) {
    const mm=json(dir,'mmc-pack.json')?.components;
    if(Array.isArray(mm) && !mm.some(p=>/forge|optifine|liteloader/i.test(p?.uid)))
      version(mm.find(p=>p?.uid==='net.minecraft')?.version,mm.some(p=>p?.uid==='org.quiltmc.quilt-loader')?'quilt':mm.some(p=>p?.uid==='net.fabricmc.fabric-loader')?'fabric':'vanilla');
    for(const f of ['profile.json','instance.json','config.json']){
      const v=json(dir,f),p=v?.metadata||v;
      version(p?.game_version||p?.gameVersion||p?.minecraftVersion||p?.version?.game,p?.loader||p?.modloader||p?.version?.loader||'vanilla');
    }
  }
  return {names:[...names].slice(0,64),versions:[...versions.values()]};
}
/** Локальные параметры запуска никогда не принимаются из импортированного CFG. */
function runtimeOptions(value={}){
  const {slot='',args=''}=value;
  if(typeof slot!=='string'||!/^[a-zA-Z0-9_-]{0,32}$/.test(slot))throw Error('Для папки используй до 32 латинских букв, цифры, дефис или подчёркивание');
  if(typeof args!=='string'||args.length>180)throw Error('Слишком много аргументов JVM');
  const list=args.trim()?args.trim().split(/\s+/):[];
  if(new Set(list.map(s=>s.split('=')[0])).size!==list.length||
    list.some(s=>!/^(-XX:ActiveProcessorCount=([1-9]|[1-5]\d|6[0-4])|-XX:ParallelGCThreads=([1-9]|[12]\d|3[0-2])|-XX:\+UseStringDeduplication)$/.test(s)))
    throw Error('Разрешены только уникальные настройки потока процессора, сборщика мусора и повторяющихся строк');
  return {slot,args:list.join(' ')};
}
function register({ipcMain,dialog,db,save,selVersion,instDir,allVersions,running}) {
  let pending;
  ipcMain.on('hit:defaults',e=>{e.returnValue=defaults;});
  ipcMain.handle('hit:studio',async(e,action,data)=>{
    const v=selVersion();
    if(!v)throw Error('Выбери версию');
    const select=async(properties,filters)=>{
      const r=await dialog.showOpenDialog({properties,filters});return r.canceled?null:r.filePaths[0];
    };
    if(action==='runtime')return runtimeOptions(db.runtime?.[v.id]);
    if(action==='setRuntime'){
      if(running())throw Error('Перед сменой папки закрой игру');
      const options=runtimeOptions(data);
      db.runtime??={};db.runtime[v.id]=options;save(db);return instDir(v);
    }
    if(action==='import'){
      const f=await select(['openFile'],[{name:'Hit CFG',extensions:['json','cfg']}]);
      return f?read(f,65536):null;
    }
    if(action==='apply') {
      cfg.validate(data);
      if(!['fabric-26.2','fabric-26.3','fabric-1.21.11'].includes(v.id)||!db.settings.visuals)
        throw Error('Выбери Fabric 1.21.11, 26.2 или 26.3 и включи визуалы');
      const f=path.join(instDir(v),'config','hit-studio.json');
      if(fs.existsSync(f))fs.copyFileSync(f,f+'.bak');
      atomic(f,data);
      return v.title;
    }
    if(action==='export'||action==='exportToast'){
      const toast=action==='exportToast';
      const o=toast?cfg.validateToast(data,defaults):cfg.validate(data);
      const r=await dialog.showSaveDialog({defaultPath:(toast?'hit-toast':o.misc.name)+'.json'});
      if(!r.canceled)atomic(r.filePath,o);
      return !r.canceled;
    }
    if(action==='scan'){
      pending=null;
      const d=await select(['openDirectory']);
      if(!d)return null;
      pending=scanProfiles(d);return pending;
    }
    if(action==='accept' && pending) {
      db.nicks=[...new Set([...(db.nicks||[]),...pending.names])];
      db.custom??=[];
      for(const x of pending.versions)if(!allVersions().some(a=>a.id===x.id))db.custom.push(x);
      pending=null;save(db);return true;
    }
    if(action==='exportProfiles'){
      const d=await select(['openDirectory','createDirectory']);
      if(!d)return false;
      const f=path.join(d,'.minecraft','launcher_profiles.json');
      if(fs.existsSync(f))throw Error('В этой папке уже есть профили. Выбери пустую папку');
      const profiles=Object.fromEntries(allVersions().filter(p=>p.loader==='vanilla').map(p=>[p.id,{name:p.title,type:'custom',lastVersionId:p.mc}]));
      atomic(f,{profiles});return true;
    }
    if(action==='java'||action==='autoJava'){
      const f=action==='java'?await select(['openFile']):null;
      if(action==='java'&&!f)return null;
      db.javaPaths??={};
      if(f)db.javaPaths[v.id]=resolveManualJava(f,v.java);else delete db.javaPaths[v.id];
      save(db);return f;
    }
    throw Error('Неизвестная операция');
  });
  ipcMain.handle('hit:drop',async(e,file)=>{
    const v=selVersion();
    if(running()||v?.loader!=='fabric')throw Error('Закрой игру и выбери Fabric');
    if(!path.isAbsolute(file)||!file.toLowerCase().endsWith('.jar')||!fs.lstatSync(file).isFile())throw Error('Нужен JAR Fabric');
    const dir=path.join(instDir(v),'mods');
    const name=path.basename(file);
    const zip=new (require('adm-zip'))(file);
    const entry=zip.getEntry('fabric.mod.json');
    if(!entry||entry.header.size>1000000)throw Error('Нет описания Fabric');
    const id=JSON.parse(entry.getData().toString('utf8')).id;
    if(!/^[a-z][a-z0-9_-]{1,63}$/.test(id)||require('./mods').list(instDir(v)).some(m=>m.id===id))
      throw Error('Неверный ID или мод уже установлен');
    const r=await dialog.showMessageBox({type:'question',buttons:['Отмена','Добавить'],defaultId:0,cancelId:0,
      message:'Добавить '+name+' в '+v.title+'?',detail:'Моды выполняют код при запуске игры. Добавляй только файлы из доверенного источника.'});
    if(r.response!==1)return false;
    fs.mkdirSync(dir,{recursive:true});
    fs.copyFileSync(file,path.join(dir,name),fs.constants.COPYFILE_EXCL);
    return true;
  });
}
module.exports={register,scanProfiles,atomic,runtimeOptions};
