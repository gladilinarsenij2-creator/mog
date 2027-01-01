'use strict';
const GlassConfig=(()=>{
  // Стандартное значение, нижняя и верхняя границы. Совпадает с GlassPrefs.java.
  const ranges={accent:[1,0,5],opacity:[72,38,96],shine:[55,0,100],radius:[22,8,32],blur:[24,0,40],speed:[100,45,160],
    motion:[1,0,1],hud:[1,0,1],loading:[1,0,1],menu:[1,0,1],map:[1,0,1],range:[96,32,256],size:[100,70,140],
    corner:[1,0,3],follow:[0,0,1],trail:[1,0,1],bases:[0,0,1],coords:[1,0,1],scale:[100,80,115]};
  const defaults=Object.fromEntries(Object.entries(ranges).map(([k,a])=>[k,a[0]]));
  const colors=['#99deff','#ad9aff','#68e6c1','#f5c38e','#ffa4be','#d7e3ef'];
  const styles={'Лёд':[0,72,55,22,24,100],'Сумерки':[1,87,28,18,32,75],'Лагуна':[2,65,66,28,18,115]};
  function preset(name){return Object.fromEntries(['accent','opacity','shine','radius','blur','speed'].map((k,i)=>[k,styles[name][i]]));}
  function validate(v){
    if(!v||typeof v!=='object'||Array.isArray(v)||Object.keys(v).length!==Object.keys(ranges).length)throw Error('Неполный профиль оформления');
    const out={};
    for(const [k,[,lo,hi]] of Object.entries(ranges)){
      if(!Object.hasOwn(v,k)||!Number.isInteger(v[k])||v[k]<lo||v[k]>hi)throw Error('Значение вне допустимого диапазона');
      out[k]=v[k];
    }
    return out;
  }
  return {defaults,ranges,colors,styles,preset,validate};
})();
if(typeof module!=='undefined')module.exports=GlassConfig;
