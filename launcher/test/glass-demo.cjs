'use strict';
// Запись именно режима предпросмотра в Hit Studio. Равномерный шаг часов, без запуска игры.
const {app,BrowserWindow,ipcMain}=require('electron');
const path=require('node:path'),fs=require('node:fs'),os=require('node:os');
const {spawn}=require('node:child_process'),{once}=require('node:events');
const target=path.resolve(process.argv[2]||'Hit-Glass.mp4');
const user=fs.mkdtempSync(path.join(os.tmpdir(),'hit-preview-'));
app.setPath('userData',user);
ipcMain.on('hit:defaults',e=>{e.returnValue=require('../src/ui/toast.json');});
require('../src/launcher/glass').register({ipcMain,running:()=>false,instDir:()=>user,selVersion:()=>({id:'fabric-26.2',mc:'26.2'})});
app.whenReady().then(async()=>{
 const win=new BrowserWindow({width:1280,height:768,show:false,useContentSize:true,webPreferences:{offscreen:true,preload:path.resolve(__dirname,'../preload.js'),backgroundThrottling:false}});
 const web=win.webContents;
 const js=code=>web.executeJavaScript(code+";void 0");
 await win.loadFile(path.resolve(__dirname,'ui.html'));
 await js('hitStudio.open()');
 await new Promise(resolve=>setTimeout(resolve,480));
 const encoder=spawn('ffmpeg',['-hide_banner','-loglevel','error','-y','-f','rawvideo','-s','1280x768','-pix_fmt','bgra','-r','30','-i','-','-an','-vcodec','libx264','-threads','3','-preset','veryfast','-crf','15','-pix_fmt','yuv420p','-movflags','+faststart',target],{stdio:['pipe','ignore','inherit']});
 const exit=once(encoder,'close');
 await js(`window.frameAt=(time)=>{
    for (const a of document.getAnimations()) {
      if(a.effect.target.classList.contains('hg-fill'))continue;
      a.pause();
      a.currentTime=a.effect.target.closest('.hg-launch')?Math.max(0,time-1800):time;
    }
  }`);
 for(let i=0;i<195;i++){
   if(i===54)await js(`(()=>{
     const raf=window.requestAnimationFrame;
     window.requestAnimationFrame=f=>{window.hitNext=f;return 0;};
     window.hitTime=0;
     performance.now=()=>window.hitTime;
     HitGlass.start('',true);
     window.hitRaf=raf;
     document.querySelector('.hg-fill').style.setProperty('transition','none','important');
   })()`);
   if(i>=54&&i<162)await js(`window.hitTime=${(i-54)*1000/30};window.hitNext()`);
   if(i===162)await js(`window.hitTime=3598;window.hitNext();window.requestAnimationFrame=window.hitRaf;delete performance.now;`);
   if(i===174)await js('HitGlass.stop()');
   await js('frameAt('+i*1000/30+')');
   if(i>=55&&i<174)await js(`(()=>{
     const bar=document.querySelector('.hg-fill').getBoundingClientRect();
     const track=document.querySelector('.hg-track').getBoundingClientRect();
     const value=parseInt(document.querySelector('.hg-progress').textContent,10);
     if(Math.abs(bar.left-track.left)>.2||Math.abs(100*bar.width/track.width-value)>.1)
       throw Error('Неточное положение полосы '+value);
   })()`);
   const image=await web.capturePage();
   const bytes=image.toBitmap();
   if(bytes.length!==1280*768*4)throw Error('Размер кадра');
   if(!encoder.stdin.write(bytes))await once(encoder.stdin,'drain');
 }
 encoder.stdin.end();
 if((await exit)[0])throw Error('Запись завершилась с ошибкой');
 console.log('PREVIEW PASS');app.exit(0);
}).catch(e=>{console.error(e);app.exit(1);});
