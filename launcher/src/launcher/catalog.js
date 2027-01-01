// Каталог версий как в Pulse: все версии Minecraft (релизы/снапшоты/старые), Vanilla или Fabric, заранее скачать.
const fs = require('fs');
const path = require('path');
const {matches,artifacts}=require('./transfers');
const { getJson, download } = require('./net');
const { ensureFabric } = require('./fabric');

const MANIFEST = 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json';
let cache = null;

async function list() {
  if (!cache) {
    const [m, fab, q] = await Promise.all([
      getJson(MANIFEST),
      getJson('https://meta.fabricmc.net/v2/versions/game').catch(() => []),
      getJson('https://meta.quiltmc.org/v3/versions/game').catch(()=>[])
    ]);
    const quilt=new Set(q.map(g=>g.version));
    const fabric = new Set(fab.map((g) => g.version));
    const min = Date.parse((m.versions.find((v) => v.id === '1.16.5') || {}).releaseTime || '2021-01-14');
    cache = m.versions.filter((v) => (v.type === 'release' || v.type === 'snapshot') && Date.parse(v.releaseTime) >= min).map((v) => ({ id: v.id, type: v.type, date: v.releaseTime, url: v.url, sha1: v.sha1, fabric: fabric.has(v.id), quilt:quilt.has(v.id) }));
  }
  return cache;
}

async function get(url, file, want) {
  if(await matches(file,want))return;
  await download(url,file,undefined,want);
}

// Скачивает клиент, библиотеки и ресурсы в те же папки, что использует запуск
async function install(root, mc, loader, onStatus) {
  if(!['fabric','quilt','vanilla'].includes(loader)||!/^[a-z0-9][a-z0-9_.+-]*$/i.test(mc))throw Error('Неверный запрос версии');
  const v = (await list()).find((x) => x.id === mc) || (await getJson(MANIFEST)).versions.find((x) => x.id === mc);
  if (!v) throw new Error('Версия не найдена: ' + mc);
  const jf = path.join(root, 'versions', mc, mc + '.json');
  await get(v.url, jf, v.sha1);
  const j = JSON.parse(fs.readFileSync(jf, 'utf8'));
  onStatus('Скачиваю клиент ' + mc, 0.02);
  onStatus('Проверяю файлы игры…', 0.01);
  await get(j.downloads.client.url, path.join(root, 'versions', mc, mc + '.jar'), j.downloads.client.sha1);
  const libs = artifacts(j.libraries);
  let ln = 0; const lq = libs.slice();
  await Promise.all(Array.from({ length: 6 }, async () => {
    for (let a; (a = lq.shift());) {
      await get(a.url, path.join(root, 'libraries', a.path), a.sha1);
      ln++; onStatus(`Библиотеки ${ln}/${libs.length}`, 0.05 + 0.25 * ln / libs.length);
    }
  }));
  if(!/^[a-z0-9][a-z0-9_.+-]*$/i.test(j.assetIndex.id))throw Error('Неверный индекс ресурсов');
  const ixf = path.join(root, 'assets', 'indexes', j.assetIndex.id + '.json');
  await get(j.assetIndex.url, ixf, j.assetIndex.sha1);
  const objs = Object.values(JSON.parse(fs.readFileSync(ixf, 'utf8')).objects);
  let done = 0;
  const work = objs.slice();
  const worker = async () => {
    for (let o; (o = work.shift());) {
      const h = o.hash, p = h.slice(0, 2) + '/' + h;
      const f = path.join(root, 'assets', 'objects', p);
      if(!/^[a-f0-9]{40}$/i.test(h))throw Error('Некорректный хеш ресурса');
      await get('https://resources.download.minecraft.net/' + p, f, h);
      if (++done % 25 === 0) onStatus(`Ресурсы ${done}/${objs.length}`, 0.3 + 0.65 * done / objs.length);
    }
  };
  await Promise.all(Array.from({ length: 8 }, worker));
  if (loader !== 'vanilla') { onStatus('Ставлю '+loader+'…', 0.97); await ensureFabric(root, mc, onStatus,loader); }
  return { java: (j.javaVersion && j.javaVersion.majorVersion) || 8 };
}

/** Используем проверенные файлы vanilla и для дочерней версии, иначе MCLC скачивает вторую копию. */
async function launchFiles(root,mc,custom){
  for(const name of [mc,custom||mc])if(!/^[a-z0-9][a-z0-9_.+-]*$/i.test(name))throw Error('Неверная версия');
  const dir=path.join(root,'versions',mc);
  const legacy=path.join(root,'versions',custom||mc);
  let versionJson=path.join(dir,mc+'.json'),minecraftJar=path.join(dir,mc+'.jar');
  if(!fs.existsSync(versionJson))versionJson=path.join(legacy,mc+'.json');
  if(!fs.existsSync(minecraftJar))minecraftJar=path.join(legacy,(custom||mc)+'.jar');
  if(!fs.existsSync(versionJson)||!fs.existsSync(minecraftJar))throw Error('Клиент ещё не скачан. Проверь подключение.');
  const meta=JSON.parse(await fs.promises.readFile(versionJson,'utf8'));
  if(!await matches(minecraftJar,meta.downloads.client.sha1))throw Error('Не совпала контрольная сумма Minecraft '+mc);
  const id=meta.assetIndex.id;
  if(!/^[a-z0-9][a-z0-9_.+-]*$/i.test(id))throw Error('Неверный индекс ресурсов');
  const indexes=path.join(root,'assets','indexes');
  const index=path.join(indexes,id+'.json'),alias=path.join(indexes,(custom||mc)+'.json');
  if(!await matches(index,meta.assetIndex.sha1)){
    if(await matches(alias,meta.assetIndex.sha1))return {versionJson,minecraftJar,assetIndex:custom||mc};
    throw Error('Неверная контрольная сумма индекса ресурсов');
  }
  if(index!==alias&&!await matches(alias,meta.assetIndex.sha1)){
    const tmp=alias+'.'+require('node:crypto').randomUUID()+'.tmp';
    try{await fs.promises.copyFile(index,tmp);await fs.promises.rename(tmp,alias);}
    finally{await fs.promises.rm(tmp,{force:true});}
  }
  return {versionJson,minecraftJar,assetIndex:id};
}
module.exports = { list, install, launchFiles };
