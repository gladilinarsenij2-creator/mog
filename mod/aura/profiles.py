"""Partial Aura profiles. Positions in logical HUD pixels, reconstructed from visible frames."""
from pathlib import Path
import base64,zlib
# number, attack shape, card, accent, anchor, potions, hotkeys, cooldowns, sword
rows=[
 (1,5,2,0,'C,-74,26','TR,-5,12','TL,68,122',None,(-.04,.09,0,20,-30,54,.68)),
 (2,6,11,1,'BC,0,-46','TL,8,74',None,'TL,110,74',None),
 (3,None,None,1,None,'TR,-112,55','TL,126,85','TR,-6,55',None),
 (4,7,0,2,'MR,-48,0','TL,62,70',None,'TL,123,24',None),
 (5,8,0,1,'C,-34,74','TL,10,65','TL,116,115','TR,-70,42',(.01,0,0,0,0,0,1)),
 (6,None,None,0,None,'TL,5,87','TR,-108,87',None,(0,-.04,0,15,-25,40,.73)),
 (7,None,2,2,'C,0,52','TL,11,52','TL,121,119','MR,-107,0',(-1.08,0,0,0,0,-5,.9)),
 (8,9,11,2,'BC,0,-54','TL,60,77','TL,154,140',None,(-.02,.20,0,20,-30,56,.44)),
 (9,None,None,2,None,None,None,None,(-.39,.25,0,0,7,74,.56)),
 (10,11,5,1,'C,-71,0',None,'TL,5,5',None,None),
 (11,10,0,2,'C,0,88',None,None,None,None),
 (12,None,None,1,None,'TR,-55,78','TL,4,84','TL,91,89',None),
 (13,11,5,1,'C,0,28',None,'TL,69,58',None,None),
 (15,None,None,1,None,'ML,2,-32',None,None,None),
 (16,None,12,3,'C,5,52','TL,0,72','TC,0,17',None,(0,0,0,15,-25,42,.94)),
 (17,None,0,1,'BC,0,-90','ML,11,0','TL,11,24','ML,11,101',None)]
lines=['Правый Shift → Конфиги → Вставить код. До импорта сохрани свой профиль отдельно.',
       'Частичные реконструкции. Параметры меча оценены по кадру. №14 — экран загрузки ресурсов.']
for i,shape,style,accent,pos,pots,keys,cd,sword in rows:
    p={'hud_style.sphere14':False,'particles.on':False,'kill_effect.on':False,'hit_burst.on':shape is not None,'hit_burst.shape':shape or 0,'hit_burst.glow':shape in (7,10,11),
       'hit_burst.displayTargets':2,'hit_burst.range':1.25 if i==11 else 1,'hit_burst.ring':False,
       'module_list.on':i==1,'hud.module_list':'TL,4,19,0.74','keystrokes.on':i==4,
       'hud.keystrokes':'TL,2,110,0.72','custom_hand.on':bool(sword),'custom_hand.blade':bool(sword),
       'watermark.strip':1 if i in (1,9,11) else 2,'armor_hud.on':i in (1,2,6,15,17),
       'armor_hud.vertical':i in (6,15),'hud.armor':'C,0,65,0.75' if i==1 else 'BR,-30,-20,0.8',
       'inventory_hud.on':i in (1,15,17),'hud.inventory':'BC,0,-56,0.6',
       'coords_hud.on':i in (1,8,10,13,17),'hud.coords_hud':{1:'BL,4,-6',10:'TR,-4,25',17:'MR,-3,-71'}.get(i,'TL,4,24')+',0.8'}
    wm='TL,5,4' if i in (3,6,8,12,13,15,16) else 'TR,-4,4' if i==10 else 'TC,0,5'
    for module,location in [('watermark',wm),('hotkeys',keys),('potions',pots),('cooldowns_hud',cd)]:
        p[module+'.on']=bool(location)
        if location:p['hud.'+module]=location+',0.8'
    if sword:
        for k,v in enumerate([*sword,sword[-1],sword[-1],1,0]):p['custom_hand.blade'+str(k)]=v
    data=''.join(f'{k}={str(v).lower() if isinstance(v,bool) else v}\n' for k,v in p.items()).encode()
    lines.extend(['',f'№{i} • реконструкция','HIT-Video%02d:'%i+base64.b64encode(zlib.compress(data)).decode()])
lines.extend(['','№14 • реконструкция','HIT-Video14:'+base64.b64encode(zlib.compress(b'hud_style.sphere14=true\n')).decode()])
Path('outputs/HitLab.txt').write_text('\n'.join(lines)+'\n','utf8')
