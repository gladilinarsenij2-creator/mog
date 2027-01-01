'use strict';
const HitConfig = (() => {
  const pos = ['top-right','top-left','bottom-right','bottom-left','center'];
  const curves = ['cubic-bezier(.2,.82,.22,1.14)','ease-out','ease-in-out','linear','cubic-bezier(.3,1.5,.5,1)'];
  const presets = {
    glass:{}, minimal:{blur:0,glow:0,opacity:.97,radius:8,height:48,padding:10,easing:'ease-out'},
    neon:{blur:12,glow:.68,opacity:.93,radius:12,weight:700},
    retro:{blur:0,glow:0,opacity:1,radius:1,weight:700,family:'Consolas',easing:'linear'}
  };
  const notices = {
    position:pos,width:[200,620,1],height:[40,160,1],padding:[4,32,1],margin:[0,80,1],
    gap:[0,40,1],radius:[0,50,1],duration:[800,30000,100],delay:[0,2000,10],speed:[.4,3,.05],
    easing:curves,family:['Segoe UI','Arial','Consolas','Verdana','Georgia','Tahoma'],
    size:[10,24,1],weight:[300,900,100],blur:[0,42,1],opacity:[.15,1,.01],glow:[0,1,.01],
    max:[1,6,1],queue:['priority','fifo','latest']
  };
  const hotkeys = ['jump','sprint','sneak','forward'];
  const fields = {
    combat:{sensitivity:[0,1,.01],fov:[30,110,1],swing:['vanilla','arc','cut','lift'],speed:[.25,3,.05],smooth:[0,1,.01]},
    movement:Object.fromEntries(hotkeys.map(k=>[k,'key'])),
    visuals:{shimmer:['off','glow','rim','pulse','rainbow','palette'],hueA:[0,359,1],hueB:[0,359,1],
      rate:[.1,3,.1],strength:[0,1,.01],particle:'color',pack:[0,5,1],trail:'bool',flash:'bool',shake:'bool',scene:['custom','balanced','beauty','low']},
    hud:{anchor:['TC','TL','TR','C','BL','BC','BR','ML','MR'],x:[-800,800,1],y:[-600,600,1],scale:[.5,1.5,.01]},
    misc:{name:'name',visualOnly:'bool'}
  };
  const example = {
    combat:{sensitivity:.5,fov:90,swing:'arc',speed:1,smooth:.65},
    movement:{jump:'space',sprint:'left.control',sneak:'left.shift',forward:'w'},
    visuals:{shimmer:'palette',hueA:185,hueB:268,rate:.6,strength:.48,particle:'#97daff',pack:0,trail:true,flash:false,shake:false,scene:'custom'},
    hud:{anchor:'TC',x:0,y:6,scale:1},misc:{name:'Северное сияние',visualOnly:false}
  };
  function scene(id) {
    if(id==='glass'){
      const cfg=scene('beauty');
      cfg.misc.name='Стекло';
      Object.assign(cfg.combat,{swing:'arc',speed:.85,smooth:.92});
      Object.assign(cfg.visuals,{particle:'#a0dbff',trail:true,hueA:196,hueB:235,strength:.31,rate:.3,flash:false,shake:false});
      return cfg;
    }
    if(!['balanced','beauty','low'].includes(id))throw Error('Неизвестная сцена');
    const config=structuredClone(example);
    const a=id==='beauty',b=id==='low';
    config.misc={name:a?'Beauty':b?'Low-end':'Balanced',visualOnly:true};
    Object.assign(config.combat,{swing:a?'lift':b?'cut':'arc',speed:a?.95:b?1.15:1,smooth:a?.8:b?.45:.65});
    Object.assign(config.visuals,{scene:id,shimmer:b?'off':'palette',hueA:a?168:198,hueB:a?265:226,
      rate:a?.4:.3,strength:a?.48:.29,trail:a,flash:false,particle:a?'#83efdf':b?'#bed5ee':'#99ceff'});
    return config;
  }
  function valid(rule,v) {
    if(rule==='color')return typeof v==='string' && /^#[\da-f]{6}$/i.test(v);
    if(rule==='bool')return typeof v==='boolean';
    if(rule==='name')return typeof v==='string' && /^[\p{L}\d _-]{1,36}$/u.test(v) && !!v.trim();
    if(rule==='key')return typeof v==='string' && /^(?:[a-z0-9]|space|left\.(shift|control|alt)|right\.(control|alt)|tab)$/.test(v);
    return typeof rule[0]==='string' ? rule.includes(v) :
      Number.isFinite(v) && v>=rule[0] && v<=rule[1] && (rule[2]<1 || Number.isInteger(v));
  }
  function check(o,schema) {
    if (!o || Array.isArray(o) || typeof o!=='object' || Object.keys(o).length!==Object.keys(schema).length)
      throw Error('Несовместимый набор полей CFG');
    for(const [k,r] of Object.entries(schema))if(!valid(r,o[k]))throw Error('Проверь поле '+k);
  }
  function validate(o) {
    if(!o || Object.keys(o).length!==5)throw Error('Нужны пять разделов Hit CFG');
    if(o.visuals && typeof o.visuals==='object' && !Object.hasOwn(o.visuals,'scene'))o.visuals.scene='custom';
    if(o.misc && typeof o.misc==='object' && !Object.hasOwn(o.misc,'visualOnly'))o.misc.visualOnly=false;
    for(const [k,s] of Object.entries(fields))check(o[k],s);
    const keys=Object.values(o.movement);
    if(new Set(keys).size!==keys.length || keys.includes('t'))throw Error('Конфликт клавиш. T зарезервирована для меча');
    return o;
  }
  function validateToast(o,base) {
    const {colors,preset,...rest}=o;
    check(rest,notices);
    if(!Object.hasOwn(presets,preset) || Object.keys(colors).length!==6)throw Error('Проверь стиль уведомлений');
    for(const k of Object.keys(base.colors))
      if(!Array.isArray(colors[k]) || colors[k].length!==6 || !colors[k].every(v=>valid('color',v)))throw Error('Проверь палитру '+k);
    return o;
  }
  return {notices,presets,fields,example,scene,validate,validateToast};
})();
if(typeof module!=='undefined')module.exports=HitConfig;
