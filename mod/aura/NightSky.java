package dev.mog.client.core;

import java.nio.charset.StandardCharsets;
import java.lang.reflect.Method;

/** Окрашивает стандартный небосвод. Глубина, дальность тумана и освещённость мира не меняются. */
public final class NightSky {
    private static final int[][] PALETTES={
        {0x0b1026,0x1a2340,0x485579,0x8c7390},
        {0x0c142e,0x202c49,0x4c6089,0x937997},
        {0x111932,0x222e4c,0x445576,0x836b86}
    };
    private static Setting choice;
    private static int first;
    private static long check;
    private static boolean external;
    private static Object iris;
    private static Method shaderPack;
    static void register(){
        choice=Modules.get("sky").s("color");
        first=choice.modes.length;
        String[] names=java.util.Arrays.copyOf(choice.modes,first+3);
        names[first]="Сумерки · Balanced";
        names[first+1]="Аврора · Beauty";
        names[first+2]="Графит · Low-end";
        choice.modes=names;
        try{
            Class<?> type=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            iris=type.getMethod("getInstance").invoke(null);
            shaderPack=type.getMethod("isShaderPackInUse");
        }catch(ClassNotFoundException ignored){}
        catch(ReflectiveOperationException|LinkageError ex){external=true;}
    }
    private static boolean external(){
        long now=System.nanoTime();
        if(shaderPack!=null&&now>=check){
            check=now+1_000_000_000L;
            try{external=(boolean)shaderPack.invoke(iris);}
            catch(ReflectiveOperationException|LinkageError ex){external=true;}
        }
        return external;
    }
    public static Object tint(int slot,Object value){
        if(choice==null||choice.mode<first)return Sky.tint(slot,value);
        int theme=choice.mode-first;
        if(!Modules.on("sky")||external()||theme>=3||slot<1||slot>4)return null;
        int color=PALETTES[theme][slot-1];
        if(value instanceof Integer rgb)return (rgb&0xff000000)|color;
        float red=(color>>16)/255f,green=(color>>8&255)/255f,blue=(color&255)/255f;
        if(value instanceof org.joml.Vector3fc)return new org.joml.Vector3f(red,green,blue);
        if(value instanceof org.joml.Vector4fc rgba)return new org.joml.Vector4f(red,green,blue,rgba.w());
        return null;
    }
    public static String shader(String source){
        if(!source.contains("void main() {")||source.contains("hitDome"))return source;
        String location=source.contains("layout(location = 1)")?"layout(location = 2) ":"";
        if(source.contains("gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);")&&source.contains("out float cylindricalVertexDistance;"))
            return source.replace("void main() {",location+"out vec3 hitDome;\nvoid main() {\n    hitDome = Position;");
        if(!source.contains("fragColor = apply_fog(ColorModulator,")||!source.contains("FogSkyEnd")||!source.contains("in float cylindricalVertexDistance;"))return source;
        try(var in=NightSky.class.getResourceAsStream("/assets/hit/night.glsl")){
            String lib=new String(in.readAllBytes(),StandardCharsets.UTF_8);
            int end=source.lastIndexOf('}');
            String patched=source.substring(0,end).replace("void main() {",location+"in vec3 hitDome;\n"+lib+"\nvoid main() {");
            System.out.println("[Hit Studio] Night sky attached");
            return patched+"    fragColor.rgb = hitSkyColor(fragColor.rgb, ColorModulator.rgb, hitDome);\n"+source.substring(end);
        }catch(Exception e){return source;}
    }

    private static Module toggle(String id,boolean value){
        Module module=Modules.get(id);module.set(value);return module;
    }
    /** Профили меняют оформление, без изменения управления и серверного времени. */
    static void apply(int scene){
        boolean low=scene==3,beauty=scene==2;
        toggle("sky",true);choice.mode=first+scene-1;
        toggle("client_color",true).s("color").mode=beauty?0:2;
        Module pane=toggle("hud_style",true);
        pane.s("look").mode=low?3:1;
        pane.s("alpha").num=low?92:beauty?74:82;
        pane.s("border").bool=!low;
        toggle("menu_glass",!low).s("opacity").num=beauty?68:60;
        toggle("open_anim",true).s("time").num=low?140:beauty?260:200;
        var ring=toggle("jump_circles",true);
        ring.s("style").mode=beauty?1:0;
        ring.s("color").mode=beauty?3:1;
        ring.s("size").num=beauty?1.1:low?.7:.9;
        ring.s("time").num=beauty?.9:low?.5:.7;
        var trail=toggle("trails",!low);
        trail.s("type").mode=beauty?6:4;
        trail.s("first_person").bool=false;
        trail.s("length").num=beauty?20:12;
        trail.s("width").num=beauty?.3:.2;
        trail.s("client_color").bool=true;
        var hit=toggle("hit_burst",true);
        hit.s("shape").mode=beauty?3:low?0:4;
        hit.s("quality").mode=low?1:0;
        hit.s("amount").num=beauty?20:low?5:10;
        hit.s("range").num=beauty?1.1:low?.6:.8;
        hit.s("life").num=beauty?700:low?320:480;
        hit.s("glow").bool=!low;
        hit.s("ring").bool=beauty;
        toggle("particles",false);
        toggle("world_particles",beauty).s("seasonFx").mode=0;
        Modules.get("world_particles").s("amount").num=1;
        Modules.get("world_particles").s("type").mode=0;
        var sound=toggle("hit_sound",true);
        sound.s("sound").mode=beauty?0:low?3:2;
        sound.s("volume").num=beauty?.25:low?.15:.20;
        var totem=toggle("totem_effect",!low);
        totem.s("type").mode=beauty?0:3;
        totem.s("others").bool=false;
        totem.s("hide_vanilla").bool=false;
        toggle("hand_glow",false);
        toggle("motion_blur",false);
        Modules.get("crosshair").s("swingMark").mode=0;
        toggle("kill_effect",false);
        toggle("use_progress",true);
        System.out.println("[Hit Studio] Scene "+choice.modes[choice.mode]);
    }
}
