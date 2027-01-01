'use strict';
const defaultsToast = api.hitDefaults;
const cloneHit = o => structuredClone(o);
function restoreToast() {
  try { return HitConfig.validateToast(JSON.parse(localStorage.hitToast),defaultsToast); }
  catch { return cloneHit(defaultsToast); }
}
const hitToasts = new HitToasts(document.getElementById('hit-stack'),restoreToast());

class SettingsOverlay {
  constructor() {
    this.el=document.getElementById('hit-studio');
    this.el.innerHTML=`
      <section role="dialog" aria-modal="true" aria-labelledby="hg-heading" tabindex="-1">
        <aside class="hg-rail"><strong><i class="hg-emblem"></i>Hit Studio</strong><div class="hg-kicker">НАСТРОЙКИ</div><nav aria-label="Разделы студии"></nav><button class="hs-help" type="button"><svg viewBox="0 0 24 24"><path d="M3 10v4m4-8v12m5-15v18m5-14v10m4-7v4"/></svg>Помощник</button><div class="hg-foot">Закрыть <kbd>Esc</kbd></div></aside>
        <header><span id="hg-heading"></span><div class="hg-gap"></div><button aria-label="Закрыть" id="hs-close" type="button"><svg aria-hidden="true" viewBox="0 0 24 24"><path d="M6 6 18 18 M6 18 18 6"/></svg></button></header>
        <main></main><footer></footer>
      </section>`;
    if(typeof ICO!=='undefined')this.el.querySelector('.hs-help').innerHTML=ICO.bot+'Помощник';
    this.el.querySelector('.hs-help').append(HitGlass.icon('Перейти'));
    this.box=this.el.querySelector('main');
    this.nav=this.el.querySelector('nav');
    this.actions=this.el.querySelector('footer');
    this.dialog=this.el.querySelector('section');
    this.app=document.querySelector('.app');
    this.el.onclick=e=>{if(e.target===this.el||e.target.closest('#hs-close'))this.close();};
    // Навигация не зависит от данных вкладки. Сохраняем элементы, фокус и обработчики.
    this.sections=new Map();
    for(const t of ['Оформление','PvP · CFG','Уведомления','Ресурс-паки','Профили','Лаунчер','Сезон']){
      const n=this.btn(t,()=>{if(this.tab!==t){this.tab=t;this.render();}},false,this.nav);
      n.prepend(HitGlass.icon(t));
      this.sections.set(t,n);
    }
    document.addEventListener('keydown',e=>{
      if(e.code!=='ShiftRight')this.shiftPending=false;
      if(e.code!=='ShiftRight'&&e.key!=='Escape')return;
      if(e.repeat || e.isComposing || document.querySelector('#licGate,#licAdm'))return;
      if(e.code==='ShiftRight' && this.el.hidden && document.querySelector('#page-assistant.active')) {
        if(e.ctrlKey||e.altKey||e.metaKey)return;
        this.shiftPending=true;
        return;
      }
      if(e.key==='Escape' && HitGlass.visible()){HitGlass.stop();return;}
      if(e.key==='Escape' && !this.el.hidden){e.preventDefault();e.stopImmediatePropagation();const dismiss=this.el.querySelector('.np-dismiss');if(dismiss)dismiss.click();else this.close();}
      if(e.code!=='ShiftRight'||e.ctrlKey||e.altKey||e.metaKey||e.target.closest?.('input:not([type=checkbox],[type=range],[type=color]),textarea,[contenteditable=true]'))return;
      if(HitGlass.visible())return;
      e.preventDefault();e.stopImmediatePropagation();
      if(this.el.hidden)this.open();else this.close();
    },true);
    document.addEventListener('keyup',e=>{
      if(e.code!=='ShiftRight'||!this.shiftPending)return;
      this.shiftPending=false;
      if(this.el.hidden&&document.querySelector('#page-assistant.active')){
        e.preventDefault();e.stopImmediatePropagation();go('home');
      }
    },true);
    window.addEventListener('blur',()=>{this.shiftPending=false;});
    this.el.querySelector('.hs-help').onclick=()=>{this.close();go('assistant');requestAnimationFrame(()=>document.querySelector('#page-assistant textarea,#page-assistant input')?.focus());};
    this.tab='Оформление';
    this.type='success';
    this.cfg=HitConfig.scene('glass');

    document.getElementById('hs-open').onclick=()=>this.open();
    const packs = document.getElementById('rp-open');
    if(packs) packs.onclick=()=>{this.tab='Ресурс-паки';this.open();};
  }
  open() {
    if(document.querySelector('#licGate,#licAdm'))return;
    if(!this.el.hidden){if(this.current!==this.tab)this.render();return;}
    this.last=document.activeElement;
    // Подготавливаем содержимое под hidden. Первый кадр видит уже собранную панель.
    HitGlass.prepare(this.el);
    this.render();
    this.app.inert=true;
    this.app.classList.add('hs-covered');
    this.el.hidden=false;
    this.focusFrame=requestAnimationFrame(()=>{
      if(!this.el.hidden&&!this.el.contains(document.activeElement))this.dialog.focus({preventScroll:true});
    });
  }
  release() {
    this.northEnd?.();this.northEnd=null;
    this.glassEnd?.();this.glassEnd=null;
    this.noticeEnd?.();this.noticeEnd=null;
  }
  close() {
    if(this.el.hidden)return;
    cancelAnimationFrame(this.focusFrame);
    this.el.hidden=true;
    this.release();
    for(const input of this.el.querySelectorAll('input[type=password]'))input.value='';
    this.app.classList.remove('hs-covered');
    this.app.inert=false;
    hitToasts.close('preview');
    if(this.last?.isConnected&&this.last!==document.body)this.last.focus({preventScroll:true});
    this.last=null;
  }
  node(tag,parent,text) {
    const n=document.createElement(tag);parent.append(n);
    if(text!=null)n.textContent=text;
    return n;
  }
  btn(label,fn,active=false,parent=this.actions) {
    const b=this.node('button',parent,label);
    if(active)b.className='sel';
    b.onclick=async()=>{try{await fn();}catch(e){hitToasts.show(e.message,'error');}};
    return b;
  }
  render() {
    this.release();
    const previous=this.sections.get(this.current);
    const next=this.sections.get(this.tab);
    if(previous!==next){
      previous?.classList.remove('sel');
      previous?.removeAttribute('aria-current');
      next?.classList.add('sel');
      next?.setAttribute('aria-current','page');
      this.el.querySelector('#hg-heading').textContent=this.tab;
      this.el.classList.toggle('north-page',this.tab==='Сезон');
      this.el.classList.toggle('glass-page',this.tab==='Оформление');
      this.current=this.tab;
    }
    // Не читаем размеры между массовыми изменениями DOM.
    if(!this.el.hidden)this.box.scrollTop=0;
    this.box.replaceChildren();this.actions.replaceChildren();
    if(this.tab==='Оформление')HitGlass.render(this);
    if(this.tab==='Сезон')renderNorth(this);
    if(this.tab==='Уведомления')this.notifications();
    if(this.tab==='PvP · CFG')this.profiles();
    if(this.tab==='Ресурс-паки')renderResourcePacks(this);
    if(this.tab==='Профили')this.transfer();
    if(this.tab==='Лаунчер')this.pages();
  }
  group(title) {
    const g=this.node('div',this.box);
    g.className='hs-group';
    this.node('h3',g,title);
    return g;
  }
  control(g,o,k,name,rule,change) {
    const row=this.node('label',g);
    this.node('span',row,name);
    const select=Array.isArray(rule)&&typeof rule[0]==='string';
    const field=this.node(select?'select':'input',row);
    const number=Array.isArray(rule)&&!select;
    const names={priority:'По приоритету',fifo:'По очереди',latest:'Сначала новые','top-right':'Справа сверху',
      'bottom-right':'Справа снизу','top-left':'Слева сверху','bottom-left':'Слева снизу',center:'По центру',
      balanced:'Сумерки',beauty:'Аврора',low:'Графит',custom:'Без смены',off:'Выкл.',glow:'Сияние',rim:'Край модели',pulse:'Пульс',rainbow:'Радуга',palette:'Два цвета',
      vanilla:'Обычный',arc:'Дуга',cut:'Срез',lift:'Восходящий'};
    if(select)for(const v of rule)this.node('option',field,names[v]||v).value=v;
    else if(number) {
      field.type='range'; [field.min,field.max,field.step]=rule;
    } else if(rule==='bool')field.type='checkbox';
    else if(rule==='color')field.type='color';
    else field.maxLength=rule==='key'?14:36;
    field.value=o[k];field.checked=!!o[k];
    const value=number?this.node('output',row,o[k]):null;
    const track=()=>field.style.setProperty('--level',100*(field.value-field.min)/(field.max-field.min)+'%');
    if(number)track();
    field.oninput=()=>{
      if(number)track();
      o[k]=number?Number(field.value):rule==='bool'?field.checked:field.value;
      if(number)value.textContent=o[k];
      change?.(number||rule==='color');
    };
  }
  notifications() {
    const c=hitToasts.c;
    let scheduled=0;
    const flush=(preview=true)=>{
      clearTimeout(scheduled);scheduled=0;
      HitConfig.validateToast(c,defaultsToast);
      localStorage.hitToast=JSON.stringify(c);
      hitToasts.configure(c);
      if(preview)this.preview();
    };
    const save=(drag=false)=>{
      if(!drag){flush();return;}
      clearTimeout(scheduled);
      scheduled=setTimeout(flush,72);
    };
    this.noticeEnd=()=>{if(scheduled)flush(false);};
    const bar=this.node('div',this.box);bar.className='hs-strip';
    for(const [id,title] of Object.entries({minimal:'Минимал',neon:'Неон',glass:'Стекло',retro:'Ретро'}))
      this.btn(title,()=>{
        Object.assign(c,cloneHit(defaultsToast),HitConfig.presets[id],{preset:id,colors:c.colors,position:c.position});
        save();this.render();
      },c.preset===id,bar);
    const labels=['Позиция','Ширина','Высота мин.','Отступ внутри','От края','Интервал','Скругление',
      'Показ, мс','Задержка, мс','Скорость','Кривая','Шрифт','Кегль','Насыщенность','Размытие','Плотность фона','Свечение','На экране','Очередь'];
    let group;
    Object.entries(HitConfig.notices).forEach(([k,rule],i)=>{
      if([0,7,11,14].includes(i))group=this.group(({0:'Расположение',7:'Движение',11:'Текст',14:'Стекло и очередь'})[i]);
      this.control(group,c,k,labels[i],rule,save);
    });
    const types=this.node('div',this.box);types.className='hs-strip';
    Object.keys(c.colors).forEach((t,i)=>this.btn(['Успех','Ошибка','Инфо','Внимание','Загрузка','Прогресс'][i],()=>{
      const y=this.box.scrollTop;
      this.type=t;this.render();this.box.scrollTop=y;this.preview();
    },t===this.type,types));
    group=this.group('Палитра');
    ['Фон','Текст','Иконка','Рамка','Акцент','Тень'].forEach((name,i)=>this.control(group,c.colors[this.type],i,name,'color',save));
    this.btn('Сбросить',()=>{Object.assign(c,cloneHit(defaultsToast));save();this.render();});
    this.btn('Загрузить JSON',async()=>{
      const next=await api.studio('import');
      if(next){Object.assign(c,HitConfig.validateToast(next,defaultsToast));save();this.render();}
    });
    this.btn('Экспорт JSON',()=>api.studio('exportToast',c));
    this.btn('Показать пример',()=>{hitToasts.close('preview');this.preview();},true);
  }
  preview() {
    const msg={success:'Профиль «Лёд» сохранён',warning:'Клавиша уже назначена',error:'Не удалось загрузить файл',
      info:'Файл профиля выбран',loading:'Проверяем ресурсы',progress:'Загрузка Fabric'};
    hitToasts.show(msg[this.type],this.type,'preview',this.type==='progress'?.68:null);
  }
  profiles() {
    const gallery=this.node('div',this.box);gallery.className='hs-scenes';
    for(const [id,title,caption] of [['glass','Стекло','Лёд · плавная дуга'],['balanced','Баланс','Сумерки · иней'],['beauty','Аврора','Сияние · кометы'],['low','Графит','Лёгкие эффекты']]){
      const active=(this.cfg.visuals.scene==='beauty'&&this.cfg.misc.name==='Стекло'?'glass':this.cfg.visuals.scene)===id;
      const b=this.btn('',()=>{this.cfg=HitConfig.scene(id);this.render();},active,gallery);
      b.dataset.scene=id;b.setAttribute('aria-pressed',String(active));
      this.node('span',b,title);
      this.node('small',b,caption);
    }
    const notes=this.node('div',this.box);notes.className='hs-swatch';
    const paint=()=>{
      const {hueA,hueB,particle}=this.cfg.visuals;
      notes.style.background='linear-gradient(110deg,hsl('+hueA+' 44% 17%),hsl('+hueB+' 42% 13%))';
      notes.style.borderLeft='5px solid '+particle;
      notes.textContent=this.cfg.misc.name+(this.cfg.misc.visualOnly?'   ·   ':'   ·   FOV '+this.cfg.combat.fov+'°   ·   ')+({vanilla:'Обычный',arc:'Дуга',cut:'Срез',lift:'Восходящий'})[this.cfg.combat.swing]+'   /   '+({off:'Выкл.',glow:'Сияние',rim:'Край модели',pulse:'Пульс',rainbow:'Радуга',palette:'Два цвета'})[this.cfg.visuals.shimmer];
    };
    paint();
    const mode=this.node('label',this.box);mode.className='hs-visual-only';
    const only=this.node('input',mode);only.type='checkbox';only.checked=this.cfg.misc.visualOnly;
    only.onchange=()=>{this.cfg.misc.visualOnly=only.checked;this.render();};
    this.node('span',mode,'Только оформление · сохранить управление, FOV, расположение HUD и паки');
    const labels={
      combat:['Удар и обзор','Чувствительность','Поле зрения','Движение меча','Скорость','Плавность'],
      movement:['Клавиши Minecraft','Прыжок','Бег','Красться','Вперёд'],
      visuals:['Оформление','Переливание','Тон A','Тон B','Частота','Интенсивность','Цвет искр','Пак Aura (0 выкл.)','След меча','Вспышка','Качание руки','Атмосфера'],
      hud:['HUD · водяной знак','Привязка','По X','По Y','Масштаб'],misc:['Профиль','Название']};
    for(const [id,fields] of Object.entries(HitConfig.fields)){
      const onlyStyle=this.cfg.misc.visualOnly;
      if(onlyStyle&&['movement','hud'].includes(id))continue;
      const g=this.group(labels[id][0]);
      Object.entries(fields).forEach(([k,r],i)=>{
        if(k==='visualOnly'||(onlyStyle&&['sensitivity','fov','pack'].includes(k)))return;
        this.control(g,this.cfg[id],k,labels[id][i+1],r,k==='scene'?()=>this.render():paint);
      });
      if(id==='combat'&&onlyStyle){
        const scene=this.cfg.visuals.scene;
        const desc={balanced:'Сумерки · звёзды и холодная дымка. 10 искр инея на 480 мс, голубой круг прыжка, звук аметиста.',beauty:'Аврора · полярная лента и звёзды. До 4 комет на 700 мс, радужный круг инея, колокольчик.',low:'Графит · мягкий градиент. 5 искр на 320 мс, один тонкий круг, короткий клик.',custom:'Текущая атмосфера останется без изменений.'};
        this.node('p',g,desc[scene]);
        this.node('p',g,'Для неба Hit отключи внешний шейдерпак. Время и погода остаются игровыми.');
      }
    }
    let saved=[];
    try{saved=JSON.parse(localStorage.hitProfiles||'[]').map(HitConfig.validate);}catch{hitToasts.show('Часть профилей повреждена. Проверь импорт.','warning');}
    const strip=this.node('div',this.box);strip.className='hs-strip';
    for(const p of saved)this.btn(p.misc.name,()=>{this.cfg=cloneHit(p);this.render();},false,strip);
    this.btn('Импорт',async()=>{
      const raw=await api.studio('import');
      if(raw){this.cfg=HitConfig.validate(raw);this.render();hitToasts.show('Проверь настройки и нажми «Применить»');}
    });
    this.btn('Экспорт',()=>api.studio('export',HitConfig.validate(this.cfg)));
    this.btn('Сохранить',()=>{
      HitConfig.validate(this.cfg);
      localStorage.hitProfiles=JSON.stringify([this.cfg,...saved.filter(p=>p.misc.name!==this.cfg.misc.name)].slice(0,40));
      this.render();hitToasts.show('Профиль сохранён','success');
    });
    this.btn('Применить',async()=>{
      const result=await api.studio('apply',HitConfig.validate(this.cfg));
      hitToasts.show('CFG записан для '+result+'. Проверка клавиш в игре.','success');
    },true);
  }
  transfer() {
    const g=this.group('Перенос профилей');
    this.node('p',g,'Выбери папку лаунчера или экземпляра. Переносим имена и поддерживаемые версии. Для сетевой учётной записи войди заново. Токены и пароли не переносятся.');
    this.btn('Выбрать папку',async()=>{
      const preview=await api.studio('scan');
      if(!preview)return;
      this.render();
      const list=this.group('Найдено');
      this.node('p',list,[...preview.names,...preview.versions.map(v=>v.title)].join('  ·  ')||'Поддерживаемых профилей нет');
      if(preview.names.length+preview.versions.length)this.btn('Добавить',async()=>{
        await api.studio('accept');Object.assign(state,await api.getState());renderAccount();renderVersions();
        hitToasts.show('Профили добавлены','success');this.render();
      },true);
    });
    this.btn('Экспорт .minecraft',async()=>{if(await api.studio('exportProfiles'))hitToasts.show('Профили Vanilla экспортированы','success');});
    const login=this.group('Вход в игру');
    const signIn=async(id,credentials)=>{
      state.account=await api.hitLogin(id,credentials);
      renderAccount();this.close();hitToasts.show('Вход выполнен','success');
    };
    this.btn('Microsoft · код устройства',()=>signIn('device'),false,login);
    this.btn('Войти через Microsoft',()=>{this.close();document.getElementById('msLogin').click();},false,login);
    this.node('p',login,'Данные для входа на альтернативный сервер. Не используй пароль Microsoft.');
    const form=this.node('div',login);
    const provider=this.node('select',form);
    this.node('option',provider,'Ely.by').value='ely';
    const host=this.node('p',form,'authserver.ely.by');
    api.hitProvider().then(p=>{
      if(!p.ygg)return;
      this.node('option',provider,'Yggdrasil').value='ygg';
      provider.onchange=()=>{host.textContent=provider.value==='ely'?'authserver.ely.by':p.ygg;password.value='';};
    }).catch(e=>hitToasts.show(e.message,'error'));
    const user=this.node('input',form);user.placeholder='Логин';
    const password=this.node('input',form);password.type='password';password.placeholder='Пароль';password.autocomplete='off';
    this.btn('Войти',async()=>{
      if(!password.value||!user.value.trim())throw Error('Заполни логин и пароль выбранного сервиса');
      const c={username:user.value.trim(),password:password.value};password.value='';
      await signIn(provider.value,c);
    },true,form);
  }
  pages() {
    const g=this.group('Разделы Hit Launcher');
    for(const [id,name] of Object.entries({launch:'Параметры запуска',binds:'Управление',mods:'Моды',account:'Аккаунты',visuals:'Визуалы',music:'Музыка',voice:'Звук и голос',play:'Серверы',news:'Новости'}))
      this.btn(name,()=>{this.close();go(id);},false,g);
    const java=this.group('Java для выбранной версии');
    this.control(java,state.settings,'discord','Показывать игру в Discord при запуске','bool',()=>api.setState({settings:state.settings}));
    const slot=this.node('input',java);
    slot.placeholder='Имя подпапки · пусто для исходной';
    this.node('p',java,'Отдельная папка для этой версии. Миры и моды остаются в прежней папке.');
    const args=this.node('input',java);
    args.placeholder='Параметры JVM';
    this.node('p',java,'Допустимы -XX:ActiveProcessorCount=4, -XX:ParallelGCThreads=2 и -XX:+UseStringDeduplication через пробел.');
    const commit=this.btn('Сохранить параметры запуска',async()=>{
      const dest=await api.studio('setRuntime',{slot:slot.value.trim(),args:args.value});
      Object.assign(state,await api.getState());renderVersions();
      hitToasts.show('Папка игры · '+dest,'success');
    },false,java);
    commit.disabled=true;
    api.studio('runtime').then(v=>{slot.value=v.slot;args.value=v.args;commit.disabled=false;})
      .catch(e=>hitToasts.show(e.message,'error'));
    const store=this.group('CurseForge');
    const query=this.node('input',store);query.placeholder='Название';
    const list=this.node('div',store);
    const search=async op=>{
      list.replaceChildren();
      const items=await api.hitCurse(op,query.value);
      if(!items.length)this.node('p',list,'Для этой версии ничего не найдено');
      for(const row of items){
        const line=this.node('p',list,row.name+' ');
        if(op==='search')this.btn('Установить',async()=>{hitToasts.show(await api.hitCurse('install',row.id),'success');},false,line);
        else if(row.url)this.btn('Открыть',()=>api.openUrl(row.url),false,line);
      }
    };
    this.btn('Моды',()=>search('search'),false,store);
    this.btn('Сборки',()=>search('packs'),false,store);
    this.btn('Выбрать Java',async()=>{const p=await api.studio('java');if(p)hitToasts.show(p,'success');},false,java);
    this.btn('Автовыбор',async()=>{await api.studio('autoJava');hitToasts.show('Автовыбор Java включён');},false,java);
  }
}
const hitStudio=new SettingsOverlay();
window.addEventListener('dragover',e=>e.preventDefault());
window.addEventListener('drop',async e=>{
  e.preventDefault();
  for(const file of e.dataTransfer.files){
    try{if(await api.dropMod(file)){hitToasts.show('Мод добавлен','success');if(document.querySelector('#page-mods.active'))loadMods();}}
    catch(err){hitToasts.show(err.message,'error');}
  }
});
