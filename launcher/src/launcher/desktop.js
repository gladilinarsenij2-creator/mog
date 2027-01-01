'use strict';
const fs = require('node:fs');
const path = require('node:path');
const {createHash} = require('node:crypto');
const {atomicFile} = require('./resource-packs');
const presets = require('../ui/studio-config');
const manifest = require('../assets/desktop/manifest.json');
const folder = path.resolve(__dirname, '../assets/desktop');
const supports = mc => Object.hasOwn(manifest.api, mc);

// Внешняя папка комплекта доступна только для чтения. Миры и профили
// остаются в стандартном каталоге Hit, в том числе при обновлении.
function javaFromPack(major, resources=process.resourcesPath, platform=process.platform, arch=process.arch) {
  if(platform!=='win32' || arch!=='x64' || !resources || ![21,25].includes(major))return null;
  const dir=path.join(resources,'runtime','java-'+major);
  try {
    const release=fs.readFileSync(path.join(dir,'release'),'utf8');
    if(!/^OS_NAME="Windows"/m.test(release) || !/^OS_ARCH="(?:amd64|x86_64)"/m.test(release) ||
       Number(/^JAVA_VERSION="(\d+)/m.exec(release)?.[1])!==major)return null;
    for (const file of ['bin/java.exe','bin/javaw.exe','bin/java.dll','bin/server/jvm.dll','lib/modules']) {
      const st=fs.statSync(path.join(dir,file));
      if(!st.isFile() || st.size < (file==='lib/modules'?1000000:1024))return null;
    }
    return path.join(dir,'bin','javaw.exe');
  } catch {return null;}
}

function willCreateStudio(game,v) {
  if(!v || !supports(v.mc) || v.id!=='fabric-'+v.mc || v.loader!=='fabric' || !v.visuals)return false;
  const dir=path.join(game,'config'),target=path.join(dir,'hit-studio.json');
  if([path.join(game,'options.txt'),target,target+'.bak'].some(p=>fs.existsSync(p)))return false;
  return true;
}
function firstProfile(game,v) {
  if(!willCreateStudio(game,v))return false;
  const dir=path.join(game,'config'),target=path.join(dir,'hit-studio.json');
  fs.mkdirSync(dir,{recursive:true});
  const cfg=presets.validate(presets.scene('glass'));
  try {fs.writeFileSync(target,JSON.stringify(cfg,null,2),{flag:'wx'});}
  catch(e){if(e.code==='EEXIST')return false;throw e;}
  return true;
}

function checked(entry,algorithm) {
  if(!/^[a-zA-Z0-9._+-]+\.jar$/.test(entry.file))throw Error('Некорректное имя библиотеки');
  const bytes=fs.readFileSync(path.join(folder,entry.file));
  if(createHash(algorithm).update(bytes).digest('hex')!==entry[algorithm])
    throw Error('Повреждён файл '+entry.file+'. Распакуй архив повторно.');
  return bytes;
}

function loaderProfile(mc) {
  if(!supports(mc))return null;
  const profile=JSON.parse(fs.readFileSync(path.join(folder,'profile-'+mc+'.json'),'utf8'));
  if(profile.inheritsFrom!==mc || !/^fabric-loader-\d+\.\d+\.\d+-[\d.]+$/.test(profile.id) ||
     !profile.id.endsWith('-'+mc) || !profile.libraries.every(lib=>manifest.libraries[lib.name]?.sha1===lib.sha1))
    throw Error('Несовместимый профиль Fabric');
  return profile;
}

function copyLibrary(lib,target) {
  const entry=manifest.libraries[lib.name];
  if(!entry || entry.sha1!==lib.sha1)return false;
  const bytes=checked(entry,'sha256');
  fs.mkdirSync(path.dirname(target),{recursive:true});
  atomicFile(target,bytes);
  return true;
}

const AdmZip = require('adm-zip');
const digest = (data, hash='sha256') => createHash(hash).update(data).digest('hex');

function fabricInfo(bytes) {
  try {
    const zip = new AdmZip(bytes);
    const entry = zip.getEntry('fabric.mod.json');
    if (!entry || entry.header.size > 1024 * 1024) return null;
    return JSON.parse(entry.getData().toString('utf8').replace(/^\uFEFF/, ''));
  } catch { return null; }
}

// Папка не сканируется Fabric. Старые или повреждённые файлы можно вернуть.
// Ссылка, папка или занятый файл не должны приводить к потере данных.
function park(file, bytes) {
  const dir = path.join(path.dirname(file), '..', '.hit-backup');
  fs.mkdirSync(dir, {recursive:true});
  const target = path.join(dir, path.basename(file) + '.' + digest(bytes).slice(0,16) + '.bak');
  if (fs.existsSync(target)) {
    if (!fs.readFileSync(target).equals(bytes)) throw Error('Занята резервная копия ' + target);
    fs.unlinkSync(file);
  } else fs.renameSync(file, target);
}

function localBytes(file) {
  const info = fs.lstatSync(file, {throwIfNoEntry:false});
  if (!info) return null;
  if (!info.isFile()) throw Error('Вместо файла обнаружена папка или ссылка: ' + file);
  return fs.readFileSync(file);
}

// В модах 2.82 и 2.85 fabric.mod.json содержит одну и ту же версию 1.0.0.
// Сравниваем сами файлы, не меняем метку времени при повторном запуске.
function syncStudio(mods, mc, assetsDir, enabled) {
  if (!supports(mc)) return false;
  const name = 'moglauncher-client-' + mc + '.jar';
  const file = path.join(mods, name);
  const old = localBytes(file);
  if (!enabled) {
    if (old && fabricInfo(old)?.id === 'moglauncher') park(file, old);
    return false;
  }
  const bytes = fs.readFileSync(path.join(assetsDir, 'studio', name));
  const meta = fabricInfo(bytes);
  if (meta?.id !== 'moglauncher' || meta.depends?.minecraft !== mc)
    throw Error('Повреждён мод Hit для ' + mc + '. Распакуй комплект заново.');
  if (old) {
    if (old.length === bytes.length && digest(old) === digest(bytes)) return false;
    const previous = fabricInfo(old);
    if (previous && previous.id !== 'moglauncher')
      throw Error('Имя ' + name + ' занято другим модом. Переименуй его в папке mods.');
    // Оставляем исходный файл до успешного атомарного переименования.
    if (!previous) {
      const dir = path.join(mods, '..', '.hit-backup');
      fs.mkdirSync(dir, {recursive:true});
      const copy = path.join(dir, name + '.' + digest(old).slice(0,16) + '.bak');
      if (!fs.existsSync(copy)) fs.copyFileSync(file, copy, fs.constants.COPYFILE_EXCL);
    }
  }
  atomicFile(file, bytes);
  return true;
}

function seedApi(mods, mc, state) {
  if (!supports(mc)) return false;
  const api = manifest.api[mc];
  const recorded = state.files['fabric-api']?.file;
  let active = null;
  const stale = [];
  // 2.82 могла поставить API из Modrinth. Сохраняем совместимые версии.
  // Совпадение префикса, например fabric-api-base, не означает наличие API.
  for (const name of fs.readdirSync(mods)) {
    if (!/^fabric-api(?:[-_.].*)?\.jar$/i.test(name) && name !== recorded) continue;
    const file = path.join(mods, name);
    const bytes = localBytes(file);
    if (!bytes) continue;
    if (name === api.file && digest(bytes,'sha512') === api.sha512) {
      active = name;
      continue;
    }
    const meta = fabricInfo(bytes);
    if (meta?.id === 'fabric-api') {
      const version = String(meta.version || '');
      const suffix = /\+(\d+(?:\.\d+)+)$/.exec(version)?.[1];
      if (name !== api.file && (suffix === mc || (!suffix && meta.depends?.minecraft === mc))) {
        active ||= name;
        continue;
      }
    } else if (meta) {
      if (name === api.file) throw Error('Имя ' + name + ' занято другим модом.');
      continue;
    } else if (name !== api.file && name !== recorded) continue;
    stale.push({file, bytes});
  }
  const source = active ? null : checked(api,'sha512');
  for (const {file, bytes} of stale) park(file, bytes);
  if (source) atomicFile(path.join(mods,api.file), source);
  const file = active || api.file;
  if (file === api.file || file === recorded) state.files['fabric-api'] = {file,project:api.id};
  else delete state.files['fabric-api']; // пользовательская установка
  if (!state.projects.includes(api.id)) state.projects.push(api.id);
  if (!state.done.includes('fabric-api')) state.done.push('fabric-api');
  return !!source;
}

module.exports={javaFromPack,willCreateStudio,firstProfile,loaderProfile,copyLibrary,seedApi,syncStudio};
