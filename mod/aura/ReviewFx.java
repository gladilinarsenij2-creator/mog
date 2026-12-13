package dev.mog.client.core;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

final class ReviewFx {
    private static long attack;
    private static final int[] TINT = {0x70F4E4,0xFF8186,0xFFDA77,0xC4A5FF,0xFFFFFF};

    static void register() {
        Labels.register();
        Modules.get("world_particles")
            .add(Setting.mode("seasonFx","Сезонные частицы",0,"Выкл","Весна","Лето","Осень","Зима"))
            .add(Setting.num("seasonDensity","Плотность сезона",3,1,10,1))
            .add(Setting.bool("seasonOnly","Только частицы сезона",false));
        Modules.get("watermark")
            .add(Setting.mode("strip","Формат плашки",0,"Обычный","Секции","Компактный"))
            .add(Setting.bool("showPlayer","Ник в новых форматах",false))
            .add(Setting.bool("portrait","Портрет рядом с ником",true));
        Modules.get("trails").add(Setting.mode("blendFx","Переход двух цветов",0,"Волна","Градиент","Полосы","Пульсация"));
        Modules.get("crosshair")
            .add(Setting.bool("react","Цвет при наведении",false))
            .add(Setting.mode("reactTint","Цвет реакции",0,"Мята","Коралл","Золото","Сирень","Белый"))
            .add(Setting.mode("swingMark","Маркер атаки",0,"Выкл","Крест","Искры","Кольцо"))
            .add(Setting.num("markMs","Маркер (мс)",300,100,800,25));
    }

    static boolean baseParticles(String id) {
        if (!Modules.on(id)) return false;
        if (!id.equals("world_particles")) return true;
        Module m=Modules.get(id);
        return m.s("seasonFx").mode==0 || !m.s("seasonOnly").bool;
    }
    static void emit() {
        Packs.tick();
        if (!Mc.inGame() || Mc.player()==null || !Modules.on("world_particles")) return;
        Module m=Modules.get("world_particles");
        int season=m.s("seasonFx").mode;
        if (season==0) return;
        double[] p=Mc.myPos();
        var rng=ThreadLocalRandom.current();
        for(int i=0;i<m.s("seasonDensity").num;i++) {
            double x=p[0]+rng.nextDouble(-8,8), z=p[2]+rng.nextDouble(-8,8);
            double y=p[1]+rng.nextDouble(2,7);
            switch(season) {
                case 1 -> Mc.particle("cherry",x,y,z,.025,-.03,.01);
                case 2 -> Mc.particle("firefly",x,p[1]+rng.nextDouble(.3,2.4),z,0,.01,0);
                case 3 -> Mc.particle("leaf",x,y,z,.035,-.03,.01);
                case 4 -> Mc.particle("snow",x,y,z,.013,-.055,0);
            }
        }
    }

    static int gradient(Module m,double t,double time,int[] colors) {
        int mode=m.s("blendFx").mode;
        if (mode==0 || !m.s("second").bool) return -1;
        boolean client=m.s("client_color").bool;
        int a=client ? Plates.ACC : colors[m.s("color1").mode];
        int b=client ? Plates.ACC2 : colors[m.s("color2").mode];
        double phase=time*m.s("speed").num*2.5;
        double k=switch(mode) {
            case 2 -> .5+.5*Math.tanh(5*Math.sin(phase+t*19));
            case 3 -> .5+.5*Math.sin(phase);
            default -> Math.clamp(t,0,1);
        };
        return Plates.mix(a|0xFF000000,b|0xFF000000,k)&0xFFFFFF;
    }

    static void attacked(){ attack=System.nanoTime(); }
    static void reticle(List<int[]> rects,int x,int y,int height) {
        if(x==0 && y==0 || !Mc.inGame()) return;
        Module m=Modules.get("crosshair");
        int tint=TINT[m.s("reactTint").mode];
        if(m.s("react").bool && Mc.lookedAt()!=null) {
            int base=Cross.argb();
            for(int[] r:rects) if(r[4]==base) r[4]=(base&0xFF000000)|tint;
        }
        int mode=m.s("swingMark").mode;
        if(mode==0 || attack==0) return;
        double t=(System.nanoTime()-attack)/(m.s("markMs").num*1e6);
        if(t<0 || t>=1) return;
        int color=((int)(Cross.alpha*(1-t*t))<<24)|tint;
        int size=Math.max(1,height/500);
        int n=mode==3 ? 32 : mode==2 ? 8 : 4;
        for(int i=0;i<n;i++) {
            double angle=2*Math.PI*i/n+Math.PI/4+(mode==2?t*.42:0);
            int steps=mode==3 ? 1 : mode==2 && i%2==0 ? 2 : 4;
            for(int j=0;j<steps;j++) {
                double radius=(8+6*t+j)*size;
                int u=x+(int)Math.round(Math.cos(angle)*radius),v=y+(int)Math.round(Math.sin(angle)*radius);
                rects.add(new int[]{u,v,u+size,v+size,color});
            }
        }
    }

    static int island(Gx g, boolean draw, Object player,String name,int ping,int fps,String clock) {
        Module m=Modules.get("watermark");
        int style=m.s("strip").mode;
        if(style==0) return -1;
        boolean nick=m.s("showPlayer").bool && !Modules.on("streamer") && name!=null && !name.isBlank();
        boolean face=nick && player!=null && m.s("portrait").bool;
        int cd=PvpVisuals.kdInIsland();
        String[] parts={nick?name:"Hit Launcher",cd<0?null:"КД "+cd+" с",
            fps<0?null:fps+" FPS",ping<0?null:ping+" ms",clock};
        int gap=style==1?14:9;
        int width=25+g.widthB(parts[0]);
        for(int i=1;i<parts.length;i++) if(parts[i]!=null) width+=gap+g.width(parts[i]);
        if(!draw) return width;
        Brand.pill(g,0,0,width,17,0xDD101923);
        if(face) g.face(player,5,3,11); else Brand.flame(g,5,3,10,0x7DE6F4,1);
        g.textB(parts[0],19,5,-1);
        int x=19+g.widthB(parts[0]);
        for(int i=1;i<parts.length;i++) if(parts[i]!=null) {
            if(style==1) g.fill(x+6,4,x+7,13,0x5589A7B9);
            x+=gap;
            g.text(parts[i],x,5,i==1?0xFFFFAA81:i==3?0xFF7DE6F4:0xFFE7F1F8);
            x+=g.width(parts[i]);
        }
        return width;
    }
}
