'use strict';
// Макет окружения рендерера. Не подключается к игровым серверам и не содержит обработчика запуска игры.
const {app,session,ipcMain,BrowserWindow}=require('electron');
const fs=require('node:fs'),path=require('node:path'),os=require('node:os');
const assert=require('node:assert/strict');
const root=fs.mkdtempSync(path.join(os.tmpdir(),'hit-summit-'));
app.setPath('appData',root);app.setPath('userData',root);
const base=path.resolve(process.argv[2]||'.'),out=path.resolve(process.argv[3]||'dist/screens');
const mode=process.argv[4]||'full',screens=mode!=='gate';
fs.mkdirSync(out,{recursive:true});
const src=name=>require(path.join(base,'src',name));
const db={versions:src('launcher/versions.js'),selected:'fabric-26.2',play:{},modCounts:{},account:{name:'Arsik',type:'offline'},
 settings:{ram:4,visuals:true,width:1280,height:720,cosmetic:{cape:'none',hat:'none'},crosshair:{enabled:true,style:3,color:'#B56CFF',size:5,gap:2,thickness:1,opacity:100},afterLaunch:'stay',fpsBoost:'auto'},
 friends:[{name:'April'},{name:'Polar'},{name:'Mint'}],servers:[{name:'FancyTime',ip:'play.example.test'},{name:'Тестовый сервер',ip:'other.example.test'}],nicks:[],binds:[],root,appVersion:'2.88.0',updatesOn:false};
db.capeCollection=src('ui/capes/collection.json');
db.settings.minimap=false;
db.friendSync={me:'Arsik',lan:true,lanReady:true,rows:{april:{mode:'online'},polar:{mode:'online'}}};
const launches=[];
let assigned=false;
const minimap=src('launcher/minimap.js');
const profile=path.join(root,db.selected);
const mapConfig=path.join(profile,'config/xaero/minimap/profiles');
fs.mkdirSync(mapConfig,{recursive:true});
fs.mkdirSync(path.join(profile,'mods'));
fs.writeFileSync(path.join(profile,'mods','xaerominimap-fabric-26.2-26.6.2.jar'),'fixture');
fs.writeFileSync(path.join(mapConfig,'default.cfg'),'hide_minimap_under_f3 = true\nhide_minimap_under_screen = true\n');
fs.writeFileSync(path.join(profile,'options.txt'),[
  'version:4903','key_gui.xaero_zoom_in:key.keyboard.unknown','key_gui.xaero_zoom_out:key.keyboard.unknown',
  'key_gui.xaero_minimap_settings:key.keyboard.y','key_gui.xaero_enlarge_map:key.keyboard.z'
].join('\n'));

ipcMain.handle('map:info',()=>({available:true,...minimap.describe(profile,db.settings,true,true)}));
ipcMain.handle('map:bind',()=>{assigned=true;return minimap.assignZoom(profile);});
ipcMain.handle('state:set',(_,patch)=>{Object.assign(db,patch);return true;});
ipcMain.handle('cosmetic:get',()=>db.settings.cosmetic);
ipcMain.handle('cosmetic:set',(_,c)=>{db.settings.cosmetic=c;return true;});
ipcMain.handle('game:launch',(_,opts)=>launches.push(opts));
const env={ipcMain,db,running:()=>false,save(){},selVersion:()=>db.versions.find(x=>x.id===db.selected),instDir:v=>path.join(root,v.id)};
require(path.join(base,'src/launcher/live.js')).register(env);
for(const m of ['glass','north','studio'])src('launcher/'+m+'.js').register(env);
for (const [k,v] of Object.entries({'music:chart':[],'state:get':db,'lic:status':{ok:screens},'server:ping':{online:true,ping:26,sample:[],motd:'Тест',players:256,max:500},'catalog:list':[],'skin:get':null,'crosshair:get':db.settings.crosshair,'mods:list':[],'hit:provider':{},'update:check':null,'music:state':{},'hit:packs':[],'bundle:info':{}}))ipcMain.handle(k,()=>v);
app.whenReady().then(async()=>{
 session.defaultSession.webRequest.onBeforeRequest({urls:['https://*/*','http://*/*']},(_,cb)=>cb({cancel:true}));
 const win=new BrowserWindow({width:1440,height:850,useContentSize:true,show:false,webPreferences:{preload:path.join(base,'preload.js'),offscreen:true,backgroundThrottling:false}});
 const web=win.webContents,js=str=>web.executeJavaScript(str),wait=t=>new Promise(r=>setTimeout(r,t)),err=[];
 web.on('console-message',(_e,l,msg)=>{if(/Error|Exception|TypeError|Unable to load|skin |warning/i.test(msg)&&!/WebGL|net::ERR|audio|browserslist|Canvas2D|media|GPU stall/i.test(msg)){console.log(msg.slice(0,320));if(/ReferenceError|SyntaxError|TypeError|Cannot read|Unable to load preload/.test(msg))err.push(msg);}});
 const click=async selector=>{await js('document.querySelector('+JSON.stringify(selector)+').click();void 0');await wait(228);};
 const snap=async(name,t=510)=>{await wait(t);fs.writeFileSync(path.join(out,name+'.png'),(await web.capturePage()).toPNG());console.log('OK',name)};
 await win.loadFile(path.join(base,'src/ui/index.html'));await wait(1150);
 if(!screens){await snap('Key');assert.ok(await js("!!document.querySelector('#licGate')"));}
 else {
  await snap('Home',850);
  assert.ok(await js("document.querySelector('#friendsWire').getBoundingClientRect().height<=45&&document.querySelector('#friendsWire svg').getBoundingClientRect().width<24"));
  const phase=async (phase,serial=1)=>{web.send('game:phase',{phase,serial});await wait(190);};
  const checkGate=async()=>{
    assert.ok(await js(`['settings','music','assistant','voice'].every(p=>go(p)===false)&&!!document.querySelector('#page-home.active')`));
    assert.deepEqual(await js(`[...document.querySelectorAll('#focusServer,.focus-drop,[data-page=voice],[data-page=music],[data-page=settings],[data-page=assistant],[data-goto=assistant],.hs-help,#player')].filter(el=>el.getClientRects().length).map(e=>e.id||e.className)`),[]);
  };
  await checkGate();
  const shift=async()=>{await js("['keydown','keyup'].forEach(type=>document.body.dispatchEvent(new KeyboardEvent(type,{bubbles:true,code:'ShiftRight',key:'Shift'})))");await wait(320);};
  const layout=async()=>{
    const failed=await js(`(()=>{
      const keys=['.nav.active','.nav[data-page=friends]','#vselBtn','.launch-split [data-launch]','#srvBtn','.homepill','#moods button','#snowSwitch','#workshop','#friendsWire','#myIdBtn','#quick-add-server','.acc-btn','#giftButton'];
      return keys.filter(k=>{
        const el=document.querySelector(k),b=el.getBoundingClientRect();
        return b.left<0||b.top<0||b.right>innerWidth||b.bottom>innerHeight||b.width<5||b.height<5||!el.contains(document.elementFromPoint(b.x+b.width/2,b.y+b.height/2));
      });
    })()`);
    assert.deepEqual(failed,[]);
    console.log('LAYOUT PASS',await js('innerWidth'));
  };
  assert.ok(await js("document.body.dataset.mood==='prism' && skinViewer && !skinViewer.renderPaused"));
  await layout();
  await shift();await snap('Studio');
  assert.ok(await js("skinViewer.renderPaused && document.body.classList.contains('still-scene')"));
  assert.equal(await js("hitStudio.el.hidden"),false);
  assert.ok(await js("!document.querySelector('.hs-help').getClientRects().length"));
  await shift();
  assert.ok(await js("!!document.querySelector('#page-home.active')"));
  await click('#workshop');
  await click('.hg-sample button');await snap('Loading',970);await js('HitGlass.stop();hitStudio.close()');
  if(mode==='horizon'){
   await wait(550);
   await click('#moods [data-mood=lake]');
   await snap('Lake',1100);
   assert.equal(await js("getComputedStyle(document.querySelector('.world.lake')).opacity"),'1');
   win.setContentSize(1024,640);await snap('Minimum',980);await layout();
   win.setContentSize(1280,780);await js("go('cosmetics')");
   await wait(900);
  assert.equal(await js("skinViewer.renderPaused && !cosViewer.renderPaused && document.querySelectorAll('#capeGrid canvas.hd').length===3"),true);
  for(const cape of db.capeCollection){
    await js("document.querySelector('[data-cape="+cape.id+"]').click()");
    await wait(100);
    assert.equal(db.settings.cosmetic.cape,cape.id);
    assert.equal(await js("document.querySelector('#capeTitle').textContent"),cape.title);
    assert.equal(await js("document.querySelector('[data-capeimg="+cape.id+"]').width"),80);
  }
  assert.ok(await js("hitToasts.live.size===1 && hitToasts.live.has('wardrobe')"));
  await snap('Capes');
  win.setContentSize(1024,640);
  await js("go('launch')");
  await wait(180);
  await js("document.querySelector('#minimapOn').click()");
  await wait(150);
  assert.equal(db.settings.minimap,true);
  await js("document.querySelector('#mapInfo').scrollIntoView({block:'center',behavior:'instant'})");
  await js("hitToasts.close('wardrobe'); hitToasts.close('map-toggle')");
  await snap('Map');
  assert.ok(await js(`(()=>{
    const info=$('#mapInfo'), button=$('#mapBind');
    return info.textContent.includes('F3') && !button.hidden && !button.disabled &&
      info.getBoundingClientRect().right <= $('#minimapOn').nextElementSibling.getBoundingClientRect().left &&
      button.getBoundingClientRect().right<=innerWidth;
  })()`));
  await js("document.querySelector('#mapBind').click()");
  await wait(100);
  assert.ok(assigned && await js("document.querySelector('#mapBind').hidden && $('#mapInfo').textContent.includes('ближе =')"));
  await js("go('home');document.querySelector('[data-qs]').click()");
  await wait(860);
  assert.deepEqual(launches[0],{server:'play.example.test',watch:'play.example.test'});
  web.send('game:closed',0);
  await wait(100);
  await js("document.querySelector('#srvBtn').click(); document.querySelector('#cleanMenu').click()");
  await wait(860);
  assert.deepEqual(launches[1],{clean:true});

   assert.equal(db.selected,'fabric-26.2');
   console.log('HORIZON PASS');
  }
  if(mode==='full'){
   await wait(340);
   assert.ok(await js('!skinViewer.renderPaused'));
   await click('#vselBtn');await snap('Picker');
   assert.ok(await js("!!document.querySelector('.winter-actions .profile-version.open')"));
   await click('#vselBtn');await click('#quick-add-server');
   assert.ok(await js("!!document.querySelector('#page-play.active') && document.activeElement.id==='serverIp'"));
   await js("go('home')");
   await click('#snowSwitch');assert.equal(await js("document.querySelector('#flurry').hidden"),true);await click('#snowSwitch');
   for(const scene of ['dusk','lobby','prism']){
     await click('[data-mood="'+scene+'"].mood-pill');
     assert.equal(await js('document.body.dataset.mood'),scene);
   }
   await js("document.querySelector('#nickInput').dispatchEvent(new KeyboardEvent('keydown',{bubbles:true,code:'ShiftRight',key:'Shift'}))");
   assert.equal(await js("hitStudio.el.hidden"),true);

   web.send('friends:change',{me:'Arsik',lan:true,lanReady:true,rows:{april:{mode:'playing',ip:'play.example.test'},polar:{mode:'online'}}});
   await wait(300);await snap('GameFriend');await click('#friendsWire');await snap('Friends');
   assert.equal(await js("document.querySelector('#friendsOnline').textContent"),'2');
   await click('[data-ftab=on]');
   assert.equal(await js("document.querySelectorAll('#friendRows .peer').length"),2);
   await click('#wireDetails summary');await js("document.querySelector('#wireConnect').scrollIntoView({block:'center',behavior:'instant'})");await snap('Group');
   await js("go('home')");
   web.send('friends:change',{me:'Arsik',lan:true,lanReady:true,rows:{april:{mode:'online'},polar:{mode:'online'}}});
   await phase('preparing');await checkGate();
   await phase('playing');
   web.send('bridge:sync',{inGame:true,me:'Arsik',online:['April'],server:'play.example.test'});await wait(920);
   assert.ok(await js("document.querySelector('#friendList .peer').textContent.includes('April')"));
   web.send('bridge:sync',{inGame:true,me:'Arsik',online:['Mint'],server:'play.example.test'});await wait(330);
   assert.equal(await js("document.querySelectorAll('#friendList .peer[data-mode=playing]').length"),1);
   assert.ok(await js("document.querySelector('#friendList .peer').textContent.includes('Mint')"));
   web.send('nav','voice');await wait(340);
   assert.ok(await js("!!document.querySelector('#page-voice.active')"));
   // Silent browser MediaStream. No real device, permission dialog or voice transmission.
   await js(`(()=>{
     const ctx=window.testContext=new AudioContext(),d=ctx.createMediaStreamDestination();
     window.testMic=d.stream.getTracks()[0];window.micCalls=0;
     Object.defineProperty(navigator,'mediaDevices',{configurable:true,value:{
       enumerateDevices:async()=>[],getUserMedia:async()=>{micCalls++;return d.stream}
     }});
   })()`);
   web.send('bridge:sync',{inGame:true,me:'Arsik',voiceOn:true,online:[],radius:16,pos:[0,0,0,0]});await wait(300);
   assert.equal(await js("micCalls"),1);
   assert.equal(await js("testMic.readyState"),"live");
   await phase('idle');await checkGate();
   assert.equal(await js("testMic.readyState"),"ended");
   web.send('bridge:sync',{inGame:true,me:'Arsik',voiceOn:true,online:[]});await wait(130);
   assert.equal(await js("micCalls"),1);
   await js("testContext.close();void 0");
   await phase('playing',2);
   web.send('nav','music');await wait(300);
   assert.ok(await js("!!document.querySelector('#page-music.active')"));
   await js("go('home')");
   await click('[data-mood="night"].mood-pill');await snap('Night');await click('[data-mood="ice"].mood-pill');
   await click('#openWinter');await snap('Season');await js('hitStudio.close()');
   web.send('nav','assistant');await snap('Helper');
   await js("if(window.HitAssistant)HitAssistant.ask('Как изменить анимацию удара меча и цвет клинка?');void 0");await snap('Reply',1300);
   await js("HitAssistant.ask('Сделай стекло мятным, плотность 80%, размер меню 110%');void 0");await snap('Confirm',1250);
   const applySelector=await js("Array.from(document.querySelectorAll('#page-assistant button')).some(b=>b.textContent.includes('Применить в игре'))");
   assert.equal(applySelector,true);
   await js("Array.from(document.querySelectorAll('#page-assistant button')).find(b=>b.textContent.includes('Применить в игре')).click();void 0");
   await snap('Applied',910);
   assert.equal(await js("api.live('read').then(d=>d.values.opacity)"),80);
   await phase('idle',2);await checkGate();await js("go('launch')");await snap('Settings');
   await js("go('versions')");await snap('Versions');
   await js("go('home')");await click('[data-mood="prism"].mood-pill');win.setContentSize(1180,720);await snap('Small',1080);await layout();
   await click('#openStudio');await snap('SmallStudio');
   assert.ok(await js('hitStudio.box.clientWidth>=hitStudio.box.scrollWidth'));
   await js("hitStudio.close();go('friends')");await snap('SmallFriends');
   await js("go('home')");win.setContentSize(1920,1080);await snap('Large',1350);await layout();
   await js("state.friends=[];state.servers=[];renderFriends();renderServers();");await snap('Empty');
   assert.ok(await js("!!document.querySelector('.friends-vacant') && !!document.querySelector('.quick-add') && document.querySelector('#quick-add-server').hidden"));
   await js("go('account')");await snap('Profile');
   assert.ok(await js('!!window.accViewer && !accViewer.renderPaused && skinViewer.renderPaused'));
   await js("go('skin')");await wait(570);
   assert.ok(await js('!!window.skinUploadViewer && !skinUploadViewer.renderPaused && accViewer.renderPaused'));
   await js("go('home')");await shift();await shift();
   assert.ok(await js("hitStudio.el.hidden && !skinViewer.renderPaused && skinUploadViewer.renderPaused"));
  }
 }
 assert.deepEqual(err,[]);console.log('SUMMIT PASS');app.exit(0);
}).catch(e=>{console.error(e);app.exit(1)});
