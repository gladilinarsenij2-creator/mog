'use strict';
// Node + real release jar, isolated profile per game version. No outside services.
const assert=require('node:assert/strict');
const fs=require('node:fs'),path=require('node:path'),os=require('node:os');
const {spawn,execFileSync}=require('node:child_process');
const delay=require('node:timers/promises').setTimeout;
const src=path.resolve(__dirname,'../../launcher/src');
const {register}=require(path.join(src,'launcher/live'));
const exe=(name,home='JAVA_HOME')=>path.join(process.env[home],'bin',name+(process.platform==='win32'?'.exe':''));
async function test(mc){
  const home=fs.mkdtempSync(path.join(os.tmpdir(),'hit-live-'));
  const v={id:'fabric-'+mc,mc,visuals:true};
  const live=register({ipcMain:{handle(){}},selVersion:()=>v,instDir:()=>home,db:{settings:{visuals:true}},running:()=>true});
  let child;
  try{
    const jar=path.join(src,'assets/studio/moglauncher-client-'+mc+'.jar');
    const tick=execFileSync(exe('javap'),['-p','-classpath',jar,'-c','dev.mog.client.mixin.StudioTick'],{encoding:'utf8'});
    assert.match(tick,/GlassLive\.tick/);
    const tests=fs.readdirSync(path.join(__dirname,'test')).filter(n=>n.endsWith('.java')).map(n=>path.join(__dirname,'test',n));
    execFileSync(exe('javac'),['--release','21','-proc:none','-encoding','UTF-8','-d',home,'-cp',jar,...tests,
      ...['GameDoubles','BladeScreen'].map(n=>path.join(__dirname,'../north/test',n+'.java'))],{stdio:'inherit'});
    assert.ok(live.start(home,v));
    child=spawn(exe('java',mc==='1.21.11'&&process.env.JAVA21_HOME?'JAVA21_HOME':'JAVA_HOME'),['-Duser.home='+home,'-Djava.awt.headless=true','-Xverify:all','-cp',home+path.delimiter+jar,'dev.mog.client.core.LiveTest',mc],{cwd:home,stdio:'inherit'});
    const result=new Promise((resolve,reject)=>{child.once('exit',resolve);child.once('error',reject);});
    let curr;
    for(let i=0;i<120;i++){
      curr=await live.handle('read');
      if(curr.ready||child.exitCode!==null)break;
      await delay(80);
    }
    assert.ok(curr.ready);
    assert.equal(curr.values.shine,55);
    const changed=await live.handle('apply',{id:curr.id,before:curr.values,changes:{shine:67}});
    assert.equal(changed.values.shine,67);
    fs.writeFileSync(path.join(home,'launcher-confirmed'),changed.message);
    assert.equal(await result,0);
    assert.match(fs.readFileSync(path.join(home,'config/hit-glass/style.properties'),'utf8'),/^opacity=80$/m);
  }finally{
    if(child&&child.exitCode===null)child.kill();
    live.stop();
    fs.rmSync(home,{recursive:true,force:true,maxRetries:3});
  }
}
(async()=>{for(const mc of process.argv.length>2?process.argv.slice(2):['26.2','26.3','1.21.11'])await test(mc);})().catch(err=>{console.error(err);process.exitCode=1;});
