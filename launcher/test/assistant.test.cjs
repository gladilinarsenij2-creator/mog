'use strict';
const test=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs'),path=require('node:path'),vm=require('node:vm');
const engine=require('../src/ui/ai-engine');
const window={};
for(const name of ['ai-kb','ai-kb-extra','ai-kb-act','ai-kb-cfg'])
 vm.runInNewContext(fs.readFileSync(path.join(__dirname,'../src/ui/'+name+'.js'),'utf8'),{window});
const model=engine.create(window);
const ctx={settings:{ram:6,visuals:true,shaders:false,fpsBoost:'auto'},version:{id:'fabric-26.2',title:'26.2',java:25,loader:'fabric'},versions:[{id:'fabric-26.2'},{id:'fabric-26.3'}],glass:{map:1,range:128,opacity:70,blur:22},appVersion:'2.86.0',ping:'Сервер A · 52 мс.'};
const ask=(s,prev)=>model.answer(s,ctx,prev);
test('Помощник обучается на локальных материалах и распознаёт опечатки',()=>{
  const stats=model.init();
  assert.ok(stats.rows>170&&stats.examples>1100);
  for(const [id,q] of [
    ['blade','как поменять мечь'],['position','как повернуть меч боком'],['swing','Как сменить анимацию удара?'],
    ['impact','Как подсветить цель при ударе?'],['restore','Вернуть обычный меч'],
    ['map','как включть минекарту'],['xaero','две карты'],['zoomxaero','Как назначить масштаб Xaero?'],['cleanlaunch','Как зайти на фантайм?'],['glass','как настройть прорачность'],
    ['shift','где правый шифт?'],['fps','как увелисить фпс'],['ping','высокий пинг'],['chat','почему на T не открывается чат'],
    ['servers','не заходит на сервер'],['crash','вылетает при запуске'],['import','как импортировать мои старые профили'],
    ['java','какую джаву выбрать?'],['hang','бесконечная загрузка'],['gl','ошибка opengl'],
    ['safe','защитник Windows блокирует установку'],['mods','настроить моды'],['assist','как работает помощник?']
  ])assert.equal(ask(q).topic,id,q);
});
test('Ответ зависит от текущего профиля и контекста предыдущего вопроса',()=>{
  const multiple=ask('Как изменить анимацию удара меча и цвет клинка?').text;
  assert.ok(['цвет','палитре','форм','траектор','«Клинок»','«Удар»'].every(k=>multiple.includes(k)));
  assert.match(ask('сколько выделено памяти?').text,/6 ГБ/);
  assert.match(ask('какая нужна java?').text,/Java 25/);
  assert.match(ask('Какой пинг?').text,/52 мс/);
  assert.match(ask('Мини-карта').text,/128 блоков/);
  assert.equal(ask('а как его убрать?', 'shader').topic,'shader');
  assert.deepEqual(ask('а выключи','map').buttons[0].data,{map:0});
  assert.equal(ask('какая версия выбрана?').buttons[0].data[1],'versions');
});
test('Вопросы и неподдержанные команды не предлагают слепую запись параметров',()=>{
  for(const s of ['как включить шейдеры?','как поставить 12 гб памяти?','не включай визуалы','как открыть прицел','что сейчас включено?','выключи и включи шейдеры','поставь 160 ГБ','поставь плотность 110%','сделай скругления -5','мод: несуществующий on 1','установи мод xray','покажи карту','как работает помощник','кто такой Пушкин?']){
    const r=ask(s);assert.ok(r.buttons.every(b=>['ask','route'].includes(b.kind)),s);assert.ok(!r.lookup,s);
  }
  assert.ok(!ask('кто такой Пушкин?').topic);
});
test('Действия возвращают только предложение с проверенными аргументами',()=>{
  for(const [s,k,d] of [
    ['Выключи визуалы и включи буст','settings',{visuals:false,fpsBoost:'on'}],['поставь 6 гб памяти','settings',{ram:6}],['оптимизируй fps','settings',{fpsBoost:'on',shaders:false}],
    ['выключи мини-карту','glass',{map:0}],['Выключи Xaero','settings',{minimap:false}],
    ['включи анимацию загрузки','glass',{loading:1}],['Поставь плотность 65%','glass',{opacity:65}],
    ['Примени конфиг Стекло','cfg','glass'],['Сделай тему Сумерки','glassPreset','Сумерки'],
    ['поставь 26.3','version','fabric-26.3'],['собери пвп сборку','pack',{kind:'pvp',base:'fabric-26.2',extra:[]}],
    ['ник Test123','nick','Test123'],['надень корону','cosmetic',{hat:'crown3d'}],
    ['надень плащ Ноктюрн','cosmetic',{cape:'nocturne'}],['надень плащ Зефир','cosmetic',{cape:'zephyr'}],
    ['надень плащ Искра','cosmetic',{cape:'ember'}]
  ]){
    const op=ask(s).buttons[0];assert.equal(op.kind,k,s);assert.deepEqual(op.data,d,s);
  }
  assert.equal(ask('установи мод appleskin').lookup,'appleskin');
  assert.equal(ask('прицел красная точка').buttons[0].data.style,1);
  assert.deepEqual(ask('открой папку модов').open,['folder','mods']);
  assert.ok(ask('примени палитру Неон').buttons[0].data.length>1);
});
