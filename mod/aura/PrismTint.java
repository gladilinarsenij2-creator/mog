package dev.mog.client.core;

import java.nio.charset.StandardCharsets;

/** Цвет модели передаёт параметры только в штатный проход видимых поверхностей. */
public final class PrismTint {
    private static volatile boolean ready;
    private static Module skin;
    private static Setting phase, low, high, rate, power;
    static void register(){
        skin=new Module("hit_shimmer","Переливание",Module.Cat.VISUALS,false,"Окрашивает видимые части скина. Освещение и глубина сохраняются.");
        skin.add(phase=Setting.mode("mode","Стиль",4,"Сияние","Край модели","Пульс","Радуга","Два цвета"))
            .add(low=Setting.num("a","Тон A",185,0,359,1))
            .add(high=Setting.num("b","Тон B",268,0,359,1))
            .add(rate=Setting.num("rate","Частота",.6,.1,3,.1))
            .add(power=Setting.num("strength","Интенсивность",.48,0,1,.01));
        Modules.ALL.add(skin);
    }

    public static String inject(String source){
        ready=false;
        int start=source.indexOf("void main() {");
        if(start<0 || !source.contains("in vec4 Color;") || !source.contains("in vec3 Normal;") ||
           !source.contains("in vec3 Position;") || !source.contains("in vec2 UV0;") ||
           !source.contains("vertexColor = Color;"))return source;
        try(var in=PrismTint.class.getResourceAsStream("/assets/hit/prism.glsl")){
            String code=new String(in.readAllBytes(),StandardCharsets.UTF_8);
            String body=source.substring(start).replaceAll("\\bColor\\b","hitColor")
                .replace("void main() {","void main() {\n    vec4 hitColor = hitSurface(Color, Normal, Position, UV0);");
            ready=true;
            System.out.println("[Hit Studio] Entity shader attached");
            return source.substring(0,start)+code+"\n"+body;
        }catch(Exception e){return source;}
    }

    public static int sample(double distanceSq){
        if(!ready || skin==null || !skin.on() || !(power.num>0))return -1;
        double fade=Math.clamp((576-distanceSq)/320,0,1);
        int level=(int)Math.round(7*power.num*fade);
        if(level<1)return -1;
        int time=(int)(System.nanoTime()*1e-9*rate.num*128)&127;
        int a=(int)Math.round(low.num/360*32)&31,b=(int)Math.round(high.num/360*32)&31;
        return 0xfe800000 | phase.mode<<20 | level<<17 | a<<12 | b<<7 | time;
    }
}
