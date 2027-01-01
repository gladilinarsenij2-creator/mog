'use strict';
const fs = require('node:fs');
const path = require('node:path');
const zlib = require('node:zlib');
const Zip = require('adm-zip');
const {options,formats,atomicFile} = require('./resource-packs');
const {atomic} = require('./studio');
const layer = 'Hit-North-Totem.zip';
const tag = 'file/'+layer;
const supported = ['fabric-1.21.11','fabric-26.2','fabric-26.3'];
const bonus = [
  ['pet','pet_penguin'],['hat','crown_ice'],['back','wings_ice'],['pet','pet_cat'],
  ['back','dragon_wings'],['hat','crown_amethyst'],['pet','pet_dragon']
];
function safeRead(file,max) {
  if(!fs.existsSync(file))return '';
  const stat=fs.lstatSync(file);
  if(!stat.isFile()||stat.size>max)throw Error('Проверь данные сезона в config/hit-north');
  return fs.readFileSync(file,'utf8');
}
function progress(folder,now=new Date()) {
  const values=Object.fromEntries(safeRead(path.join(folder,'travel.properties'),4096)
    .split(/\r?\n/).filter(s=>/^[a-z]+=[0-9]{1,8}$/.test(s)).map(s=>s.split('=')));
  const today=Math.floor(Date.UTC(now.getFullYear(),now.getMonth(),now.getDate())/86400000);
  const xp=Math.min(3500,Number(values.xp||0));
  return {xp,level:Math.floor(xp/100),today:['walk','jump','hit','time'].map(k=>Number(values.day)===today?Number(values[k]||0):0)};
}
function validArt(a){
  return Array.isArray(a)&&a.length===256&&a.every(c=>c===null||typeof c==='string'&&/^#[a-f0-9]{6}$/i.test(c));
}
function chunk(type,data) {
  const len=Buffer.alloc(4),crc=Buffer.alloc(4);
  len.writeUInt32BE(data.length);
  const bytes=Buffer.concat([Buffer.from(type),data]);
  let v=0xffffffff;
  for(const b of bytes){
    v^=b;
    for(let i=0;i<8;i++)v=(v>>>1)^(v&1?0xedb88320:0);
  }
  crc.writeUInt32BE((~v)>>>0);
  return Buffer.concat([len,bytes,crc]);
}
function texture(a) {
  if(!validArt(a)||!a.some(Boolean))throw Error('Нарисуй хотя бы один пиксель');
  const raw=Buffer.alloc(16*65),header=Buffer.alloc(13);
  header.writeUInt32BE(16);header.writeUInt32BE(16,4);header[8]=8;header[9]=6;
  for(let i=0;i<256;i++)if(a[i])raw.writeUInt32BE(parseInt(a[i].slice(1)+'ff',16),Math.floor(i/16)*65+1+(i%16)*4);
  return Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',header),chunk('IDAT',zlib.deflateSync(raw)),chunk('IEND',Buffer.alloc(0))]);
}
function setTotem(dir,mc,art) {
  if(!Object.hasOwn(formats,mc))throw Error('Неподдерживаемая версия');
  const conf=options(dir),ids=conf.ids.filter(id=>id!==tag);
  const packs=path.join(dir,'resourcepacks'),f=path.join(packs,layer);
  const metaName='assets/hit_north/owner.txt';
  if(art===null&&!conf.ids.includes(tag))return;
  if(fs.existsSync(f)){
    const info=fs.lstatSync(f);
    if(!info.isFile()||info.size>65536)throw Error('Одноимённый ресурс-пак занят');
    const zip=new Zip(f),owner=zip.getEntry(metaName);
    if(!owner||owner.header.size!==10||zip.readAsText(metaName)!=='Hit Studio')
      throw Error('Одноимённый ресурс-пак занят');
  }
  if(art!==null) {
    const png=texture(art),format=formats[mc];
    const zip=new Zip();
    zip.addFile(metaName,Buffer.from('Hit Studio'));
    zip.addFile('pack.mcmeta',Buffer.from(JSON.stringify({pack:{description:'Hit • Северный путь',pack_format:format[0],min_format:format,max_format:format}})));
    zip.addFile('assets/minecraft/textures/item/totem_of_undying.png',png);
    fs.mkdirSync(packs,{recursive:true});
    atomicFile(f,zip.toBuffer());
    if(!ids.includes('vanilla'))ids.unshift('vanilla');
    ids.push(tag);
  }
  const lines=conf.lines.filter(l=>!/^resourcePacks:/.test(l)).map(l=>l.startsWith('incompatibleResourcePacks:')?'incompatibleResourcePacks:'+JSON.stringify(conf.incompatible.filter(id=>id!==tag)):l);
  while(lines.at(-1)==='')lines.pop();
  lines.push('resourcePacks:'+JSON.stringify(ids));
  fs.mkdirSync(dir,{recursive:true});
  if(conf.exists)atomicFile(conf.file+'.hit-north.bak',fs.readFileSync(conf.file));
  atomicFile(conf.file,lines.join('\n')+'\n');
}
function handle(env,action,data) {
  const {db,save,running,instDir,selVersion}=env;
  const v=selVersion();
  if(!v||!supported.includes(v.id))throw Error('Для сезона выбери Fabric 1.21.11, 26.2 или 26.3');
  const dir=instDir(v),folder=path.join(dir,'config','hit-north'),file=path.join(folder,'locker.json');
  const travel=progress(folder);
  const state=JSON.parse(safeRead(file,65536)||'{}');
  const claimed=new Set((Array.isArray(state.claimed)?state.claimed:[]).filter(n=>Number.isInteger(n)&&n>=0&&n<=35));
  const locker={claimed:[...claimed],art:validArt(state.art)?state.art:null};
  switch(action){
    case 'read': break;
    case 'claim':
      if(!Number.isInteger(data)||data<0||data>travel.level||claimed.has(data))throw Error('Эта награда сейчас недоступна');
      locker.claimed.push(data);atomic(file,locker); break;
    case 'equip': {
      if(!Number.isInteger(data)||data<5||data>35||data%5||!claimed.has(data))throw Error('Сначала открой сундук');
      if(running())throw Error('Закрой игру перед сменой образа');
      const [slot,id]=bonus[data/5-1];
      const cf=path.join(dir,'config','moglauncher-cosmetics.properties');
      const current={...db.settings.cosmetic};
      if(fs.existsSync(cf)&&fs.statSync(cf).mtimeMs>(db.settings.cosmeticStamp||0)){
        for(const row of safeRead(cf,16384).split(/\r?\n/)){
          const m=/^(hat|back|pet|cape|neck)=([a-z0-9_-]+)$/i.exec(row);
          if(m)current[m[1]]=m[2];
        }
      }
      db.settings.cosmetic={...current,[slot]:id};db.settings.cosmeticStamp=Date.now();save(db);break;
    }
    case 'save':case 'apply':
      if(!validArt(data))throw Error('Неверный формат рисунка');
      if(action==='apply'){
        if(running())throw Error('Закрой Minecraft перед применением текстуры');
        setTotem(dir,v.mc,data);
      }
      locker.art=data;atomic(file,locker);break;
    case 'reset':
      if(running())throw Error('Закрой Minecraft перед отключением текстуры');
      setTotem(dir,v.mc,null);break;
    default:throw Error('Неизвестное действие сезона');
  }
  return {...travel,...locker,enabled:options(dir).ids.includes(tag),version:v.mc,visuals:!!db.settings.visuals,bonus};
}
function register(env){env.ipcMain.handle('hit:north',(_ev,action,data)=>handle(env,action,data));}
module.exports={register,handle,progress,texture,setTotem};
