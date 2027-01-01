'use strict';
// Local only. Publish the release assets first, then update updates/latest.json.
const {createHash}=require('node:crypto');
const fs=require('node:fs'),path=require('node:path');
const assert=require('node:assert/strict');
const {version}=require('../package.json');
const {parse}=require('../src/launcher/updater');
const repo='gladilinarsenij2-creator/mog';
async function build(input,output){
  assert.match(version,/^\d+\.\d+\.\d+$/);
  const name='Hit-Launcher-Setup-'+version+'.exe';
  fs.mkdirSync(output,{recursive:true});
  const exe=path.join(output,name);
  const src=fs.openSync(input,'r'),magic=Buffer.alloc(2);
  try{fs.readSync(src,magic,0,2,0);}finally{fs.closeSync(src);}
  assert.equal(magic.toString('ascii'),'MZ','Нужен готовый установщик NSIS для Windows');
  if(path.resolve(exe)!==path.resolve(input)){
    if(fs.existsSync(exe))throw Error('Для новой сборки укажи пустой каталог');
    fs.copyFileSync(input,exe,fs.constants.COPYFILE_EXCL);
  }
  const h=createHash('sha256');
  for await(const buf of fs.createReadStream(exe))h.update(buf);
  const m={version,url:'https://github.com/'+repo+'/releases/download/v'+version+'/'+name,
    size:fs.statSync(exe).size,sha256:h.digest('hex'),notes:[
      'Музыка, голос, оформление и помощник доступны в Minecraft через правый Shift → В игре.',
      'Статусы друзей в лаунчере и моде обновляются без перезапуска.',
      'Добавлен обмен в локальной сети и через закрытую группу GitHub.',
      'Сохранены мини-карта и гардероб «Горизонта».'
    ]};
  assert.ok(parse(m,'2.87.2'));
  assert.equal(parse(m,version),null);
  const fallback=parse({tag_name:'v'+version,assets:[{name,browser_download_url:m.url,size:m.size,digest:'sha256:'+m.sha256}]},'2.87.1');
  assert.equal(fallback.sha256,m.sha256);
  const github=path.join(output,'GitHub');
  fs.mkdirSync(github,{recursive:true});
  fs.writeFileSync(path.join(github,'latest.json'),JSON.stringify(m,null,2)+'\n');
  fs.writeFileSync(path.join(github,'RELEASE.md'),'# Hit Launcher '+version+' для Windows x64\n\n'+m.notes.map(t=>'- '+t).join('\n')+
    '\n\nЗакройте Minecraft и лаунчер перед установкой. Для активации нужен действующий ключ Hit. Для первой загрузки Minecraft требуется интернет. Синхронизация через GitHub включается отдельно.\n\nSHA-256 установщика\n\n`'+m.sha256+'`\n');
  console.log(name,m.size,m.sha256);
}
if(require.main===module)build(process.argv[2]||path.resolve(__dirname,'../dist/MogLauncher-Setup.exe'),process.argv[3]||path.resolve(__dirname,'../dist/release-'+version))
  .catch(e=>{console.error(e.message);process.exitCode=1;});
module.exports=build;
