// Сеть лаунчера: работает и без VPN.
// 1) Запросы идут через сетевой стек Chromium (как в браузере: системный прокси, IPv4/IPv6).
// 2) При сбое — повтор, потом зеркало (BMCLAPI для Mojang/Fabric, MCIM для Modrinth, TUNA для Java).
const fs = require('fs');
const path = require('path');
const dns = require('dns');
const { Readable, Transform } = require('stream');
const { pipeline } = require('stream/promises');

try { dns.setDefaultResultOrder('ipv4first'); } catch {}

const UA = 'MogLauncher/1.2.0';
let electronNet = null;
try { electronNet = require('electron').net; } catch {}

// Зеркала: [оригинал, зеркало]
const MIRRORS = [
  ['https://api.modrinth.com', 'https://mod.mcimirror.top/modrinth'],
  ['https://cdn.modrinth.com', 'https://mod.mcimirror.top'],
  ['https://meta.fabricmc.net', 'https://bmclapi2.bangbang93.com/fabric-meta'],
  ['https://maven.fabricmc.net', 'https://bmclapi2.bangbang93.com/maven'],
  ['https://piston-meta.mojang.com', 'https://bmclapi2.bangbang93.com'],
  ['https://launchermeta.mojang.com', 'https://bmclapi2.bangbang93.com'],
  ['https://piston-data.mojang.com', 'https://bmclapi2.bangbang93.com'],
  ['https://launcher.mojang.com', 'https://bmclapi2.bangbang93.com'],
  ['https://resources.download.minecraft.net', 'https://bmclapi2.bangbang93.com/assets'],
  ['https://libraries.minecraft.net', 'https://bmclapi2.bangbang93.com/maven']
];
// GitHub (обновления лаунчера): если github не открывается без VPN — качаем через публичные прокси.
// Файл проверяется по размеру и контрольной сумме, поэтому подменить его через прокси нельзя.
const GH_PROXIES = ['https://ghfast.top/', 'https://gh-proxy.com/', 'https://ghproxy.net/', 'https://gh.llkk.cc/'];
const isGitHub = (u) => /^https:\/\/(raw\.githubusercontent\.com|github\.com|objects\.githubusercontent\.com|release-assets\.githubusercontent\.com)\//.test(u);
function mirrorOf(url) {
  for (const [a, b] of MIRRORS) if (url.startsWith(a)) return b + url.slice(a.length);
  return null;
}

let preferMirror = false; // включается сам, если оригинальные серверы не отвечают
const host = (u) => { try { return new URL(u).host; } catch { return u; } };

function rawFetch(url, opts = {}) {
  const f = electronNet && electronNet.fetch ? electronNet.fetch.bind(electronNet) : fetch;
  const ctrl = new AbortController();
  const t = setTimeout(() => ctrl.abort(), opts.timeout || 30000);
  return f(url, { headers: { 'User-Agent': UA }, redirect: 'follow', signal: ctrl.signal })
    .then((res) => { res._abort = () => ctrl.abort(); return res; })
    .finally(() => clearTimeout(t));
}

// Порядок адресов: оригинал x2 → зеркало x2 (или зеркало первым, если оригинал уже подводил)
function candidates(url) {
  if (isGitHub(url)) return [url, ...GH_PROXIES.map((p) => p + url)];
  const m = mirrorOf(url);
  if (!m) return [url, url, url];
  return preferMirror ? [m, m, url] : [url, url, m, m];
}

// Выполняет запрос ЦЕЛИКОМ (заголовки + тело) с повторами и зеркалами.
// Обрыв посреди загрузки (ERR_CONNECTION_RESET) тоже ведёт к повтору/зеркалу.
async function attempt(url, opts, consume) {
  const list = candidates(url);
  const m = mirrorOf(url);
  let lastErr;
  for (let i = 0; i < list.length; i++) {
    try {
      const res = await rawFetch(list[i], opts);
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const out = await consume(res);
      if (m && list[i] === m) preferMirror = true;
      return out;
    } catch (e) {
      lastErr = new Error(`${host(list[i])}: ${e.cause?.code || e.message || e.name}`);
      if (m && list[i] === url && /RESET|ABORT|TIMED|REFUSED|CLOSED|ECONN|fetch failed|network/i.test(String(e.message) + String(e.cause?.code))) preferMirror = preferMirror || i >= 1;
    }
    await new Promise((r) => setTimeout(r, 500 * (i + 1)));
  }
  throw new Error(`Не удалось скачать (${lastErr.message}). Проверь интернет и нажми «Запустить» ещё раз.`);
}

const withLimit = (res, p) => { const t = setTimeout(() => { try { res._abort && res._abort(); } catch {} }, 30000); return p.finally(() => clearTimeout(t)); };
async function getText(url) {
  return attempt(url, { timeout: 20000 }, (res) => withLimit(res, res.text()));
}

async function getJson(url) {
  return attempt(url, { timeout: 20000 }, (res) => withLimit(res, res.json()));
}

async function download(url, dest, onProgress) {
  fs.mkdirSync(path.dirname(dest), { recursive: true });
  const tmp = dest + '.part';
  return attempt(url, { timeout: 20000 }, async (res) => {
    const total = Number(res.headers.get('content-length')) || 0;
    let done = 0;
    // если 20 секунд не пришло ни байта — обрываем и пробуем снова / с зеркала (раньше тут можно было зависнуть навсегда)
    let idle = null;
    const kick = () => { clearTimeout(idle); idle = setTimeout(() => { try { res._abort && res._abort(); } catch {} }, 20000); };
    kick();
    const counter = new Transform({
      transform(chunk, _enc, cb) {
        kick();
        done += chunk.length;
        if (onProgress && total) onProgress(done / total);
        cb(null, chunk);
      }
    });
    fs.rmSync(tmp, { force: true });
    try {
      await pipeline(Readable.fromWeb(res.body), counter, fs.createWriteStream(tmp));
    } catch (e) {
      clearTimeout(idle);
      fs.rmSync(tmp, { force: true });
      throw new Error('загрузка зависла или оборвалась: ' + (e.message || e.name));
    }
    clearTimeout(idle);
    const size = fs.statSync(tmp).size;
    if (total && size !== total && !res.headers.get('content-encoding')) {
      fs.rmSync(tmp, { force: true });
      throw new Error(`файл скачался не полностью (${size} из ${total} байт)`);
    }
    fs.rmSync(dest, { force: true });
    fs.renameSync(tmp, dest);
    return dest;
  });
}

// Быстрая проверка: доступны ли серверы Mojang. Если нет — игра качается с зеркала.
async function checkMojang() {
  try {
    const r = await rawFetch('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json', { timeout: 8000 });
    if (!r.ok) throw new Error();
    return true;
  } catch {
    preferMirror = true;
    return false;
  }
}

// Подмена адресов внутри minecraft-launcher-core (он качает через модуль "request")
function patchRequest(enabledRef) {
  const request = require('request');
  if (request.__mogPatched) return;
  const rw = (u) => (enabledRef() && typeof u === 'string' && mirrorOf(u)) || u;
  const wrap = (fn) => function (uri, ...rest) {
    if (typeof uri === 'string') uri = rw(uri);
    else if (uri && typeof uri === 'object') {
      if (uri.uri) uri.uri = rw(String(uri.uri));
      if (uri.url) uri.url = rw(String(uri.url));
    }
    return fn.call(this, uri, ...rest);
  };
  request.get = wrap(request.get);
  const origDefaults = request.defaults;
  request.defaults = function (...a) {
    const d = origDefaults.apply(this, a);
    const w = wrap(d);
    Object.assign(w, d);
    w.get = wrap(d.get);
    return w;
  };
  request.__mogPatched = true;
}

module.exports = { getJson, getText, download, checkMojang, patchRequest, isMirror: () => preferMirror, UA };
