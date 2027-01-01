'use strict';
window.HitDeck=(()=>{
 const icons={
  snow:'M12 2v20M3.3 7l17.4 10M3.3 17 20.7 7M9 4l3 3 3-3M9 20l3-3 3 3M4 10l3-1-1-3M18 18l-1-3 3-1M4 14l3 1-1 3M18 6l-1 3 3 1',
  globe:'M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0ZM3 12h18M12 3C6.5 8 6.5 16 12 21 17.5 16 17.5 8 12 3Z',
  spark:'M3 10v4m4-8v12m5-15v18m5-14v10m4-7v4',
  gift:'M3 8h18v4H3zM5 12v9h14v-9M12 8v13M12 8C12 3 6 1 6 5q0 3 6 3Zm0 0c0-5 6-7 6-3q0 3-6 3Z',
  peak:'m2 19 8-15 5 9 3-5 5 11H2Zm4-7 2 1 2-2 2 2 2-1',
  min:'M5 12h14',max:'M5 6q0-1 1-1h12q1 0 1 1v12q0 1-1 1H6q-1 0-1-1Z',close:'M6 6l12 12M18 6 6 18'
 };
 function icon(name){
  return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.85" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="'+icons[name]+'"/></svg>';
 }
 function selected(){
   const list=state?.servers||[];
   return list.find(s=>s.ip===localStorage.getItem('hit.monitor'))||list[0];
 }
 function detail(n){
   if(!n)return 'Проверка…';
   if(!n.online)return 'Нет ответа';
   return 'Онлайн'+(Number.isFinite(n.ping)?'  ·  '+n.ping+' мс':'');
 }
 const inflight=new Map();let queue=Promise.resolve();
 async function probe(list){
   const index=selected()?.ip;
   const ips=[...new Set(list.map(s=>s.ip))].sort((a,b)=>(b===index)-(a===index));
   const todo=ips.filter(k=>!inflight.has(k));
   const run=async()=>{while(todo.length){
     const key=todo.shift();
     try {serverInfo[key]=await api.ping(key);} catch{serverInfo[key]={online:false};}

   }};
   const wait=ips.map(ip=>inflight.get(ip)).filter(Boolean);
   const p=queue.then(()=>Promise.all(Array.from({length:Math.min(4,todo.length)},run)));
   queue=p.catch(()=>{});
   for(const ip of todo)inflight.set(ip,p);
   try{await Promise.all([p,...wait]);}finally{for(const ip of ips)if(inflight.get(ip)===p)inflight.delete(ip);}
 }
 const skin=()=>['prism','lake'].includes(document.body.dataset.mood)?'hit-prism.png':'hit-winter.png';
 let dressSerial=0;
 async function dress(){
   if(!skinViewer)return;
   const serial=++dressSerial;
   let sk;
   try{sk=await api.skinGet()}catch{}
   if(serial!==dressSerial)return;
   try{
     try{await skinViewer.loadSkin(sk?.png||skin(),{model:sk?.png&&sk.slim?'slim':'default'})}
     catch{await skinViewer.loadSkin(skin(),{model:'default'})}
     if(serial===dressSerial){if(motion)window.replayIntro();pause()}
   }catch(e){console.warn('Скин',e.message)}
 }
 let lastAvatar=0;
 function avatar(name){
   const key=++lastAvatar;
   function headOf(url){
     const img=new Image();
     img.onload=()=>{
       if(key!==lastAvatar||img.width<64)return;
       const c=document.createElement('canvas'),s=img.width/64;c.width=c.height=64;
       const ctx=c.getContext('2d');ctx.imageSmoothingEnabled=false;
       for(const x of [8,40])ctx.drawImage(img,x*s,8*s,8*s,8*s,0,0,64,64);
       $('#accHead').src=c.toDataURL();$('#slotHead').src=$('#accHead').src;
     };
     img.src=url;
   }
   api.skinGet().then(r=>headOf(r?.png||skin())).catch(()=>headOf(skin()));
 }
 let motion=true;
 function intro(){
   return new skinview3d.FunctionAnimation((player,t)=>{
     const s=player.skin;
     const f=motion?Math.pow(1-Math.min(1,t/.83),3):0;
     const a=motion?t:0,breath=Math.sin(a*1.9);
     player.position.set(0,-2*f,0);
     player.rotation.set(0,-.335+.5*f+.025*Math.sin(a*.75),0);
     player.scale.setScalar(1-.12*f);
     s.head.rotation.set(.015+Math.sin(a*1.1)*.025,.17+.105*Math.sin(a*.67),.02);
     s.rightArm.rotation.set(-.17+breath*.033,.09,-.087-breath*.018);
     s.leftArm.rotation.set(.13-breath*.026,0,.096+breath*.018);
     s.rightLeg.rotation.set(-.11,0,.033);s.leftLeg.rotation.set(.10,0,-.033);
   });
 }
 let mounted=false,visible=false,snow=true,c,ctx;
 const reduced=matchMedia('(prefers-reduced-motion: reduce)');
 // Only regenerate the particle field when the actual stage size changes.
 function resize(){
   const w=Math.min(1920,Math.ceil(c.parentElement.clientWidth*1.18)),h=Math.min(1250,Math.ceil(c.parentElement.clientHeight*1.18));
   if(!w||!h||c.width===w&&c.height===h)return;
   c.width=w;c.height=h;
   let seed=733;
   const rand=()=>((seed=Math.imul(seed,1664525)+1013904223>>>0)/4294967296);
   for(let i=0;i<Math.min(160,Math.ceil(w*h/5350));i++){
     const x=rand()*w,y=rand()*h,r=rand()**4*1.6+.58;
     ctx.fillStyle=i%3?'#fbf8ff':'#bafff4';ctx.globalAlpha=.27+rand()*.63;
     ctx.beginPath();ctx.arc(x,y,r,0,Math.PI*2);ctx.fill();
     if(i%16===0){ctx.fillRect(x-3,y-.4,6,.8);ctx.fillRect(x-.4,y-3,.8,6)}
   }
 }
 function pause(){
   if(!mounted)return;
   motion=!document.documentElement.classList.contains('hg-still')&&!reduced.matches;
   visible=!document.hidden&&!gameRunning&&!!$('#page-home.active')&&!$('#licGate,#licAdm,#hit-studio:not([hidden]),.hg-launch');
   document.body.classList.toggle('still-scene',!visible||!motion);
   if(visible&&snow&&motion)resize();
   c.hidden=!snow||!motion;
   pause3d();
   if(skinViewer && visible && !motion){skinViewer.animation=null;skinViewer.playerObject.position.set(0,0,0);skinViewer.playerObject.scale.setScalar(1);skinViewer.playerObject.rotation.set(0,-.34,0);}
   else if(skinViewer&&visible&&!skinViewer.animation)skinViewer.animation=intro();
 }
 function page(name){
   const home=name==='home',v=$('.profile-version');
   $('.app').classList.toggle('on-home',home);
   if(v){v.classList.toggle('up',home);(home?$('.winter-actions'):$('.vslot')).prepend(v)}
   pause();
 }
 function mood(id){
   const old=skin();if(!['prism','lobby','lake','ice','dusk','night'].includes(id))id='prism';
   document.body.dataset.mood=id;localStorage.setItem('hit.scene.v2',id);
   if(skinViewer&&old!==skin()){dress();avatar()}
   for(const b of $$('[data-mood].mood-pill'))b.setAttribute('aria-pressed',String(b.dataset.mood===id));
 }
 function mount(){
   if(mounted)return;
   mounted=true;
   const version=$('#vselBtn').closest('.drop');
   version.classList.add('up','profile-version');
   const launch=$('.launch-split');launch.classList.add('up');$('.winter-actions').prepend(version,launch);
   $('#shortcuts').append($('#openGameBtn'));
   $$('.winter-actions >button').forEach((b,i)=>b.style.setProperty('--delay',(i+1)*45+'ms'));
   $$('[data-special]').forEach(n=>n.innerHTML=icon(n.dataset.special));
   $$('[data-win]').forEach(b=>b.innerHTML=icon(b.dataset.win));
   $$('.dock button[title],.topbar button[title]').forEach(b=>b.setAttribute('aria-label',b.title));
   $('#openStudio').onclick=()=>{closeDrops();hitStudio.tab='Оформление';hitStudio.open();};
   $('#workshop').onclick=()=>$('#openStudio').click();
   $('#giftButton').onclick=()=>$('#openWinter').click();
   $('#quickRow').addEventListener('wheel',e=>{if(Math.abs(e.deltaY)>Math.abs(e.deltaX))$('#quickRow').scrollLeft+=e.deltaY;},{passive:true});
   $('#openWinter').onclick=()=>{hitStudio.tab='Сезон';hitStudio.open();};

   for(const b of $$('#moods [data-mood]')){b.title=b.textContent.trim();b.classList.add('mood-pill');b.onclick=()=>mood(b.dataset.mood);}
   const old=localStorage.getItem('hit.light');
   mood(localStorage.getItem('hit.scene.v2')||(old==='lobby'?'prism':old));
   c=$('#flurry');ctx=c.getContext('2d');resize();
   new ResizeObserver(resize).observe(c.parentElement);
   function setSnow(show){snow=show;localStorage.setItem('hit.flurry',String(show));$('#snowSwitch').setAttribute('aria-pressed',String(show));pause();}
   $('#snowSwitch').onclick=()=>setSnow(!snow);
   setSnow(localStorage.getItem('hit.flurry')!=='false');
   const obs=new MutationObserver(pause);
   obs.observe($('#hit-studio'),{attributes:true,attributeFilter:['hidden']});
   obs.observe(document.body,{childList:true});
   obs.observe(document.documentElement,{attributes:true,attributeFilter:['class']});
   document.addEventListener('visibilitychange',pause);
   document.addEventListener('keydown',e=>{if(e.key==='Escape'){
     if($('.drop.open')){closeDrops();return;}
     if(!$('#page-home.active')&&!$('#licGate,#licAdm,.hg-launch,#hit-studio:not([hidden])')&&!e.target.matches('input,textarea,[contenteditable=true]'))go('home');
   }});
   reduced.addEventListener('change',pause);

 }
 return {mount,pause,page,probe,selected,avatar,skin,intro,dress};
})();
