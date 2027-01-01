'use strict';
// Один разбор для окна лаунчера и локального диалога в игре.
// Здесь нет доступа к IPC, записи профиля или выполнению команд пользователя.
((global)=>{
  const node=typeof module!=='undefined'&&typeof window==='undefined';
  const config=node?require('./glass-config'):GlassConfig;
  const engine=node?require('./ai-engine'):HitIntent;
  const {ranges,preset,validate}=config;
  const labels={
    accent:'Цвет интерфейса',opacity:'Плотность стекла',shine:'Блики',radius:'Скругление',blur:'Размытие в студии',
    speed:'Скорость переходов',motion:'Плавные переходы',hud:'Стеклянные плашки',loading:'Анимация загрузки',
    menu:'Новое меню',map:'Мини-карта',range:'Радиус карты',size:'Размер карты',corner:'Положение карты',
    follow:'Поворот карты',trail:'След на карте',bases:'Только мои базы',coords:'Координаты',scale:'Размер меню'
  };
  const names={accent:['Лёд','Сирень','Мята','Янтарь','Роза','Серебро'],corner:['Слева вверху','Справа вверху','Слева внизу','Справа внизу']};
  const units={opacity:'%',shine:'%',radius:' пкс',blur:' пкс',speed:'%',range:' м',size:'%',scale:'%'};
  const flags=Object.keys(ranges).filter(k=>ranges[k][2]===1);
  const mapKeys=['map','size','range','corner','coords','trail','follow','bases'];
  const glassKeys=['accent','opacity','radius','shine','blur','scale','motion','speed','hud','loading','menu'];
  const nice=(key,n)=>names[key]?.[n]??(flags.includes(key)?(n?'Вкл.':'Выкл.'):String(n)+(units[key]||''));
  const read=(key,n)=>labels[key]+' — '+nice(key,n);
  const plain=answer=>({answer,changes:{},preview:''});
  function rows(values,changes) {
    return Object.entries(changes).map(([k,v])=>[labels[k],nice(k,values[k]),nice(k,v)]);
  }
  function preview(values,changes) {
    return rows(values,changes).map(([key,before,after])=>key+'   '+before+' → '+after).join('\n');
  }
  // Никаких неизвестных полей, автокоррекции чисел и частичных запросов.
  function proposal(values,requested,note=''){
    const before=validate(values);
    validate({...before,...requested});
    const changes=Object.fromEntries(Object.entries(requested).filter(([k,v])=>v!==before[k]));
    if(!Object.keys(changes).length)return plain('Параметры уже настроены.\n'+Object.keys(requested).map(k=>read(k,before[k])).join('\n'));
    const unchanged=Object.keys(requested).filter(k=>!Object.hasOwn(changes,k));
    const same=unchanged.length&&unchanged.length<=2?' Уже действует '+unchanged.map(k=>'«'+read(k,before[k])+'»').join(', ')+'.':'';
    return {answer:(note?note+' ':'')+'Проверь изменения перед применением.'+same,changes,preview:preview(before,changes)};
  }
  const action=/^(?:(?:пожалуйста|давай|можешь|можно|а|и|мне|еще|тогда|теперь|лучше|также|заодно|ну|затем|сначала|привет|просто|хочу|ты)[ ,]+)*(?:включи(?:ть)?|вкл|выключи(?:ть)?|выкл|отключи(?:ть)?|откл|убери|верни|установи(?:ть)?|поставь|постави(?:ть)?|задай|сделай|зделай|настрой|показывай|скрой|скрыть|спрячь|увеличь|уменьши|прибавь|убавь|подними|увеличить|понизь|снизь|добавь|переключи|смени|выбери|примени|используй|поменяй|измени|оставь|перенеси|перемести|сдвинь|расположи|покрась|перекрась|ускорь|замедли|сбрось|передвинь|отобрази)(?:\s|$)/;
  const on=/(?:^| )(?:включи(?:ть)?|вкл|показывай|отобрази|верни|включен[аы]?)(?: |$)/;
  const off=/(?:^| )(?:выключи(?:ть)?|отключи(?:ть)?|убери|скрой|скрыть|спрячь|выкл|откл|выключен[аы]?|отключен[аы]?|без)(?: |$)/;
  const question=/\?|(?:^|[ ,])(?:как|почему|для чего|где|зачем|когда|сколько|что|како[ейгму]|какая|какие|помоги|объясни|расскажи|подскажи|если|ли|не|нельзя|разве)(?:[ ,]|$)/;
  const system=/(?:шейдер|фпс|буст|прицел|игрок|ник(?: |$)|меч|клин[ко]|взмах|удар|попадан|шлейф|бинд|мод(?: |$)|плащ|брон|визуал|памят|\d *гб|java|аватар|скин|профил[ья]|сервер|ч[аэ]т|смерт|космет|xaero|ксаеро|вторую карту|миникарт[уы] xaero|полн.{0,4} экран|сборк|конфиг|при запуске лаунчера|полноэкран)/;
  const card=/(?:^| )(?:мини)?карт(?:[ауыое]|ой|ах|ам|ами)?(?:[ ?,!]|$)|minimap/;
  const left=/слева|лев(?:ы|о|у|е)|влево/,right=/справа|прав(?:ы|о|у|е)|вправо/;
  const top=/сверх|верх|наверх/,bottom=/(?:^| )(?:снизу|вниз|низ[уе]?|нижн)/;
  const colorWords=[/(?:^| )(?:лед(?: |$)|ледян|сини|синю|синее|синяя|голуб|небесн|лазур|blue)/,/сирен|лилов|фиолет|лаванд|пурпур|purple/,/мят|зелен|бирюз|mint/,/янтар|золот|желт|оранж|amber/,/розов|розу|роза(?: |$)|pink/,/серебр|сер(?:ый|ым|ое|ую)|белы|silver/];
  const fields=[
    ['range',/радиус(?!.*скруг)|дальность|дистанци/],['size',/размер|масштаб|величин/],
    ['corner',/(?:^| )уг[ло]|положени|расположени/],['follow',/поворот|вращен|враща|кручени|направлени|по взгляду/],
    ['trail',/маршрут|(?:^| )(?:след(?:ы|а)?|троп[ау]|трек|путь|траектори[яю])(?: |$)|пройденн/],
    ['coords',/координат|корды|коорды/],['bases',/только (?:мои |свои )?(?:баз|дом)|фильтр баз/],
    ['opacity',/плотност|прозрачн|плотнее|прозрачнее/],['shine',/блик|глянец|блеск/],
    ['radius',/скругл|закругл|округл/],['blur',/размы|блюр/],
    ['speed',/скорост|ускор|замедл|быстрее|медленнее/],['loading',/загрузк|загрузочн|заставк/],
    ['motion',/анимаци|переход|плавност/],['hud',/стеклянн.{0,10}(?:панел|плашк)|худ|hud|плашк|жидкое стекло/],
    ['menu',/меню/],['accent',/цвет|акцент|палитр|интерфейс|тем[аыу]|оформлен/]
  ];
  const colorIndex=s=>colorWords.findIndex(r=>r.test(s));
  const mapActive=(memory)=>mapKeys.includes(memory.key)||memory.topic==='map';
  function inferKey(text,memory){
    if(/(?:старый|прежний|обычный|новый) интерфейс/.test(text))return "menu";
    const map=card.test(text),menu=/меню|интерфейс|шифт|панел/.test(text);
    const corner=left.test(text)||right.test(text)||top.test(text)||bottom.test(text);
    if(corner&&(map||mapActive(memory)||/(?:^| )уг[ло]/.test(text)))return 'corner';
    const color=colorIndex(text);
    if(color>=0&&!map&&(menu||/цвет|акцент|тем[аыу]|палитр|оформлен|стекл/.test(text)||/^(?:(?:сделай|поменяй|теперь|на|а|давай|смени) ){0,4}[а-яa-z]+$/.test(text)))return 'accent';
    for(const [key,re] of fields)if(re.test(text)){
      if(key==='size'&&!map&&(menu||(!mapActive(memory)&&/масштаб/.test(text))))return 'scale';
      return key;
    }
    if(map)return /\d\s*%|побольше|поменьше|больше|меньше|крупнее|мельче|увелич|уменьш/.test(text)?'size':'map';
    if(memory.key&&/^(?:(?:а|и|еще|тогда|теперь|вместо|лучше|сделай|это|ее|его|их|снова|обратно|поставь|на|до|увеличь|уменьши|включи|выключи|отключи|убери|верни|сбрось|побольше|поменьше|больше|меньше|как|включить|отключить|выключить|изменить|поменять|настроить|убрать|можно|сколько|сейчас|здесь|там|[+-]?\d+%?)(?: |$))+$/.test(text)){
      if(memory.key==='map'&&/%|больше|меньше|увелич|уменьш/.test(text))return 'size';
      return memory.key;
    }
    return '';
  }
  function normalize(s){
    return engine.clean(s).replace(/[–—]/g,'-').replace(/^(?:пожалуйста|привет|слушай|давай)[ ,!]+/,'')
      .replace(/[\s!.]+$/,'').replace(/\s+/g,' ').replace(/(?:^| )включим /g,' включи ').replace(/(?:^| )отключим /g,' отключи ').replace(/(?:^| )выключим /g,' выключи ').trim().replace(/мин[еи]катр|минекарт/g,'миникарт')
      .replace(/прорачност|прозраност/g,'прозрачност').replace(/включть|вкючи|включии/g,'включи')
      .replace(/выкючи|выключии/g,'выключи').replace(/откючи|отключии/g,'отключи');
  }
  function split(t){
    // Десятичную запятую не считаем границей задания.
    return t.replace(/(\d),(\d)/g,'$1.$2').replace(/(?:[,;:+]\s*|\.\s+| (?:и|а|плюс|затем|и еще|также|потом|заодно|но) | (?=(?:включи|выключи|отключи|сделай|поставь|перемести|убери|скрой|поменяй) ))/g,';')
      .split(';').map(p=>p.trim().replace(/^(?:а |и |еще |также |заодно |потом |затем )+/,'')).filter(Boolean);
  }
  function quick(text,values,memory){
    if(/^(?:приветик|превет|привет|прив|здравствуй(?:те)?|здарова|здорово|хай|ку|доброе утро|добры[йи] (?:день|вечер)|доброй ночи|салют|hello|hi|ты (?:тут|здесь|на связи))\??$/.test(text))
      return plain('Привет! Я на связи. Могу настроить Hit или объяснить, где найти нужную функцию. Например, напиши «Поставь мини-карту слева внизу и скрой след».');
    if(/^(?:как (?:у тебя )?(?:дела|жизнь|сам|ты|настроение|тво[еи] дела)|как поживаешь|что делаешь|ты работаешь)\??$/.test(text))
      return plain('Всё в порядке, я готов помочь. Хочешь настроить внешний вид, мини-карту или разобраться с запуском игры?');
    if(/^(?:спс|спасибо(?: большое)?|большое спасибо|благодарю|понятно|окей|ок|хорошо|круто|класс|супер|понял[а]?|помогло)\??$/.test(text))
      return plain('Пожалуйста! Если захочешь что-то изменить, напиши название настройки и новое значение.');
    if(/^(?:пока|до свидания|до встречи|спокойной ночи)$/.test(text))return plain('До встречи! Удачной игры.');
    if(/^(?:нет|отмена|отмени|отставить|отмени задачу|не надо|не применяй|не меняй|ничего не меняй|стоп|передумал[а]?)$/.test(text))return plain('Этот запрос ничего не меняет. Новые значения записываются только после подтверждения.');
    if(/^(?:да|подтверждаю|давай|применяй|примени|согласен|ок давай)$/.test(text))return plain('Для сохранения нужна кнопка под списком изменений. Если предложение уже закрыто, повтори команду.');
    if(/^(?:как меня зовут|какой (?:у меня |мой )?ник|мой ник|кто я|как меня зовут в игре)\??$/.test(text))return plain(memory.profile?.nick?'В профиле указан ник '+memory.profile.nick+'.':'Ник появится после выбора аккаунта в лаунчере.');
    if(/^(?:что (?:ты )?умеешь|как тебя зовут|ты кто|чем (?:ты )?можешь помочь|кто ты|какие (?:у тебя )?функции|помощь|что ты можешь|команды|как (?:ты )?работаешь|ты ии|что можно настроить)\??$/.test(text))
      return plain('Я локальный помощник Hit. Объясню функции лаунчера, помогу с запуском и подготовлю сразу несколько настроек карты или оформления. Например, «Сделай интерфейс синим, поставь прозрачность 40% и выключи анимации». Перед применением покажу все изменения.');
    if(/^(?:повтори|повтори ответ|еще раз|что ты сказал)\??$/.test(text)&&memory.lastAnswer)return plain(memory.lastAnswer);
    if(/^(?:какие|покажи|какой|мои|что|текущие|проверь|что сейчас|что у меня|как).*(?:настройки|включено|включены|сейчас|настроено|у меня|параметры)/.test(text)&&values){
      if(card.test(text)){memory.key='map';memory.topic='map';return plain(mapKeys.map(k=>read(k,values[k])).join('\n'));}
      if(/оформлен|стекл|интерфейс/.test(text))return plain(glassKeys.map(k=>read(k,values[k])).join('\n'));
      if(!memory.profile&&/настройки|включено|включены/.test(text))return plain(['map','range','trail','accent','opacity','motion','hud','loading'].map(k=>read(k,values[k])).join('\n'));
    }
    return null;
  }
  function details(text,key,values){
    const val=values[key],current=read(key,val).replace(/\.$/,'')+'. ';
    if(key==='opacity'){
      const percent=Number(text.match(/(\d{1,3})\s*%/)?.[1]);
      const tip=percent>=4&&percent<=62&&/(?:^| )прозрачн/.test(text)?' Для прозрачности '+percent+'% выбери плотность '+(100-percent)+'%.':' Или напиши «Поставь прозрачность 40%».';
      return plain(current+'Прозрачность равна '+(100-val)+'%. Чем ниже плотность, тем прозрачнее панели. Нажми правый Shift, открой «Оформление» и измени «Плотность».'+tip);
    }
    if(key==='accent')return plain(current+'В разделе «Оформление» выбери оттенок. Доступны Лёд, Сирень, Мята, Янтарь, Роза и Серебро. Попробуй «Сделай интерфейс синим».');
    if(key==='corner')return plain(current+'Открой правый Shift → «Мини-карта» → «Положение» или напиши «Перенеси мини-карту в левый нижний угол».');
    if(key==='map'&&!/сейчас|включена|отключена|включено|работает ли/.test(text))return null;
    const where=mapKeys.includes(key)?'правый Shift → «Мини-карта»':key==='blur'?'лаунчер → «Оформление»':'правый Shift → «Оформление»';
    const [,lo,hi]=ranges[key];
    return plain(current+'Параметр можно изменить через '+where+'.'+(flags.includes(key)?' Напиши «Включи» или «Выключи».':' Допустимы целые числа от '+lo+' до '+hi+(units[key]||'')+'.'));
  }
  function parse(raw,values,memory){
    const t=normalize(raw);
    if(!t)return plain('Напиши, что хочешь изменить, или задай вопрос о Hit.');
    if(engine.cheat.test(t))return null;
    const small=quick(t,values,memory);
    if(small)return small;
    const text=t.replace(/[?!.]+$/,'').replace(/[, ]+пожалуйста$/,'');
    const key=inferKey(text,memory);
    const askOnly=question.test(t);
    const isFollow=!!memory.key&&/^(?:(?:а|и|еще|тогда|лучше|но|теперь|давай|снова|на|до|вместо|ее|его|сделай|пусть|будет) )+(?:[а-я -]*\d+%?|[а-я -]+)$/.test(text);
    const direct=action.test(text)||isFollow||/^(?:влево|вправо|слева|справа|внизу|вверху|сверху|снизу|поменьше|побольше|меньше|больше|\d+%?)$/.test(text)&&!!memory.key;
    if(!direct||askOnly){
      if(!system.test(text)&&values&&key&&!/ошиб|не работа|пропал|проблем|почему|баз|метк|не (?:хочу|трогай|меняй|включай|выключай)/.test(text)){
        const get=/сейчас|включен|отключен|сколько|како|кака|где измен|как (?:поменять|отключить|выключить|включить|настроить|поставить|изменить|сделать)|а как|где это|подробнее|что это|какие цвет/.test(text);
        if(get||(key==='opacity'||key==='accent')&&!/размыти|скругле|анимац|панел|плотност.*блик/.test(text)){
          const d=details(text,key,values);
          if(d){memory.key=key;memory.transparent=key==='opacity'&&/(?:^| )прозрачн/.test(text);memory.topic=mapKeys.includes(key)?'map':'glass';return d;}
        }
      }
      return null;
    }
    const parts=split(text);
    // В настройках лаунчера и редакторе меча другой жизненный цикл.
    // Смешанный запрос не должен тихо терять одну половину.
    const risky=parts.some(part=>system.test(part));
    const game=parts.some(part=>!system.test(part)&&(inferKey(part,memory)||/сумерки|лагуна|тему лед/.test(part)));
    if(risky){
      if(game)return plain('В одном действии можно менять оформление и мини-карту Hit. Другие настройки задай отдельной командой. Пока ничего не изменено.');
      return null;
    }
    if(!game)return null;
    if(!values)return plain('Не удалось прочитать настройки Hit. Выбери встроенный профиль Fabric и повтори запрос.');
    const requested={};
    const temp={key:memory.key,topic:memory.topic};
    let inherited=null,transparent=false;
    const conflict=()=>plain('В запросе есть несовместимые значения. Укажи одно значение для каждого параметра.');
    const put=(key,value)=>{
      if(Object.hasOwn(requested,key)&&requested[key]!==value)return false;
      requested[key]=value;return true;
    };
    for(const part of parts){
      if(on.test(part)&&off.test(part))return conflict();
      const toggle=on.test(part)?1:off.test(part)?0:null;
      const active=toggle??inherited;
      if(toggle!==null)inherited=toggle;
      const theme=['Сумерки','Лагуна','Лёд'].find(name=>part.split(' ').includes(engine.clean(name))&&(name!=='Лёд'||/тем[ауые]|стиль|пресет|оформлен|примени лед/.test(part)));
      if(theme&&!/цвет|акцент/.test(part)){
        if(/\d/.test(part))return plain('Укажи название темы и дополнительные значения через запятую.');
        for(const [k,v] of Object.entries(preset(theme)))if(!put(k,v))return conflict();
        temp.key='accent';continue;
      }
      const k=inferKey(part,temp);
      if(!k)return plain('Уточни фрагмент «'+part.slice(0,65)+'». Чтобы не менять настройки частично, я остановил весь запрос.');
      temp.key=k;temp.topic=mapKeys.includes(k)?'map':'glass';
      const [base,lo,hi]=ranges[k];
      const inverse=k==='opacity'&&(/(?:^| )прозрачн/.test(part)||(memory.transparent&&!/плотност|плотнее|прозрачн/.test(part)));
      const start=inverse?100-values[k]:values[k];
      const numbers=part.match(/[+-]?\d+(?:\.\d+)?/g)||[];
      const explicit=card.test(part);
      const uncertain=()=>plain('Уточни значение для «'+labels[k]+'». Если настроек несколько, раздели их запятыми.');
      let n;
      if(numbers.length>1)return uncertain();
      if(/сбрось|по умолчанию|стандартн/.test(part))n=base;
      else if(k==='corner'){
        if(numbers.length||left.test(part)&&right.test(part)||top.test(part)&&bottom.test(part))return uncertain();
        if(!(left.test(part)||right.test(part)||top.test(part)||bottom.test(part)))return plain('Напиши, где разместить карту. Например, «Перенеси карту в правый верхний угол».');
        const x=left.test(part)?0:right.test(part)?1:values.corner%2;
        const y=top.test(part)?0:bottom.test(part)?2:values.corner&2;
        n=x+y;
      }else if(k==='accent'){
        n=colorIndex(part);
        if(numbers.length||n<0)return plain('Выбери оттенок интерфейса. Есть Лёд, Сирень, Мята, Янтарь, Роза и Серебро. Синий соответствует оттенку «Лёд».');
        if(colorWords.filter(re=>re.test(part)).length!==1)return conflict();
      }else if(flags.includes(k)){
        if(numbers.length||colorIndex(part)!==-1)return uncertain();
        if(k==='menu'&&/старое|прежнее|обычное|старый|прежний|обычный/.test(part))n=active===0?1:0;
        else if(k==='menu'&&/новое|новый/.test(part))n=active??1;
        else if(k==='bases'&&/только/.test(part))n=active??1;
        else if(active!==null)n=active;
        else return plain('Включить или выключить «'+labels[k]+'»? Сейчас — '+nice(k,values[k]));
      }else {
        const more=/больше|крупнее|выше|прибав|подними|увелич|быстрее|ускор|прозрачнее|плотнее|ярче/.test(part);
        const less=/меньше|мельче|ниже|убав|понизь|снизь|уменьш|медленнее|замедл|тусклее/.test(part);
        if(numbers.length){
          n=Number(numbers[0]);
          if((more||less)&&!/(?:^| )до \d/.test(part))n=start+(more?1:-1)*n;
        }else if(k==='opacity'&&/полупрозрачн|наполовину прозрачн/.test(part))n=50;
        else if(/максим/.test(part))n=inverse?100-lo:hi;
        else if(/миним/.test(part))n=inverse?100-hi:lo;
        else if(more||less)n=start+(more?1:-1)*(k==='range'?16:k==='blur'||k==='radius'?2:5);
        else if(active===0&&lo===0)n=0;
        else if(active===1&&lo===0)n=values[k]||base;
        else return plain('Укажи целое число для «'+(inverse?'Прозрачность':labels[k])+'» от '+(inverse?100-hi:lo)+' до '+(inverse?100-lo:hi)+(units[k]||'')+'.');
        if(inverse){transparent=true;n=100-n;}
      }
      if(!Number.isInteger(n)||n<lo||n>hi)return plain((inverse?'Прозрачность':labels[k])+' задаётся целым числом от '+(inverse?100-hi:lo)+' до '+(inverse?100-lo:hi)+(units[k]||'')+'. Ничего не изменено.');
      if(toggle!==null&&explicit&&['corner','size','range'].includes(k)&&!put('map',toggle))return conflict();
      if(k==='motion'&&/все анимаци|всю анимаци/.test(part)&&!put('loading',n))return conflict();
      if(!put(k,n))return conflict();
    }
    memory.transparent=temp.key==='opacity'&&transparent;memory.key=temp.key;memory.topic=mapKeys.includes(temp.key)?'map':'glass';
    const note=transparent?'Прозрачность '+(100-requested.opacity)+'% соответствует плотности '+requested.opacity+'%.':'';
    return proposal(values,requested,note);
  }

  let classifier;
  function classify(text,values,memory){
    if(!classifier){
      const kb=node?Object.assign({},require('./ai-kb'),require('./ai-kb-extra'),require('./ai-kb-act'),require('./ai-kb-cfg')):global;
      classifier=engine.create(kb);
    }
    const ctx={...memory.profile,glass:values};
    const r=classifier.answer(text,ctx,memory.topic);
    remember(memory,r.topic);
    if(r.lookup||r.buttons.some(b=>!['route','ask'].includes(b.kind)))return plain('Эта команда доступна в помощнике лаунчера. Открой его, повтори запрос и проверь параметры перед подтверждением.');
    if(r.open)return plain('Этот раздел открывается в лаунчере. Выбери «'+(engine.routes[r.open.join(':')]||r.open[1])+'».');
    return plain(r.text);
  }
  function remember(memory,topic){
    if(!topic)return;
    memory.transparent=false;memory.topic=topic;
    memory.key=({map:'map',loading:'loading',motion:'motion',glass:'opacity'})[topic]||'';
  }
  // Передаём в общий анализатор только текст и снимок 19 разрешённых параметров.
  // В окне классификатор работает в Worker. В main используется тот же словарь через CommonJS.
  function inspect(text,values,context={}){
    const raw=String(text||'').trim();
    if(raw.length>600)return plain('Сократи запрос до 600 символов, чтобы я учёл его целиком.');
    if(/(?:^|\s)\/(?:login|register|reg|l|password|changepassword)\s+|(?:пароль|токен|password|ключ доступа|bearer)\s*(?:[:=]|\s)\s*\S{5,}|HIT1-[a-zA-Z0-9._-]{8,}/i.test(raw))return plain('Напиши вопрос без паролей, ключей и токенов.');
    const answer=parse(raw,values,context);
    if(answer?.answer)context.lastAnswer=answer.answer+(answer.preview?'\n'+answer.preview:'');
    return answer;
  }
  function plan(text,values,context={}){
    const result=inspect(text,values,context)||classify(String(text||''),values,context);
    context.lastAnswer=result.answer+(result.preview?'\n'+result.preview:'');
    return result;
  }
  const api=Object.freeze({plan,inspect,remember,rows,preview,proposal});
  if(node)module.exports=api;
  else global.HitGameIntent=api;
})(globalThis);
