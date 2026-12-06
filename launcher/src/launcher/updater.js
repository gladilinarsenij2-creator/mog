// Автообновление: лаунчер сам видит новую версию, пишет «Обновить лаунчер»,
// качает установщик и ставит его тихо, потом запускается заново.
const fs = require('fs');
const path = require('path');
const os = require('os');
const { spawn } = require('child_process');
const { getJson, download } = require('./net');

let CFG = { manifests: [] };
try { CFG = require('../update.json'); } catch {}

// 1.2.10 > 1.2.9
function newer(a, b) {
  const pa = String(a).split('.').map((x) => parseInt(x, 10) || 0);
  const pb = String(b).split('.').map((x) => parseInt(x, 10) || 0);
  for (let i = 0; i < Math.max(pa.length, pb.length); i++) {
    if ((pa[i] || 0) !== (pb[i] || 0)) return (pa[i] || 0) > (pb[i] || 0);
  }
  return false;
}

// манифест: { "version": "1.3.1", "url": "https://.../MogLauncher-Setup.exe", "mirrors": [...], "size": 123, "notes": ["..."] }
// GitHub Releases: последний релиз → { version, url (установщик .exe), size, notes }
function fromGithubRelease(r) {
  if (!r || !r.tag_name) return null;
  const a = (r.assets || []).find((x) => /\.exe$/i.test(x.name) && /setup/i.test(x.name)) || (r.assets || []).find((x) => /\.exe$/i.test(x.name));
  if (!a) return null;
  const notes = String(r.body || '').split(/\r?\n/).map((l) => l.replace(/^[-*•\s]+/, '').trim()).filter(Boolean).slice(0, 8);
  return { version: r.tag_name.replace(/^v/i, ''), url: a.browser_download_url, size: a.size, notes };
}

async function check(current) {
  let best = null;
  for (const url of CFG.manifests || []) {
    try {
      let m;
      if (/api\.github\.com\/repos\/.+\/releases\/latest/.test(url)) m = fromGithubRelease(await getJson(url));
      else m = await getJson(url + (url.includes('?') ? '&' : '?') + 't=' + Date.now());
      if (!m || !m.version || !m.url) continue;
      if (!best || newer(m.version, best.version)) best = m;
      if (!newer(m.version, current)) continue;
      return m; // нашли свежую версию
    } catch {}
  }
  return best && newer(best.version, current) ? best : null;
}

function sha256(file) {
  return new Promise((res, rej) => { const h = require('crypto').createHash('sha256'); fs.createReadStream(file).on('data', (d) => h.update(d)).on('end', () => res(h.digest('hex'))).on('error', rej); });
}

async function install(m, onProgress, quit) {
  const dest = path.join(os.tmpdir(), `MogLauncher-Setup-${m.version}.exe`);
  let lastErr;
  const REL = `https://github.com/gladilinarsenij2-creator/mog/releases/download/v${m.version}/MogLauncher-Setup.exe`;
  const urls = [...new Set([m.url, ...(m.mirrors || []), REL])];
  for (const url of urls) {
    try {
      await download(url, dest, (p) => onProgress?.(p));
      const size = fs.statSync(dest).size;
      if (m.size && size !== m.size) throw new Error('файл скачался не полностью');
      if (m.sha256 && (await sha256(dest)) !== m.sha256) throw new Error('файл повреждён (не совпала контрольная сумма)');
      lastErr = null;
      break;
    } catch (e) { lastErr = e; }
  }
  if (lastErr) throw lastErr;
  // /S — тихая установка; установщик сам закроет старый лаунчер и запустит новый
  spawn(dest, ['/S'], { detached: true, stdio: 'ignore', windowsHide: true }).unref();
  setTimeout(quit, 500);
}

module.exports = { check, install, newer, configured: () => (CFG.manifests || []).length > 0 };
