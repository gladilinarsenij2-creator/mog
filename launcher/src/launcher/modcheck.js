// Проверка папки mods перед запуском: чтобы игра запускалась с первого раза.
// - битые .jar и моды не для Fabric (Forge и т.п.) убираем в mods-disabled
// - одинаковые моды разных версий: оставляем один
// - не хватает библиотеки — скачиваем её с Modrinth, а если не вышло — убираем мод, которому она нужна
// - после вылета разбираем ошибку Fabric и убираем мод, который мешает
const fs = require('fs');
const path = require('path');
const AdmZip = require('adm-zip');
const { getJson, download } = require('./net');

// эти зависимости даёт сама игра / загрузчик
const BUILTIN = new Set(['minecraft', 'java', 'fabricloader', 'fabric-loader', 'mixinextras']);
const enc = (v) => encodeURIComponent(JSON.stringify(v));

function readModJson(zip) {
  const e = zip.getEntry('fabric.mod.json');
  if (!e) return null;
  try { return JSON.parse(e.getData().toString('utf8').replace(/^﻿/, '').replace(/[\u0000-\u0019]+/g, ' ')); } catch { return null; }
}

// все id, которые даёт мод (вместе с вложенными библиотеками внутри jar)
function collectProvides(zip, meta, out, depth = 0) {
  if (!meta) return;
  if (meta.id) out.add(meta.id);
  for (const p of meta.provides || []) out.add(typeof p === 'string' ? p : p.id);
  if (depth > 2) return;
  for (const j of meta.jars || []) {
    try {
      const inner = new AdmZip(zip.getEntry(j.file).getData());
      collectProvides(inner, readModJson(inner), out, depth + 1);
    } catch {}
  }
}

function scan(modsDir) {
  const mods = [];
  const bad = [];
  let files = [];
  try { files = fs.readdirSync(modsDir).filter((f) => f.toLowerCase().endsWith('.jar')); } catch {}
  for (const file of files) {
    const full = path.join(modsDir, file);
    try {
      const zip = new AdmZip(full);
      const meta = readModJson(zip);
      if (!meta || !meta.id) { bad.push({ file, why: 'не для Fabric' }); continue; }
      const provides = new Set();
      collectProvides(zip, meta, provides);
      mods.push({ file, full, id: meta.id, name: meta.name || meta.id, version: String(meta.version || ''), depends: meta.depends || {}, provides, mtime: fs.statSync(full).mtimeMs });
    } catch { bad.push({ file, why: 'файл повреждён' }); }
  }
  return { mods, bad };
}

function moveOff(gameDir, file) {
  const off = path.join(gameDir, 'mods-disabled');
  fs.mkdirSync(off, { recursive: true });
  const dest = path.join(off, file);
  try { fs.rmSync(dest, { force: true }); } catch {}
  try { fs.renameSync(path.join(gameDir, 'mods', file), dest); return true; } catch { return false; }
}

function managedFiles(gameDir) {
  try { return new Set(Object.values(JSON.parse(fs.readFileSync(path.join(gameDir, '.mog-mods-v3.json'), 'utf8')).files || {}).map((r) => r.file)); } catch { return new Set(); }
}

async function fetchDependency(id, mc, modsDir) {
  for (const slug of [...new Set([id, id.replace(/_/g, '-'), id.replace(/-/g, '_')])]) {
    try {
      const list = await getJson(`https://api.modrinth.com/v2/project/${slug}/version?loaders=${enc(['fabric'])}&game_versions=${enc([mc])}`);
      const v = list.find((x) => x.version_type === 'release') || list[0];
      if (!v) continue;
      const f = v.files.find((x) => x.primary) || v.files[0];
      if(path.basename(f.filename)!==f.filename || /[\\/:]/.test(f.filename))throw Error('Некорректное имя файла');
    await download(f.url, path.join(modsDir, f.filename),undefined,f.hashes?.sha512||f.hashes?.sha1);
      return f.filename;
    } catch {}
  }
  return null;
}

// Возвращает список сообщений для пользователя
async function checkMods(gameDir, mc, onStatus) {
  const modsDir = path.join(gameDir, 'mods');
  const notes = [];
  if (!fs.existsSync(modsDir)) return notes;
  onStatus?.('Проверяю моды…', 0.98);

  let { mods, bad } = scan(modsDir);
  for (const b of bad) if (moveOff(gameDir, b.file)) notes.push(`Убрал ${b.file} — ${b.why}`);

  // дубликаты: оставляем тот, что ставит лаунчер, иначе самый новый
  const managed = managedFiles(gameDir);
  const byId = new Map();
  for (const m of mods) { if (!byId.has(m.id)) byId.set(m.id, []); byId.get(m.id).push(m); }
  for (const [, list] of byId) {
    if (list.length < 2) continue;
    list.sort((a, b) => (managed.has(b.file) - managed.has(a.file)) || (b.mtime - a.mtime));
    for (const extra of list.slice(1)) if (moveOff(gameDir, extra.file)) notes.push(`Убрал копию мода ${extra.name}: ${extra.file}`);
  }

  // недостающие библиотеки
  for (let pass = 0; pass < 3; pass++) {
    ({ mods } = scan(modsDir));
    const have = new Set();
    for (const m of mods) for (const p of m.provides) have.add(p);
    const missing = new Map();
    for (const m of mods) for (const dep of Object.keys(m.depends)) {
      if (BUILTIN.has(dep) || have.has(dep) || dep.startsWith('fabric-') && have.has('fabric-api')) continue;
      if (!missing.has(dep)) missing.set(dep, []);
      missing.get(dep).push(m);
    }
    if (!missing.size) break;
    let changed = false;
    for (const [dep, users] of missing) {
      onStatus?.(`Докачиваю библиотеку для модов: ${dep}`, 0.98);
      const got = await fetchDependency(dep, mc, modsDir);
      if (got) { notes.push(`Докачал ${dep} (нужен для ${users.map((u) => u.name).join(', ')})`); changed = true; continue; }
      for (const u of users) {
        if (u.id === 'moglauncher') continue;
        if (moveOff(gameDir, u.file)) { notes.push(`Отключил ${u.name}: нужна библиотека ${dep}, а её нет под эту версию`); changed = true; }
      }
    }
    if (!changed) break;
  }
  return notes;
}

// Разбор ошибки Fabric после вылета. Возвращает { fabricApiMissing, culprits: [file] }
function analyzeCrash(gameDir, lines) {
  const text = lines.join('\n');
  const res = { fabricApiMissing: /requires[^\n]*fabric-api[^\n]*missing/i.test(text) || /requires[^\n]*fabric-api/i.test(text) && /missing/i.test(text), culprits: [] };
  const ids = new Set();
  for (const m of text.matchAll(/(?:Mod|mod) '[^']*' \(([a-z0-9_\-]+)\)/g)) ids.add(m[1]);
  for (const m of text.matchAll(/Mixin apply for mod ([a-z0-9_\-]+) failed/gi)) ids.add(m[1]);
  for (const m of text.matchAll(/from mod ([a-z0-9_\-]+)/gi)) ids.add(m[1]);
  if (!ids.size) return res;
  const managed = managedFiles(gameDir);
  const { mods } = scan(path.join(gameDir, 'mods'));
  for (const m of mods) {
    if (!ids.has(m.id) || m.id === 'moglauncher' || managed.has(m.file)) continue;
    res.culprits.push(m);
  }
  return res;
}

module.exports = { checkMods, analyzeCrash, moveOff, scan };
