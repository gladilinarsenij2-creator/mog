'use strict';
// Pixel art made in Hit's own format. Transparent cells are null.
const NorthArt=(()=>{
  const palettes=[
    ['#173459','#196789','#40c9df','#adfff8','#f7ffff','#ffad35'],
    ['#392862','#6544c4','#a480ff','#e1baff','#fff1ff','#5affd6'],
    ['#5b231f','#a44424','#fc773c','#ffc854','#fff0ad','#67e7ff'],
    ['#541d40','#a94271','#ff779e','#ffc9db','#fffcf2','#fff27b'],
    ['#17374d','#117a77','#23c08e','#9effbe','#d5fff2','#eebe86'],
    ['#322854','#4a56bc','#5b94ff','#96dfff','#f9f6ff','#ff9780'],
    ['#4e2f30','#9f562d','#e5932e','#ffd953','#fff4ba','#b07aff']
  ];
  const models=[
  ['        ','       1','      14',' 11  125',' 1311444',' 1232332',' 1221555','  112414','   11233',' 1154332','12454321',' 1342123','  12 123','      12','       1','        '],
  ['       1','      15','     143','   11232','  135543',' 1354321',' 1232216','  111161','     142','  111334',' 1245342','  123321','    1124','      13','       1','        '],
  [' 1      ',' 151    ',' 1451111',' 1234544','  133322','   12155','  134211','  123342','   11223',' 1143235','12421146',' 111 123','     143','     122','      11','        '],
  ['        ',' 11    1',' 141  15',' 1541144','  134243','   13521','  114216',' 1243211','  111235','   11446','  154234',' 1432133','  11 124','      13','       1','        '],
  ['     11 ','    1441',' 1  1354',' 151 123',' 1431144',' 1234343','  112155','   14261','   12343',' 1143223','13454156',' 1231134','  1  123','      14','       1','        '],
  ['   11  1','   15 14',' 1114145',' 1344523','  122343','   14333','   12155',' 1143261','12541123',' 131 145',' 11  126','  114543','  123124','   1  13','       1','        ']
  ];
  const colours=['Лёд','Аметист','Пламя','Сакура','Нефрит','Сапфир','Золото'];
  const shapes=['Лис','Клинок','Сова','Мотылёк','Страж','Дракон'];
  const desc=id=>id<=0?[0,-id]:[1+(id-1)%5,Math.floor((id-1)/5)];
  function create(id){
    const [shape,pal]=desc(id);
    return models[shape].flatMap(row=>[...row,...Array.from(row).reverse()].map(c=>palettes[pal][+c-1]||null));
  }
  function paint(c,pixels){
    if(c.width!==16||c.height!==16)c.width=c.height=16;
    const g=c.getContext('2d');g.clearRect(0,0,16,16);
    pixels.forEach((v,i)=>{if(v){g.fillStyle=v;g.fillRect(i%16,Math.floor(i/16),1,1);}});
  }
  function box(c,gold){
    const rows=['      1111111','    115555444111','  1155444444433311',' 15444444444333221',' 14444444433332221',' 15555443322222421',' 15222555554444421',' 14232111114433321',' 11112266621111111',' 15321165511222421',' 14221162211333421',' 14233111114333221',' 15333333334222211',' 144444444441111','  1111111111'];
    c.width=20;c.height=16;
    const g=c.getContext('2d'),pal=palettes[gold?6:0];
    rows.forEach((row,y)=>[...row].forEach((v,x)=>{if(+v){g.fillStyle=pal[+v-1];g.fillRect(x,y,1,1);}}));
  }
  return {create,paint,box,palettes,name:id=>shapes[desc(id)[0]]+' · '+colours[desc(id)[1]]};
})();
function renderNorth(studio) {
  const panel=studio.node('div',studio.box);panel.className='north';
  const notice=(s,k='success')=>hitToasts.show(s,k);
  let live=true,view='Пропуск',page=-1,st,edit,detail=null,locked=false,timer,undo=[],redo=[],popup;
  const section=(where,cls,txt)=>{const n=studio.node('div',where,txt);n.className=cls;return n;};
  const btn=(where,cls,label,fn,title)=>{
    const b=studio.btn(label,fn,false,where);b.className=cls;
    if(title){b.title=title;b.setAttribute('aria-label',title);}return b;
  };
  const paint=(el,id)=>NorthArt.paint(studio.node('canvas',el),NorthArt.create(id));
  const stop=()=>{live=false;clearInterval(timer);popup?.remove();};
  studio.northEnd=stop;
  const daily=[['Пройди 180 блоков',180,80],['Прыгни 12 раз',12,65],['Атакуй 8 раз',8,75],['Играй 4 минуты',240,55]];
  const gifts=['Король-пингвин','Корона льда','Ледяные крылья','Белый кот','Крылья дракона','Корона аметиста','Дракончик'];
  function bar(el,f){
    const line=section(el,'np-line');
    section(line,'').style.width=Math.max(0,Math.min(1,f))*100+'%';
  }
  function rewardArt(el,id,open){
    if(open||id%5!==0)paint(el,id);
    else NorthArt.box(studio.node('canvas',el),id>0);
  }
  function info(){
    if(!live||!st)return;
    const sub=panel.querySelector('.np-view');
    sub.replaceChildren();
    if(view==='Тотемы'){editor(sub);return;}
    const track=view==='Пропуск';
    const hero=section(sub,'np-hero');
    section(hero,'np-snow');
    const left=section(hero,'np-in');
    section(left,'np-eyebrow',track?'ЗИМНИЙ СЕЗОН':'ГАРДЕРОБ СЕЗОНА');
    section(left,'np-title',track?'Северный путь':'Коллекция');
    const stats=section(left,'np-flex');
    section(stats,'np-lv','Уровень '+st.level);
    section(stats,'np-xp',track?(st.xp===3500?'Сезон пройден':st.xp%100+' / 100 XP'):st.claimed.length+' из 36');
    bar(left,track?(st.xp===3500?1:(st.xp%100)/100):st.claimed.length/36);
    if(!st.claimed.includes(0))btn(hero,'np-starter','Открыть подарок',()=>reveal(0));
    if(track){
      const label=section(sub,'np-titlebar');
      section(label,'np-heading','Задания дня');
      const done=st.today.filter((n,i)=>n>=daily[i][1]).length;
      section(label,'np-hint',st.visuals?done+' из 4  ·  XP начисляется в игре':'Включи визуалы в настройках лаунчера');
      const tasks=section(sub,'np-tasks');
      daily.forEach(([name,goal,bonus],i)=>{
        let current=Math.min(st.today[i],goal);
        const box=section(tasks,'np-task'+(current===goal?' ready':''));
        section(box,'np-name',name);
        const line=section(box,'np-flex');
        const time=v=>Math.floor(v/60)+':'+String(v%60).padStart(2,'0');
        section(line,'np-hint',i===3?time(current)+' / 4:00':current+' / '+goal);
        section(line,'np-bonus',(goal===current?'✓  ':'+')+bonus+' XP');bar(box,current/goal);
      });
      const heading=section(sub,'np-titlebar');
      section(heading,'np-heading','Награды');
      const pager=section(heading,'np-flex');
      section(pager,'np-hint',(page*7+1)+'–'+(page*7+7)+' из 35');
      btn(pager,'np-arrow','‹',()=>{page--;info();},'Предыдущие уровни').disabled=page===0;
      btn(pager,'np-arrow','›',()=>{page++;info();},'Следующие уровни').disabled=page===4;
      const strip=section(sub,'np-rewards');
      for(let i=page*7+1;i<=page*7+7;i++){
        const earned=st.claimed.includes(i),available=i<=st.level;
        const b=btn(strip,'np-prize'+(available?' unlocked':'')+(i%5?'':' gold'),'',()=>reveal(i),'Уровень '+i+' • '+NorthArt.name(i));
        section(b,'np-index',earned?'✓ '+i:'Ур. '+i);
        rewardArt(b,i,earned);
        section(b,'np-label',earned?'В коллекции':available?(i%5===0?'Открыть':'Забрать'):i%5===0?'Сундук':NorthArt.name(i).split(' · ')[0]);
      }
    }else{
      const head=section(sub,'np-titlebar');section(head,'np-heading','Твои награды');
      section(head,'np-hint','Выбери предмет для примерки или редактирования');
      if(!st.claimed.length)section(sub,'np-empty','Начни с подарка на обложке сезона.');
      const closet=section(sub,'np-rewards np-grid');
      for(const id of [...st.claimed].sort((a,b)=>a-b)){
        const item=btn(closet,'np-prize unlocked','',()=>reveal(id),NorthArt.name(id));
        paint(item,id);section(item,'np-label',NorthArt.name(id).split(' · ')[0]);
        if(id&&id%5===0){
          const [slot,name]=st.bonus[id/5-1],label=gifts[id/5-1];
          const wear=btn(closet,'np-prize unlocked gold','',()=>reveal(id),label);
          const img=studio.node('img',wear);img.src='cos/'+name+'.png';img.alt=label;section(wear,'np-label',label);
        }
      }
    }
  }
  function dismiss(){popup?.remove();popup=null;detail=null;}
  function reveal(id){
    if(!live)return;dismiss();detail=id;
    const claimed=st.claimed.includes(id),ready=st.level>=id,special=id>0&&id%5===0;
    popup=section(panel,'np-veil');popup.onclick=e=>{if(e.target===popup)dismiss();};
    const card=section(popup,'np-loot');card.setAttribute('role','dialog');
    btn(card,'np-dismiss','×',dismiss,'Закрыть награду');
    section(card,'np-eyebrow',!id?'ПОДАРОК СЕЗОНА':'УРОВЕНЬ '+id+(special?'  •  СУНДУК':''));
    const img=section(card,'np-treasure'+(claimed?' open':''));
    if(id===0&&!claimed)NorthArt.box(studio.node('canvas',img),false);else rewardArt(img,id,claimed);
    if(special){
      const photo=studio.node('img',img);photo.src='cos/'+st.bonus[id/5-1][1]+'.png';
    }
    section(card,'np-heading',NorthArt.name(id));
    section(card,'np-hint','Шаблон тотема'+(special?' и образ «'+gifts[id/5-1]+'»':''));
    const options=section(card,'np-options');
    if(claimed){
      btn(options,'np-main','В редактор',()=>{setPixels(NorthArt.create(id));dismiss();show('Тотемы');});
      if(special)btn(options,'','Надеть образ',async()=>{await api.north('equip',id);notice('Косметика надета • для следующего запуска');dismiss();});
    }else if(ready){
      const get=btn(options,'np-main',special||!id?'Открыть сундук':'Забрать награду',async()=>{
        if(locked)return;locked=true;get.disabled=true;
        try{st=await api.north('claim',id);info();if(detail===id)reveal(id);}
        finally{locked=false;get.disabled=false;}
      });get.focus();
    }else section(options,'np-remains','Осталось '+(id*100-st.xp)+' XP');
  }
  const cap=64;
  function setPixels(pixels){if(edit)undo.push(edit.slice());if(undo.length>cap)undo.shift();edit=pixels.slice();redo=[];}
  let tool='Кисть',mirror=false,color='#7ff9dd';
  function editor(root){
    if(!edit)edit=st.art?.slice()||NorthArt.create(0);
    const layout=section(root,'np-layout'),board=section(layout,'np-board');
    const canvas=studio.node('canvas',board);canvas.className='np-canvas';
    const menu=section(layout,'np-menu');
    const row=section(menu,'np-flex');
    section(row,'np-heading','Мастерская тотемов');
    const chip=section(row,'np-hint',st.enabled?'Слой активен':'16 × 16');
    const tools=section(menu,'np-tools');
    const switches={};
    const preview=studio.node('canvas',board);preview.className='np-small';
    function redraw(){
      NorthArt.paint(canvas,edit);
      if(preview.width!==16||preview.height!==16)preview.width=preview.height=16;
      const small=preview.getContext('2d');small.clearRect(0,0,16,16);small.drawImage(canvas,0,0);
      for(const [name,b] of Object.entries(switches))b.classList.toggle('chosen',name===tool||(name==='Зеркало'&&mirror));
      prev.disabled=!undo.length;next.disabled=!redo.length;
    }
    for(const name of ['Кисть','Ластик','Заливка','Пипетка','Зеркало']){
      switches[name]=btn(tools,'',name,()=>{if(name==='Зеркало')mirror=!mirror;else tool=name;redraw();});
    }
    const swatches=section(menu,'np-swatches');
    const picker=studio.node('input',swatches);picker.type='color';picker.value=color;picker.title='Свой цвет';
    function choose(c){color=c;picker.value=c;tool='Кисть';redraw();}
    picker.oninput=()=>choose(picker.value);
    for(const value of ['#fbfeff','#7ff9dd','#27b8e3','#3182ff','#152140','#9162ef','#fabdff','#fa5a85','#ff953b','#ffdf69','#82e577','#51242e']){
      btn(swatches,'np-dot','',()=>choose(value),value).style.background=value;
    }
    const edits=section(menu,'np-tools');
    const prev=btn(edits,'','↶ Отменить',()=>{if(undo.length){redo.push(edit);edit=undo.pop();redraw();}});
    const next=btn(edits,'','↷ Вернуть',()=>{if(redo.length){undo.push(edit);edit=redo.pop();redraw();}});
    btn(edits,'','Очистить',()=>{setPixels(Array(256).fill(null));redraw();});
    section(menu,'np-hint','Шаблоны и награды');
    const templates=section(menu,'np-templates');
    for(const id of new Set([0,-1,-2,-3,-4,-5,...st.claimed])){
      const b=btn(templates,'','',()=>{setPixels(NorthArt.create(id));redraw();},NorthArt.name(id));paint(b,id);
    }
    const controls=section(menu,'np-options');
    async function action(a){
      st=await api.north(a,a==='reset'?null:edit);
      chip.textContent=st.enabled?'Слой активен':'16 × 16';
      notice(a==='reset'?'Слой отключён':a==='save'?'Рисунок сохранён':'Тотем применён • запусти Minecraft');
    }
    btn(controls,'np-main','Применить',()=>action('apply'));
    btn(controls,'','Сохранить',()=>action('save'));
    btn(controls,'','Отключить слой',()=>action('reset'));
    section(menu,'np-hint','Меняется текстура обычного тотема в выбранном профиле. ПКМ стирает пиксель.');
    function fill(i,repl){
      const old=edit[i];if(old===repl)return;
      const stack=[i];
      while(stack.length){
        const j=stack.pop();if(j<0||j>=256||edit[j]!==old)continue;
        edit[j]=repl;
        if(j%16)stack.push(j-1);if(j%16<15)stack.push(j+1);stack.push(j-16,j+16);
      }
    }
    let from=null,erasing=false;
    function pos(e){
      const r=canvas.getBoundingClientRect();
      return ['X','Y'].map((ax,i)=>Math.min(15,Math.max(0,Math.floor(16*(e['client'+ax]-(i?r.top:r.left))/(i?r.height:r.width)))));
    }
    function draw(e,coords){
      const [x,y]=coords||pos(e);
      if(from&&from[0]===x&&from[1]===y)return;
      const [a,b]=from||[x,y],size=Math.max(1,Math.abs(a-x),Math.abs(b-y));
      for(let n=0;n<=size;n++){
        const u=Math.round(a+(x-a)*n/size),v=Math.round(b+(y-b)*n/size)*16;
        edit[v+u]=erasing?null:color;
        if(mirror)edit[v+15-u]=edit[v+u];
      }
      from=[x,y];redraw();
    }
    canvas.oncontextmenu=e=>e.preventDefault();
    canvas.onpointerdown=e=>{
      const [x,y]=pos(e),i=x+16*y;
      if(tool==='Пипетка'&&e.button===0){if(edit[i])choose(edit[i]);return;}
      setPixels(edit);
      if(tool==='Заливка'&&e.button===0){fill(i,color);if(mirror)fill(15-x+16*y,color);redraw();return;}
      erasing=tool==='Ластик'||e.button===2;
      canvas.setPointerCapture(e.pointerId);from=null;draw(e,[x,y]);
    };
    canvas.onpointermove=e=>{if(from&&e.buttons&&canvas.hasPointerCapture(e.pointerId))draw(e);};
    canvas.onlostpointercapture=canvas.onpointerup=()=>{from=null;};redraw();
  }
  function show(name){
    view=name;panel.replaceChildren();
    const top=section(panel,'np-top');
    const nav=section(top,'np-tools');
    for(const t of ['Пропуск','Коллекция','Тотемы'])btn(nav,name===t?'chosen':'',t,()=>show(t));
    section(top,'np-hint','Локальный профиль   /   Fabric '+st.version);
    section(panel,'np-view');info();studio.box.scrollTop=0;
  }
  async function load(first){
    if(!live||locked||popup||view!=='Пропуск'||(!first&&document.hidden))return;
    try{
      const result=await api.north('read');
      if(!live||locked||popup||view!=='Пропуск')return;
      if(first||!st||result.version!==st.version){
        st=result;page=Math.min(4,Math.floor(Math.max(0,st.level-1)/7));show('Пропуск');
      }else if(JSON.stringify(st)!==JSON.stringify(result)){st=result;info();}
    }catch(e){if(live){panel.replaceChildren();section(panel,'np-empty',e.message.split('Error: ').pop());clearInterval(timer);}}
  }
  timer=setInterval(()=>load(false),5000);load(true);
}
