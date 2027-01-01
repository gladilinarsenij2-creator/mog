// Визуалы для PvP: моды с Modrinth + шейдеры (красивое небо) + подсветка блока + настройки игры.
// Всё ставится автоматически при первом запуске Fabric-версии.
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { getJson, download } = require('./net');
const { syncStudio, seedApi } = require('./desktop');
const { atomicFile } = require('./resource-packs');
const safeName = name => typeof name === 'string' && !/[\\/:]/.test(name) && /\.jar$/i.test(name);
const minimap = require('./minimap');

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
  if(path.basename(f.filename)!==f.filename || /[\\/:]/.test(f.filename))throw Error('Некорректное имя файла');
  if (fileOk(dest, f)) return;
  if (fs.existsSync(dest)) throw Error('Имя уже занято: ' + f.filename);
  for (let i = 0; i < 2; i++) {
    await download(f.url, dest,undefined,f.hashes?.sha512||f.hashes?.sha1);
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

// Управляем только файлами, которые записал сам лаунчер. Совпадения по
// префиксу недостаточно: рядом могут лежать моды, установленные вручную.
function moveManaged(state, from, to, matches) {
  const moved = [];
  for (const record of Object.values(state.files || {})) {
    const name = record?.file;
    if (!safeName(name) || !matches(name)) continue;
    const source = path.join(from, name), target = path.join(to, name);
    if (!fs.existsSync(source) || fs.existsSync(target)) continue;
    try {
      if (!fs.lstatSync(source).isFile()) continue;
      fs.mkdirSync(to, {recursive:true});
      fs.renameSync(source, target);
      moved.push(name);
    } catch (e) { console.warn('Не удалось переместить', name, e.message); }
  }
  return moved;
}

const optionalMod = name => OPTIONAL_PREFIXES.some(p => name.toLowerCase().startsWith(p));

function disableOptional(gameDir) {
  const marker = path.join(gameDir, '.mog-mods-v3.json');
  const state = readState(gameDir, marker);
  const moved = moveManaged(state, path.join(gameDir, 'mods'), path.join(gameDir, 'mods-disabled'), optionalMod);
  state.safeMode = true;
  state.safeModeReason = 'mod-crash';
  try { atomicFile(marker, JSON.stringify(state, null, 2)); } catch {}
  return moved;
}

function readState(gameDir, marker) {
  let state = {};
  try { state = JSON.parse(fs.readFileSync(marker, 'utf8')); } catch {
    try { state.shader = JSON.parse(fs.readFileSync(path.join(gameDir,'.mog-visuals-v2.json'),'utf8')).shader; } catch {}
  }
  if (!state || typeof state !== 'object' || Array.isArray(state)) state = {};
  const files = Object.entries(state.files || {}).filter(([,rec]) => safeName(rec?.file) &&
    ['mods','mods-disabled'].some(dir => fs.existsSync(path.join(gameDir, dir, rec.file))));
  state.files = Object.fromEntries(files);
  state.done = files.map(([id]) => id);
  state.projects = [...new Set(files.map(([,rec]) => rec.project).filter(Boolean))];
  state.shader ||= null;
  return state;
}

// Не подменяем другую версию мода, в том числе отключённую пользователем.
function alreadyPresent(gameDir, filename) {
  const base = name => name.toLowerCase().replace(/[-_]v?\d.*$/, '').replace(/\.jar$/, '');
  return ['mods', 'mods-disabled'].some(dir => {
    const root = path.join(gameDir, dir);
    return fs.existsSync(root) && fs.readdirSync(root).some(name =>
      safeName(name) && base(name) === base(filename));
  });
}

function offline() {
  try { return require('electron').net?.isOnline() === false; } catch { return false; }
}

const primary = (v) => v.files.find((f) => f.primary) || v.files[0];

function studioScene(gameDir) {
  const file=path.join(gameDir,'config','hit-studio.json');
  try {
    if(!fs.existsSync(file) || fs.statSync(file).size>65536)return false;
    const cfg=require('../ui/studio-config').validate(JSON.parse(fs.readFileSync(file,'utf8')));
    return cfg.misc.visualOnly && cfg.visuals.scene!=='custom';
  }catch{return false;}
}
async function installVisuals(gameDir, mc, onStatus, assetsDir, opts = {}) {
  const modsDir = path.join(gameDir, 'mods');
  const offDir = path.join(gameDir, 'mods-disabled');
  const marker = path.join(gameDir, '.mog-mods-v3.json');
  const enabled = opts.enabled !== false;
  const state = readState(gameDir, marker);
  // Сначала локальный комплект. Не требуется ни Modrinth, ни папка шейдеров.
  try {
    if (enabled) fs.mkdirSync(modsDir, {recursive:true});
    if (syncStudio(modsDir, mc, assetsDir || path.resolve(__dirname,'../assets'), enabled))
      onStatus?.('Мод Hit обновлён из комплекта', 1);
    if (!enabled) return {installed:[],shader:null};
    if (seedApi(modsDir, mc, state)) onStatus?.('Fabric API из сборки', 1);
  } catch (e) {
    const error = new Error('Не удалось подготовить мод Hit для ' + mc + '. ' + e.message, {cause:e});
    error.code = 'HIT_MODULE';
    throw error;
  }

  const cosmetics = studioScene(gameDir);
  const shaderDir = path.join(gameDir, 'shaderpacks');
  const legacy = isLegacy(mc);
  let skipNetwork = opts.offline === true || offline();
  const disable = test => moveManaged(state, modsDir, offDir, test);
  const restore = test => moveManaged(state, offDir, modsDir, test);
  if (state.safeMode && (!state.safeModeReason || opts.fpsBoost === 'on')) {
    state.safeMode = false;
    delete state.safeModeReason;
    restore(optionalMod);
  }
  const skipOpt = state.safeMode || opts.fpsBoost === 'off';
  if (opts.fpsBoost === 'off') {
    state.fpsOff = true;
    disable(optionalMod);
  } else if (!state.safeMode && state.fpsOff) {
    state.fpsOff = false;
    restore(optionalMod);
  }
  disable(f => /^(immediatelyfast|moreculling)/i.test(f));
  const noIris = /^26\.3/.test(String(mc));
  if (noIris) disable(f => /^iris/i.test(f));
  let map;
  try { map=minimap.sync(gameDir,opts.minimap,cosmetics); }
  catch(e){e.code='HIT_MAP';throw e;}

  // Записываем локальное состояние до обращения к сети, даже если в дальнейшем
  // внешние моды или шейдеры окажутся недоступны.
  const save = () => {
    const data = JSON.stringify(state, null, 2);
    if (!fs.existsSync(marker) || fs.readFileSync(marker,'utf8') !== data) atomicFile(marker, data);
  };
  save();
  const jars = fs.readdirSync(modsDir);
  const queue = skipNetwork ? [] : MODS.filter(m => m.slug!=='fabric-api' || !jars.some(name=>/^fabric-api(?:[-_.].*)?\.jar$/i.test(name)))
    .filter(m => !cosmetics || m.slug !== 'lambdynamiclights')
    .filter(m => !(m.slug === 'iris' && (noIris || (cosmetics && !opts.shaders))))
    .filter(m => m.slug === 'xaeros-minimap' ? map.download :
      !(m.modernOnly && legacy) && !(m.optional && skipOpt) && !state.done.includes(m.slug))
    .map(m => ({ id:m.slug }));

  let i = 0;
  while (queue.length) {
    const { id, versionId } = queue.shift(); i++;
    onStatus?.(`Ставлю мод: ${id}`, Math.min(0.95, i / (MODS.length + 4)));
    let pid = null;
    try {
      // если другой мод требует точную версию — ставим именно её (так Iris и Sodium всегда совместимы)
      const v = versionId ? await getJson(`https://api.modrinth.com/v2/version/${versionId}`) : await latestVersion(id, mc, ['fabric']);
      if (!state.done.includes(id)) state.done.push(id);
      if (!v || state.projects.includes(v.project_id)) {
        if (!v) state.done = state.done.filter(x => x !== id);
        continue;
      }
      state.projects.push(v.project_id); pid = v.project_id;
      const f = primary(v);
      const dest = path.join(modsDir, f.filename);
      if (!safeName(f.filename)) throw Error('Некорректное имя мода');
      if (alreadyPresent(gameDir, f.filename)) continue;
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
      // Не ждём тайм-аут каждого необязательного мода, если сеть оборвалась.
      if (/ENOTFOUND|EAI_AGAIN|ENETUNREACH|ETIMEDOUT|ERR_INTERNET_DISCONNECTED|ERR_NAME_NOT_RESOLVED|ERR_TIMED_OUT|fetch failed|aborted/i.test(e.message)) {
        skipNetwork = true;
        break;
      }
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
  if (opts.shaders && !state.shader && !skipNetwork) {
    fs.mkdirSync(shaderDir, {recursive:true});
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
  save();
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
  const firstHitPack = packs.findIndex(pack => require('./resource-packs').packName.test(pack));
  if (firstHitPack === -1) packs.push(id);
  else packs.splice(firstHitPack, 0, id);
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

module.exports = { installVisuals, prepareInstance, disableOptional, MODS, studioScene };
