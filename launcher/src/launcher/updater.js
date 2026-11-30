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
  for (const url of CFG.manifests || []) {
    try {
      if (/api\.github\.com\/repos\/.+\/releases\/latest/.test(url)) {
        const m = fromGithubRelease(await getJson(url));
        if (m) return newer(m.version, current) ? m : null;
        continue;
      }
      const m = await getJson(url + (url.includes('?') ? '&' : '?') + 't=' + Date.now());
      if (m && m.version && m.url) return newer(m.version, current) ? m : null;
    } catch {}
  }
  return null;
}

async function install(m, onProgress, quit) {
  const dest = path.join(os.tmpdir(), `MogLauncher-Setup-${m.version}.exe`);
  let lastErr;
  for (const url of [m.url, ...(m.mirrors || [])]) {
    try {
      await download(url, dest, (p) => onProgress?.(p));
      const size = fs.statSync(dest).size;
      if (m.size && size !== m.size) throw new Error('файл скачался не полностью');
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
