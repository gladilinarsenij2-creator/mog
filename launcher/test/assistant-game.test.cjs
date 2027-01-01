'use strict';
const test=require('node:test');
const assert=require('node:assert/strict');
const {defaults,validate,ranges}=require('../src/ui/glass-config');
const intent=require('../src/ui/game-intent');
const snapshot=Object.freeze({...defaults,map:0,corner:0});
const plan=(q,memory={},values=snapshot)=>intent.plan(q,values,memory);
test('Один вопрос, одно предложение с четырьмя проверяемыми изменениями',()=>{
 const text='Включи мини-карту справа вверху, сделай её размер 110% и отключи след';
 const p=plan(text);
 assert.deepEqual(p.changes,{map:1,corner:1,size:110,trail:0});
 assert.deepEqual(p.preview.split('\n'),['Мини-карта   Выкл. → Вкл.','Положение карты   Слева вверху → Справа вверху','Размер карты   100% → 110%','След на карте   Вкл. → Выкл.']);
 assert.equal(snapshot.map,0);
 const updated=validate({...snapshot,...p.changes});
 assert.deepEqual(plan(text,{},updated).changes,{});
 assert.equal(plan(text,{},updated).preview,'');
 assert.deepEqual(plan(text,{},defaults).changes,{size:110,trail:0});
});
test('Разбор каждого из параметров игрового профиля',()=>{
 const examples={
   accent:['сделай интерфейс синим',0],opacity:['поставь прозрачность 40%',60],
   shine:['поставь блики 42%',42],radius:['сделай скругления 19',19],
   blur:['поставь размытие в студии 30',30],speed:['поставь скорость анимаций 90%',90],
   motion:['выключи анимации',0],hud:['отключи стеклянные плашки',0],
   loading:['отключи анимацию загрузки',0],menu:['верни старое меню',0],
   map:['включи мини-карту',1],range:['поставь радиус мини-карты 144 м',144],
   size:['поставь размер карты 125%',125],corner:['перенеси карту в правый нижний угол',3],
   follow:['включи вращение карты по взгляду',1],trail:['скрой след пройденного пути',0],
   bases:['показывай только мои базы',1],coords:['отключи координаты на карте',0],
   scale:['поставь масштаб меню 110%',110]
 };
 assert.deepEqual(Object.keys(examples).sort(),Object.keys(ranges).sort());
 for(const [key,[phrase,value]] of Object.entries(examples)){
   const r=plan(phrase);assert.deepEqual(r.changes,{[key]:value},phrase+' '+r.answer);assert.match(r.preview,/ → /);
 }
});
test('Комбинации параметров и пользовательские формулировки',()=>{
 for(const [text,expected] of [
   ['Сделай интерфейс синим, поставь прозрачность 40% и выключи все анимации',{accent:0,opacity:60,motion:0,loading:0}],
   ['сделай плотность 65%, блики 40, размер карты 120',{opacity:65,shine:40,size:120}],
   ['сделай размер карты больше на 10% и отключи след',{size:110,trail:0}],
   ['уменьши размер карты до 85% и отключи координаты',{size:85,coords:0}],
   ['поставь мини-карту справа снизу, радиус 125 и размер 110',{corner:3,range:125,size:110}],
   ['выключи переходы, анимацию загрузки и стеклянные плашки',{motion:0,loading:0,hud:0}],
   ['выключи след, включи мини-карту и выключи анимации',{trail:0,map:1,motion:0}],
   ['поставь плотность 62 и скругления 17',{opacity:62,radius:17}],
   ['поставь тему Сумерки',{opacity:87,shine:28,radius:18,blur:32,speed:75}],
   ['сделай стекло сиреневым и полупрозрачным',{opacity:50}]
 ])assert.deepEqual(plan(text).changes,expected,text);
 assert.deepEqual(plan('сделай стекло сиреневым и полупрозрачным',{},{...snapshot,accent:0}).changes,{accent:1,opacity:50});
});
test('Вопросы, неоднозначности и ошибки не создают частичных действий',()=>{
 for(const q of ['Как сделать стекло синим?', 'Можно ли выключить мини-карту?','Включи карту?', 'Как отключить след и поставить размер 115?', 'Не включай карту','Поставь прозрачность -20%','Сделай интерфейс синим и дай мне золото','Поставь плотность 75,5% и отключи след','Включи карту и поставь её размер 340%', 'Выключи анимации и включи анимации','Включи карту и поставь 8 ГБ','Включи карту и запусти игру','Поставь прозрачность 63%','поставь прозрачность 3%','Поставь плотность 55 и плотность 62','Как включить поиск чужих баз?','да','отмена','мод: abc xyz 1','сделай прицел синим','выключи анимацию удара','выключи Xaero','поставь 6 гб памяти','/login secret','отключи след и '+ 'а'.repeat(650)]){
   const r=plan(q);assert.ok(r.answer,q);assert.deepEqual(r.changes,{},q);assert.equal(r.preview,'',q);
 }
});
test('Профиль, продолжение диалога, опечатки и справка чата',()=>{
 const memory={profile:{nick:'Test',settings:{ram:6,shaders:true,fpsBoost:'auto'},version:{title:'26.2',java:25,loader:'fabric'}}};
 for(const [question,answer] of [
  ['Привет! Как дела?',/Всё в порядке/],['Ты кто?',/локальный помощник/],['Как меня зовут?',/Test/],
  ['что настроить для плавной игры?',/FPS/],['Как открыть чат помощника в игре?',/правый Shift → «Помощник»/],
  ['как поменять мечь',/Мастерской меча/],['Какая Java нужна?',/Java 25/],['сколько памяти выделено?',/6 ГБ/],
  ['какие сейчас настройки карты?',/Радиус карты/],['Как поставить прозрачность 35%?',/плотность 65%/]
 ])assert.match(plan(question,memory).answer,answer,question);
 assert.deepEqual(plan('поставь прозрачность 45%',memory).changes,{opacity:55});
 assert.deepEqual(plan('А теперь 50%',memory).changes,{opacity:50});
 assert.deepEqual(plan('теперь на 40%',memory).changes,{opacity:60});
 assert.deepEqual(plan('поставь плотность 65%',memory).changes,{opacity:65});
 assert.deepEqual(plan('а теперь 60%',memory).changes,{opacity:60});
 assert.deepEqual(plan('включи мини-карту',memory).changes,{map:1});
 assert.deepEqual(plan('сделай её больше',memory).changes,{size:105});
 assert.deepEqual(plan('а теперь 125%',memory).changes,{size:125});
 assert.deepEqual(plan('а теперь 125%',{}).changes,{});
});
