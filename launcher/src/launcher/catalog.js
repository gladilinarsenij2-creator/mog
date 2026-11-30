// Каталог версий как в Pulse: все версии Minecraft (релизы/снапшоты/старые), Vanilla или Fabric, заранее скачать.
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { getJson, download } = require('./net');
const { ensureFabric } = require('./fabric');

const MANIFEST = 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json';
let cache = null;

async function list() {
  if (!cache) {
    const [m, fab] = await Promise.all([
      getJson(MANIFEST),
      getJson('https://meta.fabricmc.net/v2/versions/game').catch(() => [])
    ]);
    const fabric = new Set(fab.map((g) => g.version));
    const min = Date.parse((m.versions.find((v) => v.id === '1.16.5') || {}).releaseTime || '2021-01-14');
    cache = m.versions.filter((v) => (v.type === 'release' || v.type === 'snapshot') && Date.parse(v.releaseTime) >= min).map((v) => ({ id: v.id, type: v.type, date: v.releaseTime, url: v.url, sha1: v.sha1, fabric: fabric.has(v.id) }));
  }
  return cache;
}

const sha1 = (f) => crypto.createHash('sha1').update(fs.readFileSync(f)).digest('hex');
async function get(url, file, want) {
  if (fs.existsSync(file) && (!want || sha1(file) === want)) return;
  fs.mkdirSync(path.dirname(file), { recursive: true });
  await download(url, file);
}
const allowed = (lib) => !lib.rules || lib.rules.reduce((ok, r) => (!r.os || r.os.name === 'windows' ? r.action === 'allow' : ok), false);

// Скачивает клиент, библиотеки и ресурсы в те же папки, что использует запуск
async function install(root, mc, loader, onStatus) {
  const v = (await list()).find((x) => x.id === mc) || (await getJson(MANIFEST)).versions.find((x) => x.id === mc);
  if (!v) throw new Error('Версия не найдена: ' + mc);
  const jf = path.join(root, 'versions', mc, mc + '.json');
  await get(v.url, jf, v.sha1);
  const j = JSON.parse(fs.readFileSync(jf, 'utf8'));
  onStatus('Скачиваю клиент ' + mc, 0.02);
  onStatus('Проверяю файлы игры…', 0.01);
  await get(j.downloads.client.url, path.join(root, 'versions', mc, mc + '.jar'), j.downloads.client.sha1);
  const libs = j.libraries.filter(allowed).map((l) => l.downloads && l.downloads.artifact).filter(Boolean);
  let ln = 0; const lq = libs.slice();
  await Promise.all(Array.from({ length: 6 }, async () => {
    for (let a; (a = lq.shift());) {
      await get(a.url, path.join(root, 'libraries', a.path), a.sha1);
      ln++; onStatus(`Библиотеки ${ln}/${libs.length}`, 0.05 + 0.25 * ln / libs.length);
    }
  }));
  const ixf = path.join(root, 'assets', 'indexes', j.assetIndex.id + '.json');
  await get(j.assetIndex.url, ixf, j.assetIndex.sha1);
  const objs = Object.values(JSON.parse(fs.readFileSync(ixf, 'utf8')).objects);
  let done = 0;
  const work = objs.slice();
  const worker = async () => {
    for (let o; (o = work.shift());) {
      const h = o.hash, p = h.slice(0, 2) + '/' + h;
      const f = path.join(root, 'assets', 'objects', p);
      let okSize = false; try { okSize = fs.statSync(f).size === o.size; } catch {}
      if (!okSize) await get('https://resources.download.minecraft.net/' + p, f, h).catch(() => {});
      if (++done % 25 === 0) onStatus(`Ресурсы ${done}/${objs.length}`, 0.3 + 0.65 * done / objs.length);
    }
  };
  await Promise.all(Array.from({ length: 8 }, worker));
  if (loader === 'fabric') { onStatus('Ставлю Fabric…', 0.97); await ensureFabric(root, mc, onStatus); }
  return { java: (j.javaVersion && j.javaVersion.majorVersion) || 8 };
}

module.exports = { list, install };
