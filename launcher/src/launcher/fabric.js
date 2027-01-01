// Ставит Fabric Loader и сам проверяет/докачивает его библиотеки (с проверкой sha1 и зеркалами).
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { getJson, getText, download } = require('./net');

const sha1 = (file) => crypto.createHash('sha1').update(fs.readFileSync(file)).digest('hex');

// org.ow2.asm:asm:9.10.1 -> org/ow2/asm/asm/9.10.1/asm-9.10.1.jar
function mavenPath(name) {
  if(!/^[\w-]+(?:\.[\w-]+)*:[\w.-]+:[\w.+-]+$/.test(name)||name.split(':').some(s=>s==='.'||s==='..'))throw Error('Неверные координаты Maven');
  const [g, a, v] = name.split(':');
  return path.join(...g.split('.'), a, v, `${a}-${v}.jar`);
}

// jar должен быть zip-архивом: начинаться с "PK"
function looksLikeJar(file) {
  try {
    const st = fs.statSync(file);
    if (st.size < 100) return false;
    const fd = fs.openSync(file, 'r');
    try {
      const b = Buffer.alloc(2); fs.readSync(fd, b, 0, 2, 0);
      if (b[0] !== 0x50 || b[1] !== 0x4b) return false;
      // конец zip-архива (PK\x05\x06) должен быть в последних 64 КБ — иначе файл недокачан
      const n = Math.min(st.size, 65557); const t = Buffer.alloc(n);
      fs.readSync(fd, t, 0, n, st.size - n);
      for (let i = n - 22; i >= 0; i--) if (t[i] === 0x50 && t[i + 1] === 0x4b && t[i + 2] === 5 && t[i + 3] === 6) return true;
      return false;
    } finally { fs.closeSync(fd); }
  } catch { return false; }
}

async function ensureFabricLibs(root, profile, onStatus) {
  const libs = profile.libraries || [];
  for (let i = 0; i < libs.length; i++) {
    const lib = libs[i];
    const rel = mavenPath(lib.name);
    const file = path.join(root, 'libraries', rel);
    const base = (lib.url || 'https://maven.fabricmc.net/').replace(/\/?$/, '/');
    if(!base.startsWith('https://'))throw Error('Репозиторий должен использовать HTTPS');
    const url = base + rel.split(path.sep).join('/');
    let want = lib.sha1||lib.hashes?.sha1;
    if (!want) { try { want = (await getText(url + '.sha1')).trim().slice(0, 40); } catch {} }
    const ok = fs.existsSync(file) && looksLikeJar(file) && (!want || sha1(file) === want);
    if (ok) continue;
    onStatus?.(`Готовлю библиотеки (${i + 1}/${libs.length}): ${lib.name.split(':')[1]}`, (i + 1) / libs.length);
    if (!require('./desktop').copyLibrary(lib,file)) await download(url, file, undefined, want);
    if (!looksLikeJar(file) || (want && sha1(file) !== want)) {
      fs.rmSync(file, { force: true });
      throw new Error(`Файл Fabric скачался с ошибкой: ${path.basename(file)}. Попробуй ещё раз`);
    }
  }
}

// Удаляет битые .jar в папке libraries (пустые или не архивы) — лаунчер скачает их заново
function repairLibraries(root) {
  const removed = [];
  const walk = (dir) => {
    let list = [];
    try { list = fs.readdirSync(dir, { withFileTypes: true }); } catch { return; }
    for (const e of list) {
      const p = path.join(dir, e.name);
      if (e.isDirectory()) walk(p);
      else if (e.name.endsWith('.jar') && !looksLikeJar(p)) { try { fs.rmSync(p, { force: true }); removed.push(e.name); } catch {} }

    }
  };
  walk(path.join(root, 'libraries'));
  return removed;
}

function selectLoader(loaders,kind) {
  if(kind==='quilt'){
    const versions=loaders.map(x=>x.loader.version).filter(s=>/^\d+\.\d+\.\d+$/.test(s));
    if(!versions.length)throw Error('Нет стабильного Quilt для этой версии');
    return versions.sort((a,b)=>a.localeCompare(b,'en',{numeric:true})).at(-1);
  }
  return (loaders.find(l=>l.loader.stable)||loaders[0]).loader.version;
}
async function ensureFabric(root, mc, onStatus, kind='fabric') {
  if(!['fabric','quilt'].includes(kind)||!/^[a-z0-9][a-z0-9_.+-]*$/i.test(mc))throw Error('Неверная версия');
  const bundled=kind==='fabric' && require('./desktop').loaderProfile(mc);
  if(bundled){
    const file=path.join(root,'versions',bundled.id,bundled.id+'.json');
    let profile=bundled;
    if(fs.existsSync(file)){
      const current=JSON.parse(fs.readFileSync(file,'utf8'));
      if(current.id!==bundled.id || current.inheritsFrom!==mc || !Array.isArray(current.libraries))
        throw Error('Проверь установленный профиль '+bundled.id);
      profile=current;
      for(const lib of profile.libraries){
        const same=bundled.libraries.find(x=>x.name===lib.name);
        if(same && !lib.sha1 && !lib.hashes?.sha1)lib.sha1=same.sha1;
      }
    }else{
      fs.mkdirSync(path.dirname(file),{recursive:true});
      fs.writeFileSync(file,JSON.stringify(profile,null,2),{flag:'wx'});
    }
    await ensureFabricLibs(root,profile,onStatus);
    return profile.id;
  }
  const endpoint=kind==='quilt'?'https://meta.quiltmc.org/v3':'https://meta.fabricmc.net/v2';
  let loader;
  try {
    const loaders = await getJson(`${endpoint}/versions/loader/${mc}`);
    loader=selectLoader(loaders,kind);
  } catch (e) {
    // нет интернета — берём уже установленный Fabric (например, из готовой сборки)
    const have = (() => { try { return fs.readdirSync(path.join(root, 'versions')).filter((d) => d.startsWith(kind+'-loader-') && d.endsWith('-' + mc)); } catch { return []; } })();
    if (!have.length) throw e;
    const id = have.sort().pop();
    const profile = JSON.parse(fs.readFileSync(path.join(root, 'versions', id, id + '.json'), 'utf8'));
    await ensureFabricLibs(root, profile, onStatus);
    return id;
  }
  if(!/^[\w.+-]+$/.test(loader))throw Error('Неверная версия загрузчика');
  const id = `${kind}-loader-${loader}-${mc}`;
  const file = path.join(root, 'versions', id, `${id}.json`);
  let profile = null;
  try { profile = JSON.parse(fs.readFileSync(file, 'utf8')); } catch {}
  if (!profile || !profile.libraries) {
    profile = await getJson(`${endpoint}/versions/loader/${mc}/${loader}/profile/json`);
    if(profile.inheritsFrom!==mc||!Array.isArray(profile.libraries))throw Error('Неверный профиль загрузчика');
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, JSON.stringify(profile, null, 2));
  }
  await ensureFabricLibs(root, profile, onStatus);
  return id;
}

module.exports = { ensureFabric, repairLibraries, selectLoader };
