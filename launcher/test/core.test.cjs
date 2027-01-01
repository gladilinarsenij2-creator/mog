'use strict';
const test=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs'),path=require('node:path'),os=require('node:os'),crypto=require('node:crypto');
const {matches,createDownloader,artifacts}=require('../src/launcher/transfers');
const {scanProfiles,register,atomic,runtimeOptions}=require('../src/launcher/studio');
const {resolveManualJava}=require('../src/launcher/java');
const {provider,cleanLog,accounts}=require('../src/launcher/accounts');
const cfg=require('../src/ui/studio-config');
const defaults=require('../src/ui/toast.json');
const hash=(v,algo='sha256')=>crypto.createHash(algo).update(v).digest('hex');
function folder(t){
  const root=fs.mkdtempSync(path.join(os.tmpdir(),'hit-test-'));
  t.after(()=>fs.rmSync(root,{recursive:true,force:true}));
  return root;
}
test('Привязка новой лицензии к установке ОС, обычный клиент не получает права издателя',t=>{
  const bound=require('../src/launcher/bound');
  const {privateKey,publicKey}=crypto.generateKeyPairSync('ed25519');
  const data=crypto.randomBytes(8),code='a'.repeat(32);
  const issued=bound.issue(data,code,privateKey);
  assert.deepEqual(bound.verify(issued,publicKey,()=>code),data);
  assert.equal(bound.verify(issued,publicKey,()=>'b'.repeat(32)),null);
  const dir=folder(t),file=path.join(dir,'sample.pem');
  fs.writeFileSync(file,privateKey.export({type:'pkcs8',format:'pem'}));
  const license=require('../src/launcher/license')(dir);
  assert.equal(license.importAdmin(file).ok,false);
  assert.equal(license.status().ok,false);
});
test('Fabric использует тот же проверенный JAR и индекс, что и каталог',async t=>{
  const {launchFiles}=require('../src/launcher/catalog');
  const root=folder(t),base=path.join(root,'versions','26.2','26.2'),indexes=path.join(root,'assets','indexes');
  atomic(base+'.json',{downloads:{client:{sha1:hash('client','sha1')}},assetIndex:{id:'28',sha1:hash('{}','sha1')}});
  fs.writeFileSync(base+'.jar','client');fs.mkdirSync(indexes,{recursive:true});
  fs.writeFileSync(path.join(indexes,'28.json'),'{}');
  const o=await launchFiles(root,'26.2','fabric-loader-0.20.1-26.2');
  assert.equal(o.minecraftJar,base+'.jar');assert.equal(o.assetIndex,'28');
  assert.equal(fs.readFileSync(path.join(indexes,'fabric-loader-0.20.1-26.2.json'),'utf8'),'{}');
  fs.writeFileSync(base+'.jar','corrupt');
  await assert.rejects(launchFiles(root,'26.2'),/контрольная сумма/);
});
const stub=(fn,urls=['one'])=>createDownloader(fn,()=>urls,async()=>{});
test('Докачка с проверкой диапазона и трёх форматов хеша',async t=>{
  const file=path.join(folder(t),'file'),want=hash('testing');
  fs.writeFileSync(file+'.'+hash(want).slice(0,20)+'.part','test');
  const get=stub(async(url,opts)=>{
    assert.equal(opts.headers.Range,'bytes=4-');
    return new Response('ing',{status:206,headers:{'content-range':'bytes 4-6/7'}});
  });
  await get('origin',file,null,want);
  for(const algo of ['sha1','sha256','sha512'])assert.ok(await matches(file,hash('testing',algo)));
  assert.equal(await matches(file,hash('corrupt')),false);
  await assert.rejects(matches(file,'bad'));
});
test('Неверный хеш не заменяет рабочий файл, зеркало может восстановить загрузку',async t=>{
  const dir=folder(t),file=path.join(dir,'x');
  fs.writeFileSync(file,'old');
  await assert.rejects(stub(async()=>new Response('wrong'))('x',file,null,hash('right')),/контрольная сумма/);
  assert.equal(fs.readFileSync(file,'utf8'),'old');
  assert.deepEqual(fs.readdirSync(dir),['x']);
  await stub(async url=>new Response(url),['wrong','right'])('x',file,null,hash('right'));
  assert.equal(fs.readFileSync(file,'utf8'),'right');
});
test('Конкурентные запросы разделяют одну загрузку, конфликт отклонён',async t=>{
  const file=path.join(folder(t),'file');
  let count=0;
  const get=stub(async()=>{count++;return new Response('ok');});
  const a=get('a',file);
  assert.equal(a,get('a',file));
  await assert.rejects(get('b',file));
  await a;
  assert.equal(count,1);
});
test('Выбор natives по ОС и процессору, запрет выхода из каталога',()=>{
  const libs=[{downloads:{artifact:{path:'lib.jar'},classifiers:{'linux-64':{path:'l.jar'}}},natives:{linux:'linux-$'+'{arch}'}},
    ...['x86','arm64','x64'].map(a=>({rules:[{action:'allow',os:{name:'windows'}}],
      downloads:{artifact:{path:'lwjgl-natives-windows-'+a+'.jar'}}}))];
  assert.deepEqual(artifacts(libs,'win32','arm64').map(a=>a.path),['lib.jar','lwjgl-natives-windows-arm64.jar']);
  assert.deepEqual(artifacts(libs,'linux','x64').map(a=>a.path),['lib.jar','l.jar']);
  assert.throws(()=>artifacts([{downloads:{artifact:{path:'../escape'}}}]));
});
test('Импортирует имена и поддерживаемые версии, пропускает токены и Forge',t=>{
  const root=folder(t);
  atomic(path.join(root,'launcher_accounts.json'),{accounts:{id:{minecraftProfile:{name:'Demo_12'},accessToken:'secret'}}});
  atomic(path.join(root,'launcher_profiles.json'),{profiles:{game:{lastVersionId:'1.21.11'}}});
  atomic(path.join(root,'instances','a','mmc-pack.json'),{components:[{uid:'net.minecraft',version:'26.2'},{uid:'net.fabricmc.fabric-loader'}]});
  atomic(path.join(root,'instances','b','mmc-pack.json'),{components:[{uid:'net.minecraft',version:'1.18.2'},{uid:'net.minecraftforge'}]});
  atomic(path.join(root,'profiles','c','profile.json'),{metadata:{game_version:'26.3',loader:'fabric'}});
  const result=scanProfiles(root);
  assert.deepEqual(result.names,['Demo_12']);
  assert.deepEqual(result.versions.map(v=>v.id).sort(),['fabric-26.2','fabric-26.3','vanilla-1.21.11']);
  assert.ok(!JSON.stringify(result).includes('secret'));
});
test('Только разрешённые поля, цвета и клавиши',()=>{
  assert.deepEqual(cfg.validate(require('../../mod/aura/example.json')),cfg.example);
  for(const mutate of [o=>o.combat.fov=111,o=>o.movement.jump='t',o=>o.movement.forward='left.shift',
    o=>o.movement.forward='right.shift',o=>o.visuals.particle='url(invalid)',o=>o.misc.args='-Xmx9G',o=>o.other=1]){
    const o=structuredClone(cfg.example);mutate(o);assert.throws(()=>cfg.validate(o));
  }
});
test('Три сцены, импорт прошлой версии и выбор Quilt',()=>{
  const {selectLoader}=require('../src/launcher/fabric');
  assert.equal(selectLoader(['0.9.9','0.30.0-beta.3','0.20.2'].map(version=>({loader:{version}})),'quilt'),'0.20.2');
  const old=structuredClone(cfg.example);delete old.misc.visualOnly;delete old.visuals.scene;
  assert.deepEqual(cfg.validate(old),cfg.example);
  for(const name of ['balanced','beauty','low']){
    const c=cfg.validate(cfg.scene(name));assert.equal(c.misc.visualOnly,true);assert.equal(c.visuals.scene,name);
  }
  assert.throws(()=>cfg.scene('unknown'));
});
test('Все пресеты и шесть цветов уведомлений',()=>{
  for(const [preset,values] of Object.entries(cfg.presets))
    cfg.validateToast({...defaults,...values,preset},defaults);
  assert.throws(()=>cfg.validateToast({...defaults,max:100},defaults));
  const o=structuredClone(defaults);o.colors.error[3]='invalid';
  assert.throws(()=>cfg.validateToast(o,defaults));
});
test('CFG через обработчик лаунчера, копия, отмена, запрет повторного экспорта профиля',async t=>{
  const dir=folder(t),calls={},db={settings:{visuals:true}},v={id:'fabric-26.2',title:'26.2'};
  let busy=false;
  register({ipcMain:{on(){},handle(k,fn){calls[k]=fn;}},db,save(){},selVersion:()=>v,instDir:()=>dir,running:()=>busy,
    allVersions:()=>[{id:'vanilla-26.2',mc:'26.2',loader:'vanilla',title:'Minecraft'}],
    dialog:{showOpenDialog:async()=>({filePaths:[dir]})}});
  const action=(a,d)=>calls['hit:studio'](null,a,d);
  await action('apply',cfg.example);
  const next=structuredClone(cfg.example);next.combat.fov=77;
  await action('apply',next);
  const file=path.join(dir,'config','hit-studio.json');
  assert.deepEqual(JSON.parse(fs.readFileSync(file)),next);
  assert.deepEqual(JSON.parse(fs.readFileSync(file+'.bak')),cfg.example);
  db.settings.visuals=false;
  await assert.rejects(action('apply',cfg.example));
  await action('exportProfiles');
  await assert.rejects(action('exportProfiles'));
  busy=true;
  await assert.rejects(action('setRuntime',{slot:'test'}));
});
test('Профиль запуска не принимает путь к внешней программе',()=>{
  assert.deepEqual(runtimeOptions({slot:'Practice',args:'-XX:ActiveProcessorCount=4'}),{slot:'Practice',args:'-XX:ActiveProcessorCount=4'});
  assert.throws(()=>runtimeOptions({slot:'../real'}));
  assert.throws(()=>runtimeOptions({args:'-javaagent:plugin.jar'}));
});
test('Проверяет JVM без запуска выбранного файла',t=>{
  assert.throws(()=>resolveManualJava(null,21));
  const root=folder(t),bin=path.join(root,'bin',process.platform==='win32'?'java.exe':'java');
  fs.mkdirSync(path.dirname(bin));fs.mkdirSync(path.join(root,'lib'));
  fs.writeFileSync(bin,'test');fs.writeFileSync(path.join(root,'lib','modules'),Buffer.alloc(1000001));
  assert.throws(()=>resolveManualJava(bin,21));
  fs.writeFileSync(path.join(root,'release'),'JAVA_VERSION="21.0.5"');
  assert.equal(resolveManualJava(bin,21),bin);
  assert.throws(()=>resolveManualJava(bin,25));
});
test('Журнал скрывает токены, пользовательский провайдер требует HTTPS',t=>{
  assert.ok(!cleanLog('--accessToken TEST_A --clientId TEST_B Bearer TEST_C "password":"TEST_D"').includes('TEST'));
  const prev=process.env.HIT_YGG_ROOT;
  t.after(()=>{if(prev===undefined)delete process.env.HIT_YGG_ROOT;else process.env.HIT_YGG_ROOT=prev;});
  process.env.HIT_YGG_ROOT='http://example.org';
  assert.throws(()=>provider('ygg'));
  process.env.HIT_YGG_ROOT='https://example.org/api';
  assert.equal(provider('ygg').base,'https://example.org/api/authserver/');
  assert.throws(()=>accounts({safeStorage:{isEncryptionAvailable:()=>false},ipcMain:{handle(){}},db:{}}).store({name:'Demo',id:'0'},'sample','browser'));
});
test('Визуальные сцены устанавливают свою Aura без дополнительных игровых модов',async t=>{
  const {studioScene,installVisuals,MODS}=require('../src/launcher/visuals');
  const root=folder(t),dir=path.join(root,'mods'),assets=path.resolve(__dirname,'../src/assets');
  const profile=path.join(root,'config','hit-studio.json');
  fs.mkdirSync(dir);
  const marker={done:[],files:{},projects:[]};
  for(const {slug} of MODS){
    if(['iris','xaeros-minimap','lambdynamiclights'].includes(slug))continue;
    const file=slug+'.jar';fs.writeFileSync(path.join(dir,file),'');
    marker.files[slug]={file,project:slug};marker.projects.push(slug);marker.done.push(slug);
  }
  fs.writeFileSync(path.join(dir,'modmenu.jar'),'user');
  fs.writeFileSync(path.join(root,'.mog-mods-v3.json'),JSON.stringify(marker));
  assert.equal(studioScene(root),false);
  for(const name of ['balanced','beauty','low']){
    atomic(profile,cfg.scene(name));assert.equal(studioScene(root),true);
    const requested=[];
    await installVisuals(root,'26.2',s=>requested.push(s),assets,{shaders:false});
    assert.deepEqual(requested.filter(x=>x.startsWith('Ставлю мод')),[]);
    assert.equal(fs.readFileSync(path.join(dir,'modmenu.jar'),'utf8'),'user');
    const jar='moglauncher-client-26.2.jar';
    assert.equal(hash(fs.readFileSync(path.join(dir,jar))),hash(fs.readFileSync(path.join(assets,'studio',jar))));
  }
  atomic(profile,cfg.example);assert.equal(studioScene(root),false);
});
