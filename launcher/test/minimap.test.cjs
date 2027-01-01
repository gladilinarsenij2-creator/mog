'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const crypto = require('node:crypto');
const Zip = require('adm-zip');
const map = require('../src/launcher/minimap');

const file = 'xaerominimap-fabric-26.2-26.6.2.jar';
const unknown = 'version:4903\r\nlang:ru_ru\r\nkey_gui.xaero_zoom_in:key.keyboard.unknown\r\nkey_gui.xaero_zoom_out:key.keyboard.unknown\r\n';
function instance(t) {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'hit-map-'));
  t.after(() => fs.rmSync(root,{recursive:true,force:true}));
  const put = (name,data) => {
    const target=path.join(root,name);
    fs.mkdirSync(path.dirname(target),{recursive:true});
    fs.writeFileSync(target,data);
  };
  return {root,put,get:name=>fs.readFileSync(path.join(root,name),'utf8')};
}

test('Выбор карты учитывает сцену Studio и явное решение пользователя', t=>{
  const {root,put,get}=instance(t);
  assert.equal(map.plan(root,undefined,true).enabled,false);
  assert.equal(map.plan(root,true,true).download,true);
  assert.equal(map.plan(root,undefined,false).download,true);
  assert.equal(map.plan(root,true,false,false).download,false);
  put('mods/'+file,'installed');
  put('mods/xaerominimap-extra-icons-1.jar','icons');
  assert.equal(map.plan(root,undefined,true).enabled,true);
  assert.deepEqual(map.sync(root,false,true,false).disabled,[file]);
  assert.equal(get('mods-disabled/'+file),'installed');
  assert.equal(get('mods/xaerominimap-extra-icons-1.jar'),'icons');
  assert.equal(map.sync(root,undefined,false).enabled,false);
  assert.deepEqual(map.sync(root,true,true,false).active,[file]);
  assert.equal(get('mods/'+file),'installed');
});

test('Конфликт имён и несколько отключённых версий сохраняют все файлы',t=>{
  const {root,put,get}=instance(t);
  put('mods/'+file,'first');
  put('mods-disabled/'+file,'second');
  assert.throws(()=>map.sync(root,false,true),/Две копии/);
  assert.equal(get('mods/'+file),'first');
  assert.equal(get('mods-disabled/'+file),'second');
  fs.renameSync(path.join(root,'mods',file),path.join(root,'mods-disabled','Xaeros_Minimap_25.0.0_Fabric.jar'));
  assert.throws(()=>map.sync(root,true,true),/Несколько версий/);
  assert.equal(map.plan(root,true,true).disabled.length,2);
});

test('Активный профиль Xaero, меню, видимость и клавиши читаются без правки файлов',t=>{
  const {root,put,get}=instance(t);
  put('mods/'+file,'map');
  put('options.txt',unknown+'key_gui.xaero_minimap_settings:key.keyboard.y\r\n');
  put('config/xaero/minimap/client.cfg','current_profile = custom\r\n');
  const cfg='minimap_opacity = 0\r\ndisplay_radar = false\r\nhide_minimap_under_f3 = true\r\nhide_minimap_under_screen = true';
  put('config/xaero/minimap/profiles/custom.cfg',cfg);
  const info=map.describe(root,{},true,true);
  assert.ok(info.enabled && info.unbound);
  for (const word of ['карта скрыта','значки существ скрыты','F3','меню Y','в меню']) assert.ok(info.text.includes(word));
  assert.equal(get('config/xaero/minimap/profiles/custom.cfg'),cfg);
  put('config/xaero/minimap/client.cfg','current_profile = ../profiles/custom\n');
  assert.ok(!map.describe(root,{},true,true).text.includes('карта скрыта'));
});

test('Клавиши масштаба назначаются один раз с точной резервной копией', t=>{
  const {root,put,get}=instance(t);
  put('options.txt',unknown);
  assert.equal(map.assignZoom(root),'= и −');
  const expected=unknown.replace('unknown','equal').replace('unknown','minus');
  assert.equal(get('options.txt'),expected);
  assert.throws(()=>map.assignZoom(root),/Свободных настроек/);
  const backups=fs.readdirSync(root).filter(x=>x.endsWith('.bak'));
  assert.equal(backups.length,1);
  assert.equal(get(backups[0]),unknown);
  put('options.txt',unknown.replace('unknown','page.up'));
  assert.equal(map.assignZoom(root),'−');
  assert.ok(get('options.txt').includes('key.keyboard.page.up'));
});

test('Нет записи при конфликте клавиш или до первого сохранения версии игры', t=>{
  const {root,put,get}=instance(t);
  put('options.txt',unknown.slice(14));
  assert.throws(()=>map.assignZoom(root),/Minecraft/);
  put('options.txt',unknown);
  assert.throws(()=>map.assignZoom(root,[{code:45}]),/занята/);
  assert.equal(get('options.txt'),unknown);
  const other=unknown+'key_key.jump:key.keyboard.equal\r\n';
  put('options.txt',other);
  assert.throws(()=>map.assignZoom(root),/занята/);
  assert.equal(get('options.txt'),other);
  assert.deepEqual(fs.readdirSync(root),['options.txt']);
});

test('Быстрый вход FunTime изолирует Vanilla, выбор обычной сборки остаётся',()=>{
  const selected=Object.freeze({id:'pack-beauty-26.2',mc:'26.2',loader:'fabric',visuals:true});
  for (const host of ['mc.funtime.su','PLAY.FUNTIME.SU.:25565','funtime.su','mc.fantime.su']) {
    const plan=map.launchPlan(selected,{server:host});
    assert.equal(plan.address,host);
    assert.deepEqual(plan.version,{id:'hit-clean-26.2',title:'Vanilla 26.2',mc:'26.2',loader:'vanilla',visuals:false,java:25});
    assert.equal(plan.clean,true);
  }
  for(const host of ['notfuntime.su','funtime.su.example.org','127.0.0.1:25565','']) {
    assert.equal(map.launchPlan(selected,{server:host}).version,selected);
  }
  const fallback=map.launchPlan({mc:'1.16.5'},{clean:true});
  assert.equal(fallback.version.mc,'1.21.11');
  assert.equal(fallback.version.java,21);
  assert.equal(map.launchPlan(selected).version,selected);
  assert.throws(()=>map.launchPlan(selected,{server:{ip:'mc.funtime.su'}}),/адрес/);
});

test('Установщик Studio получает Xaero и зависимость один раз при включении',async t=>{
  const network=require('../src/launcher/net');
  const calls=[];
  const data=Buffer.from('PK-TEST');
  const sha1=crypto.createHash('sha1').update(data).digest('hex');
  t.mock.method(network,'getJson',async url=>{
    calls.push(url);
    const dep=url.endsWith('/version/lib-version');
    const mod={project_id:dep?'lib':'map',version_type:'release',
      files:[{filename:dep?'lib.jar':file,primary:true,hashes:{sha1},url:'offline'}],
      dependencies:dep?[]:[{dependency_type:'required',project_id:'lib',version_id:'lib-version'}]};
    return dep?mod:[mod];
  });
  t.mock.method(network,'download',async (_url,dest)=>fs.writeFileSync(dest,data));
  const {MODS,installVisuals}=require('../src/launcher/visuals');
  const cfg=require('../src/ui/studio-config');
  for(const name of ['low','beauty','balanced']){
    const {root,put,get}=instance(t);
    const marker={done:[],files:{},projects:[],safeMode:true};
    for (const {slug} of MODS) {
      if(['iris','lambdynamiclights','xaeros-minimap'].includes(slug))continue;
      const filename=slug+'.jar';
      marker.done.push(slug);
      marker.projects.push(slug);
      marker.files[slug]={file:filename,project:slug};
      put('mods/'+filename,'local');
    }
    put('config/hit-studio.json',JSON.stringify(cfg.scene(name)));
    put('.mog-mods-v3.json',JSON.stringify(marker));
    put('mods-disabled/user.jar','untouched');
    calls.length=0;
    for(const enabled of [true,false,true]){
      await installVisuals(root,'26.2',undefined,undefined,{minimap:enabled});
      assert.equal(get((enabled?'mods/':'mods-disabled/')+file),'PK-TEST');
      assert.equal(get('mods/lib.jar'),'PK-TEST');
      assert.equal(get('mods-disabled/user.jar'),'untouched');
      assert.equal(calls.length,2);
      assert.match(calls[0],/project\/xaeros-minimap\/version/);
      assert.match(calls[1],/\/version\/lib-version/);
    }
  }
});

test('В трёх JAR Studio те же плащи и уведомление MIT, что и в гардеробе',()=>{
  const base=path.join(__dirname,'../src/ui/capes');
  const capes=require('../src/ui/capes/collection.json');
  assert.equal(capes.length,3);
  const notice=fs.readFileSync(path.join(base,'NOTICE.txt'));
  assert.match(notice.toString(),/MIT License/);
  for(const v of ['1.21.11','26.2','26.3']){
    const jar=new Zip(path.join(__dirname,'../src/assets/studio','moglauncher-client-'+v+'.jar'));
    assert.deepEqual(jar.readFile('META-INF/HIT-CAPES-NOTICE.txt'),notice);
    for(const {id,icon} of capes){
      const texture=fs.readFileSync(path.join(base,id+'.png'));
      assert.equal(texture.readUInt32BE(16),512);
      assert.equal(texture.readUInt32BE(20),256);
      assert.ok(notice.toString().includes('/'+icon+'.svg'));
      assert.ok(jar.readFile('dev/mog/client/MogCosmetics.class').includes(id));
      assert.deepEqual(jar.readFile('assets/moglauncher/textures/cape/'+id+'.png'),texture);
    }
  }
});
