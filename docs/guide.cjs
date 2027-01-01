'use strict';
const fs=require('node:fs'),path=require('node:path');
const dir=path.resolve(process.argv[2]||'../../outputs/Hit-Studio');
const read=f=>fs.readFileSync(path.join(dir,f));
const write=(f,s)=>fs.writeFileSync(path.join(dir,f),s+'\n');
const table=fs.readFileSync(path.join(__dirname,'effects.tsv'),'utf8').trim().split(/\r?\n/).map(x=>x.split('\t'));
const [header,...rows]=table;
if(table.some(r=>r.length!==6 || r.some(x=>!x.trim())) || new Set(rows.map(r=>r.slice(0,2).join())).size!==rows.length)throw Error('Проверь таблицу');
const esc=s=>s.replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;');
const png=name=>'data:image/png;base64,'+read(name+'.png').toString('base64');
const palettes=[
['Midnight','0B1026','91B8FF'],['Cyberpunk','141229','40F0E3'],['Twilight','191830','D3AFFA'],['Lavender','211C36','B9ABFF'],
['Sakura','2B1927','FFB5D9'],['Crimson','271721','FF7889'],['Aurora','102435','83EFDF'],['Ember','291D1B','FFAB67'],
['Sunset','251C34','FFA8A2'],['RGB','151728','9DDFFF'],['Dark','11151D','C5D0E3'],['Custom','182436','A9E5E0']];
const scenes=[
['Balanced','Сумерки','0B1026 1A2340 485579 8C7390','62%','Холодные звёзды · 0,47','Иней · 10 × 480 мс · радиус 0,8','Дуга ×1 · плавность 0,65','Круг 0,9 · 700 мс','Лента 12 × 0,20','Стекло 82% · окна 200 мс','Аметист 20% · Душа','Основной вариант для игры. Холодная дымка отделяет небо от земли. Синяя лента остаётся за спиной, центр кадра чистый.'],
['Beauty','Аврора','0C142E 202C49 4C6089 937997','55%','Звёзды · 0,70 и сияние · 0,14','До 4 комет · 700 мс · радиус 1,1','Восходящий ×0,95 · плавность 0,80','Иней 1,1 · 900 мс','Аврора 20 × 0,30','Стекло 74% · окна 260 мс','Колокольчик 25% · Феникс','Для съёмки. Над облаками появляется спокойная мятно-сиреневая лента. У меча короткий световой след. В воздухе редкие светлячки.'],
['Low-end','Графит','111932 222E4C 445576 836B86','70%','Штатный небосвод в новой палитре','Звёзды · 5 × 320 мс · радиус 0,6','Срез ×1,15 · плавность 0,45','Круг 0,7 · 500 мс','Выключен','Графит 92% · окна 140 мс','Клик 15% · штатный тотем','Для слабой графики. Цветовой переход сохраняется. Нет дополнительных звёзд, сияния, шлейфа, светлячков, переливания скина и ореола удара.']
];
const keys=['Яркость','Небо','Удар','Меч','Прыжок','Шлейф F5','HUD','Звук удара и тотем'];
const colors=['Зенит','Дымка','Облака','Закат'];
const about='Референсы и названия взяты из твоего списка. Числа описывают реализованные сцены Hit или предложенный дизайн. Настройки сторонних клиентов не проверялись. Метка Hit означает функцию Studio, Aura и Minecraft — существующие настройки, «Замена» — только указанный косметический вариант, «Эскиз» — идея без реализации в этих сборках. Параметры, помеченные как ориентир, подбираются вручную.';
const notes=[
['Слегка тёмное небо','Для первого сравнения выбери Balanced. Цвет зенита переходит в дымку с лёгким высветлением в середине градиента. Меняется оттенок облаков и тумана. Дальность, осадки, прозрачность облаков, видимость и освещение блоков задаёт игра. Для съёмки дождись заката около 18–20 часов игрового времени. Часы мира не переводятся.'],
['Мягкий свет','Встроенный слой неба Hit рисует неподвижные холодные звёзды. Их яркость плавно растёт от горизонта. Beauty добавляет статичное сияние примерно в 21° над горизонтом. Коэффициенты указаны до смешивания, это не проценты непрозрачности. Низкое небо и тёмные пещеры не высветляются. Не выкручивай яркость, экспозицию и bloom на максимум.'],
['Слои и читаемость','Сначала мир, затем один локальный эффект, затем HUD. У инея размер внешнего спрайта примерно 5–30 единиц отрисовки, у звёзд 2,7–16,2. Размер кометы зависит от радиуса и расстояния. В Beauty 20 сегментов образуют до четырёх хвостов. Ниже 55 FPS авторежим урезает бюджет всплеска до 14 сегментов. Это не ограничитель FPS.'],
['Чистый кадр','Декоративная прозрачность применяется к блику, следу и интерфейсу. Руки и предметы сохраняют непрозрачность. Всплеск остаётся в точке удара. Для перелива соблюдаются проверка глубины и штатная невидимость. Дополнительные карточки соперников в трёх профилях выключены. Новые эффекты без собственного звука, если в таблице не указан звуковой акцент.'],
['Совместимость','Для показанных кадров использованы Fabric, Fabric API и Hit. Другой шейдер не требуется. При обнаружении активного шейдерпака через Iris API цвет неба Hit уступает ему. Смешивание с внешними паками, OptiFine и сторонними заменами рендера не проверялось. Выбери один источник неба. Если интерфейс тусклый, сначала отключи второй слой стекла.'],
['Проверка','Снимки сделаны в локальных мирах 1.21.11 при 1440 × 900 и 26.2 и 26.3 при 1100 × 700. На всех трёх проверена смена трёх сцен. Для 1.21.11 интерфейс скрыт при съёмке, чтобы было лучше видно небо. При одном из запусков 26.3 во время загрузки мира возник код 0xC0000005. Две повторные проверки прошли с кодом 0. Причина разового сбоя не подтверждена. Сеанс без сетевой авторизации и с отключённым звуком. Громкость не прослушивалась. Нагрузка оценочная, измерения на слабом ПК и в массовом бою не проводились.']
];
const steps=[
'Распакуй папку Hit-Studio целиком. В Windows запусти MogLauncher.exe. Выбери встроенную Fabric 26.2, 26.3 или 1.21.11 с включёнными визуалами. Для начала рекомендую 26.2.',
'Для первой проверки в окне лаунчера нажми правый Shift → Лаунчер. Укажи новую подпапку hit-sky и сохрани параметры запуска. Текущие миры и моды останутся в прежней папке. Отключи внешние шейдеры.',
'В окне лаунчера нажми правый Shift → PvP · CFG → Balanced → Применить. Можно выбрать «Импорт» и указать JSON. «Сохранить» запоминает карточку, «Применить» отправляет профиль в выбранную игру.',
'Войди в локальный мир. Закрой меню, подожди секунду. Для переключения без перезапуска оставь лаунчер открытым и примени другую сцену. В самой игре правый Shift открывает Aura.',
'С одного места сравни небо и дымку, затем прыгни, проверь след в F5, возьми меч. T открывает редактор с кнопкой «Пробный взмах». При конфликте назначь отдельную клавишу чата или редактора. Проверь один звук на комфортной громкости.',
'Сравни три одинаковых поворота камеры с одним разрешением и дальностью прорисовки. При просадках сначала убери светлячков и шлейф, затем переключись на Low-end. Не добавляй второй круг, генератор частиц или фильтр яркости.'
];
const rowsHtml=rows.map(([ref,name,src,style,fps,conf])=>`<tr data-ref="${esc(ref)}" data-kind="${src.split(' · ')[0]}" data-fps="${fps}"><td><b>${esc(name)}</b><small>${esc(ref)}</small></td><td>${esc(src)}</td><td>${esc(style)}</td><td><span class="load">${fps}</span></td><td>${esc(conf)}</td></tr>`).join('');
const select=(key,label,col)=>`<select aria-label="${label}" id="${key}"><option value="">${label}</option>${[...new Set(rows.map(row=>row[col].split(' · ')[0]))].map(x=>'<option>'+esc(x)+'</option>').join('')}</select>`;
const screen=scenes.map(([name,title,hex,...values],i)=>{
 const f=read('CFG/'+name+'.json'),cfg=JSON.parse(f.toString());
 if(cfg.misc.name!==name||!cfg.misc.visualOnly)throw Error(name);
 return `<article id="scene${i}" ${i?'hidden':''}><div class="picture">${['-12111','','-263'].map((suffix,k)=>'<img alt="Локальный мир Minecraft, '+name+'" src="'+png(name+suffix)+'" data-world="'+k+'" '+(k?'hidden':'')+'>').join('')}<div class="chips">${hex.split(' ').map((c,k)=>`<span><i style="background:#${c}"></i>${colors[k]} <code>#${c}</code></span>`).join('')}</div></div><div class="details"><h2>${title}</h2><p>${values.at(-1)}</p>${keys.map((label,j)=>`<div class="line"><small>${label}</small><b>${values[j]}</b></div>`).join('')}<a class="button" download="${name}.json" href="data:application/json;base64,${f.toString('base64')}">Скачать ${name}.json ↓</a></div></article>`;
}).join('');
const md=['# Hit Studio · оформление Minecraft',about,...scenes.map(([name,title,hex,...values])=>'## '+name+' · '+title+'\n\n'+values.at(-1)+'\n\n'+hex.split(' ').map((c,j)=>colors[j]+' #'+c).join(' · ')+'\n\n'+keys.map((k,j)=>'- '+k+' — '+values[j]).join('\n')),...notes.map(([h,p])=>'## '+h+'\n\n'+p),'## 12 палитр HUD · эскизы',palettes.map(([title,bg,a])=>'- '+title+' · #'+bg+' → #'+a).join('\n'),'## Эффекты по референсам',[header,header.map(()=>'---'),...rows].map(r=>'| '+r.join(' | ')+' |').join('\n'),'## Порядок включения',steps.map(x=>'- [ ] '+x).join('\n')].join('\n\n');
write('Effects.md',md);

const page=`<!doctype html><html lang="ru"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Hit Studio · Сумерки, Аврора и Графит</title>
<style>
*{box-sizing:border-box}html{background:#0b0f1c;color:#eef3ff;font:15px/1.53 "Segoe UI",sans-serif;color-scheme:dark;scroll-behavior:smooth}
body{margin:0 auto;width:min(1440px,94%);padding:24px 0 64px}a{color:#aaceff;text-decoration:none}
header,.tabs,.bar,.chips,.line,.tools{display:flex;align-items:center;gap:12px;flex-wrap:wrap}
header{border-bottom:1px solid #26314a;padding-bottom:18px;gap:26px}header strong{display:flex;align-items:center;gap:10px;font-size:19px;margin-right:auto}
header a{color:#b6c2dd;font-size:14px}small,.dim,p{color:#afbedc}small{display:block;font-size:13px}
h1,h2,h3,p{margin:0}h1{font-size:clamp(32px,4vw,60px);letter-spacing:-.04em;line-height:1.04}
h2{font-size:28px;letter-spacing:-.02em}h3{font-size:17px;margin-bottom:8px}p{max-width:95ch;margin:8px 0}
.bar{margin:40px 0 22px;justify-content:space-between}button,select,input,.button{font:inherit;border:1px solid #36415e;background:#171f34;color:#edf2ff;border-radius:11px;padding:10px 15px}
button,select,.button{cursor:pointer}button[aria-pressed=true],.button{background:#b3d5ff;color:#081327;font-weight:650;border-color:#b3d5ff}
:focus-visible{outline:2px solid #9deedf;outline-offset:3px}button:hover,.button:hover{filter:brightness(1.13)}
article{display:grid;grid-template-columns:1.8fr 1fr;border:1px solid #2c3754;background:#12192c;border-radius:22px;overflow:hidden}
[hidden]{display:none!important}.picture{background:#0e1426;align-self:center}img{display:block;width:100%;height:auto}.chips{padding:18px;justify-content:space-between;font-size:13px;color:#cdd9f6}
.chips span{display:flex;align-items:center;gap:7px}.chips i{width:20px;height:20px;border-radius:50%;border:1px solid #ffffff36}
.details{padding:22px 26px;align-self:center}.line{padding:8px 0;border-bottom:1px solid #25304c;justify-content:space-between;font-size:14px;gap:4px}.line b{text-align:right;font-weight:500}.button{display:inline-block;margin-top:18px;font-size:14px}
section{margin-top:42px}section h2{margin-bottom:14px}.notes,.swatches{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:15px}
.notes div,.swatches div{padding:20px;border-radius:15px;background:#131b2f;border:1px solid #242e47}.notes p{font-size:14px;margin:0}
.swatches{grid-template-columns:repeat(6,1fr);gap:10px;margin-top:16px}.swatches div{padding:16px;box-shadow:inset 3px 0 currentColor}.swatches code{display:block;font-size:12px;color:#d9e2f9;margin-top:4px}
.tools{padding:12px 0;position:sticky;top:0;background:#0b0f1c;z-index:2}input[type=search]{flex:1;min-width:170px}.tools span{padding:8px;font-variant-numeric:tabular-nums}
table{width:100%;border-spacing:0;font-size:14px;border:1px solid #2c344b;border-radius:14px;overflow:hidden}
th{font-size:13px;letter-spacing:.03em;color:#bccdf3;background:#1a253e}th,td{text-align:left;vertical-align:top;padding:15px}td{border-top:1px solid #242e47;color:#d9e1f6}td b{color:#fff}td:first-child{width:15%}td:nth-child(2){width:15%;color:#9fcafa}td:nth-child(3){width:34%}
tr:nth-child(even){background:#10182b}tr:hover td{background:#17223c}.load{color:#7bdfc4}tr[data-fps=Средняя] .load{color:#ffcd8b}tr[data-fps=Тяжёлая] .load{color:#ff99a6}#steps label{display:flex;gap:14px;max-width:1000px;padding:12px 0;border-bottom:1px solid #283450}input[type=checkbox]{width:19px;height:19px;flex:none;accent-color:#83efdf}label:has(input:checked){color:#91d6c6}details{margin-top:20px}summary{cursor:pointer;color:#aaceff}details img{width:min(100%,1140px);margin-top:16px}
@media(max-width:1100px){article{grid-template-columns:1fr 1fr}.notes{grid-template-columns:1fr 1fr}.swatches{grid-template-columns:repeat(3,1fr)}th,td{padding:10px}}
@media(max-width:820px){article,.notes{display:block}.notes div{margin-top:8px}.swatches{grid-template-columns:1fr 1fr}.tools{position:static}.tools>*{font-size:13px}header{gap:12px}.tabs{gap:8px}.tabs button{padding:8px 10px}table,tbody,tr,td{display:block;width:100%!important}td{padding:6px 12px;border:0}tr{padding:12px 0;border-top:1px solid #2b3c58}td:first-child{font-size:18px}td:before{display:block;font-size:12px;color:#94a6ca}td:nth-child(3):before{content:"Вид и параметры"}td:nth-child(4):before{content:"Нагрузка"}td:nth-child(5):before{content:"Совместимость"}thead{display:none}}
@media(prefers-reduced-motion:reduce){html{scroll-behavior:auto}}
</style>
<header><strong><svg width="33" height="28" viewBox="0 0 33 28" aria-hidden="true"><path d="M3 19 11 4 M10 24 22 4 M22 23 30 9 M6 13H27" stroke="#96C9FF" fill="none" stroke-width="4" stroke-linecap="round"/></svg>Hit Studio</strong><a href="#sky">Атмосфера</a><a href="#themes">Темы</a><a href="#catalog">Эффекты</a><a href="#steps">Как включить</a></header>
<main><div class="bar"><div><h1>Три оттенка сумерек</h1><p>Minecraft Java · Fabric · Сравнение в локальных мирах</p></div><div class="tabs"><select id="world" aria-label="Версия игры"><option>1.21.11 · небо</option><option>26.2 · с HUD</option><option>26.3 · с HUD</option></select>${scenes.map(([name],i)=>'<button data-scene="'+i+'" aria-pressed="'+(i===0)+'">'+name+'</button>').join('')}</div></div>
${screen}
<details><summary>Посмотреть окно выбора профиля и настройку уведомлений</summary><img src="${png('Hit-CFG')}" alt="Выбор профиля"><img src="${png('Hit-Studio')}" alt="Стили уведомлений"></details>
<section id="sky"><h2>Свет и движение</h2><div class="notes">${notes.map(([h,p])=>'<div><h3>'+h+'</h3><p>'+p+'</p></div>').join('')}</div></section>
<section id="themes"><h2>12 палитр HUD</h2><p>Эскизы для подбора фона и акцента. Для RGB показан первый оттенок цикла, рекомендованный период 12 с. Custom можно начать с этой пары. В рабочем лаунчере есть четыре отдельных стиля уведомлений.</p><div class="swatches">${palettes.map(([title,bg,a])=>'<div style="background:#'+bg+';color:#'+a+'"><b>'+title+'</b><code>#'+bg+' / #'+a+'</code></div>').join('')}</div></section>
<section id="catalog"><h2>Каталог эффектов</h2><p>${about}</p>
<div class="tools"><input type="search" id="search" aria-label="Поиск" placeholder="Например, туман или JumpCircles">${select('ref','Все референсы',0)}${select('kind','Все источники',2)}${select('fps','Любая нагрузка',4)}<button id="reset">Сбросить</button><span id="result" aria-live="polite"></span></div>
<table><thead><tr><th>Эффект</th><th>Источник</th><th>Вид и параметры</th><th>Нагрузка</th><th>Совместимость и конфликты</th></tr></thead><tbody>${rowsHtml}</tbody></table>
<p id="empty" hidden>Ничего не найдено. Измени запрос или сбрось фильтры.</p></section>
<section id="steps"><h2>Порядок включения</h2>${steps.map((s,i)=>'<label><input type="checkbox"><span>'+(i+1)+'. '+s+'</span></label>').join('')}<p>Все три JSON используют «Только оформление». Они меняют яркость и визуальные модули, сохраняя FOV, чувствительность, привязки клавиш, выбранные наборы ресурсов и позиции HUD. Предыдущий файл настроек сохраняется рядом как hit-studio.json.bak при повторном применении.</p></section></main>
<script>
const $=id=>document.getElementById(id);
$('world').onchange=()=>document.querySelectorAll('[data-world]').forEach(img=>img.hidden=Number(img.dataset.world)!==$('world').selectedIndex);
const buttons=Array.from(document.querySelectorAll('[data-scene]'));
buttons.forEach(b=>b.onclick=()=>buttons.forEach(other=>{const on=other===b;other.setAttribute('aria-pressed',String(on));$('scene'+other.dataset.scene).hidden=!on}));
const records=Array.from(document.querySelectorAll('tbody tr'));
function filter(){
 const q=$('search').value.trim().toLowerCase();
 let n=0;
 for(const r of records){
 r.hidden=!r.textContent.toLowerCase().includes(q)||['ref','kind','fps'].some(k=>$(k).value && r.dataset[k]!==$(k).value);
 if(!r.hidden)n++;
 }
 $('result').textContent=n+' / '+records.length;$('empty').hidden=n!==0;
}
const fields=['search','ref','kind','fps'];
fields.forEach(k=>$(k).oninput=filter);
$('reset').onclick=()=>{fields.forEach(k=>$(k).value='');filter()};filter();
</script></html>`;
write('Guide.html',page);
console.log({rows:rows.length,ref:new Set(rows.map(r=>r[0])).size,scenes:scenes.length});
