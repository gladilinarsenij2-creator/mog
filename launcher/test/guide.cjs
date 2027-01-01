'use strict';
const {app,BrowserWindow}=require('electron');
const assert=require('node:assert/strict');
const path=require('node:path');
const fs=require('node:fs');
app.setPath('userData',fs.mkdtempSync(path.join(app.getPath('temp'),'hit-guide-')));
app.whenReady().then(async()=>{
  const w=new BrowserWindow({width:1366,height:900,show:false,webPreferences:{sandbox:true,contextIsolation:true,nodeIntegration:false}});
  const dir=path.resolve(process.argv[2]);
  await w.loadFile(path.join(dir,'Guide.html'));
  const check=script=>w.webContents.executeJavaScript(script);
  assert.equal(await check("document.querySelectorAll('tbody tr').length"),77);
  assert.ok(await check("Array.from(document.images).every(i=>i.naturalWidth>0)"));
  for (const [i,name] of ['Balanced','Beauty','Low-end'].entries()){
    const data=await check("document.querySelectorAll('[data-scene]')["+i+"].click();document.querySelector('article:not([hidden]) a').href");
    assert.equal(data.split(',')[1],fs.readFileSync(path.join(dir,'CFG',name+'.json')).toString('base64'));
  }
  assert.equal(await check("$('search').value='JumpCircles';filter();$('result').textContent"),'4 / 77');
  assert.equal(await check("$('ref').value='Wexside';filter();$('result').textContent"),'1 / 77');
  assert.equal(await check("$('reset').click();$('result').textContent"),'77 / 77');
  for(let i=0;i<3;i++){
    assert.equal(await check("$('world').selectedIndex="+i+";$('world').onchange();document.querySelector('article:not([hidden]) img:not([hidden])').naturalWidth"),i===0?1440:1100);
  }
  await check("$('world').selectedIndex=0;$('world').onchange();document.querySelectorAll('[data-scene]')[1].click()");
  for(const width of [390,1366]){
    w.setContentSize(width,900);
    await new Promise(resolve=>setTimeout(resolve,300));
    assert.ok(await check('document.documentElement.scrollWidth <= innerWidth'));
  }
  await check("document.querySelectorAll('[data-scene]')[1].click()");
  await new Promise(resolve=>setTimeout(resolve,120));
  fs.writeFileSync(path.join(dir,'Preview.png'),(await w.webContents.capturePage()).toPNG());
  console.log('GUIDE PASS');app.exit(0);
}).catch(e=>{console.error(e);app.exit(1);});
