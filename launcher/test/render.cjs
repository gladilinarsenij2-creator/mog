const {app, BrowserWindow,ipcMain}=require('electron');
const path=require('node:path'),fs=require('node:fs'),os=require('node:os');
const assert=require('node:assert/strict');
const out=path.resolve(process.argv[2]||'dist/preview');
fs.mkdirSync(out,{recursive:true});
app.setPath('userData',fs.mkdtempSync(path.join(os.tmpdir(),'hit-ui-')));
ipcMain.on('hit:defaults',e=>{e.returnValue=require('../src/ui/toast.json');});
require('../src/launcher/glass').register({ipcMain,running:()=>false,instDir:()=>app.getPath('userData'),selVersion:()=>({id:'fabric-26.2',mc:'26.2'})});
app.whenReady().then(async()=>{
  const window=new BrowserWindow({width:1400,height:875,show:false,useContentSize:true,
    webPreferences:{offscreen:true,preload:path.resolve(__dirname,'../preload.js'),backgroundThrottling:false}});
  const web=window.webContents;
  const js=code=>web.executeJavaScript(code);
  const wait=ms=>new Promise(r=>setTimeout(r,ms));
  const shot=async label=>{await wait(460);fs.writeFileSync(path.join(out,label+'.png'),(await web.capturePage()).toPNG());};
  await window.loadFile(path.resolve(__dirname,'ui.html'));
  await js("document.body.dispatchEvent(new KeyboardEvent('keydown',{code:'ShiftRight',bubbles:true}))");
  assert.equal(await js("hitStudio.el.hidden"),false);
  await js("hitStudio.nav.children[2].click()");
  for(const name of ['minimal','neon','retro','glass']){
    await js("document.querySelectorAll('.hs-strip button')[['minimal','neon','glass','retro'].indexOf('"+name+"')].click()");
    assert.equal(await js("hitToasts.c.preset"),name);
  }
  await js("hitToasts.show('Загрузка Fabric','progress','demo',.68);hitToasts.show('Нужна новая версия','warning','warn')");
  await shot('Hit-Studio');
  assert.equal(await js("document.querySelector('#hit-stack [data-type=progress] small').textContent"),'68%');
  assert.equal(await js("getComputedStyle(document.querySelector('#hit-stack article')).backdropFilter"),'blur(18px)');
  await js("hitToasts.show('Идёт загрузка','loading','load');hitToasts.show('Не найден файл','error','err');hitToasts.show('Профиль','info','inf');hitToasts.close('warn')");
  await wait(520);
  console.log(await js("JSON.stringify({live:[...hitToasts.live.keys()],wait:hitToasts.wait.map(x=>x.id),anim:document.getAnimations().map(a=>a.currentTime)})"));
  assert.equal(await js("hitToasts.live.has('err') && hitToasts.live.size===3"),true);
  await js("hitToasts.wait.length=0;for(const k of [...hitToasts.live.keys()])hitToasts.close(k);hitStudio.nav.children[1].click()");
  for (const id of ['beauty','low','balanced']){
    await js("document.querySelector('[data-scene="+id+"]').click()");
    assert.equal(await js("hitStudio.cfg.visuals.scene"),id);
    assert.ok(await js("hitStudio.cfg.misc.visualOnly && HitConfig.validate(hitStudio.cfg).misc.visualOnly"));
  }
  await shot('Hit-CFG');
  await js("hitStudio.close();hitToasts.configure({...hitToasts.c,duration:800,delay:0});hitToasts.show('Готово','success')");
  // Wait for the exit animation on slower software renderers.
  for(let i=0;i<32&&await js("document.querySelector('#hit-stack article')!==null");i++)await wait(80);
  assert.equal(await js("document.querySelectorAll('#hit-stack article').length"),0);
  console.log('UI PASS');app.exit(0);
}).catch(e=>{console.error(e);app.exit(1);});
