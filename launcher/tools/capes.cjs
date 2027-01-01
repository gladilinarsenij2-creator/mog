'use strict';
// Подготовка атласа через Canvas 2D в комплектном Chromium. Запускается только при сборке.
const {app, BrowserWindow}=require('electron');
const fs=require('node:fs'),path=require('node:path');
const dir=path.resolve(__dirname,'../src/ui/capes');
const src=path.resolve(__dirname,'../../mod/aura/tabler');
const collection=require(path.join(dir,'collection.json'));
const rev='c85b1d2a4cb0ec82b50c72473d04876f6dcffe42';
function render({colors,paths,icon}) {
  const c=document.createElement('canvas'),g=c.getContext('2d');
  c.width=512;c.height=256;
  const [ink,mid,accent,light]=colors;
  const gradient=g.createLinearGradient(0,0,0,136);
  gradient.addColorStop(0,mid);gradient.addColorStop(.38,ink);
  gradient.addColorStop(.89,mid);gradient.addColorStop(1,accent);
  g.fillStyle=gradient;g.fillRect(0,0,176,136);
  g.fillStyle=accent;g.fillRect(8,0,160,2);
  // Срезы для крыльев и обратная сторона используют ту же палитру.
  g.fillStyle=gradient;g.fillRect(176,0,200,192);g.fillRect(0,136,176,56);
  for(let i=0;i<2;i++){
    g.save();g.translate(8+88*i,8);
    g.beginPath();g.rect(0,0,80,128);g.clip();
    for(let n=0;n<40;n++){
      const x=n*43%77,y=n*n*7%113;
      g.fillStyle=n%5===0?light+'96':accent+'6b';g.fillRect(x,y,1+n%2,1+n%2);
    }
    const ridge=(top,color,phase)=>{
      g.fillStyle=color;
      for(let x=0;x<80;x+=4) {
        const d=Math.abs(40-x);
        const h=icon==='moon-stars'?Math.abs((x+phase)%40-20):
          icon==='feather'?10+Math.sin((x+phase)*.1)*9:(x*3+phase)%20;
        g.fillRect(x,top+Math.floor(h/4)*4-d*.25,4,50);
      }
    };
    ridge(85,accent+'ab',6);ridge(92,mid,18);ridge(99,ink,32);
    g.strokeStyle=accent;g.lineWidth=2;
    g.beginPath();g.moveTo(4,0);g.lineTo(4,102);g.lineTo(40,122);g.lineTo(76,102);g.lineTo(76,0);g.stroke();
    g.fillStyle=light;
    for(const x of [3,75]) {g.fillRect(x,10,2,20);g.fillRect(x,100,2,4);}
    for(const y of [11,76,108]){g.save();g.translate(40,y);g.rotate(Math.PI/4);g.fillRect(-2,-2,4,4);g.restore();}
    g.translate(13,17);g.scale(2.25,2.25);
    g.strokeStyle=light;g.lineWidth=1.6;g.lineCap='round';g.lineJoin='round';
    g.shadowColor=accent;g.shadowBlur=8;
    for(const d of paths)g.stroke(new Path2D(d));
    g.restore();
  }
  return c.toDataURL('image/png').split(',')[1];
}
app.whenReady().then(async()=>{
  const win=new BrowserWindow({show:false,webPreferences:{sandbox:true}});
  await win.loadURL('about:blank');
  const credits=['Hit Launcher / Tabler Icons, outline. Coloured emblems on original cape textures.'];
  for(const entry of collection){
    const svg=fs.readFileSync(path.join(src,entry.icon+'.svg'),'utf8');
    const paths=Array.from(svg.matchAll(/<path d="([^"]+)"/g),m=>m[1]);
    if(!paths.length)throw Error(entry.icon);
    const data=await win.webContents.executeJavaScript('('+render.toString()+')('+JSON.stringify({...entry,paths})+')');
    fs.writeFileSync(path.join(dir,entry.id+'.png'),Buffer.from(data,'base64'));
    credits.push(entry.id+' — https://github.com/tabler/tabler-icons/blob/'+rev+'/icons/outline/'+entry.icon+'.svg');
  }
  fs.writeFileSync(path.join(dir,'NOTICE.txt'),credits.join('\n')+'\n\n'+fs.readFileSync(path.join(src,'LICENSE'),'utf8'));
  console.log('Cape textures:',collection.length);
  app.exit(0);
}).catch(error=>{console.error(error);app.exit(1);});
