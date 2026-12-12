// Автоматически скачивает нужную Java (Eclipse Temurin) — игроку ничего ставить не надо.
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const { download } = require('./net');

// Запасной источник Java: зеркало Adoptium (TUNA), если api.adoptium.net недоступен
async function mirrorJavaUrl(major, os, arch) {
  const base = `https://mirrors.tuna.tsinghua.edu.cn/Adoptium/${major}/jre/${arch}/${os}/`;
  const res = await fetch(base, { headers: { 'User-Agent': 'MogLauncher' } });
  const html = await res.text();
  const ext = os === 'windows' ? 'zip' : 'tar\\.gz';
  const files = [...html.matchAll(new RegExp(`href="(OpenJDK[^"]*jre[^"]*\\.${ext})"`, 'g'))].map((m) => m[1]);
  if (!files.length) throw new Error('зеркало Java пустое');
  return base + files.sort().pop();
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
  const dir = path.join(root, 'runtime', `java-${major}`);
  const existing = fs.existsSync(dir) && findJava(dir);
  if (existing) return existing;

  const isWin = process.platform === 'win32';
  const url = `https://api.adoptium.net/v3/binary/latest/${major}/ga/${osName()}/${archName()}/jre/hotspot/normal/eclipse`;
  const archive = path.join(root, 'runtime', `java-${major}${isWin ? '.zip' : '.tar.gz'}`);

  onStatus?.(`Скачиваю Java ${major}…`, 0);
  try {
    await download(url, archive, (p) => onStatus?.(`Скачиваю Java ${major}…`, p));
  } catch (e) {
    onStatus?.(`Скачиваю Java ${major} с зеркала…`, 0);
    const mirror = await mirrorJavaUrl(major, osName(), archName());
    await download(mirror, archive, (p) => onStatus?.(`Скачиваю Java ${major} с зеркала…`, p));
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
    execFileSync('powershell.exe', ['-NoProfile', '-Command', `Expand-Archive -LiteralPath '${archive}' -DestinationPath '${dir}' -Force`], { windowsHide: true });
  } finally {
    fs.rmSync(archive, { force: true });
  }

  const java = findJava(dir);
  if (!java) {
    fs.rmSync(dir, { recursive: true, force: true });
    throw new Error('Java распаковалась с ошибкой, нажми «Играть» ещё раз');
  }
  if (!isWin) fs.chmodSync(java, 0o755);
  return java;
}

function resolveManualJava(executable, requiredMajor) {
  const name = process.platform === 'win32' ? 'java.exe' : 'java';
  if (!path.isAbsolute(executable) || path.basename(executable).toLowerCase() !== name || !isValid(executable)) {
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
