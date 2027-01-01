'use strict';
const test=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs'),path=require('node:path'),os=require('node:os');
const {handle}=require('../src/launcher/glass');
const {validate,ranges,defaults,preset,styles}=require('../src/ui/glass-config');
const cfg=require('../src/ui/studio-config');
function setup(t,mc){
 const dir=fs.mkdtempSync(path.join(os.tmpdir(),'hit-glass-'));
 t.after(()=>fs.rmSync(dir,{recursive:true,force:true}));
 const file=path.join(dir,'config/hit-glass/style.properties');
 const env={running:()=>false,instDir:()=>dir,selVersion:()=>({id:'fabric-'+mc,mc})};
 return {file,env,read:()=>handle(env,'read'),write:o=>handle(env,'save',o)};
}
for(const mc of ['1.21.11','26.2','26.3'])test(mc+' • сохранение профиля и защита более свежей копии',t=>{
 const {file,env,read,write}=setup(t,mc);
 const a=read();assert.deepEqual(a.values,defaults);assert.ok(!fs.existsSync(file));
 const updated={...defaults,...preset('Сумерки')};
 const saved=write({...a,values:updated});assert.deepEqual(read().values,updated);
 assert.throws(()=>write(a),/изменились/);
 assert.throws(()=>write({...saved,id:'другой'}),/изменились/);
 env.running=()=>true;assert.throws(()=>write(saved),/закрой/);
 env.running=()=>false;
 const last=fs.readFileSync(file,'utf8');
 write({...saved,values:defaults});assert.equal(fs.readFileSync(file+'.bak','utf8'),last);
 assert.equal(read().values.accent,defaults.accent);
 fs.writeFileSync(file,'invalid=yes');
 assert.throws(()=>read(),/формат/);
 assert.equal(fs.readFileSync(file,'utf8'),'invalid=yes');
});
test('Профили оформления, пределы, целые значения',t=>{
 for(const k in styles)validate({...defaults,...preset(k)});
 for(const [k,[,lo,hi]] of Object.entries(ranges)){
   for(const v of [hi+1,lo-1,lo+.5,null,'1',NaN])assert.throws(()=>validate({...defaults,[k]:v}));
 }
 assert.throws(()=>validate({...defaults,path:'xx'}));assert.throws(()=>setup(t,'1.16.5').read());
});
test('Конфиг «Стекло» сохраняет управление, не включает тряску и вспышки',()=>{
 const scene=cfg.validate(cfg.scene('glass'));
 assert.ok(scene.misc.visualOnly);assert.ok(scene.combat.smooth>.9);
 assert.ok(!scene.visuals.flash&&!scene.visuals.shake);
 assert.deepEqual(scene,JSON.parse(fs.readFileSync(path.resolve(__dirname,'../../docs/Hit-Glass.json'),'utf8')));
});
