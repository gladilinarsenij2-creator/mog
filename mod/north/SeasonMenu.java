package dev.mog.client.core;
import java.nio.file.*;

/** Title background in game coordinates; the launch window stays unchanged. */
final class SeasonMenu {
    // Сохранённые в menu.txt значения 0–4 не меняются.
    static final int PRISM=5;
    static final String[] names={"Зима","Весна","Лето","Осень","Классика","Призма"};
    static final int[] hue={0xeaffff,0xffbed9,0xffe491,0xff9949};
    static final Path file=Expedition.folder.resolve("menu.txt");
    static int theme=read(),w,h;
    static long changed=System.nanoTime();
    static int read(){
        try{if(Files.isRegularFile(file)&&Files.size(file)<8)return Math.clamp(Integer.parseInt(Files.readString(file).trim()),0,names.length-1);}
        catch(Exception ignored){}return PRISM;
    }
    static boolean click(double x,double y){
        if(w<315||x<w/2-48||x>=w/2+48||y<5||y>=21)return false;
        pick(Math.floorMod(theme+(x<w/2?-1:1),names.length));
        return true;
    }
    static void pick(int next){
        if(next==theme || next<0 || next>=names.length)return;
        theme=next;changed=System.nanoTime();
        try{Files.createDirectories(file.getParent());Files.writeString(file,Integer.toString(theme));}
        catch(Exception e){System.err.println("[Hit North] "+e);}
    }
    static void draw(Gx g,float alpha){
        background(g,alpha);
        if(w>=315){
            g.round(w/2-48,5,96,16,0xca0e1c35);g.center(names[theme],w/2,9,0xfff5faff);
            g.text("<",w/2-40,9,0xff7af9db);g.text(">",w/2+35,9,0xff7af9db);
        }
    }
    static void prismScene(Gx g){
        boolean motion=GlassPrefs.on("motion");
        double t=motion?System.nanoTime()*1e-9*GlassPrefs.get("speed")/100.:0;
        // Привязка к линии переднего плана сохраняет опору под ногами даже на 21:9.
        int sw=Math.max(1,Math.min(1672,(int)(941.*w/h)));
        int sh=Math.max(1,Math.min(941,(int)(1672.*h/w)));
        if(motion){sw=Math.max(1,(int)(sw*.989));sh=Math.max(1,(int)(sh*.989));}
        float u=(float)((1672-sw)*.5+Math.min(8,(1672-sw)*.5)*Math.sin(t*.12));
        float v=(941-sh)*.868f;
        g.image("textures/north/eclipse.png",0,0,w,h,u,v,sw,sh,1672,941);
        if(!motion)return;
        // Редкие искры поверх северного сияния. Готовые спрайты без обновления текстур.
        int count=Math.clamp(w/31,14,34);
        for(int i=0;i<count;i++){
            double phase=i*47.715,depth=.34+(i%6)*.125;
            double pos=i*.35713+t*.029*depth;
            double y=pos-Math.floor(pos);
            double x=(i*.618034)%1.+.014*Math.sin(t*.4+phase);
            double lum=Math.sin(y*Math.PI)*(.6+.4*Math.cos(phase+t*1.41));
            int a=(int)(178*lum);
            if(a>8)Sprites.draw(g,13,x*w,(.91-y*.8)*h,1.8+depth*2.7,(a<<24)|(i%3==0?0x72e4ce:0xe9e1ff));
        }
    }
    static void background(Gx g,float alpha){
        w=g.w();h=g.h();
        if(w<=0||h<=0)return;
        if(theme==PRISM)prismScene(g);
        else if(theme==4)Backdrop.draw(g,alpha);
        else{
            boolean winter=theme==0;
            int width=winter?1672:1536,height=winter?941:1024;
            int y=winter?0:new int[]{0,2,343,684}[theme],region=winter?941:335;
            double time=GlassPrefs.on("motion")?System.nanoTime()/1e9*GlassPrefs.get("speed")/100.:1;
            int sw=Math.min(width,(int)(region*(double)w/Math.max(1,h))),sh=Math.min(region,(int)(width*(double)h/Math.max(1,w)));
            if(winter && GlassPrefs.on("motion")){sw=Math.max(1,(int)(sw*.974)); sh=Math.max(1,(int)(sh*.974));}
            float u=(float)((width-sw)*((winter?.60:.50)+.075*Math.sin(time*.106)));
            g.image(winter?"textures/north/winter.png":"textures/north/atlas.png",0,0,w,h,u,y+(region-sh)/2f,sw,sh,width,height);
            g.grad(0,0,w,h,0x26041027,0x42030c1c);
            int count=Math.clamp(w/6,28,84);
            for(int i=0;i<count;i++){
                double phase=i*53.313,depth=(i%7+1)/7.;
                double clock=(i*17.73+time*(theme==2?-6:9+11*depth))/(h+12);
                double py=(clock-Math.floor(clock))*(h+12)-6;
                double px=(phase*5)%w+Math.sin(time*.8+phase)*(theme==0?6:14);
                int c=((int)(104+146*depth)<<24)|hue[theme];
                Sprites.draw(g,0,px,py,1.65+depth*4.25,c);
                if(depth>.8)Sprites.draw(g,13,px,py,2.4,c);
            }
        }
        double a=1-(System.nanoTime()-changed)/410000000.;
        if(a>0&&GlassPrefs.on("motion"))g.fill(0,0,w,h,((int)(130*a*a)<<24)|0x100d22);
    }
}
