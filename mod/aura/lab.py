"""Build the in-game overlay against the shipped Aura jars, without modifying them."""
import json,os,zipfile,subprocess,tempfile
from pathlib import Path
here=Path(__file__).resolve().parent
game=Path(os.environ['APPDATA'])/'.moglauncher'
jdk=next(Path('work').glob('jdk-25*/bin'),Path(os.getenv('JAVA_HOME',''))/'bin')
def run(tool,*args):
    subprocess.run([jdk/(tool+'.exe'),*args],check=True)
def legacy(s):
    classes={'world.entity.LivingEntity':'1309','client.input.KeyEvent':'11908','client.input.MouseButtonEvent':'11909','client.Minecraft':'310','client.CameraType':'5498','client.gui.screens.Screen':'437','client.gui.GuiGraphicsExtractor':'332','network.chat.Component':'2561','client.KeyMapping':'304','client.KeyboardHandler':'309','world.item.ItemStack':'1799','world.InteractionHand':'1268','client.renderer.ItemInHandRenderer':'759','client.player.AbstractClientPlayer':'742','client.renderer.SubmitNodeCollector':'11659'}
    for path,n in classes.items():
        s=s.replace('net.minecraft.'+path,'net.minecraft.class_'+n).replace(path.split('.')[-1]+' ', 'class_'+n+' ').replace(path.split('.')[-1]+'.','class_'+n+'.')
    s=s.replace('Bladeclass_437','BladeScreen').replace('setclass_437','setScreen')
    for src,dst in {'InputConstants':'3675','PoseStack':'4587'}.items():
        s=s.replace('com.mojang.blaze3d.'+('platform.' if src=='InputConstants' else 'vertex.')+src,'net.minecraft.class_'+dst).replace(src,'class_'+dst)
    a='gui.screen() gui.setScreen getInstance player options keyChat matches getCameraType setCameraType FIRST_PERSON literal removed minecraft extractRenderState isPauseScreen mouseClicked mouseDragged mouseReleased keyPressed onClose key() modifiers() x() y() button() getMainArm translate mulPose scale setKey getKey resetMapping save() MAIN_HAND'.split()
    b='field_1755 method_1507 method_1551 field_1724 field_1690 field_1890 method_1417 method_31044 method_31043 field_26664 method_43470 method_25432 field_22787 method_25394 method_25421 method_25402 method_25403 method_25406 method_25404 method_25419 comp_4795() comp_4797() comp_4798() comp_4799() method_74245() method_6068 method_46416 method_22907 method_22905 method_1422 method_15985 method_1426 method_1640() field_5808'.split()
    import re
    for x,y in zip(a,b,strict=True):
        s=re.sub(r'(?<![\w])'+re.escape(x)+r'(?![\w])',y,s)
    return s.replace('getAbsorptionAmount','method_6067').replace('extractBackground','method_25420').replace('net.field_22787','net.minecraft').replace('Modules.method_1640()', 'Modules.save()').replace('"keyPress"','"method_1466"').replace('submitArmWithItem','method_3228')
def build(v,tmp):
    old=v=='1.21.11'
    base=here.parents[1]/'launcher/src/assets/mods'/f'moglauncher-client-{v}.jar'
    mc=next((game/'instances/fabric-1.21.11/.fabric/remappedJars').rglob('client-intermediary.jar')) if old else game/f'versions/{v}/{v}.jar'
    libs=[p for p in (game/'libraries').rglob('*.jar') if p.name.startswith(('brigadier-','authlib-','datafixerupper-','guava-','fastutil-','jspecify-','sponge-mixin','joml-','lwjgl-glfw','slf4j-api','gson-','fabric-loader-'))]
    for name in ['BladeScreen','BladeKeys','BladeMotion','Hook','StudioPlayer','StudioShader','StudioTick','StudioProfile']:
        s=(here/(name+'.in')).read_text('utf8')
        if v=='26.3':s=s.replace('pose.mulPose','pose.rotate')
        if name=='BladeMotion':
            params='net.minecraft.client.player.AbstractClientPlayer player'
            if v=='26.3':
                params='net.minecraft.client.renderer.state.level.PlayerRenderState state,net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState hands'
                s=s.replace('ItemInHandRenderer','FirstPersonHandsAndItemsRenderer').replace('// EXTRA','''
    @Inject(method="submitArmWithItem",at=@At("HEAD"),remap=false)
    private void hit$pose(PARAMS,CallbackInfo ci){
        pose.pushPose();
        if(hand==InteractionHand.MAIN_HAND) BladeScreen.apply(stack,pose);
    }
    @Inject(method="submitArmWithItem",at=@At("RETURN"),remap=false)
    private void hit$end(PARAMS,CallbackInfo ci){pose.popPose();}''')
            s=s.replace('INDEX','6' if v=='26.3' else '5').replace('PARAMS',params+',float delta,float pitch,InteractionHand hand,float swing,ItemStack stack,float equip,PoseStack pose,net.minecraft.client.renderer.SubmitNodeCollector collector,int light')
        if old and name!='Hook':
            s=s.replace('net.minecraft.world.item.ItemStack item','net.minecraft.class_1799 item').replace('.hasFoil()', '.method_7958()')
            for n,k in {'renderer.ShaderManager':'10151','renderer.entity.LivingEntityRenderer':'922','renderer.entity.state.LivingEntityRenderState':'10042','renderer.entity.state.AvatarRenderState':'10055'}.items():
                s=s.replace('net.minecraft.client.'+n,'net.minecraft.class_'+k).replace(n.split('.')[-1],'class_'+k)
            for x,y in {'getModelTint':'method_62484','loadShader':'method_62939','"tick"':'"method_1574"','isInvisibleToPlayer':'field_53461','isInvisible':'field_53333','hasRedOverlay':'field_53460','isSpectator':'field_53542','distanceToCameraSq':'field_53332','opt.keyJump':'opt.field_1903','opt.keyUp':'opt.field_1894','opt.keyShift':'opt.field_1832','opt.keySprint':'opt.field_1867','opt.keyMappings':'opt.field_1839','opt.sensitivity().set':'opt.method_42495().method_41748','opt.gamma().set':'opt.method_42473().method_41748','opt.fov().set':'opt.method_41808().method_41748','key.saveString()':'key.method_1428()','InputConstants.getKey':'InputConstants.method_15981','HudLayout.save()':'HudLayout.persistHUD()'}.items():s=s.replace(x,y)
            if name.startswith('Studio'):
                import re
                literals=[]
                def protect(m):
                    literals.append(m[0])
                    return f'__STRING_{len(literals)-1}__'
                s=re.sub(r'"(?:\\.|[^"\\])*"',protect,s)
                s=legacy(s).replace('FabricLoader.method_1551','FabricLoader.getInstance').replace('persistHUD()', 'save()').replace('.method_1417(','.matches(')
                for i,literal in enumerate(literals):s=s.replace(f'__STRING_{i}__',literal)
            else:
                s=legacy(s).replace('method_15981(chat)','method_15985(chat)')
        (tmp/(name+'.java')).write_text(s,'utf8')
    cp=os.pathsep.join(map(str,[base,mc,*libs]))
    run('javac','-proc:none','--release','21','-encoding','UTF-8','-cp',cp,'-d',tmp,*tmp.glob('Blade*.java'),*tmp.glob('Studio*.java'),*[here/(x+'.java') for x in ['HitHud','Labels','TargetCard','Sprites','LoadingSphere','PrismTint','SwordFrames','StudioExtension','StudioPlugins','NightSky']])
    with zipfile.ZipFile(base) as z:
        capes=here.parents[1]/'launcher/src/ui/capes'
        entries=json.loads((capes/'collection.json').read_text('utf8'))
        cosmetic=z.extract('dev/mog/client/MogCosmetics.class',tmp)
        run('java','-cp',cp,tmp/'Hook.java',cosmetic,'capes',*[c[k] for c in entries for k in ('id','title')])
        sky=z.extract('dev/mog/client/mixin/SkyMixin.class',tmp)
        run('java','-cp',cp,tmp/'Hook.java',sky,'sky')
        brand=z.extract('dev/mog/client/core/Brand.class',tmp)
        run('java','-cp',cp,tmp/'Hook.java',brand)
        if v!='26.3':
            hand=z.extract('dev/mog/client/mixin/HandMixin.class',tmp)
            run('java','-cp',cp,tmp/'Hook.java',hand,'method_22903' if old else 'pushPose','field_5808' if old else 'MAIN_HAND')
        run('java',here/'MakeMasks.java',tmp/'hitfx')
        key='moglauncher.mixins.json'
        config=json.loads(z.read(key))
        config['client']=[x for x in config['client'] if x not in ('HitGlowMixin','HitGlowColorMixin','NameGlowMixin')]
        config['client'].extend(['BladeKeys','BladeMotion','StudioTick','StudioPlayer','StudioShader'])
        patches={p.relative_to(tmp).as_posix():p.read_bytes() for p in tmp.rglob('*.class')}
        patches.update({'hitfx/'+p.name:p.read_bytes() for p in (tmp/'hitfx').glob('*.png') if int(p.stem)>=14})
        patches[key]=json.dumps(config).encode()
        patches['META-INF/HIT-CAPES-NOTICE.txt']=(capes/'NOTICE.txt').read_bytes()
        for c in entries:
            name=c['id']+'.png'
            patches['assets/moglauncher/textures/cape/'+name]=(capes/name).read_bytes()
        patches['assets/hit/prism.glsl']=(here/'prism.glsl').read_bytes()
        patches['assets/hit/night.glsl']=(here/'night.glsl').read_bytes()
        meta='resourcepacks/smooth_font/pack.mcmeta'
        pack=json.loads(z.read(meta))
        pack['pack']['min_format']=75
        patches[meta]=json.dumps(pack).encode()
        dest=here.parents[1]/'launcher/src/assets/studio'/f'moglauncher-client-{v}.jar'
        dest.parent.mkdir(exist_ok=True)
        with zipfile.ZipFile(dest,'w',zipfile.ZIP_DEFLATED) as f:
            for n in z.namelist():f.writestr(n,patches.pop(n,z.read(n)))
            for n,data in patches.items():f.writestr(n,data)
        with zipfile.ZipFile(dest) as f:assert f.testzip() is None
        print(v,'OK',flush=True)
for version in ['26.2','26.3','1.21.11']:
    with tempfile.TemporaryDirectory() as t:build(version,Path(t))

# Apply the seasonal overlay last, after all three base builds.
import sys
subprocess.run([sys.executable, here.parent/'north'/'build.py'], check=True,
               env={**os.environ,'JAVA_HOME':str(jdk.resolve().parent)})
