'use strict';

const {test} = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');
const fs = require('node:fs');
const os = require('node:os');
const {createHash} = require('node:crypto');
const AdmZip = require('adm-zip');
const assets = path.resolve(__dirname, '../src/assets');
const {api} = require('../src/assets/desktop/manifest.json');
const net = require('../src/launcher/net');
let requests, downloads, reply;
net.getJson = async url => { requests.push(url); return reply(url); };
net.download = async url => { downloads.push(url); throw Error('Тест не использует Интернет'); };
const {installVisuals, disableOptional} = require('../src/launcher/visuals');

const sha = (file, algo='sha256') => createHash(algo).update(fs.readFileSync(file)).digest('hex');
function mod(id, version, mc) {
  const zip = new AdmZip();
  zip.addFile('fabric.mod.json', Buffer.from(JSON.stringify({id, version, depends:{minecraft:mc}})));
  return zip.toBuffer();
}

// Без архива тест создаёт минимальный JAR с теми же id и версией.
// HIT_282_ASAR позволяет дополнительно проверить настоящую сборку 2.82.
function legacy(name, mc) {
  if (!process.env.HIT_282_ASAR) return mod('moglauncher','1.0.0',mc);
  const asar = require('@electron/asar');
  const read = file => asar.extractFile(path.resolve(process.env.HIT_282_ASAR),file);
  assert.equal(JSON.parse(read('package.json')).version,'2.82.0');
  return read('src/assets/studio/' + name);
}

function instance(t, mc='26.2') {
  requests = []; downloads = []; reply = () => [];
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'Миграция Hit '));
  t.after(() => fs.rmSync(root,{recursive:true,force:true}));
  const mods = path.join(root,'mods'), name = 'moglauncher-client-' + mc + '.jar';
  fs.mkdirSync(mods);
  const hit = path.join(mods,name);
  const run = (options = {}, folder = assets) =>
    installVisuals(root,mc,()=>{},folder,{offline:true,...options});
  return {root,mods,name,hit,run,packaged:path.join(assets,'studio',name)};
}

for (const mc of Object.keys(api)) {
  test(mc + ' · обновляет Hit 2.82 без сети, сохраняет профиль и пропускает повторную запись', async t => {
    const {root,mods,name,hit,run,packaged} = instance(t,mc);
    const user = path.join(mods,'modmenu.jar');
    const config = path.join(root,'config','hit-studio.json');
    fs.mkdirSync(path.dirname(config));
    fs.writeFileSync(config,'{"my":"settings"}');
    fs.writeFileSync(user,mod('modmenu','3.0',mc));
    fs.writeFileSync(hit,legacy(name,mc));
    const userHash = sha(user);
    assert.notEqual(sha(hit),sha(packaged));
    await run();
    const fabric = path.join(mods,api[mc].file);
    assert.equal(sha(hit),sha(packaged));
    assert.equal(sha(fabric,'sha512'),api[mc].sha512);
    for (const file of [hit,fabric]) fs.utimesSync(file,1000000000,1000000000);
    await run();
    for (const file of [hit,fabric]) assert.equal(fs.statSync(file).mtimeMs,1000000000000);
    await run({enabled:false});
    assert.ok(!fs.existsSync(hit));
    assert.ok(fs.existsSync(fabric));
    await run({enabled:true});
    assert.equal(sha(hit),sha(packaged));
    assert.equal(sha(user),userHash);
    assert.equal(fs.readFileSync(config,'utf8'),'{"my":"settings"}');
    assert.deepEqual(requests,[]);
    assert.deepEqual(downloads,[]);
  });
}

test('Сетевой сбой не мешает установке и восстановлению повреждённого API', async t => {
  const {root,mods,hit,run,packaged} = instance(t);
  const fabric = path.join(mods,api['26.2'].file);
  fs.writeFileSync(fabric,'bad API');
  fs.writeFileSync(hit,'bad Hit');
  let ready = false;
  reply = () => {
    ready = sha(hit) === sha(packaged) && sha(fabric,'sha512') === api['26.2'].sha512;
    throw Error('ERR_INTERNET_DISCONNECTED');
  };
  await run({offline:false,shaders:true});
  assert.equal(ready,true);
  assert.equal(requests.length,1);
  assert.deepEqual(downloads,[]);
  const dir = path.join(root,'.hit-backup');
  assert.deepEqual(fs.readdirSync(dir).map(name=>fs.readFileSync(path.join(dir,name),'utf8')).sort(),['bad API','bad Hit']);
});

test('Несовместимый API заменяется, совместимый пользовательский сохраняется', async t => {
  const {mods,run} = instance(t);
  const wrong = path.join(mods,api['26.3'].file);
  fs.copyFileSync(path.join(assets,'desktop',api['26.3'].file),wrong);
  await run();
  assert.ok(!fs.existsSync(wrong));
  const fabric = path.join(mods,api['26.2'].file);
  assert.equal(sha(fabric,'sha512'),api['26.2'].sha512);
  fs.unlinkSync(fabric);
  const alternate = path.join(mods,'fabric-api-0.173.1+26.2.jar');
  const bytes = mod('fabric-api','0.173.1+26.2','26.2');
  fs.writeFileSync(alternate,bytes);
  await run({offline:false});
  assert.ok(!fs.existsSync(fabric));
  assert.deepEqual(fs.readFileSync(alternate),bytes);
  assert.ok(!requests.some(url=>url.includes('fabric-api')));
});

test('Не затирает ручные и отключённые моды, не выдаёт их за установленные лаунчером', async t => {
  const {root,mods,run} = instance(t);
  const off = path.join(root,'mods-disabled');
  fs.mkdirSync(off);
  const files = [path.join(mods,'sodium-fabric-1.jar'),path.join(off,'lithium-1.jar'),
    path.join(mods,'dynamic-fps-1.jar'),path.join(mods,'moreculling-custom.jar')];
  for (const file of files) fs.writeFileSync(file,'user');
  const managed = 'ferritecore-1.jar';
  fs.writeFileSync(path.join(mods,managed),'managed');
  const marker = path.join(root,'.mog-mods-v3.json');
  fs.writeFileSync(marker,JSON.stringify({files:{'ferrite-core':{file:managed,project:'abc'}}}));
  reply = url => {
    const slug = /project\/(sodium|lithium)\//.exec(url)?.[1];
    if (!slug) return [];
    const filename = slug === 'sodium' ? 'sodium-fabric-2.jar' : 'lithium-2.jar';
    return [{project_id:slug,files:[{filename,url:'unused'}]}];
  };
  await run({offline:false,fpsBoost:'off'});
  assert.equal(fs.readFileSync(path.join(off,managed),'utf8'),'managed');
  await run({fpsBoost:'on'});
  assert.deepEqual(disableOptional(root),[managed]);
  for (const file of files) assert.equal(fs.readFileSync(file,'utf8'),'user');
  assert.deepEqual(downloads,[]);
  const state = JSON.parse(fs.readFileSync(marker,'utf8'));
  assert.ok(!state.files.sodium && !state.files.lithium);
});

test('Ошибка локального комплекта явная, файл с чужим id остаётся на месте', async t => {
  const {hit,run,root} = instance(t);
  const bytes = mod('another','1','26.2');
  fs.writeFileSync(hit,bytes);
  await assert.rejects(run({offline:false}),{code:'HIT_MODULE'});
  await assert.rejects(run({},root),{code:'HIT_MODULE'});
  await run({enabled:false});
  assert.deepEqual(fs.readFileSync(hit),bytes);
  assert.deepEqual(requests,[]);
});
