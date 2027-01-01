'use strict';
// Stage a NEW unpacked Windows folder. Only reuse the runtime, licenses and production
// dependencies of a trusted installed Hit build, never profiles or the uninstaller.
const fs=require('node:fs'),path=require('node:path'),os=require('node:os');
const {execFileSync}=require('node:child_process');
const assert=require('node:assert/strict');
const asar=require('@electron/asar');
const source=path.resolve(__dirname,'..');
const meta=require('../package.json');
const read=f=>JSON.parse(fs.readFileSync(f,'utf8'));
const dest=path.resolve(process.argv[3]||path.join(source,'dist','win-unpacked'));
async function main(){
  if(!process.argv[2])throw Error('Укажите путь к установленному Hit Launcher с Java 21 и 25.');
  const from=fs.realpathSync(process.argv[2]);
  if(fs.existsSync(dest))throw Error('Папка назначения уже существует. Выберите новый каталог для сборки.');
  if(dest.startsWith(from+path.sep))throw Error('Укажите отдельную папку вне установленной программы.');
  const contents=['MogLauncher.exe','LICENSE.electron.txt','LICENSES.chromium.html',
    'chrome_100_percent.pak','chrome_200_percent.pak','d3dcompiler_47.dll','ffmpeg.dll',
    'icudtl.dat','libEGL.dll','libGLESv2.dll','locales','resources/runtime','resources.pak',
    'snapshot_blob.bin','v8_context_snapshot.bin','vk_swiftshader.dll','vk_swiftshader_icd.json','vulkan-1.dll','Лицензии'];
  for(const name of [...contents,'resources/app.asar','resources/runtime/java-21/bin/javaw.exe','resources/runtime/java-25/bin/javaw.exe']){
    fs.accessSync(path.join(from,name));
  }
  const tmp=fs.mkdtempSync(path.join(os.tmpdir(),'Hit-stage-'));
  const app=path.join(tmp,'app'),old=path.join(tmp,'from');
  const copy=(a,b)=>fs.cpSync(a,b,{recursive:true,filter:f=>{
    if(fs.lstatSync(f).isSymbolicLink())throw Error('Ссылка в дистрибутиве '+f);
    return !/^(?:__pycache__|\.DS_Store)$|\.(?:tmp|pyc)$/.test(path.basename(f));
  }});
  try{
    asar.extractAll(path.join(from,'resources','app.asar'),old);
    const previous=read(path.join(old,'package.json'));
    assert.equal(previous.name,meta.name);
    assert.deepEqual(previous.dependencies,meta.dependencies,'Пакеты отличаются. Нужна сборка с подходящими зависимостями.');
    fs.mkdirSync(app);
    copy(path.join(old,'node_modules'),path.join(app,'node_modules'));
    for(const name of ['main.js','preload.js','src','build/icon.png'])copy(path.join(source,name),path.join(app,name));
    fs.rmSync(path.join(app,'src','assets','mods'),{recursive:true,force:true});
    const slim={name:meta.name,productName:meta.productName,version:meta.version,description:meta.description,main:meta.main,dependencies:meta.dependencies};
    fs.writeFileSync(path.join(app,'package.json'),JSON.stringify(slim,null,2)+'\n');
    fs.mkdirSync(dest,{recursive:true});
    for(const file of contents)copy(path.join(from,file),path.join(dest,file));
    copy(path.resolve(source,'../docs/Hit-Glass.json'),path.join(dest,'Дополнительно/Hit-Glass.json'));
    const out=path.join(dest,'resources','app.asar');
    await asar.createPackage(app,out);
    for(const name of ['main.js','preload.js','package.json','src/launcher/friends.js','src/ui/friend-state.js']){
      assert.ok(asar.extractFile(out,name).equals(fs.readFileSync(path.join(app,name))),name);
    }
    execFileSync(process.execPath,[path.join(__dirname,'win-brand.cjs'),path.join(dest,'MogLauncher.exe')],{stdio:'inherit'});
    console.log('STAGE PASS',dest);
  }finally{fs.rmSync(tmp,{recursive:true,force:true});}
}
main().catch(e=>{console.error(e.message);process.exitCode=1;});
