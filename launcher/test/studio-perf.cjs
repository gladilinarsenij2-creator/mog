'use strict';
// Запуск из корня лаунчера в Electron, например electron test/studio-perf.cjs . dist/studio --ozone-platform=headless --disable-gpu
// Использует макет игрового профиля, без подключения к серверам и запуска игры.
const {app,session,ipcMain,BrowserWindow}=require('electron');
const fs=require('node:fs'),path=require('node:path'),os=require('node:os');
const assert=require('node:assert/strict');
const root=fs.mkdtempSync(path.join(os.tmpdir(),'hit-summit-'));
app.setPath('appData',root);app.setPath('userData',root);
const base=path.resolve(process.argv[2]||'.'),out=path.resolve(process.argv[3]||'dist/screens');
fs.mkdirSync(out,{recursive:true});
const src=name=>require(path.join(__dirname,'../src',name));
const db={versions:src('launcher/versions.js'),selected:'fabric-26.2',play:{},modCounts:{},account:{name:'Arsik323442',type:'offline'},
 settings:{ram:4,visuals:true,width:1280,height:720,cosmetic:{cape:'none',hat:'none'},crosshair:{enabled:true,style:3,color:'#B56CFF',size:5,gap:2,thickness:1,opacity:100},afterLaunch:'stay',fpsBoost:'auto'},
 friends:[{name:'Mishanya'},{name:'Pelmen8889'},{name:'Lum'}],servers:[{name:'FancyTime',ip:'play.example.test'},{name:'Тестовый сервер',ip:'other.example.test'}],nicks:[],binds:[],root,appVersion:'2.86.0',updatesOn:false};
const env={ipcMain,db,running:()=>false,save(){},selVersion:()=>db.versions.find(x=>x.id===db.selected),instDir:v=>path.join(root,v.id)};
src('launcher/live.js').register(env);
for(const m of ['glass','north','studio'])src('launcher/'+m+'.js').register(env);
for (const [k,v] of Object.entries({'state:get':db,'lic:status':{ok:true},'server:ping':{online:true,ping:26,sample:['Mishanya'],motd:'Тест',players:256,max:500},'catalog:list':[],'skin:get':null,'state:set':true,'cosmetic:get':db.settings.cosmetic,'crosshair:get':db.settings.crosshair,'mods:list':[],'hit:provider':{},'update:check':null,'music:state':{},'hit:packs':[],'bundle:info':{}}))ipcMain.handle(k,()=>v);
app.whenReady().then(async()=>{
 session.defaultSession.webRequest.onBeforeRequest({urls:['https://*/*','http://*/*']},(_,cb)=>cb({cancel:true}));
 const win=new BrowserWindow({width:1440,height:850,useContentSize:true,show:false,webPreferences:{preload:path.join(base,'preload.js'),offscreen:true,backgroundThrottling:false}});
 const web=win.webContents,js=str=>web.executeJavaScript(str),wait=t=>new Promise(r=>setTimeout(r,t)),err=[];
 web.on('console-message',(_e,l,msg)=>{if(/Error|Exception|TypeError|Unable to load|skin |warning/i.test(msg)&&!/WebGL|net::ERR|audio|browserslist|Canvas2D|media|GPU stall/i.test(msg)){console.log(msg.slice(0,320));if(/ReferenceError|SyntaxError|TypeError|Cannot read|Unable to load preload/.test(msg))err.push(msg);}});

 const snap=async(name,t=510)=>{await wait(t);fs.writeFileSync(path.join(out,name+'.png'),(await web.capturePage()).toPNG());console.log('OK',name)};
 await win.loadFile(path.join(base,'src/ui/index.html'));await wait(1150);
 // Синтетическая нагрузка, по три события ползунка на кадр и одна смена вкладки на четыре кадра.
 // Рендерер сообщит паузы rAF, второй счётчик собирает кадры, переданные Electron.
 web.setFrameRate(60);
 let paints=0;
 web.on('paint',()=>{paints++;});
 const shift=()=>js("['keydown','keyup'].forEach(type=>document.body.dispatchEvent(new KeyboardEvent(type,{bubbles:true,code:'ShiftRight',key:'Shift'})))");
 await shift();await snap('Panel');
 const result={};
 const stats=async name=>{
   paints=0;
   const data=await js('(async name=>{'+
    'const times=[],costs=[],f=document.querySelector("[data-option="+name+"]");'+
    'const now=()=>performance.now();let then=now(),start=then,stop=then+2400;'+
    'while(then<stop){await new Promise(r=>requestAnimationFrame(r));const t=now();times.push(t-then);then=t;'+
    'if(f){for(let j=0;j<3;j++){f.value=Number(f.min)+(Math.cos(times.length*.12+j*.02)+1)*(Number(f.max)-Number(f.min))/2;f.dispatchEvent(new Event("input",{bubbles:true}));}}'+
    'if(name==="tabs"&&times.length%4===0)hitStudio.nav.children[Math.floor(times.length/4)%3].click();'+
    'costs.push(now()-t);}'+
    'const p=(data,pct)=>data.slice().sort((a,b)=>a-b)[Math.floor(data.length*pct)];'+
    'return {ms:Math.round(then-start),raf:Math.round(1000*times.length/(then-start)),p95:Math.round(p(times,.95)),handler95:+p(costs,.95).toFixed(2),pauses:times.filter(t=>t>=50).length};'+
    '})('+JSON.stringify(name)+')');
   data.paintedFps=Math.round(1000*paints/data.ms);
   result[name]=data;
   console.log(name,JSON.stringify(data));
 };
 await stats('idle');
 await stats('blur');
 await stats('opacity');
 await stats('tabs');
 await js("hitStudio.tab='Оформление';hitStudio.render()");
 await wait(340);
 const stats2=await js('(()=>{const entries=[];for(let i=0;i<32;i++){const t=performance.now();hitStudio.close();hitStudio.open();entries.push(performance.now()-t)}return {meanMs:+(entries.reduce((a,b)=>a+b)/entries.length).toFixed(2),maxMs:+Math.max(...entries).toFixed(2),nodes:hitStudio.el.querySelectorAll("*").length}})()');
 console.log('reopen',JSON.stringify(stats2));result.reopen=stats2;
 assert.ok(await js("!hitStudio.el.hidden && hitStudio.box.scrollWidth<=hitStudio.box.clientWidth+1"));
 await shift();assert.ok(await js('hitStudio.el.hidden'));
 assert.deepEqual(err,[]);
 fs.writeFileSync(path.join(out,'results.json'),JSON.stringify(result,null,2));
 console.log('STUDIO PERF PASS');app.exit(0);
}).catch(e=>{console.error(e);app.exit(1);});
