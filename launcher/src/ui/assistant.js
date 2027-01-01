'use strict';
// Локальное распознавание в отдельном потоке. Сетевые действия доступны только в явных сценариях.
(() => {
  const panel=document.getElementById('page-assistant');
  if(!panel||typeof HitIntent==='undefined')return;
  const $a=selector=>panel.querySelector(selector);
  const el=(parent,tag,cls,text)=>{
    const node=document.createElement(tag);node.className=cls||'';
    if(text!=null)node.textContent=text;
    parent?.append(node);return node;
  };
  const button=(parent,txt,fn,cls='ai-act')=>{
    const b=el(parent,'button',cls,txt);b.type='button';
    b.onclick=async()=>{if(b.disabled)return;try{await fn(b);}catch(e){issue(e);}};return b;
  };
  const shapes={
    star:'M4 13c6-1 7-3 8-9 1 6 2 8 8 9-6 1-7 3-8 9-1-6-2-8-8-9Z M19 2v5 M16.5 4.5h5',
    send:'M12 19V5m-6 6 6-6 6 6',go:'M6 18 18 6M8 6h10v10',plus:'M4 12h16M12 4v16',
    cube:'m12 2 9 5v10l-9 5-9-5V7Zm9 5-9 5-9-5m9 5v10',
    blade:'m4 20 4-4m-3-3 6 6m-3-6L18 3l3-.2-.3 3.2L11 16',
    pulse:'M2 12h5l3-8 4 16 3-8h5',
    focus:'M3 9V5a2 2 0 0 1 2-2h4m6 0h4a2 2 0 0 1 2 2v4m0 6v4a2 2 0 0 1-2 2h-4M9 21H5a2 2 0 0 1-2-2v-4M9 12a3 3 0 1 0 6 0 3 3 0 1 0-6 0',
    glass:'M3 7l9-4 9 4-9 4-9-4Zm0 5 9 4 9-4M3 17l9 4 9-4'
  };
  function icon(key){
    const svg=document.createElementNS('http://www.w3.org/2000/svg','svg');
    svg.setAttribute('viewBox','0 0 24 24');svg.setAttribute('aria-hidden','true');
    const p=document.createElementNS(svg.namespaceURI,'path');p.setAttribute('d',shapes[key]);svg.append(p);return svg;
  }
  let worker=null,local=null,serial=0,mode='Подготовка',online=false,active=false,prev='',gamePrev='';
  let live=null,mirror=null,memory={},lastChange=null;
  const tasks=[];
  const requests=new Map();
  function useLocal(){
    worker?.terminate();worker=null;local??=HitIntent.create(window);local.init();
    mode='Локально';markReady();
    for(const [id,r] of requests){clearTimeout(r.timer);r.done(local.answer(...r.args));requests.delete(id);}
  }
  function markReady(){online=true;const node=$a('.ai-mode');if(node)node.textContent=mode;}
  function prepare(){
    if(worker||local)return;
    try{
      worker=new Worker(new URL('ai-engine.js',document.baseURI));
      worker.onerror=e=>{e.preventDefault();useLocal();};
      worker.onmessage=({data})=>{
        if(data.ready){mode='Локально';markReady();return;}
        const r=requests.get(data.id);if(!r)return;
        if(data.error){useLocal();return;}
        clearTimeout(r.timer);requests.delete(data.id);r.done(data.answer);
      };
    }catch{useLocal();}
  }
  async function infer(text,context,last){
    prepare();
    if(local)return local.answer(text,context,last);
    return new Promise(done=>{
      const id=++serial;
      const timer=setTimeout(()=>{if(requests.has(id))useLocal();},5000);
      requests.set(id,{done,timer,args:[text,context,last]});
      try{worker.postMessage({id,text,context,prev:last});}catch{useLocal();}
    });
  }
  const gameBusy=()=>typeof gameRunning!=='undefined'&&gameRunning;
  const profile=()=>state.versions.find(v=>v.id===state.selected)||{};
  async function xaeroSetting(s){
    if(typeof s.minimap==='boolean')return s.minimap;
    try{return !!(await api.mapInfo()).enabled;}catch{return false;}
  }
  async function context(){
    let glass,error='';
    try{
      glass=await api.live('read');
      glass.values=GlassConfig.validate(glass.values);
    }catch(e){glass=null;error=errorText(e);}
    const v=profile(),s=state.settings||{};
    const server=state.servers?.find(x=>typeof serverInfo!=='undefined'&&serverInfo[x.ip]?.online&&Number.isFinite(serverInfo[x.ip].ping));
    const ping=server?'Последнее измерение · '+server.name+' · '+Math.round(serverInfo[server.ip].ping)+' мс.':'';
    const ctx={version:{id:v.id,title:v.title,mc:v.mc,loader:v.loader,java:v.java,base:v.base},
      versions:state.versions.map(i=>({id:i.id})),settings:{ram:s.ram,fpsBoost:s.fpsBoost||'auto',visuals:!!s.visuals,fullscreen:!!s.fullscreen,shaders:!!s.shaders,minimap:await xaeroSetting(s),deathMarks:s.deathMarks!==false,afterLaunch:s.afterLaunch||'stay'},
      nick:state.account?.name,appVersion:state.appVersion,glass:glass?.values,ping};
    return {ctx,glass,error};
  }
  function scrub(t){
    if(/(?:^|\s)\/(?:login|register|reg|l|password|changepassword)\s+|(?:пароль|токен|password|ключ доступа|bearer)\s*(?:[:=]|\s)\s*\S{5,}|HIT1-[a-zA-Z0-9._-]{8,}/i.test(t))return '';
    return t.slice(0,600);
  }
  function scroll(){const root=$a('#aiLog');if(root)root.scrollTop=root.scrollHeight;}
  function say(text,me=false){
    const log=$a('#aiLog');
    $a('.ai-welcome')?.remove();
    const item=el(log,'div','ai-msg '+(me?'me':'bot'));
    if(!me)el(item,'span','ai-mini').append(icon('star'));
    el(item,'p','ai-body',text);
    while(log.childElementCount>70)log.firstElementChild.remove();
    scroll();return item;
  }
  const errorText=e=>String(e?.message||e).replace(/^Error invoking remote method '[^']+': (Error: )?/,'').slice(0,290);
  function issue(e){return say('Не удалось выполнить действие. '+errorText(e));}
  function navigate([type,id]){
    if(type==='page'&&document.getElementById('page-'+id))go(id);
    else if(type==='studio'){hitStudio.tab=id;hitStudio.open();}
    else if(type==='folder'){if(id==='mods')api.openMods();else if(id==='game')api.openGame();else api.openFolder();}
  }
  function applyUI(){
    const s=state.settings;
    const one=(id,fn)=>{const n=document.getElementById(id);if(n)fn(n);};
    one('ram',n=>n.value=s.ram);one('ramVal',n=>n.textContent=s.ram+' ГБ');
    for(const [id,val] of Object.entries({minimapOn:s.minimap!==false,deathMarks:s.deathMarks!==false,visualsToggle:!!s.visuals,shadersToggle:!!s.shaders}))one(id,n=>n.checked=val);
    for(const [id,val] of Object.entries({afterLaunch:s.afterLaunch||'stay',fpsBoost:s.fpsBoost||'auto',winMode:s.fullscreen?'full':'window'}))
      one(id,n=>n.querySelectorAll('button[data-val]').forEach(b=>b.classList.toggle('on',b.dataset.val===val)));
    info();
  }
  async function execute(op,source){
    const d=op.data;
    const now=await api.getState();
    if(now.selected!==source.ctx.version.id||now.selected!==state.selected)throw Error('Профиль сменился. Повтори запрос для выбранной версии.');
    if(gameBusy()&&['cfg','mod','pack','download','launch','version'].includes(op.kind))throw Error('Сначала закрой игру.');
    switch(op.kind){
      case 'settings':{
        for(const k of Object.keys(d)){
          const value=k==='minimap'?await xaeroSetting(now.settings):now.settings[k]??({deathMarks:true,afterLaunch:'stay',fpsBoost:'auto'})[k]??false;
          if(value!==source.ctx.settings[k])throw Error('Настройки изменились. Запроси новый предпросмотр.');
        }
        const changed={...now.settings,...d};
        if(d.afterLaunch)changed.closeOnLaunch=false;
        if(!await api.setState({settings:changed}))throw Error('Не удалось записать настройки.');
        Object.assign(state.settings,changed);applyUI();
        if(typeof refreshMap==='function' && (d.minimap!==undefined || d.visuals!==undefined))await refreshMap();
        return 'Настройки сохранены. Параметры игры вступят в силу при следующем запуске.';
      }
      case 'live':{
        const g=source.glass;
        if(!g?.ready)throw Error('Нет связи с игровым профилем. Повтори запрос после загрузки мира.');
        const before=GlassConfig.validate(g.values);
        const result=await api.live('apply',{id:g.id,before,changes:d});
        const values=GlassConfig.validate(result.values);
        if(result.id!==g.id||Object.keys(d).some(k=>d[k]!==values[k]))throw Error('Новые параметры не подтверждены. Проверь их в меню правого Shift.');
        try{localStorage.setItem('hit.glass.active',JSON.stringify(values));}catch{}
        lastChange={id:g.id,after:d,before:Object.fromEntries(Object.keys(d).map(k=>[k,before[k]]))};
        try{await HitGlass.sync();}catch{}
        return result.message||(result.running?'Применено в игре.':'Сохранено в профиле. Изменения появятся при запуске игры.');
      }
      case 'cfg':{
        const config=HitConfig.validate(HitConfig.scene(d));
        await api.studio('apply',config);hitStudio.cfg=structuredClone(config);
        return 'Сохранён профиль «'+config.misc.name+'». Настройки управления оставлены без изменений.';
      }
      case 'pack':{
        const result=await api.packBuild(d.kind,d.base,d.extra);
        Object.assign(state,await api.getState());renderVersions();info();
        return 'Сборка «'+result.title+'» выбрана. Установлено модов — '+result.ok.length+'.'+(result.skipped.length?' Пропущены '+result.skipped.join(', ')+'.':'');
      }
      case 'removePack':
        await api.packRemove(d);Object.assign(state,await api.getState());renderVersions();info();return 'Убрал сборку из списка.';
      case 'mod':{
        const installed=await api.modsInstall(d.id);
        if(!installed?.length)return 'Modrinth не подтвердил установку мода. Проверь раздел «Моды».';
        return 'Установлено · '+installed.join(', ')+'. Изменения появятся при запуске игры.';
      }
      case 'version':
        if(!now.versions.some(x=>x.id===d))throw Error('Такой версии нет в списке.');
        await selectVersion(d);info();return 'Выбран профиль «'+profile().title+'».';
      case 'download':
        await api.catalogInstall(d.mc,d.type);Object.assign(state,await api.getState());renderVersions();info();return 'Файлы версии '+d.mc+' установлены.';
      case 'launch':
        go('home');await launch();return '';
      case 'nick':
        await useNick(d);if(state.account?.name!==d)throw Error('Проверь ник в разделе аккаунта.');return 'Текущий офлайн-ник — '+d+'.';
      case 'bind':{
        const list=[...(now.binds||[])];
        if(list.some(x=>x.code===d.code))throw Error('Эта клавиша уже занята. Измени назначение в разделе «Бинды».');
        list.push(d);await api.setState({binds:list});state.binds=list;renderBinds();return 'Клавиша '+d.key+' назначена.';
      }
      case 'cosmetic':{
        const next={...(await api.getCosmetic()),...d};
        await api.setCosmetic(next);cos=next;state.settings.cosmetic={...next};renderCosmetics();return 'Косметика обновлена.';
      }
      case 'crosshair':{
        const old=await api.getCrosshair(),next={...CH_DEFAULT,...(old?.length!=null?old:{}),...d};
        clearTimeout(chSaveT);await api.setCrosshair(next);ch=next;renderCrosshair();return 'Настройки прицела сохранены.';
      }
      case 'module':
        if(!gameBusy())throw Error('Открой мир Minecraft и повтори запрос.');
        for(const [name,key,value] of d)api.gameSet(name,key,value);
        return 'Передал параметры в игру. Результат можно посмотреть в меню модулей.';
      default:throw Error('Эта команда недоступна.');
    }
  }
  // Храним только последние задачи текущего диалога в памяти окна.
  function renderTasks(){
    const list=$a('.ai-tasks');
    list.replaceChildren();list.hidden=!tasks.length;
    if(!tasks.length)return;
    const heading=el(list,'div','ai-task-head','Задачи');
    el(heading,'span','',String(tasks.length));
    const group=el(list,'div','ai-task-list');
    for(const task of tasks){
      const row=button(group,'',()=>{
        if(task.anchor.isConnected)task.anchor.scrollIntoView({block:'nearest',behavior:'smooth'});
      },'ai-task');
      row.title=task.title;row.dataset.phase=task.phase;
      el(row,'span','',task.title);
      el(row,'small','',({waiting:'Ждёт подтверждения',writing:'Выполняется',done:'Выполнено',failed:'Ошибка',cancelled:'Отменено'})[task.phase]);
    }
  }
  function track(source,root,op){
    const task={title:source.query||op.label,phase:'waiting',anchor:root};
    tasks.unshift(task);
    if(tasks.length>6)tasks.pop();
    renderTasks();
    return task;
  }
  function clearLive(phase='cancelled'){
    if(!live)return;
    const {bar,task}=live;
    for(const b of bar.querySelectorAll('button'))b.disabled=true;
    task.phase=phase;live=null;renderTasks();
  }
  function working(on){
    active=on;
    const btn=$a('#aiForm button');
    if(btn)btn.disabled=on;
    const root=$a('#aiLog');
    if(root)root.setAttribute('aria-busy',String(on));
    $a('.ai-new').disabled=on;
  }
  function drawPreview(root,rows,note){
    const box=el(root,'div','ai-diff');
    const table=el(box,'table');
    table.setAttribute('aria-label','Предпросмотр изменений');
    const heading=el(el(table,'thead'),'tr');
    for(const label of ['Параметр','Сейчас','После'])el(heading,'th','',label);
    const body=el(table,'tbody');
    for(const row of rows){
      const tr=el(body,'tr');
      for(const field of row)el(tr,'td','',field);
    }
    if(note)el(box,'div','ai-note',note);
  }
  function gameReply(plan,source){
    const g=source.glass;
    if(!g)return HitIntent.choice(source.error||'Для оформления выбери встроенный профиль Fabric и включи «Визуалы».',HitIntent.route(['page','versions']));
    if(!g.ready)return HitIntent.choice('Игра открыта, но ещё не подтвердила доступ к настройкам. Войди в мир с включёнными визуалами Hit и повтори запрос.',HitIntent.ask(source.query));
    if(!Object.keys(plan.changes).length)return HitIntent.choice(plan.answer);
    const rows=HitGameIntent.rows(g.values,plan.changes);
    const note=g.running?'Игра открыта. Дождись подтверждения от Hit.':'Игра закрыта. Сохраню параметры в профиле для следующего запуска.';
    return {text:plan.answer,rows,note,buttons:[{kind:'live',label:'Применить в игре',data:plan.changes}]};
  }
  function show(reply,source){
    const root=say(reply.text);
    if(reply.rows?.length)drawPreview(root,reply.rows,reply.note);
    const bar=el(root,'div','ai-replies');
    for(const op of reply.buttons||[]){
      if(op.kind==='route'){
        const b=button(bar,op.label,()=>navigate(op.data),'ai-act ai-jump');
        b.append(icon('go'));
      }else if(op.kind==='ask')button(bar,op.label,()=>send(op.data));
      else{
        clearLive();
        const task=track(source,root,op);
        live={bar,task,op,source};
        button(bar,op.label,async()=>{
          if(active||live?.bar!==bar)return;
          clearLive('writing');working(true);
          const line=say(op.kind==='live'&&source.glass.running?'Жду подтверждения от игры…':'Выполняю…');mirror=line.querySelector('p');
          try{
            const done=await execute(op,source);
            if(done)mirror.textContent=done;else line.remove();
            task.phase='done';
            if(op.kind==='live'){
              const applied=lastChange;
              button(el(line,'div','ai-replies'),'Вернуть как было',()=>send('Верни предыдущие значения',applied),'ai-act ai-undo');
            }
          }catch(e){
            line.remove();task.phase='failed';
            const error=issue(e);
            if(source.query&&op.kind==='live'&&!source.undo)button(el(error,'div','ai-replies'),'Обновить предпросмотр',()=>send(source.query),'ai-act ai-retry');
          }
          finally{working(false);mirror=null;renderTasks();scroll();}
        },'ai-act ai-yes');
        button(bar,'Отмена',()=>{if(live?.bar===bar){clearLive();say('Отменено. Ничего не изменилось.');}},'ai-act ai-cancel');
      }
    }
    scroll();
  }
  async function answer(clean,data){
    memory.profile=data.ctx;
    if(data.undo){
      const old=data.undo;
      if(old.id!==data.glass?.id||Object.keys(old.after).some(k=>data.glass.values[k]!==old.after[k]))
        return HitIntent.choice('Профиль или его настройки изменились. Я не стал перезаписывать новые значения. Запроси их ещё раз.');
      return gameReply(HitGameIntent.proposal(data.glass.values,old.before,'Можно вернуть предыдущие значения.'),data);
    }
    const plan=HitGameIntent.inspect(clean,data.ctx.glass,memory);
    if(plan){
      if(memory.topic)prev=memory.topic;
      if(plan.preview||plan.answer.startsWith('Параметры уже настроены')||plan.answer.startsWith('Не удалось прочитать настройки Hit'))return gameReply(plan,data);
      return HitIntent.choice(plan.answer);
    }
    const reply=await infer(clean,data.ctx,prev);
    if(reply.topic){prev=reply.topic;HitGameIntent.remember(memory,prev);}
    memory.lastAnswer=reply.text;
    const op=reply.buttons.find(o=>!['route','ask'].includes(o.kind));
    if(op?.kind==='glass'||op?.kind==='glassPreset'){
      if(!data.glass)return gameReply(null,data);
      const changes=op.kind==='glassPreset'?GlassConfig.preset(op.data):op.data;
      return gameReply(HitGameIntent.proposal(data.glass.values,changes),data);
    }
    if(op?.kind==='settings'){
      const changed=Object.fromEntries(Object.entries(op.data).filter(([k,v])=>v!==data.ctx.settings[k]));
      if(!Object.keys(changed).length)return HitIntent.choice('В профиле уже заданы эти настройки.');
      op.data=changed;
      reply.rows=HitIntent.diff(data.ctx.settings,changed);
      reply.text='Предлагаю изменить настройки лаунчера.';
      reply.note='Изменения вступят в силу при следующем запуске.'+
        (changed.deathMarks===false?' Старые метки смерти Xaero могут быть удалены.':'')+
        (changed.shaders&&!(changed.visuals??data.ctx.settings.visuals)?' Для шейдеров также понадобятся визуалы.':'');
    }
    return reply;
  }
  async function send(text,undo=null){
    if(active||!text?.trim())return;
    if(text.trim().length>600){say('Сократи запрос до 600 символов, чтобы я учёл его целиком.');return;}
    const clean=scrub(text.trim());
    if(!clean){say('Не отправляй пароли, ключи или токены. Спроси ещё раз без личных данных.');return;}
    const normalized=HitIntent.clean(clean).replace(/[.!]+$/,'');
    say(clean,true);
    if(live&&/^(?:да|согласен|хорошо|применяй|давай|примени|подтверждаю|ок)$/.test(normalized)){
      say('Для подтверждения нажми «'+live.op.label+'» под предложением.');return;
    }
    if(live&&/^(?:нет|отмена|отмени|отставить|отмени задачу|не надо|не применяй|не меняй|ничего не меняй|стоп|передумал[а]?)$/.test(normalized)){
      clearLive();say('Отменено. Ничего не изменилось.');return;
    }
    clearLive();working(true);
    const line=say('Сверяю с профилем…');line.classList.add('ai-thinking');
    try{
      const data=await context();
      data.query=clean;
      data.undo=undo||(/^(?:верни (?:предыдущие значения|как было)|откати|отмени (?:последнее изменение|изменения))$/.test(normalized)?lastChange:null);
      const reply=await answer(clean,data);
      if(reply.lookup){
        if(data.ctx.version.loader!=='fabric')throw Error('Выбери Fabric для установки модов.');
        const search=await api.modsSearch(reply.lookup,0);
        const hit=search?.hits?.find(x=>x.slug?.toLowerCase()===reply.lookup)||search?.hits?.[0];
        if(!hit)throw Error('Такого мода для выбранной версии нет.');
        if(HitIntent.cheat.test(hit.title+' '+hit.slug+' '+hit.desc))throw Error('Для этого мода автоматическая установка недоступна.');
        const id=hit.id||hit.project_id;
        if(!/^[a-zA-Z0-9_-]+$/.test(id||''))throw Error('Нет идентификатора мода.');
        reply.text='Установить «'+hit.title+'» с Modrinth для '+data.ctx.version.mc+'?\n'+String(hit.desc||'').slice(0,180);
        reply.buttons=[{kind:'mod',label:'Установить',data:{id}}];
      }
      const pack=reply.buttons.find(o=>o.kind==='pack');
      if(pack){
        const list=(await api.packList()).find(o=>o.kind===pack.data.kind);
        if(!list)throw Error('Этот набор недоступен.');
        reply.text+='\n\n'+list.title+' · '+[...list.mods,...pack.data.extra].join(', ');
      }
      line.remove();show(reply,data);
      if(reply.open)navigate(reply.open);
    }catch(e){line.remove();issue(e);}
    finally{working(false);scroll();}
  }
  function info(){
    if(!state||!$a('.ai-summary'))return;
    const values=$a('.ai-summary');values.replaceChildren();
    const v=profile(),s=state.settings;
    el(values,'div','ai-over','Текущий профиль');
    const title=el(values,'h3','ai-version');title.append(icon('cube'));
    el(title,'span','',v.pack?v.title:((v.loader==='fabric'?'Fabric ':'')+(v.mc||v.title||'—')));
    for(const [name,detail] of [['Память',s.ram+' ГБ'],['Визуалы',s.visuals?'Вкл.':'Выкл.'],['Шейдеры',s.shaders?'Вкл.':'Выкл.'],['FPS Boost',({on:'Вкл.',off:'Выкл.',auto:'Авто'})[s.fpsBoost]||'Авто']]){
      const row=el(values,'div','ai-data');el(row,'span','',name);el(row,'b','',detail);
    }
    const jump=button(values,'Открыть настройки',()=>go('settings'),'ai-config');jump.append(icon('go'));
    const packs=$a('#aiPacks');packs.replaceChildren();
    const list=state.versions.filter(v=>v.pack);
    if(!list.length){el(packs,'p','', 'Подбери моды под свою игру.');}
    for(const p of list){
      const row=el(packs,'div','ai-pack');
      const select=button(row,p.title,async()=>{if(!active){await selectVersion(p.id);info();}},p.id===state.selected?'ai-picked':'');
      select.title=p.title;
      const close=button(row,'×',async()=>{if(!active){clearLive();show(HitIntent.choice('Убрать «'+p.title+'» из списка?',{kind:'removePack',label:'Убрать',data:p.id}),await context());}});
      close.title='Убрать из списка';
    }
    const create=button(packs,'Подобрать сборку',()=>send('Какие сборки доступны?'),'ai-config');create.append(icon('plus'));
  }
  function reset(){
    if(active)return;
    prev='';memory={};lastChange=null;clearLive();tasks.length=0;renderTasks();
    const log=$a('#aiLog');log.replaceChildren();
    const hello=el(log,'div','ai-welcome');
    el(hello,'span','ai-gem').append(icon('star'));
    el(hello,'h3','', 'С чего начнём?');
    el(hello,'p','', 'Можно задать вопрос или поменять сразу несколько настроек игры.');
    const items=el(hello,'div','ai-examples');
    for(const [symbol,label,prompt] of [
      ['blade','Мастерская меча','Как открыть конструктор мечей?'],['glass','Настроить стекло','Сделай интерфейс синим и поставь прозрачность 40%'],
      ['pulse','Поднять FPS','Как поднять FPS?'],['focus','Настроить карту','Включи мини-карту справа вверху, сделай её размер 110% и отключи след']]){
      const b=button(items,label,()=>send(prompt),'ai-example');b.prepend(icon(symbol));b.append(icon('go'));
    }
    $a('#aiText').value='';
  }
  let inited=false;
  window.initAssistant=()=>{
    if(inited||!state||(typeof hasGame==='function'&&!hasGame()))return;
    inited=true;
    const heading=$a('.page-title');heading.replaceChildren();
    el(heading,'span','', 'Помощник Hit');
    el(heading,'span','ai-mode',mode);
    const add=button(heading,'Новый диалог',()=>{reset();$a('#aiText').focus();},'ai-new');add.prepend(icon('plus'));
    const form=$a('#aiForm'),input=$a('#aiText'),sendButton=form.querySelector('button');
    input.maxLength=600;input.placeholder='Спроси про игру или попроси изменить настройки…';input.setAttribute('aria-label','Вопрос помощнику');
    sendButton.replaceChildren(icon('send'));sendButton.title='Отправить';sendButton.setAttribute('aria-label','Отправить');
    form.onsubmit=e=>{e.preventDefault();if(active||!input.value.trim())return;const text=input.value;input.value='';send(text);};
    const log=$a('#aiLog');log.setAttribute('role','log');log.setAttribute('aria-live','polite');
    const side=$a('.ai-side');side.lastElementChild.remove();
    side.prepend(el(null,'div','panel ai-tasks'),el(null,'div','panel ai-summary'));
    const chips=$a('#aiChips');chips.replaceChildren();
    for(const [name,prompt] of [['Мои настройки','Что сейчас включено?'],['Метка на карте','Как поставить метку на мини-карте?'],['Снизить пинг','Как снизить пинг?'],['Игра вылетает','Игра вылетает'],['Эффекты удара','Как настроить эффект попадания?']]){
      button(chips,name,()=>send(prompt),'ai-chip');
    }
    reset();info();
    const refresh=()=>{prepare();info();requestAnimationFrame(()=>{if(panel.classList.contains('active')){scroll();input.focus({preventScroll:true});}});};
    window.addEventListener('mog:page',ev=>{if(ev.detail==='assistant')refresh();});
    if(panel.classList.contains('active'))refresh();
    window.HitAssistant={ask(text){go('assistant');return send(text);},ready:()=>online,thread:()=>worker?'worker':'main'};
  };
  api.onStatus?.(d=>{if(mirror&&d?.text?.startsWith('Помощник собирает'))mirror.textContent=d.text;});
  let bridgeQueue=Promise.resolve();
  api.onBridge?.(g=>{
    for(const cmd of Array.isArray(g?.cmd)?g.cmd:[]){
      if(typeof cmd!=='string'||!cmd.startsWith('ai:'))continue;
      // Игровой мост читает ответы. Изменения подтверждаются в самом лаунчере.
      bridgeQueue=bridgeQueue.then(async()=>{
        const question=scrub(cmd.slice(3).trim());
        if(!question)return api.bridgeAi({t:'Напиши вопрос без паролей и ключей.',a:[]});
        const {ctx}=await context();
        const r=await infer(question,ctx,gamePrev);if(r.topic)gamePrev=r.topic;
        const changes=r.lookup||r.buttons.some(o=>!['ask','route'].includes(o.kind));
        api.bridgeAi({t:(changes?'Для изменения открой «Помощник» в лаунчере и подтверди действие. ':'' )+(r.lookup?'':r.text),a:r.buttons.filter(o=>o.kind==='ask').map(o=>[o.label,o.data]).slice(0,3)});
      }).catch(()=>api.bridgeAi({t:'Не получилось прочитать профиль. Открой помощника в лаунчере.',a:[]}));
    }
  });
  if(state&&(typeof hasGame!=='function'||hasGame()))window.initAssistant();
})();
