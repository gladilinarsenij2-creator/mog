'use strict';
// Проверка распакованной сборки с настоящими ресурсами и без обращения к сети.
const {app}=require('electron');
const fs=require('node:fs'),path=require('node:path'),os=require('node:os');
const {createHash}=require('node:crypto');
const assert=require('node:assert/strict');
const root=fs.mkdtempSync(path.join(os.tmpdir(),'Проверка Hit '));
const install=path.resolve(process.argv[2]);
const resources=path.join(install,'resources'),asar=path.join(resources,'app.asar');
const read=name=>require(path.join(asar,name));
const sha=file=>createHash('sha256').update(fs.readFileSync(file)).digest('hex');
app.setPath('userData',root);
app.whenReady().then(async()=>{
  const net=read('src/launcher/net.js');
  const requests=[];
  net.getJson=async url=>{requests.push(url);return [];};
  net.getText=net.download=async url=>{requests.push(url);throw Error('Сеть отключена');};
  const desk=read('src/launcher/desktop.js');
  const {ensureFabric}=read('src/launcher/fabric.js');
  const {prepareInstance,installVisuals}=read('src/launcher/visuals.js');
  const {checkMods}=read('src/launcher/modcheck.js');
  const assets=path.join(asar,'src/assets');
  const versions=read('src/launcher/versions.js');
  assert.equal(versions[0].id,'fabric-26.2');
  const want=JSON.parse(fs.readFileSync(path.join(install,'Дополнительно','Hit-Glass.json'),'utf8'));
  for(const mc of ['26.2','1.21.11','26.3']){
    const v=versions.find(o=>o.id==='fabric-'+mc);
    const instance=path.join(root,'instances',v.id);
    const java=desk.javaFromPack(v.java,resources,'win32','x64');
    assert.equal(java,path.join(resources,'runtime','java-'+v.java,'bin/javaw.exe'));
    const headers=fs.readFileSync(java);
    assert.equal(headers.readUInt16LE(headers.readUInt32LE(60)+4),0x8664);
    assert.ok(desk.firstProfile(instance,v));
    assert.deepEqual(JSON.parse(fs.readFileSync(path.join(instance,'config/hit-studio.json'),'utf8')),want);
    prepareInstance(instance,v,[],assets);
    const id=await ensureFabric(root,mc,()=>{});
    await installVisuals(instance,mc,()=>{},assets,{});
    const names=fs.readdirSync(path.join(instance,'mods'));
    const jar='moglauncher-client-'+mc+'.jar';
    assert.ok(names.includes(jar) && names.some(x=>x.startsWith('fabric-api-')));
    assert.equal(sha(path.join(instance,'mods',jar)),sha(path.join(assets,'studio',jar)));
    assert.deepEqual(await checkMods(instance,mc,()=>{}),[]);
    assert.ok(!desk.firstProfile(instance,v));
    console.log('READY',id,'Java',v.java,'Hit + API',names.length);
  }
  assert.ok(requests.every(x=>x.startsWith('https://api.modrinth.com/v2/project/')&&!x.includes('fabric-api')));
  console.log('PC PACKAGE PASS');
}).then(()=>finish(0)).catch(e=>{console.error(e);finish(1);});
function finish(code){fs.rmSync(root,{recursive:true,force:true});app.exit(code);}
