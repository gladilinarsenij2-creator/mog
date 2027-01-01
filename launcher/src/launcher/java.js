// Автоматически скачивает нужную Java (Eclipse Temurin) — игроку ничего ставить не надо.
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const { download, getJson } = require('./net');

async function runtimePackage(major) {
  const arch=archName(),os=osName();
  const data=await getJson('https://api.adoptium.net/v3/assets/latest/'+major+'/hotspot?architecture='+arch+'&image_type=jre&os='+os+'&vendor=eclipse');
  const pkg=data[0]?.binary?.package;
  if(!pkg||!/^https:\/\//.test(pkg.link)||!/^OpenJDK[\w.+-]+\.(zip|tar\.gz)$/.test(pkg.name)||!/^[a-f0-9]{64}$/i.test(pkg.checksum))
    throw Error('Не получен проверяемый пакет Temurin. Выбери установленную Java.');
  return {...pkg,mirror:'https://mirrors.tuna.tsinghua.edu.cn/Adoptium/'+major+'/jre/'+arch+'/'+os+'/'+pkg.name};
}

function osName() {
  if (process.platform === 'win32') return 'windows';
  if (process.platform === 'darwin') return 'mac';
  return 'linux';
}
function archName() {
  return process.arch === 'arm64' ? 'aarch64' : 'x64';
}

// Java целая, если есть непустые javaw и lib/modules
function isValid(javaExe) {
  try {
    const lib = path.join(path.dirname(javaExe), '..', 'lib');
    const big = (f) => { try { return fs.statSync(path.join(lib, f)).size > 1000000; } catch { return false; } };
    // Java 9+ — lib/modules, Java 8 — lib/rt.jar
    return fs.statSync(javaExe).size > 0 && (big('modules') || big('rt.jar'));
  } catch { return false; }
}

function findJava(dir) {
  const exe = process.platform === 'win32' ? 'javaw.exe' : 'java';
  const stack = [dir];
  while (stack.length) {
    const cur = stack.pop();
    let entries = [];
    try { entries = fs.readdirSync(cur, { withFileTypes: true }); } catch { continue; }
    for (const e of entries) {
      const p = path.join(cur, e.name);
      if (e.isDirectory()) stack.push(p);
      else if (e.name === exe && path.basename(cur) === 'bin' && isValid(p)) return p;
    }
  }
  return null;
}

async function ensureJava(root, major, onStatus) {
  const bundled = require('./desktop').javaFromPack(major);
  if (bundled) {
    onStatus?.(`Использую Java ${major} из сборки`, 1);
    return bundled;
  }
  const dir = path.join(root, 'runtime', `java-${major}`);
  const existing = fs.existsSync(dir) && findJava(dir);
  if (existing) return verifyRuntime(existing,major);

  const isWin = process.platform === 'win32';
  const pkg=await runtimePackage(major);
  const archive = path.join(root, 'runtime', `java-${major}${isWin ? '.zip' : '.tar.gz'}`);

  onStatus?.(`Скачиваю Java ${major}…`, 0);
  try {
    await download(pkg.link,archive,p=>onStatus?.(`Скачиваю Java ${major}…`,p),pkg.checksum);
  } catch (e) {
    onStatus?.(`Скачиваю Java ${major} с зеркала…`, 0);
    await download(pkg.mirror,archive,p=>onStatus?.(`Скачиваю Java ${major} с зеркала…`,p),pkg.checksum);
  }
  onStatus?.(`Распаковываю Java ${major}…`, 1);

  fs.rmSync(dir, { recursive: true, force: true });
  fs.mkdirSync(dir, { recursive: true });
  try {
    // tar есть в Windows 10/11 и умеет zip — надёжнее, чем распаковка на JS
    if (isWin) execFileSync(path.join(process.env.SystemRoot || 'C:\\Windows', 'System32', 'tar.exe'), ['-xf', archive, '-C', dir], { windowsHide: true });
    else execFileSync('tar', ['-xzf', archive, '-C', dir]);
  } catch (e) {
    if (!isWin) throw e;
    // запасной вариант — PowerShell
    execFileSync('powershell.exe',['-NoProfile','-Command','Expand-Archive -LiteralPath $env:HIT_ZIP -DestinationPath $env:HIT_DEST -Force'],
      {windowsHide:true,env:{...process.env,HIT_ZIP:archive,HIT_DEST:dir}});
  } finally {
    fs.rmSync(archive, { force: true });
  }

  const java = findJava(dir);
  if (!java) {
    fs.rmSync(dir, { recursive: true, force: true });
    throw new Error('Java распаковалась с ошибкой, нажми «Играть» ещё раз');
  }
  if (!isWin) fs.chmodSync(java, 0o755);
  return verifyRuntime(java,major);
}

function verifyRuntime(file, major) {
  const name = process.platform === 'win32' ? 'java.exe' : 'java';
  resolveManualJava(path.join(path.dirname(file), name), major);
  return file;
}
function resolveManualJava(executable, requiredMajor) {
  const name = process.platform === 'win32' ? 'java.exe' : 'java';
  if (typeof executable !== 'string' || !path.isAbsolute(executable) || path.basename(executable).toLowerCase() !== name || !isValid(executable)) {
    throw new Error(`Укажи полный путь к ${name} в папке bin установленной Java`);
  }
  const release = path.join(path.dirname(executable), '..', 'release');
  let version;
  try {
    version = fs.readFileSync(release, 'utf8').match(/^JAVA_VERSION="(?:1\.)?(\d+)/m)?.[1];
  } catch {}
  if (!version) throw new Error('Не удалось определить версию Java. Проверь файл release в папке Java.');
  if (requiredMajor && Number(version) !== Number(requiredMajor)) {
    throw new Error(`Этой сборке нужна Java ${requiredMajor}. Выбрана Java ${version}. Измени путь или очисти поле для автоматического выбора.`);
  }
  return executable;
}

module.exports = { ensureJava, resolveManualJava };
