const { app, BrowserWindow, ipcMain, shell, clipboard, dialog } = require('electron');
const path = require('path');
const fs = require('fs');
const { Client, Authenticator } = require('minecraft-launcher-core');
const { Auth } = require('msmc');
const mcUtil = require('minecraft-server-util');

const VERSIONS = require('./src/launcher/versions');
const packs = require('./src/launcher/packs');
const { ensureJava, resolveManualJava } = require('./src/launcher/java');
const { ensureFabric, repairLibraries } = require('./src/launcher/fabric');
const { installVisuals, prepareInstance, disableOptional } = require('./src/launcher/visuals');
const { checkMods, analyzeCrash, moveOff } = require('./src/launcher/modcheck');
const net = require('./src/launcher/net');
const updater = require('./src/launcher/updater');
const mods = require('./src/launcher/mods');
const bridge = require('./src/launcher/bridge');
const music = require('./src/launcher/music');
net.patchRequest(() => net.isMirror()); // игра качается с зеркала, если Mojang недоступен

// Папка игры: %APPDATA%/.moglauncher
const ROOT = path.join(app.getPath('appData'), '.moglauncher');
const STORE = path.join(ROOT, 'launcher.json');
fs.mkdirSync(ROOT, { recursive: true });

// ---------- хранилище ----------
const defaults = {
  selected: VERSIONS[0].id,
  account: { type: 'offline', name: 'Player' }, // { type: 'microsoft'|'offline', name, uuid, msSave? }
  settings: { ram: 4, javaExecutable: '', fpsLimit: null, vsync: 'profile', visuals: true, closeOnLaunch: false, afterLaunch: 'stay', fpsBoost: 'auto', fullscreen: false, width: 1280, height: 720,
    crosshair: { enabled: true, style: 3, color: '#B56CFF', opacity: 100, size: 5, thickness: 1, gap: 2, outline: true }, crosshairStamp: 0, deathMarks: true,
    cosmetic: { cape: 'moglauncher', hat: 'none', back: 'none', neck: 'none', pet: 'none' }, cosmeticStamp: 0 },
  friends: [],               // [{ name }]
  nicks: [],                 // сохранённые офлайн-ники
  servers: [{ name: 'Hypixel', ip: 'mc.hypixel.net' }],
  binds: [],                 // [{ code, key, text }] — клавиша → команда
  bindsStamp: 0,
  packs: []                  // сборки от помощника (как версии)
};
function load() {
  try { return { ...defaults, ...JSON.parse(fs.readFileSync(STORE, 'utf8')) }; }
  catch { return { ...defaults }; }
}
function save(data) { fs.writeFileSync(STORE, JSON.stringify(data, null, 2)); }
let db = load();
const allVersions = () => [...VERSIONS, ...(db.custom || []), ...(db.packs || [])];
const catalog = require('./src/launcher/catalog');
if (!allVersions().some((v) => v.id === db.selected)) db.selected = VERSIONS[0].id;
// 26.3 вылетает — один раз переводим на стабильную 26.2
if (!db.mig262) { if (db.selected === 'fabric-26.3') db.selected = 'fabric-26.2'; db.mig262 = true; try { save(db); } catch {} }
if (!db.account) db.account = { type: 'offline', name: 'Player' };
db.settings = { ...defaults.settings, ...db.settings };
if (db.settings.closeOnLaunch && db.settings.afterLaunch === 'stay') db.settings.afterLaunch = 'hide';

// ---------- окно ----------
let win;
function createWindow() {
  win = new BrowserWindow({
    width: 1400, height: 840, minWidth: 720, minHeight: 560,
    frame: false, backgroundColor: '#0d0820', show: false,
    icon: path.join(__dirname, 'src', 'ui', 'logo.png'),
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, backgroundThrottling: false }
  });
  win.loadFile(path.join(__dirname, 'src', 'ui', 'index.html'));
  win.once('ready-to-show', () => win.show());
}
app.whenReady().then(() => { try { app.configureHostResolver({ secureDnsMode: 'automatic', secureDnsServers: ['https://dns.google/dns-query', 'https://cloudflare-dns.com/dns-query', 'https://dns.quad9.net/dns-query'] }); } catch {} }).then(() => {
  createWindow();
  // мост к моду в игре: музыка и голос
  bridge.start((data) => {
    // «Открыть» на плашке музыки в игре — показать окно лаунчера на странице музыки
    if (data && Array.isArray(data.cmd) && data.cmd.includes('show') && win) { try { if (win.isMinimized()) win.restore(); win.show(); win.focus(); send('nav', 'music'); } catch {} data.cmd = data.cmd.filter((c) => c !== 'show'); }
    send('bridge:sync', data);
  }).catch(() => {});
  try { require('./src/launcher/media').start(); } catch {}
  // микрофон для голосового чата — разрешаем только своему окну
  const { session } = require('electron');
  session.defaultSession.setPermissionRequestHandler((wc, perm, cb) => cb(perm === 'media' || perm === 'audioCapture' || perm === 'local-fonts'));
});
app.on('window-all-closed', () => app.quit());
app.on('will-quit', () => { try { require('./src/launcher/media').stop(); } catch {} });

const LOG = path.join(ROOT, 'launcher.log');
const send = (ch, data) => {
  if (ch === 'log') try { fs.appendFileSync(LOG, `[${new Date().toLocaleTimeString()}] ${data}\n`); } catch {}
  if (win && !win.isDestroyed()) win.webContents.send(ch, data);
};
const status = (text, progress) => send('status', { text, progress });

// ---------- окно: кнопки ----------
ipcMain.on('win:min', () => win.minimize());
ipcMain.on('win:max', () => (win.isMaximized() ? win.unmaximize() : win.maximize()));
ipcMain.on('win:close', () => win.close());
ipcMain.on('copy', (_e, text) => clipboard.writeText(String(text)));
ipcMain.on('open:folder', () => shell.openPath(ROOT));
ipcMain.on('open:game', () => { const d = path.join(ROOT, 'instances', db.selected); fs.mkdirSync(d, { recursive: true }); shell.openPath(d); });
ipcMain.on('open:url', (_e, url) => { if (/^https:\/\//.test(url)) shell.openExternal(url); });

// ---------- данные ----------
ipcMain.handle('state:get', () => ({
  versions: allVersions(),
  play: db.play || {},
  modCounts: Object.fromEntries(allVersions().map((x) => { try { return [x.id, fs.readdirSync(path.join(ROOT, 'instances', x.id, 'mods')).filter((f) => f.endsWith('.jar')).length]; } catch { return [x.id, 0]; } })),
  selected: db.selected,
  account: db.account ? { type: db.account.type, name: db.account.name, uuid: db.account.uuid } : null,
  settings: db.settings,
  friends: db.friends,
  servers: db.servers,
  nicks: db.nicks || [],
  binds: readBackBinds(),
  root: ROOT,
  appVersion: app.getVersion(),
  updatesOn: updater.configured()
}));

// ---------- автообновление ----------
let pendingUpdate = null;
async function checkUpdate() {
  try {
    pendingUpdate = await updater.check(app.getVersion());
    if (pendingUpdate) send('update:available', { version: pendingUpdate.version, notes: pendingUpdate.notes || [] });
  } catch {}
  return pendingUpdate ? { version: pendingUpdate.version, notes: pendingUpdate.notes || [] } : null;
}
app.whenReady().then(() => { setTimeout(checkUpdate, 3000); setInterval(checkUpdate, 30 * 60 * 1000); });
ipcMain.handle('update:check', () => checkUpdate());
ipcMain.handle('update:install', async () => {
  if (!pendingUpdate) await checkUpdate();
  if (!pendingUpdate) throw new Error('Обновлений нет');
  if (running) throw new Error('Сначала закрой игру');
  await updater.install(pendingUpdate, (p) => send('update:progress', p), () => app.quit());
  return true;
});

// ---------- метки смерти (мини-карта Xaero) ----------
// Выключено: в настройках Xaero отключаем точки смерти и удаляем уже поставленные.
function applyDeathMarks(gameDir, show) {
  const walk = (dir, depth, fn) => {
    let list = [];
    try { list = fs.readdirSync(dir, { withFileTypes: true }); } catch { return; }
    for (const e of list) {
      const p = path.join(dir, e.name);
      if (e.isDirectory()) { if (depth < 6) walk(p, depth + 1, fn); } else if (/\.(txt|cfg|properties)$/i.test(e.name)) fn(p);
    }
  };
  const roots = [path.join(gameDir, 'config'), path.join(gameDir, 'XaeroWaypoints'), path.join(gameDir, 'xaero')];
  let changed = 0;
  for (const root of roots) walk(root, 0, (file) => {
    if (!/xaero/i.test(file)) return;
    let txt; try { txt = fs.readFileSync(file, 'utf8'); } catch { return; }
    let out = txt.replace(/^(\s*(?:old)?deathpoints\s*[:=]\s*)(true|false)/gim, (_m, k) => k + (show ? 'true' : 'false'));
    if (!show) out = out.split(/\r?\n/).filter((l) => !/^waypoint:gui\.xaero_deathpoint/i.test(l)).join('\n');
    if (out !== txt) { try { fs.writeFileSync(file, out); changed++; } catch {} }
  });
  return changed;
}

// ---------- прицел (общий с модом: config/moglauncher-crosshair.properties) ----------
const chFile = (v) => path.join(instDir(v), 'config', 'moglauncher-crosshair.properties');
function readCrosshairFile(file) {
  const p = {};
  for (const l of fs.readFileSync(file, 'utf8').split(/\r?\n/)) { const m = l.match(/^([a-z_]+)=(.*)$/); if (m) p[m[1]] = m[2].trim(); }
  const c = (p.color || 'FF00FF00').replace('#', '').padStart(8, 'F');
  const n = (k, d) => (p[k] != null && p[k] !== '' && !isNaN(+p[k]) ? +p[k] : d);
  return {
    enabled: p.enabled !== 'false', style: n('cs_style', 0), length: n('cs_length', 2.5), thickness: n('cs_thickness', 0.5), gap: n('cs_gap', -1.5),
    outline: p.outline !== 'false', outlineThk: n('cs_outline', 1), dot: p.cs_dot === 'true', tStyle: p.cs_t === 'true',
    red: parseInt(c.slice(2, 4), 16), green: parseInt(c.slice(4, 6), 16), blue: parseInt(c.slice(6, 8), 16), alpha: n('cs_alpha', 255)
  };
}
function writeCrosshairFile(file, c) {
  c = { enabled: true, style: 0, length: 2.5, thickness: 0.5, gap: -1.5, outline: true, outlineThk: 1, dot: false, tStyle: false, red: 50, green: 250, blue: 50, alpha: 255, ...c };
  if (c.red == null || isNaN(c.red)) { const h = (c.color || '#32FA32').replace('#', ''); c.red = parseInt(h.slice(0, 2), 16); c.green = parseInt(h.slice(2, 4), 16); c.blue = parseInt(h.slice(4, 6), 16); }
  if (c.length == null || isNaN(c.length)) { c.length = 2.5; c.thickness = 0.5; c.gap = -1.5; }
  const h = (v) => (v | 0).toString(16).padStart(2, '0').toUpperCase();
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, ['# Hit Launcher crosshair (CS2)', 'enabled=' + c.enabled, 'cs_style=' + c.style, 'cs_length=' + c.length, 'cs_thickness=' + c.thickness,
    'cs_gap=' + c.gap, 'outline=' + c.outline, 'cs_outline=' + c.outlineThk, 'cs_dot=' + c.dot, 'cs_t=' + c.tStyle, 'cs_alpha=' + c.alpha,
    'color=FF' + h(c.red) + h(c.green) + h(c.blue)].join('\n') + '\n');
}
ipcMain.handle('crosshair:get', () => {
  // если прицел меняли в игре позже, чем в лаунчере — показываем игровой
  try { const f = chFile(selVersion()); if (fs.statSync(f).mtimeMs > (db.settings.crosshairStamp || 0)) return readCrosshairFile(f); } catch {}
  return db.settings.crosshair;
});
// косметика: тот же принцип — что поменяли позже (лаунчер или игра), то и главное
const cosFile = (v) => path.join(instDir(v), 'config', 'moglauncher-cosmetics.properties');
ipcMain.handle('cosmetic:get', () => {
  try {
    const f = cosFile(selVersion());
    if (fs.statSync(f).mtimeMs > (db.settings.cosmeticStamp || 0)) {
      const p = {}; for (const l of fs.readFileSync(f, 'utf8').split(/\r?\n/)) { const m = l.match(/^(cape|hat|back|neck|pet)=(\w+)/); if (m) p[m[1]] = m[2]; }
      return { ...db.settings.cosmetic, ...p };
    }
  } catch {}
  return db.settings.cosmetic;
});
ipcMain.handle('cosmetic:set', (_e, c) => { db.settings.cosmetic = c; db.settings.cosmeticStamp = Date.now(); save(db); return true; });
function syncCosmetic(v) {
  try {
    const f = cosFile(v); let mt = 0; try { mt = fs.statSync(f).mtimeMs; } catch {}
    if (!mt || (db.settings.cosmeticStamp || 0) > mt) {
      fs.mkdirSync(path.dirname(f), { recursive: true });
      fs.writeFileSync(f, `# Hit Launcher cosmetics\ncape=${db.settings.cosmetic.cape}\nhat=${db.settings.cosmetic.hat}\nback=${db.settings.cosmetic.back || 'none'}\nneck=${db.settings.cosmetic.neck || 'none'}\npet=${db.settings.cosmetic.pet || 'none'}\n`);
    }
  } catch {}
}
ipcMain.handle('crosshair:set', (_e, c) => { db.settings.crosshair = c; db.settings.crosshairStamp = Date.now(); save(db); return true; });
function syncCrosshair(v) {
  try {
    const f = chFile(v);
    let mt = 0; try { mt = fs.statSync(f).mtimeMs; } catch {}
    if (!mt || (db.settings.crosshairStamp || 0) > mt) writeCrosshairFile(f, db.settings.crosshair);
  } catch {}
}

// ---------- моды (каталог Modrinth) ----------
const selVersion = () => allVersions().find((x) => x.id === db.selected);
const instDir = (v) => path.join(ROOT, 'instances', v.id);
ipcMain.handle('mods:search', (_e, { query, offset }) => {
  const v = selVersion();
  if (v.loader !== 'fabric') throw new Error('Моды работают только на Fabric-версиях');
  return mods.search(query, v.mc, offset || 0);
});
ipcMain.handle('mods:list', () => { const v = selVersion(); return mods.list(instDir(v)); });
ipcMain.handle('mods:install', async (_e, projectId) => {
  const v = selVersion();
  if (v.loader !== 'fabric') throw new Error('Моды работают только на Fabric-версиях');
  return mods.install(instDir(v), v.mc, projectId);
});
ipcMain.handle('mods:toggle', (_e, { file, on }) => mods.toggle(instDir(selVersion()), file, on));
ipcMain.handle('mods:remove', (_e, file) => mods.remove(instDir(selVersion()), file));
ipcMain.on('open:mods', () => { const d = path.join(instDir(selVersion()), 'mods'); fs.mkdirSync(d, { recursive: true }); shell.openPath(d); });
ipcMain.handle('state:set', (_e, patch) => {
  const settings = { ...db.settings, ...patch.settings };
  if (typeof settings.javaExecutable !== 'string' || settings.javaExecutable.length > 1024) throw new Error('Введи полный путь к Java');
  if (settings.javaExecutable && settings.javaExecutable !== db.settings.javaExecutable) {
    resolveManualJava(settings.javaExecutable);
  }
  if (settings.fpsLimit !== null && (!Number.isInteger(settings.fpsLimit) || settings.fpsLimit < 30 || settings.fpsLimit > 260)) throw new Error('Лимит FPS должен быть целым числом от 30 до 260');
  if (!['profile', 'on', 'off'].includes(settings.vsync)) throw new Error('Выбери режим вертикальной синхронизации');
  const next = { ...db, settings };
  for (const k of ['selected', 'friends', 'servers', 'nicks', 'binds']) if (k in patch) next[k] = patch[k];
  if ('binds' in patch) next.bindsStamp = Date.now();
  save(next);
  db = next;
  return true;
});

// бинды, изменённые в игре («Кейбинд менеджер»), возвращаются в лаунчер
function readBackBinds() {
  try {
    const v = selVersion(); if (!v || v.loader !== 'fabric') return db.binds || [];
    const bf = path.join(instDir(v), 'config', 'moglauncher-binds.txt');
    if (fs.statSync(bf).mtimeMs > (db.bindsStamp || 0) + 2000) {
      const list = [];
      for (const l of fs.readFileSync(bf, 'utf8').split(/\r?\n/)) { const m = l.match(/^(-?\d+)=(.+)$/); if (m) list.push({ code: +m[1], text: m[2].trim() }); }
      db.binds = list; db.bindsStamp = fs.statSync(bf).mtimeMs; save(db);
    }
  } catch {}
  return db.binds || [];
}

// Win+Alt+R — старт/стоп записи Xbox Game Bar (встроено в Windows 10/11)
function gameBarRecord() {
  if (process.platform !== 'win32') return;
  const ps = "Add-Type -Name K -Namespace W -MemberDefinition '[DllImport(\"user32.dll\")] public static extern void keybd_event(byte b, byte s, uint f, UIntPtr e);';" +
    "[W.K]::keybd_event(0x5B,0,0,[UIntPtr]::Zero);[W.K]::keybd_event(0x12,0,0,[UIntPtr]::Zero);[W.K]::keybd_event(0x52,0,0,[UIntPtr]::Zero);" +
    "Start-Sleep -Milliseconds 60;[W.K]::keybd_event(0x52,0,2,[UIntPtr]::Zero);[W.K]::keybd_event(0x12,0,2,[UIntPtr]::Zero);[W.K]::keybd_event(0x5B,0,2,[UIntPtr]::Zero)";
  require('child_process').execFile('powershell.exe', ['-NoProfile', '-NonInteractive', '-WindowStyle', 'Hidden', '-Command', ps], { windowsHide: true }, () => {});
}

// ---------- свой скин ----------
const SKIN_BAN = /путин|putin|зеленск|zelensk|трамп|trump|байден|biden|гитлер|hitler|сталин|stalin|нацист|nazi|свастик|swastika|секс|sex|порн|porn|голая|голый|naked|nude|хентай|hentai|xxx|nsfw|18\+/i;
// скин → короткая строка для игры: [число цветов][палитра RGBA][4096 индексов] → zlib → base64url
function encodeSkin(rgba) {
  const zlib = require('zlib');
  let px = []; for (let i = 0; i < 4096; i++) { const o = i * 4; px.push(rgba[o + 3] < 128 ? 0 : ((rgba[o] << 24) | (rgba[o + 1] << 16) | (rgba[o + 2] << 8) | 255) >>> 0); }
  let bits = 8, pal;
  for (;;) { // если цветов больше 256 — огрубляем
    const q = (c) => { if (!c) return 0; const m = (0xff << (8 - bits)) & 0xff; return ((((c >>> 24) & m) << 24) | (((c >>> 16) & m) << 16) | (((c >>> 8) & m) << 8) | 255) >>> 0; };
    const qs = px.map(q); pal = [...new Set(qs)];
    if (pal.length <= 256) { px = qs; break; }
    bits--;
  }
  const idx = new Map(pal.map((c, i) => [c, i]));
  const buf = Buffer.alloc(1 + pal.length * 4 + 4096);
  buf[0] = pal.length & 255;
  pal.forEach((c, i) => { buf[1 + i * 4] = c >>> 24; buf[2 + i * 4] = (c >>> 16) & 255; buf[3 + i * 4] = (c >>> 8) & 255; buf[4 + i * 4] = c ? 255 : 0; });
  px.forEach((c, i) => (buf[1 + pal.length * 4 + i] = idx.get(c)));
  return zlib.deflateSync(buf, { level: 9 }).toString('base64url');
}
ipcMain.handle('skin:get', () => db.skin || null);
// ---------- музыка ----------
ipcMain.handle('music:search', (_e, q) => music.search(String(q || '').slice(0, 80)));
ipcMain.handle('music:radio', (_e, q) => music.radio({ q: String(q || '').slice(0, 80) }));
ipcMain.handle('music:chart', (_e, id) => music.chart(String(id)));
// ---------- мост с игрой ----------
ipcMain.on('bridge:state', (_e, s) => bridge.setState(s));
ipcMain.on('bridge:ai', (_e, r) => bridge.aiOut(r));
ipcMain.on('bridge:mod', (_e, id, key, val) => bridge.modSet(id, key, val));
ipcMain.on('bridge:send', (_e, to, body) => bridge.queue(String(to), String(body).slice(0, 220)));
ipcMain.handle('skin:save', (_e, d) => {
  if (!d) { db.skin = null; save(db); return { ok: true }; }
  if (SKIN_BAN.test(String(d.name || ''))) return { blocked: 'Название запрещено: политики и 18+ нельзя.' };
  if (!Array.isArray(d.rgba) || d.rgba.length !== 16384) throw new Error('скин должен быть 64×64');
  // слишком много оттенков — аккуратно упрощаем цвета, пока скин не влезет (на глаз почти незаметно)
  let px = d.rgba, code = encodeSkin(px);
  for (const step of [4, 8, 12, 16, 24, 32, 48, 64]) {
    if (code.length <= 6000) break;
    px = d.rgba.map((v, i) => (i % 4 === 3 ? (v < 128 ? 0 : 255) : Math.min(255, Math.round(v / step) * step)));
    code = encodeSkin(px);
  }
  if (code.length > 6000) throw new Error('скин слишком пёстрый — убери шум или мелкие узоры');
  db.skin = { name: String(d.name || '').slice(0, 24), png: String(d.png || '').slice(0, 200000), code };
  save(db);
  return { ok: true, size: code.length };
});

// ---------- готовая сборка: всё в одном zip, ставится без интернета и VPN ----------
const { execFile } = require('child_process');
const tarExe = () => process.platform === 'win32' ? path.join(process.env.SystemRoot || 'C:\\Windows', 'System32', 'tar.exe') : 'tar';
const run = (args, cwd) => new Promise((res, rej) => execFile(tarExe(), args, { cwd, windowsHide: true, maxBuffer: 1 << 26 }, (e, _o, er) => (e ? rej(new Error(er || e.message)) : res())));
ipcMain.handle('bundle:export', async () => {
  const v = selVersion(); if (!v) throw new Error('Выбери версию');
  const parts = [];
  const add = (rel) => { if (fs.existsSync(path.join(ROOT, rel))) parts.push(rel); };
  add(path.join('versions', v.mc));
  try { for (const d of fs.readdirSync(path.join(ROOT, 'versions'))) if (d.startsWith('fabric-loader-') && d.endsWith('-' + v.mc)) add(path.join('versions', d)); } catch {}
  add('libraries'); add(path.join('assets', 'indexes')); add(path.join('assets', 'objects'));
  add(path.join('runtime', 'java-' + v.java));
  for (const sub of ['mods', 'config', 'resourcepacks', 'shaderpacks', 'options.txt']) add(path.join('instances', v.id, sub));
  if (!parts.length || !fs.existsSync(path.join(ROOT, 'versions', v.mc))) throw new Error('Сначала запусти эту версию один раз — тогда будет что упаковать');
  const out = path.join(app.getPath('desktop'), `MogLauncher-${v.title.replace(/[^\w.\-]+/g, '_')}-ready.zip`);
  try { fs.rmSync(out, { force: true }); } catch {}
  status('Упаковываю готовую сборку ' + v.title + '… (пару минут)', 0.5);
  await run(['-a', '-c', '-f', out, ...parts], ROOT);
  status('Готовая сборка сохранена на рабочий стол', 1);
  shell.showItemInFolder(out);
  return { file: out, size: fs.statSync(out).size };
});
async function importBundle(file) {
  status('Распаковываю готовую сборку… (пару минут)', 0.5);
  fs.mkdirSync(ROOT, { recursive: true });
  await run(['-x', '-f', file, '-C', ROOT], ROOT);
  status('Готовая сборка установлена — можно играть без интернета', 1);
  return true;
}
ipcMain.handle('bundle:import', async () => {
  const r = await dialog.showOpenDialog(win, { title: 'Выбери готовую сборку Hit Launcher', filters: [{ name: 'Готовая сборка', extensions: ['zip'] }], properties: ['openFile'] });
  if (r.canceled || !r.filePaths[0]) return false;
  return importBundle(r.filePaths[0]);
});

// ---------- каталог версий (как в Pulse) ----------
ipcMain.handle('catalog:list', async () => { const l = await catalog.list(); const have = new Set(allVersions().map((v) => v.loader + ':' + v.mc)); return l.map((v) => ({ ...v, haveV: have.has('vanilla:' + v.id), haveF: have.has('fabric:' + v.id) })); });
ipcMain.handle('catalog:install', async (_e, { mc, loader }) => {
  const id = `${loader}-${mc}`;
  const r = await catalog.install(ROOT, mc, loader, status);
  const java = r.java >= 25 ? 25 : r.java >= 21 ? 21 : r.java >= 17 ? 17 : 8;
  if (!allVersions().some((v) => v.id === id)) (db.custom = db.custom || []).push({ id, title: (loader === 'fabric' ? 'Fabric ' : '') + mc, subtitle: loader === 'fabric' ? 'Fabric · из каталога' : 'Vanilla · из каталога', desc: 'Версия из каталога', mc, loader, java, visuals: false, custom: true });
  db.selected = id; save(db); status('Версия ' + mc + ' скачана!', 1);
  return { id };
});
ipcMain.handle('catalog:remove', (_e, id) => { db.custom = (db.custom || []).filter((x) => x.id !== id); if (db.selected === id) db.selected = VERSIONS[0].id; save(db); return true; });

// ---------- помощник: сборки ----------
ipcMain.handle('pack:list', () => Object.entries(packs.PACKS).map(([k, p]) => ({ kind: k, title: p.title, desc: p.desc, mods: p.mods.map((m) => m[0]) })));
ipcMain.handle('pack:build', async (_e, { kind, base, extra }) => {
  const b = VERSIONS.find((x) => x.id === base) || VERSIONS.find((x) => x.id === (selVersion()?.base || db.selected)) || VERSIONS[0];
  if (b.loader !== 'fabric') throw new Error('Сборки работают только на Fabric (26.3, 26.2 или 1.21.11)');
  const r = await packs.build(kind, b, ROOT, (t, k) => { send('log', t); status('Помощник собирает: ' + t, k ?? 0); }, extra || []);
  db.packs = (db.packs || []).filter((x) => x.id !== r.version.id); db.packs.push(r.version);
  db.selected = r.version.id; save(db);
  status('Сборка готова!', 1);
  return { id: r.version.id, title: r.version.title, ok: r.ok, skipped: r.skipped };
});
ipcMain.handle('pack:remove', (_e, id) => {
  db.packs = (db.packs || []).filter((x) => x.id !== id);
  if (db.selected === id) db.selected = VERSIONS[0].id;
  save(db); return true;
});
ipcMain.handle('mods:installSlug', async (_e, slug) => { const v = selVersion(); if (v.loader !== 'fabric') throw new Error('Моды — только для Fabric-версий'); return mods.install(instDir(v), v.mc, slug); });

// ---------- аккаунт ----------
ipcMain.handle('auth:microsoft', async () => {
  const auth = new Auth('select_account');
  const xbox = await auth.launch('electron');
  const mc = await xbox.getMinecraft();
  db.account = { type: 'microsoft', name: mc.profile.name, uuid: mc.profile.id, msSave: xbox.save() };
  save(db);
  return { type: 'microsoft', name: mc.profile.name, uuid: mc.profile.id };
});
ipcMain.handle('auth:offline', (_e, name) => {
  if (!/^[A-Za-z0-9_]{3,16}$/.test(name)) throw new Error('Ник: 3–16 символов, латиница, цифры и _');
  db.account = { type: 'offline', name };
  db.nicks = [name, ...(db.nicks || []).filter((n) => n !== name)].slice(0, 12);
  save(db);
  return db.account;
});
ipcMain.handle('auth:logout', () => { db.account = { type: 'offline', name: db.account?.name || 'Player' }; save(db); return db.account; });

async function getAuthorization() {
  const acc = db.account;
  if (!acc) throw new Error('Сначала войди в аккаунт');
  if (acc.type === 'offline') return Authenticator.getAuth(acc.name);
  const auth = new Auth('select_account');
  const xbox = await auth.refresh(acc.msSave);
  const mc = await xbox.getMinecraft();
  db.account.msSave = xbox.save();
  save(db);
  return mc.mclc();
}

// ---------- серверы: пинг и кто онлайн ----------
ipcMain.handle('server:ping', async (_e, ip) => {
  const [host, port] = ip.split(':');
  try {
    const r = await mcUtil.status(host, Number(port) || 25565, { timeout: 5000 });
    return {
      online: true,
      players: r.players.online,
      max: r.players.max,
      sample: (r.players.sample || []).map((p) => p.name),
      motd: r.motd.clean,
      version: r.version.name,
      ping: r.roundTripLatency,
      favicon: r.favicon
    };
  } catch (e) {
    return { online: false, error: e.message };
  }
});

// ---------- запуск игры ----------
let running = false;
let LIC = null; const lic = () => LIC || (LIC = require('./src/launcher/license')(app.getPath('userData')));
ipcMain.handle('lic:status', () => lic().status());
ipcMain.handle('lic:activate', (_e, k) => lic().activate(k));
ipcMain.handle('lic:logout', () => lic().logout());
ipcMain.handle('lic:gen', (_e, days, n) => { try { return { ok: true, keys: lic().generate(days, n) }; } catch (e) { return { ok: false, err: e.message }; } });
ipcMain.handle('lic:importAdmin', async () => {
  const r = await dialog.showOpenDialog({ title: 'Файл админ-ключа (mog-admin.key)', filters: [{ name: 'Ключ', extensions: ['key'] }], properties: ['openFile'] });
  if (r.canceled || !r.filePaths[0]) return lic().status();
  fs.copyFileSync(r.filePaths[0], path.join(app.getPath('userData'), 'mog-admin.key')); return lic().status();
});
ipcMain.handle('game:launch', async (_e, opts = {}) => { if (!lic().status().ok) throw new Error('Нужен ключ доступа'); return doLaunch(opts, 0); });

async function doLaunch(opts = {}, attempt = 0) {
  if (running) throw new Error('Игра уже запущена — закрой её, чтобы запустить заново');
  const v = allVersions().find((x) => x.id === db.selected);
  if (!v) throw new Error('Версия не найдена');
  running = true;
  try {
    const manualJava = db.settings.javaExecutable ? resolveManualJava(db.settings.javaExecutable, v.java) : null;
    const authorization = await getAuthorization();
    status('Проверяю соединение…', 0);
    const direct = await net.checkMojang();
    send('log', direct ? 'Серверы Mojang доступны' : 'Серверы Mojang недоступны — качаю через зеркало');
    const broken = repairLibraries(ROOT);
    if (broken.length) send('log', 'Удалил битые файлы, скачаю заново: ' + broken.join(', '));
    // проверяем и докачиваем файлы игры по контрольным суммам (битые .jar перекачиваются)
    try { await catalog.install(ROOT, v.mc, 'vanilla', status); } catch (e) { send('log', 'Проверка файлов: ' + e.message); }
    status('Проверяю Java…', 0);
    const javaPath = manualJava || await ensureJava(ROOT, v.java, status);

    const gameDir = path.join(ROOT, 'instances', v.id);
    fs.mkdirSync(gameDir, { recursive: true });

    status('Готовлю меню Hit Launcher…', 0);
    prepareInstance(gameDir, v, db.servers, path.join(__dirname, 'src', 'assets'), db.settings);
    if (v.loader === 'fabric') { syncCrosshair(v); syncCosmetic(v); }
    // бинды: клавиша → команда. Что поменяли позже (лаунчер или «Кейбинд менеджер» в игре), то и главное
    if (v.loader === 'fabric') try {
      const bf = path.join(gameDir, 'config', 'moglauncher-binds.txt'); let mt = 0; try { mt = fs.statSync(bf).mtimeMs; } catch {}
      if (!mt || (db.bindsStamp || 0) > mt) {
        fs.mkdirSync(path.join(gameDir, 'config'), { recursive: true });
        fs.writeFileSync(bf, '# Hit Launcher binds: код=команда\n' + (db.binds || []).filter((b) => b.text && b.code != null).map((b) => `${b.code}=${b.text.replace(/[\r\n]/g, ' ')}`).join('\n') + '\n');
      }
      // аккаунты для смены прямо в игре (как в Pulse)
      const af = path.join(gameDir, 'config', 'moglauncher-accounts.txt'); let have = [];
      try { have = fs.readFileSync(af, 'utf8').split(/\r?\n/).map((x) => x.trim()).filter(Boolean); } catch {}
      for (const n of have) if (/^\w{3,16}$/.test(n) && !(db.nicks || []).includes(n)) (db.nicks = db.nicks || []).push(n);
      const all = [...new Set([db.account.name, ...(db.nicks || [])])].filter((n) => /^\w{3,16}$/.test(n));
      fs.writeFileSync(af, all.join('\n') + '\n'); save(db);
    } catch {}
    if (v.loader === 'fabric') { const n = applyDeathMarks(gameDir, db.settings.deathMarks !== false); if (n) send('log', `Метки смерти ${db.settings.deathMarks !== false ? 'включены' : 'убраны'} (${n} файлов)`); }
    // друзья из лаунчера — в игре они считаются тиммейтами
    try {
      fs.mkdirSync(path.join(gameDir, 'config'), { recursive: true });
      fs.writeFileSync(path.join(gameDir, 'config', 'moglauncher-friends.txt'), db.friends.map((f) => f.name).join('\n'));
      try { fs.writeFileSync(path.join(gameDir, 'config', 'moglauncher-bridge.txt'), bridge.fileText()); } catch {}
      const skinFile = path.join(gameDir, 'config', 'moglauncher-skin.txt');
      if (db.skin && db.skin.code) fs.writeFileSync(skinFile, db.skin.code); else fs.rmSync(skinFile, { force: true });
    } catch {}

    const version = { number: v.mc, type: 'release' };
    if (v.loader === 'fabric') {
      status('Ставлю Fabric…', 0);
      version.custom = await ensureFabric(ROOT, v.mc, status);
      if (v.visuals && db.settings.visuals) {
        let r = { installed: [], shader: null };
        try { r = await installVisuals(gameDir, v.mc, status, path.join(__dirname, 'src', 'assets'), { fpsBoost: db.settings.fpsBoost, shaders: db.settings.shaders === true, minimap: db.settings.minimap !== false }); } catch (e) { send('log', 'Моды не обновлены (нет связи), играю с теми, что есть: ' + e.message); }
        send('log', `Визуалы: ${r.installed.join(', ')}; шейдер: ${r.shader || 'нет'}`);
      }
      // проверяем моды, которые добавил игрок: битые, копии, не хватает библиотек
      try {
        const notes = await checkMods(gameDir, v.mc, status);
        for (const n of notes) send('log', n);
        if (notes.length) send('notice', notes[notes.length - 1]);
      } catch (e) { send('log', 'Проверка модов: ' + e.message); }
    }

    send('log', `Запуск ${v.title} (${v.mc}, ${v.loader}), ник ${db.account.name}, Java: ${javaPath}`);
    let started = false;
    const tail = [];
    const startedAt = Date.now();
    const launcher = new Client();
    const RU = { assets: 'ресурсы игры', 'assets-copy': 'ресурсы игры', natives: 'нативные библиотеки', classes: 'библиотеки', 'classes-custom': 'библиотеки Fabric', 'classes-maven-custom': 'библиотеки Fabric' };
    launcher.on('progress', (p) => status(`Скачиваю ${RU[p.type] || p.type}`, p.total ? p.task / p.total : 0));
    launcher.on('debug', (d) => send('log', String(d)));
    launcher.on('data', (d) => {
      send('log', String(d));
      tail.push(...String(d).split('\n').filter((l) => l.trim()));
      if (tail.length > 200) tail.splice(0, tail.length - 200);
      if (!started && (String(d).includes('Setting user') || String(d).includes('LWJGL'))) {
        started = true;
        status('Игра запущена!', 1);
        if (db.settings.afterLaunch === 'hide') win.hide();
        else if (db.settings.afterLaunch === 'minimize') win.minimize();
      }
    });
    // запись игры: мод пишет запрос в config/moglauncher-record.req → жмём Win+Alt+R (Xbox Game Bar)
    const recFile = path.join(gameDir, 'config', 'moglauncher-record.req');
    try { fs.rmSync(recFile, { force: true }); } catch {}
    let recLast = '';
    const recTimer = setInterval(() => {
      try {
        const t = fs.readFileSync(recFile, 'utf8');
        if (t && t !== recLast) { recLast = t; gameBarRecord(); send('log', t.startsWith('start') ? 'Запись: старт (Win+Alt+R)' : 'Запись: стоп (Win+Alt+R)'); }
      } catch {}
    }, 400);
    // диагностика мода: строки про наши миксины и ошибки из лога игры — в консоль лаунчера
    const scanLog = () => {
      try {
        const lines = fs.readFileSync(path.join(gameDir, 'logs', 'latest.log'), 'utf8').split(/\r?\n/);
        const hit = lines.filter((l) => /\[MOG\]|moglauncher\.mixins|dev\.mog\.client\.mixin|Mixin apply failed|InvalidInjectionException|InvalidMixinException|Critical injection failure/i.test(l)).slice(-40);
        if (hit.length) send('log', '── Диагностика мода ──\n' + hit.join('\n'));
      } catch {}
    };
    const scanTimer = setTimeout(scanLog, 60000);
    launcher.on('close', (code) => {
      clearTimeout(scanTimer); scanLog();
      clearInterval(recTimer);
      running = false;
      // время в игре и «когда играли» — как в Pulse
      try { db.play = db.play || {}; const p = db.play[v.id] || { total: 0, last: 0 }; if (started) { p.total += Math.round((Date.now() - startedAt) / 60000); p.last = Date.now(); } db.play[v.id] = p; save(db); } catch {}
      // вылет: игра закрылась с ошибкой или сразу после старта
      const crashed = (code !== 0 && code !== null) || (!started && Date.now() - startedAt < 120000);
      if (crashed) {
        const reason = tail.filter((l) => /ERROR|Exception|Error:|Caused by|Incompatible|requires|crash/i.test(l)).slice(-6);
        send('log', `ИГРА ВЫЛЕТЕЛА (код ${code})`);
        const relaunch = (msg) => {
          status(msg, 0);
          setTimeout(() => doLaunch(opts, attempt + 1).catch((e) => {
            send('log', 'ОШИБКА: ' + e.message);
            send('game:crashed', { code, lines: [e.message] });
            send('game:closed', code);
          }), 1500);
        };
        // мешает мод, который добавил игрок, или пропала Fabric API — чиним и запускаем снова
        if (attempt < 2 && !started && v.loader === 'fabric') {
          const a = analyzeCrash(gameDir, tail);
          if (a.culprits.length) {
            const names = a.culprits.filter((m) => moveOff(gameDir, m.file)).map((m) => m.name);
            if (names.length) {
              send('log', 'Отключил моды, из-за которых игра вылетала (лежат в mods-disabled): ' + names.join(', '));
              send('notice', 'Отключил несовместимые моды: ' + names.join(', '));
              return relaunch('Убрал мешающие моды — запускаю снова…');
            }
          }
          if (a.fabricApiMissing) {
            try { fs.rmSync(path.join(gameDir, '.mog-mods-v3.json'), { force: true }); } catch {}
            send('log', 'Не хватало Fabric API — ставлю моды заново');
            return relaunch('Ставлю недостающие моды и запускаю снова…');
          }
        }
        // битые файлы Fabric — удаляем и перекачиваем
        if (attempt === 0 && tail.some((l) => /ClassNotFoundException: net\.fabricmc|ZipException|invalid LOC header|zip END header/i.test(l))) {
          const broken = repairLibraries(ROOT);
          try { fs.rmSync(path.join(ROOT, 'libraries', 'net', 'fabricmc', 'fabric-loader'), { recursive: true, force: true }); } catch {}
          send('log', 'Файлы Fabric повреждены — перекачиваю. ' + broken.join(', '));
          status('Чиню файлы Fabric и запускаю снова…', 0);
          setTimeout(() => doLaunch(opts, 1).catch((e) => {
            send('log', 'ОШИБКА: ' + e.message);
            send('game:crashed', { code, lines: [e.message] });
            send('game:closed', code);
          }), 1500);
          return;
        }
        // безопасный режим: отключаем моды для FPS и запускаем ещё раз
        const modError = tail.some((l) => /mixin|moreculling|immediatelyfast|ferrite|dynamic.?fps|cloth.?config/i.test(l))
          && !tail.some((l) => /ClassNotFoundException: net\.fabricmc\.loader/.test(l));
        if (attempt === 0 && !started && v.loader === 'fabric' && modError) {
          const off = disableOptional(gameDir);
          if (off.length) {
            send('log', 'Отключаю моды для FPS и пробую снова: ' + off.join(', '));
            status('Игра вылетела — запускаю без модов для FPS…', 0);
            setTimeout(() => doLaunch(opts, 1).catch((e) => {
              send('log', 'ОШИБКА: ' + e.message);
              send('game:crashed', { code, lines: [e.message] });
              send('game:closed', code);
            }), 1500);
            return;
          }
        }
        send('game:crashed', { code, lines: (reason.length ? reason : tail.slice(-6)).map((l) => l.slice(0, 220)) });
      }
      send('game:closed', code);
      if (win && !win.isVisible()) win.show();
      if (win && win.isMinimized()) win.restore();
    });

    const opt = {
      root: ROOT,
      authorization,
      version,
      javaPath,
      memory: { max: `${db.settings.ram}G`, min: `${db.settings.ram}G` }, // min = max: куча не растёт рывками — меньше фризов
      // настройки Java против фризов: быстрый сборщик мусора с короткими паузами
      customArgs: [
        '-XX:+UseG1GC', '-XX:+ParallelRefProcEnabled', '-XX:MaxGCPauseMillis=40',
        '-XX:+UnlockExperimentalVMOptions', '-XX:+DisableExplicitGC', '-XX:G1NewSizePercent=30',
        '-XX:G1MaxNewSizePercent=40', '-XX:G1HeapRegionSize=8M', '-XX:G1ReservePercent=20',
        '-XX:InitiatingHeapOccupancyPercent=15'
      ],
      overrides: { gameDirectory: gameDir, detached: false, maxSockets: 32 },
      window: { width: db.settings.width || 1280, height: db.settings.height || 720, fullscreen: !!db.settings.fullscreen }
    };
    if (opts.server) {
      // 1.20+ — quickPlay multiplayer, старые версии — --server/--port
      const [maj, min] = v.mc.split('.').map(Number); const modern = maj > 1 || min >= 20;
      opt.quickPlay = { type: modern ? 'multiplayer' : 'legacy', identifier: opts.server };
    }
    status('Скачиваю игру…', 0);
    try {
      const proc = await launcher.launch(opt);
      if (!proc) throw new Error('Игра не запустилась — подробности в консоли (Настройки)');
    } catch (e) {
      // битый архив (invalid block type) — чистим нативы и качаем заново
      send('log', 'Ошибка: ' + e.message + ' — пробую ещё раз');
      fs.rmSync(path.join(ROOT, 'natives', v.mc), { recursive: true, force: true });
      const proc = await launcher.launch(opt);
      if (!proc) throw new Error('Игра не запустилась — подробности в консоли (Настройки)');
    }
    return true;
  } catch (e) {
    running = false;
    send('log', 'ОШИБКА: ' + (e.stack || e.message));
    status('Ошибка: ' + e.message, 0);
    throw e;
  }
}
