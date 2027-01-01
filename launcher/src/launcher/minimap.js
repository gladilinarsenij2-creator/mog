'use strict';
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { domainToASCII } = require('node:url');

// Учитываем и старое имя .jar, и xaerominimap-fabric-26.x. Чужие аддоны не трогаем.
const MAP = /^xaeros?[-_]?minimap(?:[-_](?:fabric|fair[-_]?play|v?\d)[-_.+\w ]*)?\.jar$/i;
function files(dir) {
  try { return fs.readdirSync(dir, {withFileTypes:true}).filter(f => f.isFile() && MAP.test(f.name)).map(f => f.name); }
  catch (e) { if (e.code === 'ENOENT') return []; throw e; }
}
function plan(gameDir, requested, scene, install = true) {
  const active = files(path.join(gameDir,'mods'));
  const disabled = files(path.join(gameDir,'mods-disabled'));
  // Без явного выбора не меняем набор модов пользователя или готовой сцены.
  const enabled = requested === true || (requested !== false &&
    (active.length > 0 || (!scene && install && !disabled.length)));
  return { active, disabled, enabled, download: enabled && !active.length && !disabled.length && install };
}
function sync(gameDir, requested, scene, install = true) {
  const p = plan(gameDir,requested,scene,install);
  const from = path.join(gameDir, p.enabled ? 'mods-disabled' : 'mods');
  const to = path.join(gameDir, p.enabled ? 'mods' : 'mods-disabled');
  const move = p.enabled ? (p.active.length ? [] : p.disabled) : p.active;
  if (p.enabled && move.length > 1) throw Error('Несколько версий Xaero. В разделе «Моды» выбери одну версию карты.');
  if (move.length) fs.mkdirSync(to,{recursive:true});
  for (const name of move) {
    if (fs.existsSync(path.join(to,name))) throw Error('Две копии ' + name + '. Проверь «Моды» — файлы сохранены.');
  }
  for (const name of move) fs.renameSync(path.join(from,name),path.join(to,name));
  return plan(gameDir, requested, scene, install);
}
function profile(gameDir) {
  const dir = path.join(gameDir,'config','xaero','minimap');
  const read = f => {
    try {
      if (fs.statSync(f).size > 512*1024) return {};
      const pairs = fs.readFileSync(f,'utf8').matchAll(/^([a-z_][a-z_0-9]*)[ \t]*=[ \t]*([^\r\n]*)/gm);
      return Object.fromEntries([...pairs].map(m=>[m[1],m[2].trim()]));
    } catch { return {}; }
  };
  const id = read(path.join(dir,'client.cfg')).current_profile || 'default';
  if (!/^[\w -]{1,80}$/.test(id)) return {};
  return read(path.join(dir,'profiles',id+'.cfg'));
}
const zoomKeys = [['zoom_in','equal',61],['zoom_out','minus',45]];
function options(gameDir) {
  const file=path.join(gameDir,'options.txt');
  try {
    if (!fs.lstatSync(file).isFile() || fs.statSync(file).size>2*1024*1024) return '';
    return fs.readFileSync(file,'utf8');
  } catch { return ''; }
}
function keys(source) {
  return Object.fromEntries([...source.matchAll(/^(key_[^:\r\n]+):([^\r\n]+)/gm)].map(m=>[m[1],m[2].trim()]));
}
function assignZoom(gameDir, binds = []) {
  const source = options(gameDir), current = keys(source);
  if (!/^version:\d+\r?$/m.test(source)) throw Error('Сначала запусти Minecraft и выйди, чтобы игра сохранила настройки.');
  const file = path.join(gameDir,'options.txt');
  let next = source;
  const assigned=[];
  for(const [suffix,code,glfw] of zoomKeys) {
    const name='key_gui.xaero_'+suffix, target='key.keyboard.'+code;
    if (current[name] !== 'key.keyboard.unknown') continue;
    if (Object.values(current).includes(target) || binds.some(b=>Number(b.code)===glfw))
      throw Error('Клавиша «'+(code==='equal'?'=':'−')+'» занята. Выбери другую в управлении Minecraft.');
    next=next.replace(new RegExp('^'+name.replaceAll('.','\\.')+':key\\.keyboard\\.unknown(?=\\r?$)','gm'),name+':'+target);
    assigned.push(code==='equal'?'=':'−');
  }
  if (next === source) throw Error('Свободных настроек масштаба нет. Проверь управление Minecraft после запуска Xaero.');
  const tmp = file+'.hit-'+crypto.randomUUID();
  try {
    fs.writeFileSync(tmp,next,{flag:'wx'});
    if (source!==options(gameDir)) throw Error('Настройки изменились. Повтори после выхода из игры.');
    fs.copyFileSync(file,tmp+'.bak',fs.constants.COPYFILE_EXCL);
    fs.renameSync(tmp,file);
  } finally { fs.rmSync(tmp,{force:true}); }
  return assigned.join(' и ');
}
function describe(gameDir, settings, scene, install) {
  const p = plan(gameDir, settings.minimap, scene, install);
  const cfg = profile(gameDir), source = options(gameDir), key = keys(source);
  const parts = [p.active.length ? 'Xaero в сборке' : p.disabled.length ? 'Xaero отключён' : 'Xaero не установлен'];
  if (p.enabled) {
    if (p.download) parts.push('установка с Modrinth при запуске');
    else if (!p.active.length && !p.disabled.length) parts.push('для установки включи визуалы Fabric');
    else if (!p.active.length) parts.push('включится при запуске');
    if ((p.disabled.length > 1 && !p.active.length) || p.active.length > 1) parts.push('выбери одну версию в «Модах»');
    if (cfg.display_minimap === 'false' || cfg.minimap_opacity === '0') parts.push('карта скрыта в настройках Xaero');
    if (cfg.display_radar === 'false') parts.push('значки существ скрыты');
    if (cfg.hide_minimap_under_f3 === 'true') parts.push('скрывается при F3');
    if (cfg.hide_minimap_under_screen === 'true') parts.push('скрывается в меню');
    const label = v => v === 'key.keyboard.unknown' ? 'не назначено' :
      ({'key.keyboard.equal':'=', 'key.keyboard.minus':'−'})[v] || (v||'').replace('key.keyboard.','').toUpperCase();
    const noZoom = zoomKeys.every(([id])=>key['key_gui.xaero_'+id]==='key.keyboard.unknown');
    for(const [id,title] of [['minimap_settings','меню'],['enlarge_map','увеличить'],['zoom_in','ближе'],['zoom_out','дальше']]) {
      const k = key['key_gui.xaero_'+id];
      if (k && !(noZoom && id.startsWith('zoom_'))) parts.push(title+' '+label(k));
    }
    if (noZoom) parts.push('клавиши масштаба не назначены');
  } else if (p.active.length) parts.push('отключится при запуске');
  return { enabled:p.enabled, text:parts.join(' · '),
    unbound:p.enabled && /^version:\d+\r?$/m.test(source) && zoomKeys.some(([suffix])=>key['key_gui.xaero_'+suffix]==='key.keyboard.unknown') };
}
// Защита действует до запуска JVM. При вводе адреса внутри Minecraft нужен явный чистый запуск.
function isFunTime(address) {
  const host=domainToASCII(String(address||'').trim().replace(/:\d+$/,'')).toLowerCase().replace(/\.+$/,'');
  return /(^|\.)(?:funtime|fantime)\.su$/.test(host);
}
function launchPlan(version, opts = {}) {
  const address=typeof opts.server==='string' ? opts.server.trim() : '';
  if (opts.server && !address) throw Error('Не удалось определить адрес сервера.');
  if (!isFunTime(address) && opts.clean !== true) return {version, address, clean:false};
  const mc=/^(?:1\.21\.11|26\.[123](?:\.\d+)?)$/.test(version.mc) ? version.mc : '1.21.11';
  return {version:{id:'hit-clean-'+mc, title:'Vanilla '+mc, mc, java:mc.startsWith('26.')?25:21,
    loader:'vanilla',visuals:false},address,clean:true};
}
module.exports={plan,sync,describe,assignZoom,isFunTime,launchPlan};
