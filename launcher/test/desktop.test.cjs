'use strict';
const fs = require('node:fs'),path=require('node:path'),os=require('node:os');
const {createHash}=require('node:crypto');
const test=require('node:test');
const assert=require('node:assert/strict');
const desktop=require('../src/launcher/desktop');
const manifest=require('../src/assets/desktop/manifest.json');
const versions=require('../src/launcher/versions');
const assets=path.resolve(__dirname,'../src/assets');
const cfg=require('../src/ui/studio-config');
const hash=(p,a='sha256')=>createHash(a).update(fs.readFileSync(p)).digest('hex');
const net=require('../src/launcher/net');
const requested=[];
net.getJson=async url=>{requested.push(url);return [];};
net.getText=net.download=async url=>{requested.push(url);throw Error('Сеть отключена');};
const {ensureFabric}=require('../src/launcher/fabric');
const {prepareInstance,installVisuals,studioScene}=require('../src/launcher/visuals');
const {checkMods}=require('../src/launcher/modcheck');
function folder(t){
  const root=fs.mkdtempSync(path.join(os.tmpdir(),'Тест Hit ПК '));
  t.after(()=>fs.rmSync(root,{recursive:true,force:true}));
  return root;
}
for(const mc of ['26.2','1.21.11','26.3']){
  test('Комплект '+mc+' подготавливает профиль, загрузчик, API и мод Hit без сети',async t=>{
    const base=folder(t),v=versions.find(e=>e.id==='fabric-'+mc);
    const game=path.join(base,'instances',v.id),mods=path.join(game,'mods');
    const studio=path.join(game,'config/hit-studio.json');
    requested.length=0;
    assert.ok(desktop.willCreateStudio(game,v));
    assert.equal(fs.existsSync(studio),false);
    assert.ok(desktop.firstProfile(game,v));
    assert.equal(desktop.willCreateStudio(game,v),false);
    assert.deepEqual(JSON.parse(fs.readFileSync(studio)),cfg.scene('glass'));
    assert.equal(studioScene(game),true);
    prepareInstance(game,v,[],assets);
    const id=await ensureFabric(base,mc,()=>{});
    const profile=JSON.parse(fs.readFileSync(path.join(base,'versions',id,id+'.json')));
    assert.equal(profile.inheritsFrom,mc);
    function libfile(lib){
      const [group,code,ver]=lib.name.split(':');
      return path.join(base,'libraries',...group.split('.'),code,ver,code+'-'+ver+'.jar');
    }
    for(const lib of profile.libraries)assert.equal(hash(libfile(lib)),manifest.libraries[lib.name].sha256);
    // Восстановление испорченной локальной копии.
    const first=profile.libraries[0];
    fs.writeFileSync(libfile(first),'not a jar');
    await ensureFabric(base,mc,()=>{});
    assert.equal(hash(libfile(first)),manifest.libraries[first.name].sha256);
    assert.deepEqual(requested,[]);
    const api=manifest.api[mc],own='moglauncher-client-'+mc+'.jar';
    await installVisuals(game,mc,()=>{},assets,{});
    assert.equal(hash(path.join(mods,api.file),'sha512'),api.sha512);
    assert.equal(hash(path.join(mods,own)),hash(path.join(assets,'studio',own)));
    assert.deepEqual(await checkMods(game,mc,()=>{}),[]);
    assert.ok(!requested.some(u=>u.includes('fabric-api')||u.includes('xaeros-minimap')));
    fs.writeFileSync(studio,JSON.stringify(cfg.scene('low')));
    assert.equal(desktop.firstProfile(game,v),false);
    assert.deepEqual(JSON.parse(fs.readFileSync(studio)),cfg.scene('low'));
    await installVisuals(game,mc,()=>{},assets,{});
    assert.equal(fs.readdirSync(mods).length,2);
  });
}
test('Существующая папка, отключённый профиль и ранние версии не меняются',t=>{
  const dir=folder(t),v=versions[0];
  assert.ok(!desktop.firstProfile(dir,{...v,visuals:false}));
  assert.ok(!desktop.firstProfile(dir,{...v,id:'modpack-26.2'}));
  assert.ok(!desktop.firstProfile(dir,versions.find(x=>x.mc==='1.16.5')));
  fs.writeFileSync(path.join(dir,'options.txt'),'lang:ru_ru');
  assert.ok(!desktop.firstProfile(dir,v));
  assert.deepEqual(fs.readdirSync(dir),['options.txt']);
  assert.equal(desktop.loaderProfile('1.16.5'),null);
});
test('Версия и архитектура Java должны совпадать с профилем',t=>{
  const dir=folder(t),java=path.join(dir,'runtime/java-25');
  const get=(arch='x64')=>desktop.javaFromPack(25,dir,'win32',arch);
  assert.equal(get(),null);
  for(const name of ['bin/java.exe','bin/javaw.exe','bin/java.dll','bin/server/jvm.dll','lib/modules']){
    const file=path.join(java,name); fs.mkdirSync(path.dirname(file),{recursive:true});
    fs.writeFileSync(file,Buffer.alloc(name==='lib/modules'?1100000:1800));
  }
  const rel=path.join(java,'release');
  const write=v=>fs.writeFileSync(rel,'OS_NAME="Windows"\r\nOS_ARCH="x86_64"\r\nJAVA_VERSION="'+v+'.0.3"\r\n');
  write(21);assert.equal(get(),null);
  write(25);assert.equal(get(),path.join(java,'bin/javaw.exe'));
  assert.equal(get('arm64'),null);
  assert.equal(desktop.javaFromPack(25,dir,'linux','x64'),null);
  fs.rmSync(path.join(java,'bin/java.dll'));assert.equal(get(),null);
});
