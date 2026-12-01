// Визуалы для PvP: моды с Modrinth + шейдеры (красивое небо) + подсветка блока + настройки игры.
// Всё ставится автоматически при первом запуске Fabric-версии.
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { getJson, download } = require('./net');

// файл на месте и не битый (сверяем sha1 с Modrinth)
function fileOk(dest, f) {
  try {
    const buf = fs.readFileSync(dest);
    if (buf.length < 4 || buf[0] !== 0x50 || buf[1] !== 0x4b) return false;
    const want = f.hashes && f.hashes.sha1;
    return !want || crypto.createHash('sha1').update(buf).digest('hex') === want;
  } catch { return false; }
}
async function getFile(f, dest) {
  if (fileOk(dest, f)) return;
  for (let i = 0; i < 2; i++) {
    await download(f.url, dest);
    if (fileOk(dest, f)) return;
  }
  try { fs.rmSync(dest, { force: true }); } catch {}
  throw new Error('файл скачался с ошибкой: ' + f.filename);
}

// slug с modrinth.com. Если мода нет под версию — он пропускается. Обязательные библиотеки ставятся сами.
const MODS = [
  { slug: 'fabric-api',        why: 'База для модов' },
  { slug: 'iris',              why: 'Шейдеры: красивое небо, тени, вода' },
  { slug: 'sodium',            why: 'Много FPS' },
  { slug: 'lithium',           why: 'Оптимизация' },
  { slug: 'entityculling',     why: 'Не рисует то, что за стенами — больше FPS' },
  { slug: 'ferrite-core',      why: 'Меньше памяти — меньше фризов', optional: true },
  { slug: 'dynamic-fps',       why: 'Не грузит ПК, когда игра свёрнута', optional: true },
  { slug: 'lambdynamiclights', why: 'Динамический свет от факела в руке' },
  { slug: 'xaeros-minimap',    why: 'Мини-карта с координатами' }
];

const SHADERS = ['complementary-reimagined', 'bsl-shaders', 'makeup-ultra-fast-shaders'];

// 1.16.5 — старая версия; 1.20+, 1.21 и новые 26.x — современные
const isLegacy = (mc) => { const [a, b] = mc.split('.').map(Number); return a === 1 && b < 20; };

const enc = (v) => encodeURIComponent(JSON.stringify(v));

async function latestVersion(idOrSlug, mc, loaders, anyVersion = false) {
  let url = `https://api.modrinth.com/v2/project/${idOrSlug}/version?loaders=${enc(loaders)}`;
  if (!anyVersion) url += `&game_versions=${enc([mc])}`;
  const versions = await getJson(url);
  // сначала стабильный релиз, бета — только если релиза нет
  return versions.find((x) => x.version_type === 'release') || versions[0] || null;
}
// Моды для FPS, которые можно отключить, если с ними игра вылетает (и их библиотека Cloth Config)
const OPTIONAL_PREFIXES = ['ferritecore', 'ferrite-core', 'immediatelyfast', 'moreculling', 'dynamic-fps', 'dynamic_fps', 'dynamicfps', 'cloth-config'];

function disableOptional(gameDir) {
  const modsDir = path.join(gameDir, 'mods');
  const off = path.join(gameDir, 'mods-disabled');
  const moved = [];
  try {
    fs.mkdirSync(off, { recursive: true });
    for (const f of fs.readdirSync(modsDir)) {
      if (OPTIONAL_PREFIXES.some((p) => f.toLowerCase().startsWith(p))) {
        try { fs.renameSync(path.join(modsDir, f), path.join(off, f)); moved.push(f); } catch {}
      }
    }
    // больше не ставить их в этой версии
    const marker = path.join(gameDir, '.mog-mods-v3.json');
    let st = {};
    try { st = JSON.parse(fs.readFileSync(marker, 'utf8')); } catch {}
    st.safeMode = true;
    st.safeModeReason = 'mod-crash';
    fs.writeFileSync(marker, JSON.stringify(st, null, 2));
  } catch {}
  return moved;
}

// Удаляет другие версии того же мода (sodium-fabric-0.9.4… когда ставим sodium-fabric-0.9.2…)
function removeOldCopies(modsDir, filename) {
  const m = filename.match(/^(.*?)[-_]v?\d/);
  if (!m) return;
  const prefix = m[1].toLowerCase() + filename[m[1].length];
  for (const f of fs.readdirSync(modsDir)) {
    if (f !== filename && f.toLowerCase().startsWith(prefix) && /[-_]v?\d/.test(f.slice(prefix.length - 1, prefix.length + 2))) {
      try { fs.rmSync(path.join(modsDir, f), { force: true }); } catch {}
    }
  }
}

const primary = (v) => v.files.find((f) => f.primary) || v.files[0];

// Чужие моды, которые заменил наш собственный мод MogLauncher Client — удаляем
const REPLACED = ['fancymenu', 'konkrete', 'melody', 'fpsoverlay', 'armor_hud', 'modmenu', 'kaleidoscope'];

// Наш мод: меню MogLauncher, плашка с пингом/FPS, броня, инвентарь
function installOwnMod(modsDir, mc, assetsDir) {
  const own = path.join(assetsDir, 'mods', `moglauncher-client-${mc}.jar`);
  for (const f of fs.readdirSync(modsDir)) {
    if (REPLACED.some((p) => f.toLowerCase().startsWith(p))) {
      try { fs.rmSync(path.join(modsDir, f), { force: true }); } catch (e) { console.warn('занят файл', f, e.message); }
    }
  }
  try { if (fs.existsSync(own)) fs.writeFileSync(path.join(modsDir, path.basename(own)), fs.readFileSync(own)); }
  catch (e) { console.warn('мод MogLauncher занят', e.message); }
}

async function installVisuals(gameDir, mc, onStatus, assetsDir, opts = {}) {
  const modsDir = path.join(gameDir, 'mods');
  const shaderDir = path.join(gameDir, 'shaderpacks');
  fs.mkdirSync(modsDir, { recursive: true });
  fs.mkdirSync(shaderDir, { recursive: true });

  // запоминаем, что уже поставлено — новые моды из списка доставятся при следующем запуске
  const marker = path.join(gameDir, '.mog-mods-v3.json');
  let state = { done: [], projects: [], shader: null };
  try { state = { ...state, ...JSON.parse(fs.readFileSync(marker, 'utf8')) }; } catch {
    // переезд со старой версии лаунчера: эти моды уже стоят
    try { const old = JSON.parse(fs.readFileSync(path.join(gameDir, '.mog-visuals-v2.json'), 'utf8')); state.done = old.installed || []; state.shader = old.shader || null; } catch {}
  }
  // если моды удалили руками из папки mods — ставим их заново
  state.files = state.files || {};
  const has = (fn) => fs.existsSync(path.join(modsDir, fn)) || fs.existsSync(path.join(gameDir, 'mods-disabled', fn));
  for (const [id, rec] of Object.entries(state.files)) {
    if (!has(rec.file)) {
      state.done = state.done.filter((x) => x !== id);
      state.projects = state.projects.filter((x) => x !== rec.project);
      delete state.files[id];
    }
  }
  // старые записи без имени файла — один раз перепроверяем эти моды
  state.done = state.done.filter((id) => state.files[id]);
  state.projects = state.projects.filter((p) => Object.values(state.files).some((r) => r.project === p));
  let jars = []; try { jars = fs.readdirSync(modsDir); } catch {}
  if (!jars.some((f) => /^fabric-api/i.test(f))) { state.done = []; state.projects = []; state.files = {}; }
  const legacy = isLegacy(mc);
  // безопасный режим из 1.2.2 мог включиться зря — возвращаем моды для FPS
  if (state.safeMode && !state.safeModeReason) {
    state.safeMode = false;
    const off = path.join(gameDir, 'mods-disabled');
    try { for (const f of fs.readdirSync(off)) fs.renameSync(path.join(off, f), path.join(modsDir, f)); } catch {}
  }
  // FPS Boost: «Вкл» — моды для FPS всегда стоят, «Выкл» — убраны, «Авто» — убираются только если с ними вылет
  const offDir = path.join(gameDir, 'mods-disabled');
  const isOpt = (f) => OPTIONAL_PREFIXES.some((p) => f.toLowerCase().startsWith(p));
  if (opts.fpsBoost === 'on' && state.safeMode) {
    state.safeMode = false; delete state.safeModeReason;
    try { for (const f of fs.readdirSync(offDir)) if (isOpt(f)) fs.renameSync(path.join(offDir, f), path.join(modsDir, f)); } catch {}
  }
  const skipOpt = state.safeMode || opts.fpsBoost === 'off';
  if (opts.fpsBoost === 'off') {
    state.fpsOff = true;
    fs.mkdirSync(offDir, { recursive: true });
    try { for (const f of fs.readdirSync(modsDir)) if (isOpt(f)) fs.renameSync(path.join(modsDir, f), path.join(offDir, f)); } catch {}
  } else if (!state.safeMode && state.fpsOff) {
    state.fpsOff = false;
    try { for (const f of fs.readdirSync(offDir)) if (isOpt(f) && Object.values(state.files).some((r) => r.file === f)) fs.renameSync(path.join(offDir, f), path.join(modsDir, f)); } catch {}
  }
  // ImmediatelyFast и MoreCulling ломают кастомные предметы с серверов (головы, /shop) — убираем всегда
  try {
    fs.mkdirSync(offDir, { recursive: true });
    for (const f of fs.readdirSync(modsDir)) if (/^(immediatelyfast|moreculling)/i.test(f)) fs.renameSync(path.join(modsDir, f), path.join(offDir, f));
  } catch {}
  // Iris для 26.3 пока несовместим с Sodium 0.9 — игра падает при запуске. Убираем, пока не выйдет совместимый.
  const noIris = /^26\.3/.test(String(mc));
  if (noIris) try {
    fs.mkdirSync(offDir, { recursive: true });
    for (const f of fs.readdirSync(modsDir)) if (/^iris/i.test(f)) fs.renameSync(path.join(modsDir, f), path.join(offDir, f));
  } catch {}
  // мини-карту можно выключить в настройках лаунчера
  try {
    fs.mkdirSync(offDir, { recursive: true });
    if (opts.minimap === false) { for (const f of fs.readdirSync(modsDir)) if (/^xaeros?[-_]?minimap/i.test(f)) fs.renameSync(path.join(modsDir, f), path.join(offDir, f)); }
    else { for (const f of fs.readdirSync(offDir)) if (/^xaeros?[-_]?minimap/i.test(f)) fs.renameSync(path.join(offDir, f), path.join(modsDir, f)); }
  } catch {}
  const queue = MODS.filter((m) => !(m.slug === 'iris' && noIris)).filter((m) => !(m.slug === 'xaeros-minimap' && opts.minimap === false)).filter((m) => !(m.modernOnly && legacy) && !(m.optional && skipOpt) && !state.done.includes(m.slug)).map((m) => ({ id: m.slug }));

  let i = 0;
  while (queue.length) {
    const { id, versionId } = queue.shift(); i++;
    onStatus?.(`Ставлю мод: ${id}`, Math.min(0.95, i / (MODS.length + 4)));
    let pid = null;
    try {
      // если другой мод требует точную версию — ставим именно её (так Iris и Sodium всегда совместимы)
      const v = versionId ? await getJson(`https://api.modrinth.com/v2/version/${versionId}`) : await latestVersion(id, mc, ['fabric']);
      if (!state.done.includes(id)) state.done.push(id);
      if (!v || state.projects.includes(v.project_id)) continue;
      state.projects.push(v.project_id); pid = v.project_id;
      const f = primary(v);
      const dest = path.join(modsDir, f.filename);
      removeOldCopies(modsDir, f.filename);
      await getFile(f, dest);
      state.files[id] = { file: f.filename, project: v.project_id };
      // обязательные библиотеки мода; точные версии — вперёд очереди
      for (const d of v.dependencies || []) {
        if (d.dependency_type !== 'required' || !d.project_id || state.projects.includes(d.project_id)) continue;
        const qi = queue.findIndex((q) => q.id === d.project_id);
        if (qi >= 0) queue.splice(qi, 1);
        if (d.version_id) queue.unshift({ id: d.project_id, versionId: d.version_id });
        else queue.push({ id: d.project_id });
      }
    } catch (e) {
      console.warn('mod skip', id, e.message);
      // не получилось — попробуем в следующий раз
      state.done = state.done.filter((x) => x !== id);
      if (pid) state.projects = state.projects.filter((x) => x !== pid);
    }
  }

  // без Fabric API не запустится ни один мод — без неё игру не стартуем
  let jarsNow = []; try { jarsNow = fs.readdirSync(modsDir); } catch {}
  if (!jarsNow.some((f) => /^fabric-api/i.test(f))) {
    fs.writeFileSync(marker, JSON.stringify({ ...state, done: [], projects: [], files: {} }, null, 2));
    throw new Error('Не удалось скачать Fabric API (нужна для модов). Проверь интернет и нажми «Запустить» ещё раз.');
  }

  // Шейдеры («как в реальной жизни») — по умолчанию ВЫКЛ, включаются в настройках лаунчера
  const irisCfg = path.join(gameDir, 'config', 'iris.properties');
  if (!opts.shaders) {
    try {
      fs.mkdirSync(path.join(gameDir, 'config'), { recursive: true });
      let cur = ''; try { cur = fs.readFileSync(irisCfg, 'utf8'); } catch {}
      cur = /enableShaders=/.test(cur) ? cur.replace(/enableShaders=\w+/, 'enableShaders=false') : cur + 'enableShaders=false\n';
      fs.writeFileSync(irisCfg, cur);
    } catch {}
  } else if (state.shader) {
    try { fs.writeFileSync(irisCfg, `enableShaders=true\nshaderPack=${state.shader}\n`); } catch {}
  }
  if (opts.shaders && !state.shader) {
    for (const slug of SHADERS) {
      onStatus?.(`Ставлю шейдеры: ${slug}`, 0.97);
      try {
        const v = (await latestVersion(slug, mc, ['iris'])) || (await latestVersion(slug, mc, ['iris'], true));
        if (!v) continue;
        const f = primary(v);
        const dest = path.join(shaderDir, f.filename);
        await getFile(f, dest);
        state.shader = f.filename;
        break;
      } catch (e) { console.warn('shader skip', slug, e.message); }
    }
    if (state.shader) {
      fs.mkdirSync(path.join(gameDir, 'config'), { recursive: true });
      fs.writeFileSync(path.join(gameDir, 'config', 'iris.properties'), `enableShaders=true\nshaderPack=${state.shader}\n`);
    }
  }
  shaderOutline(shaderDir);
  if (assetsDir) installOwnMod(modsDir, mc, assetsDir);
  fs.writeFileSync(marker, JSON.stringify(state, null, 2));
  return { installed: state.done, shader: state.shader };
}

// Фиолетовая подсветка блока, на который смотришь (настройка шейдера Complementary)
function shaderOutline(shaderDir) {
  let files = [];
  try { files = fs.readdirSync(shaderDir).filter((f) => f.endsWith('.zip')); } catch { return; }
  for (const f of files) {
    const txt = path.join(shaderDir, f + '.txt');
    if (fs.existsSync(txt)) continue;
    fs.writeFileSync(txt, 'SELECT_OUTLINE=3\nSELECT_OUTLINE_I=1.50\nSELECT_OUTLINE_R=1.35\nSELECT_OUTLINE_G=0.35\nSELECT_OUTLINE_B=1.75\n');
  }
}

// ---------- options.txt: язык, PvP-настройки и наш ресурспак с меню ----------
function setOptions(gameDir, legacy, packName) {
  const file = path.join(gameDir, 'options.txt');
  const opts = new Map();
  if (fs.existsSync(file)) {
    for (const line of fs.readFileSync(file, 'utf8').split(/\r?\n/)) {
      const i = line.indexOf(':'); if (i > 0) opts.set(line.slice(0, i), line.slice(i + 1));
    }
  } else {
    // первый запуск — ставим настройки под PvP
    Object.entries({
      lang: 'ru_ru', fov: '0.5', gamma: '1.0', renderDistance: '12', maxFps: '260',
      enableVsync: 'false', particles: '1', bobView: 'false', attackIndicator: '1',
      simulationDistance: '8', entityShadows: 'false', biomeBlendRadius: '1', mipmapLevels: '2',
      renderClouds: '"true"', skipMultiplayerWarning: 'true', onboardAccessibility: 'false',
      tutorialStep: 'none', joinedFirstServer: 'true'
    }).forEach(([k, v]) => opts.set(k, v));
    if (legacy) opts.set('renderClouds', 'true');
  }
  // наш ресурспак с меню всегда включён и стоит сверху
  const id = `file/${packName}`;
  let packs = [];
  try { packs = JSON.parse(opts.get('resourcePacks') || '[]'); } catch {}
  packs = packs.filter((p) => p !== id);
  if (!packs.includes('vanilla')) packs.unshift('vanilla');
  packs.push(id);
  opts.set('resourcePacks', JSON.stringify(packs));
  let inc = [];
  try { inc = JSON.parse(opts.get('incompatibleResourcePacks') || '[]'); } catch {}
  if (!inc.includes(id)) inc.push(id);
  opts.set('incompatibleResourcePacks', JSON.stringify(inc));
  fs.writeFileSync(file, [...opts].map(([k, v]) => `${k}:${v}`).join('\n') + '\n');
}

// Готовит папку версии: меню MogLauncher, настройки, серверы
function prepareInstance(gameDir, v, servers, assetsDir) {
  const legacy = isLegacy(v.mc);
  const packName = 'MogLauncher-Menu.zip';
  const rp = path.join(gameDir, 'resourcepacks');
  fs.mkdirSync(rp, { recursive: true });
  fs.writeFileSync(path.join(rp, packName), fs.readFileSync(path.join(assetsDir, legacy ? 'MogMenu-legacy.zip' : 'MogMenu-modern.zip')));
  setOptions(gameDir, legacy, packName);
  try { require('./nbt').syncServers(path.join(gameDir, 'servers.dat'), servers); } catch (e) { console.warn('servers.dat', e.message); }
}

module.exports = { installVisuals, prepareInstance, disableOptional, MODS };
