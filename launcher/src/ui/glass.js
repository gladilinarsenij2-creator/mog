'use strict';
const HitGlass=(()=>{
  const {defaults,ranges,colors,styles,preset,validate}=GlassConfig;
  let overlay=null,timeout=0,live={...defaults},seq=0,progressNodes=null,frame=0;
  const sceneUrl=new URL('eclipse.png',document.currentScript?.src||document.baseURI).href;
  const themes=Object.entries(styles).map(([name])=>[name,preset(name)]);
  const equal=(v,patch)=>Object.keys(patch).every(k=>v[k]===patch[k]);
  const paths={
    'Оформление':'M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0ZM7 12a5 5 0 0 1 5-5',
    'PvP · CFG':'m3 17 4-4 5 5-4 3-5-4Zm6-2L18 3l3 0-1 4-10 10M5 10 14 19',
    'Уведомления':'M5 10a7 7 0 0 1 14 0v4l2 3H3l2-3Zm5 10h4',
    'Ресурс-паки':'m12 2 10 5-10 5L2 7Zm-9 10 9 5 9-5M3 17l9 5 9-5',
    'Профили':'M16 8a4 4 0 1 1-8 0 4 4 0 0 1 8 0ZM4 21a8 7 0 0 1 16 0',
    'Лаунчер':'M5 4h14q2 0 2 2v10q0 2-2 2H5q-2 0-2-2V6q0-2 2-2Zm7 14v3m-4 0h8M3 8h18',
    'Сезон':'M12 2v20M3 7l18 10M3 17 21 7M9 4l3 3 3-3M9 20l3-3 3 3',
    'Метка':'M20 11c0 5-8 11-8 11S4 16 4 11a8 8 0 1 1 16 0Zm-5 0a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z',
    'Копия':'M8 3h12v13H8zM4 8v13h11',
    'Перейти':'M6 18 18 6 M8 6h10v10',
    'Запуск':'M10 5l10 7-10 7z',
    'Сброс':'M4 10a8 8 0 1 1 1 7M4 4v6h6'
  };
  function icon(t){
    const svg=document.createElementNS('http://www.w3.org/2000/svg','svg');
    svg.setAttribute('viewBox','0 0 24 24');svg.setAttribute('aria-hidden','true');
    const p=document.createElementNS(svg.namespaceURI,'path');p.setAttribute('d',paths[t]);svg.append(p);return svg;
  }
  function el(root,tag,cls,txt){
    const n=document.createElement(tag);n.className=cls;if(txt!==undefined)n.textContent=txt;root.append(n);return n;
  }
  function readLocal(key){
    try{return validate(JSON.parse(localStorage.getItem(key)));}catch{return null;}
  }
  // Статичная подложка. Масштабируем картинку один раз, размытие считаем на
  // уменьшенном холсте и повторяем только при изменении радиуса или размера окна.
  let scene=null,source=null,loadingScene=false,lastRadius=-1;
  function backdrop(studio,blur){
    if(!scene){
      scene=document.createElement('canvas');
      scene.className='hs-scene';scene.setAttribute('aria-hidden','true');
      scene.width=448;scene.height=252;
      studio.prepend(scene);
    }
    if(scene.dataset.blur!==String(blur))scene.dataset.blur=blur;
    if(!source){
      if(loadingScene)return;
      loadingScene=true;
      const image=new Image();
      image.decoding='async';
      image.onload=()=>{
        source=document.createElement('canvas');
        source.width=scene.width;source.height=scene.height;
        source.getContext('2d').drawImage(image,0,0,source.width,source.height);
        backdrop(studio,Number(scene.dataset.blur));
      };
      image.onerror=()=>{loadingScene=false;};
      image.src=sceneUrl;
      return;
    }
    const scale=Math.max(innerWidth/scene.width,innerHeight/scene.height);
    const radius=+(blur/scale).toFixed(2);
    if(lastRadius===radius)return;
    const c=scene.getContext('2d',{alpha:false});
    c.filter='none';c.fillStyle='#08090f';c.fillRect(0,0,scene.width,scene.height);
    if(radius>0)c.filter='blur('+radius+'px)';
    c.drawImage(source,0,0);
    lastRadius=radius;
  }
  function prepare(studio){
    studio.classList.toggle('hg-still',!live.motion);
    backdrop(studio,live.blur);
  }
  // Черновик ограничен деревом студии, сохранённый профиль действует во всём окне.
  function update(v,r=document.documentElement,key){
    const vars={
      accent:[['--hg',colors[v.accent]],['--hg-tint',colors[v.accent]+'28']],
      radius:[['--hg-r',v.radius+'px']],opacity:[['--hg-alpha',v.opacity/100]],
      shine:[['--hg-shine',v.shine/100]],blur:[['--hg-frost',v.blur+'px']],
      speed:[['--hg-period',550/v.speed+'s'],['--hg-ease',28000/v.speed+'ms']]
    };
    for(const k of key?[key]:Object.keys(vars))for(const [prop,value] of vars[k]||[]){
      if(r.style.getPropertyValue(prop)!==String(value))r.style.setProperty(prop,value);
    }
    if(!key||key==='motion')r.classList.toggle('hg-still',!v.motion);
  }
  function jewel(root){
    const art=el(root,'div','hg-orbit');art.setAttribute('aria-hidden','true');
    el(art,'i','hg-path outer');el(art,'i','hg-path inner');
    const ball=el(art,'div','hg-ball');el(ball,'i','hg-emblem');el(ball,'i','hg-sheen');
  }
  function stop(){
    ++seq;clearTimeout(timeout);cancelAnimationFrame(frame);overlay?.remove();overlay=null;progressNodes=null;
  }
  function start(mc,preview=false,draft=live){
    stop();
    if(!live.loading&&!preview)return;
    const stamp=seq;
    overlay=el(document.body,'div','hg-launch');overlay.setAttribute('role','status');
    if(preview){overlay.classList.add('hg-demo');update(draft,overlay);}
    const card=el(overlay,'div','hg-loader');
    const hide=el(card,'button','hg-hide','×');hide.setAttribute('aria-label','Скрыть анимацию');hide.onclick=stop;
    el(card,'div','hg-kicker',preview?'ПРЕДПРОСМОТР':'HIT    /    MINECRAFT '+String(mc));
    jewel(card);
    const label=el(card,'div','hg-launch-label','Подготовка игры');
    const track=el(card,'div','hg-track waiting');
    progressNodes={label,track,fill:el(track,'i','hg-fill'),value:el(card,'div','hg-progress','Ожидание данных')};
    if(preview){
      const messages=['Проверяем профиль','Загружаем ресурсы','Открываем игру'];
      const now=performance.now();
      const demo=()=>{
        if(seq!==stamp)return;
        const t=Math.min(1,(performance.now()-now)/3600);
        progress(messages[Math.min(2,Math.floor(t*3))],t);
        if(t===1){timeout=setTimeout(stop,650);return;}
        frame=requestAnimationFrame(demo);
      };demo();
    }
  }
  function progress(msg,v){
    if(!overlay)return;
    const good=msg==='Игра запущена!';
    const known=good||(Number.isFinite(v)&&v>0&&v<=1);
    const pct=good?100:Math.round((v||0)*100);
    const {label,value,track,fill}=progressNodes;
    if(label.textContent!==String(msg))label.textContent=String(msg);
    const detail=known?pct+'%':'Выполняется';
    if(value.textContent!==detail){
      value.textContent=detail;
      track.classList.toggle('waiting',!known);
      fill.style.transform=known?'scaleX('+pct/100+')':'';
    }
    if(good){clearTimeout(timeout);timeout=setTimeout(stop,540);}
    if(/^Ошибка/.test(msg))stop();
  }
  function stored(){return readLocal('hit.glass.saved');}
  function error(e){return String(e.message||e).split('Error: ').pop();}
  function render(studio){
    const root=studio.box;
    let active=true,selected=null,v={...live},saved=stored(),timer=0,paintFrame=0;
    const edited=new Set(),pending=new Set();
    const actions=studio.actions;
    const info=el(actions,'div','hg-info','Читаю профиль…');info.setAttribute('role','status');
    const reset=studio.btn('Сбросить',()=>{v={...defaults};edit();});
    const save=studio.btn('Применить',commit,true);save.disabled=true;
    const grid=el(root,'div','hg-grid');
    const a=el(grid,'div','hg-part hg-settings'),b=el(grid,'div','hg-part hg-preview'),d=el(grid,'div','hg-part hg-anim');
    el(a,'h3','','Жидкое стекло');
    const names=el(a,'div','hg-presets');
    const presets=themes.map(([name,patch])=>studio.btn(name,()=>{Object.assign(v,patch);edit(Object.keys(patch));},false,names));
    const own=studio.btn('Мой',()=>{if(saved){v={...saved};edit();}},false,names);own.disabled=!saved;
    const colorsRow=el(a,'div','hg-colors');
    const palette=colors.map((color,i)=>{
      const pill=studio.btn('',()=>{v.accent=i;edit(['accent']);},false,colorsRow);
      pill.style.setProperty('--sw',color);pill.title=['Лёд','Сирень','Мята','Янтарь','Роза','Серебро'][i];pill.setAttribute('aria-label',pill.title);return pill;
    });
    const copy=studio.btn('Запомнить',()=>{localStorage.setItem('hit.glass.saved',JSON.stringify(v));saved={...v};own.disabled=false;hitToasts.show('Профиль «Мой» сохранён','success','hg-saved');refresh();},false,colorsRow);
    copy.prepend(icon('Копия'));copy.title='Сохранить текущие настройки в слот «Мой»';
    const updates=new Map();
    function slider(part,key,title,unit){
      const row=el(part,'label','hg-range');
      el(row,'span','',title);
      const n=el(row,'output','');
      const f=el(row,'input','');f.type='range';f.min=ranges[key][1];f.max=ranges[key][2];f.dataset.option=key;
      f.oninput=()=>{
        const x=Number(f.value);if(x===v[key])return;
        v[key]=x;edited.add(key);pending.add(key);
        mark();
        // Единственное обновление меток и локального образца за кадр.
        if(!paintFrame)paintFrame=requestAnimationFrame(()=>{
          paintFrame=0;
          for(const k of pending){updates.get(k)();if(k!=='blur')update(v,b,k);}
          pending.clear();markPresets();
        });
        clearTimeout(timer);
        timer=setTimeout(flush,90);
      };
      f.onchange=flush;
      updates.set(key,()=>{
        if(f.value!==String(v[key]))f.value=v[key];
        n.textContent=v[key]+unit;
        f.style.setProperty('--level',100*(v[key]-f.min)/(f.max-f.min)+'%');
      });
    }
    function toggle(part,key,title){
      const row=el(part,'label','hg-option');el(row,'span','',title);
      const f=el(row,'input','');f.type='checkbox';f.dataset.option=key;
      f.onchange=()=>{v[key]=Number(f.checked);edit([key]);};updates.set(key,()=>{f.checked=Boolean(v[key]);});
    }
    slider(a,'opacity','Плотность стекла','%');slider(a,'shine','Блики','%');slider(a,'blur','Размытие в студии',' пкс');slider(a,'radius','Скругление',' пкс');
    toggle(a,'hud','Стеклянные плашки в игре');
    toggle(a,'menu','Новое меню в игре');
    el(b,'div','hg-kicker','ПРЕДПРОСМОТР');
    jewel(b);
    const example=el(b,'div','hg-sample');
    el(example,'i','hg-tone');
    const tone=el(example,'span','','Лёд');
    const play=studio.btn('Анимация',()=>start('',true,v),false,example);play.prepend(icon('Запуск'));
    el(d,'h3','','Движение и навигация');
    toggle(d,'motion','Плавные переходы');
    toggle(d,'loading','Экран загрузки');
    slider(d,'speed','Скорость движения','%');
    toggle(d,'map','Встроенная мини-карта');
    function markPresets(){
      for(const [i,n] of presets.entries()){
        const match=equal(v,themes[i][1]);
        if(n.classList.contains('sel')!==match){n.classList.toggle('sel',match);n.setAttribute('aria-pressed',String(match));}
      }
      own.classList.toggle('sel',!!saved&&equal(v,saved));
    }
    function flush(){
      clearTimeout(timer);cancelAnimationFrame(paintFrame);timer=paintFrame=0;
      for(const k of pending)updates.get(k)();
      pending.clear();
      update(v,studio.el);backdrop(studio.el,v.blur);
      b.removeAttribute('style');
      markPresets();
    }
    function refresh(keys){
      flush();
      const toneName=palette[v.accent].title;
      if(tone.textContent!==toneName)tone.textContent=toneName;
      if(keys)keys.forEach(k=>updates.get(k)?.());
      else updates.forEach(fn=>fn());
      palette.forEach((n,i)=>{
        n.classList.toggle('hg-active',i===v.accent);
        n.setAttribute('aria-pressed',String(i===v.accent));
      });
    }
    function mark(){
      if(info.dataset.dirty&&!info.dataset.error)return;
      delete info.dataset.error;
      info.dataset.dirty='1';
      info.textContent=selected?.running?'Игра открыта. Настройки доступны в игре.':'Изменения не сохранены';
    }
    function edit(keys){
      (keys||Object.keys(v)).forEach(k=>edited.add(k));
      refresh(keys);mark();
    }
    async function commit(){
      if(!selected)return;
      save.disabled=true;const values=validate(v);
      try{
        const result=await api.glass('save',{id:selected.id,stamp:selected.stamp,values});
        live={...result.values};delete info.dataset.error;localStorage.setItem('hit.glass.active',JSON.stringify(live));selected=result;
        update(live);
        if(active){
          if(equal(v,values)){edited.clear();delete info.dataset.dirty;info.textContent='Сохранено   ·   Fabric '+result.mc;}
          refresh();
        }
        hitToasts.show('Оформление сохранено','success','hg-saved');
      }catch(e){if(active){info.dataset.error='1';info.textContent=error(e);}hitToasts.show(error(e),'error');}
      finally{if(active)save.disabled=false;}
    }
    refresh();
    studio.glassEnd=()=>{
      active=false;clearTimeout(timer);cancelAnimationFrame(paintFrame);
      hitToasts.close('hg-saved');studio.el.removeAttribute('style');
      studio.el.classList.toggle('hg-still',!live.motion);
      if(!studio.el.hidden)backdrop(studio.el,live.blur);
    };
    api.glass('read').then(data=>{
      if(!active)return;
      selected=data;save.disabled=data.running;
      live={...data.values};
      // При быстром вводе не теряем ранние правки и не затираем остальные поля профиля.
      const current={...live};
      edited.forEach(k=>current[k]=v[k]);
      if(!equal(v,current)){v=current;refresh();}
      if(!edited.size||data.running)info.textContent=data.running?'Игра открыта. Настройки доступны в игре.':'Локальный профиль   /   Fabric '+data.mc;
    }).catch(e=>{if(active){info.dataset.error='1';info.textContent=error(e);}});
  }
  async function sync(){
    try{live=(await api.glass('read')).values;}catch{live=readLocal('hit.glass.active')||{...defaults};}
    update(live);
  }
  live=readLocal('hit.glass.active')||live;
  update(live);
  return {prepare,render,icon,sync,start,progress,stop,visible:()=>!!overlay};
})();
