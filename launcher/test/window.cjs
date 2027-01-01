'use strict';
const {app,session}=require('electron');
const fs=require('node:fs'),path=require('node:path'),os=require('node:os');
const assert=require('node:assert/strict');
const root=fs.mkdtempSync(path.join(os.tmpdir(),'hit-app-smoke-'));
app.setPath('appData',root);app.setPath('userData',root);
const dir=path.resolve(process.argv[2]||'.');
app.whenReady().then(()=>{
  session.defaultSession.webRequest.onBeforeRequest({urls:['https://*/*','http://*/*']},(_,cb)=>cb({cancel:true}));
});
const errors=[];
app.on('browser-window-created',(_,win)=>{
  win.show=()=>{};
  const web=win.webContents;
  web.on('console-message',(_event,level,message)=>{
    if(level>1&&/ReferenceError|SyntaxError|TypeError|Unable to load preload/.test(message))errors.push(message);
  });
  web.once('did-finish-load',()=>setTimeout(async()=>{
    try{
      const data=await web.executeJavaScript('({glass:typeof HitGlass,config:typeof api.glass,studio:typeof hitStudio,toast:typeof hitToasts,overlay:!!document.querySelector("#hit-studio"),license:!!document.querySelector("#licGate"),profile:!!state?.selected})');
      console.log(data,errors);
      assert.deepEqual(errors,[]);
      assert.equal(data.studio,'object');assert.equal(data.glass,'object');assert.equal(data.config,'function');assert.equal(data.toast,'object');
      assert.ok(data.profile&&data.license&&data.overlay);
      const info=await web.executeJavaScript("api.friendsManage('status')");
      assert.equal(info.phase,"idle");assert.equal(info.repo,"");
      assert.equal(await web.executeJavaScript("api.friendsManage('lan',{on:false}).then(r=>r.lan)"),false);
      console.log('WINDOW PASS');app.exit(0);
    }catch(e){console.error(e);app.exit(1);}
  },620));
});
setTimeout(()=>{console.error('Window timed out');app.exit(2);},27000);
// В тесте не запускаем монитор музыки Windows, поиск обновлений и пинг внешних серверов.
require(path.join(dir,'src/launcher/media.js')).start=()=>{};
require(path.join(dir,'src/launcher/updater.js')).check=async()=>null;
const util=require.resolve(path.join(dir,'node_modules/minecraft-server-util'));
require(util);
require.cache[util].exports={status:async()=>{throw new Error('test offline');}};
try{require(path.join(dir,'main.js'));}catch(e){console.error(e);app.exit(1);}
