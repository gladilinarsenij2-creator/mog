// Каталог модов (как в Pulse): поиск на Modrinth, установка в один клик, вкл/выкл, удаление.
const fs = require('fs');
const path = require('path');
const { getJson, download } = require('./net');
const { scan } = require('./modcheck');

const enc = (v) => encodeURIComponent(JSON.stringify(v));
// эти моды ставит и обновляет сам лаунчер — их нельзя удалить из каталога
const CORE = /^(fabric-api|iris|sodium|lithium|entityculling|moglauncher-client)/i;

async function search(query, mc, offset = 0) {
  const facets = [['categories:fabric'], [`versions:${mc}`], ['project_type:mod']];
  const url = `https://api.modrinth.com/v2/search?limit=30&offset=${offset}&index=${query ? 'relevance' : 'downloads'}`
    + `&facets=${enc(facets)}${query ? '&query=' + encodeURIComponent(query) : ''}`;
  const r = await getJson(url);
  return {
    total: r.total_hits,
    hits: r.hits.map((h) => ({ id: h.project_id, slug: h.slug, title: h.title, desc: h.description, icon: h.icon_url, downloads: h.downloads, follows: h.follows }))
  };
}

function list(gameDir) {
  const res = [];
  const add = (dir, enabled) => {
    const { mods, bad } = scan(dir);
    for (const m of mods) res.push({ file: m.file, name: m.name, id: m.id, version: m.version, enabled, core: CORE.test(m.file) });
    for (const b of bad) res.push({ file: b.file, name: b.file, id: '', version: '', enabled, core: false, broken: b.why });
  };
  add(path.join(gameDir, 'mods'), true);
  add(path.join(gameDir, 'mods-disabled'), false);
  return res.sort((a, b) => a.name.localeCompare(b.name));
}

async function install(gameDir, mc, projectId, depth = 0) {
  const modsDir = path.join(gameDir, 'mods');
  fs.mkdirSync(modsDir, { recursive: true });
  const versions = await getJson(`https://api.modrinth.com/v2/project/${projectId}/version?loaders=${enc(['fabric'])}&game_versions=${enc([mc])}`);
  const v = versions.find((x) => x.version_type === 'release') || versions[0];
  if (!v) throw new Error('Этого мода нет под твою версию игры');
  const f = v.files.find((x) => x.primary) || v.files[0];
  // старая версия этого же мода — убираем
  const installed = scan(modsDir).mods;
  if(path.basename(f.filename)!==f.filename || /[\\/:]/.test(f.filename))throw Error('Некорректное имя файла');
    await download(f.url, path.join(modsDir, f.filename),undefined,f.hashes?.sha512||f.hashes?.sha1);
  const fresh = scan(modsDir).mods.find((m) => m.file === f.filename);
  if (fresh) for (const old of installed) if (old.id === fresh.id && old.file !== f.filename) { try { fs.rmSync(old.full, { force: true }); } catch {} }
  const added = [v.name || f.filename];
  if (depth < 3) {
    const have = new Set(scan(modsDir).mods.map((m) => m.id));
    for (const d of v.dependencies || []) {
      if (d.dependency_type !== 'required' || !d.project_id) continue;
      try {
        const p = await getJson(`https://api.modrinth.com/v2/project/${d.project_id}`);
        if (have.has(p.slug) || have.has(p.slug.replace(/-/g, '_')) || p.slug === 'fabric-api') continue;
        added.push(...(await install(gameDir, mc, d.project_id, depth + 1)));
      } catch {}
    }
  }
  return added;
}

function toggle(gameDir, file, on) {
  if (!on && /^(fabric-api|moglauncher-client)/i.test(path.basename(file))) throw new Error('Без этого мода игра не запустится');
  const a = path.join(gameDir, on ? 'mods-disabled' : 'mods', path.basename(file));
  const bDir = path.join(gameDir, on ? 'mods' : 'mods-disabled');
  fs.mkdirSync(bDir, { recursive: true });
  const target=path.join(bDir, path.basename(file));
  if(fs.existsSync(target))throw Error('Файл с таким именем уже есть. Проверь дубликаты в папке модов.');
  fs.renameSync(a, target);
  return true;
}

function remove(gameDir, file) {
  const name = path.basename(file);
  if (CORE.test(name)) throw new Error('Этот мод нужен лаунчеру — его можно только выключить');
  for (const d of ['mods', 'mods-disabled']) fs.rmSync(path.join(gameDir, d, name), { force: true });
  return true;
}

module.exports = { search, list, install, toggle, remove };
