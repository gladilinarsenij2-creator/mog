package dev.mog.client.core;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.concurrent.*;
import static java.lang.Math.*;
import static dev.mog.client.core.GlassArt.*;

/** The only mutations while the workbench is open are to this temporary draft. */
final class BladeDesk {
    static final int W=520,H=704,INK=0x171629,FG=0xf5f4fd,MUTED=0xaaaabb,ACC=0xad9aff;
    static final String[] TABS={"Клинок","Положение","Удар"};
    static final String[] AXES={"Сдвиг X","Сдвиг Y","Сдвиг Z","Поворот X","Поворот Y","Поворот Z","Ширина","Длина","Толщина","Скорость","Плавность","Подсветка, мс"};
    static final String[] TOGGLES={"Шлейф","Блик","Качание руки","Подсветка попадания"};
    static final int[] BUTTON={26,154,292,494};
    static final Layer page=new Layer("workbench");
    static final ExecutorService pool=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"Hit • Мастерская");t.setDaemon(true);return t;});
    static CompletableFuture<byte[]> pending;
    static boolean open,broken,trail,flash,shake,impact,hasSword,conflict;
    static int shape,metal,motion,code,bind,tab,hover,dragging=-1,action,duration;
    static float x,y,zoom;
    static long begin,stamp;
    static double[] draft;
    static Setting[] axis;
    static int revision,painted;
    static final int PW=W*3/2,PH=H*3/2;
    static void start(double[] a,Setting[] axes){
        draft=a;axis=Arrays.copyOf(axes,12);axis[11]=SwordFrames.ms;
        shape=clamp(SwordFrames.form.mode,0,3);metal=clamp(SwordFrames.metal.mode,0,4);
        motion=clamp(SwordFrames.style.mode,0,3);
        trail=SwordFrames.trail.bool;flash=SwordFrames.flash.bool;shake=SwordFrames.shake.bool;
        impact=SwordFrames.impact.bool;duration=(int)SwordFrames.ms.num;
        hover=code=bind=tab=action=0;dragging=-1;begin=stamp=painted=0;
        open=true;revision=1;
    }
    static void end(){
        open=false;draft=null;pending=null;dragging=-1;action=0;
        // A single retained texture is reused at next open, without retaining its old screen.
    }
    static void apply(){
        SwordFrames.form.mode=shape;SwordFrames.metal.mode=metal;SwordFrames.style.mode=motion;
        SwordFrames.trail.bool=trail;SwordFrames.flash.bool=flash;SwordFrames.shake.bool=shake;
        SwordFrames.impact.bool=impact;SwordFrames.ms.num=duration;
    }
    static void reset(){
        shape=metal=0;motion=1;duration=310;trail=true;shake=flash=false;impact=true;
        for(int i=0;i<11;i++)draft[i]=i<6?0:i<9?1:i==9?.85:.92;
    }
    static void release(){dragging=-1;}
    static int first(int page){return page==0?6:page==1?0:9;}
    static int count(int page){return page==0||page==2?3:6;}
    static int base(int page){return page==0?366:page==1?145:253;}
    static int step(int page){return page==1?66:57;}
    static int top(int n,int page){return base(page)+step(page)*(n-first(page));}
    static boolean drag(double mx){
        if(!open)return false;
        int n=dragging;if(n<0||zoom<=0)return true;
        Setting s=axis[n];
        double unit=clamp(((mx-x)/zoom-36)/448,0,1);
        double value=round((s.min+unit*(s.max-s.min))/s.step)*s.step;
        value=clamp(round(value*100)/100.,s.min,s.max);
        if(n==11)duration=(int)value;else draft[n]=value;
        revision++;return true;
    }
    static int region(double px,double py,int page){
        if(px<26||px>=494)return 0;
        if(py>=81&&py<127)return 10+(int)((px-26)/156);
        if(py>=606&&py<656)return px<150?1:px<288?2:3;
        if(py>=547&&py<588)return px<260?4:5;
        if(page==0){
            if(py>=238&&py<283)return 20+(int)((px-26)/117);
            if(py>=302&&py<352&&px<236)return 30+(int)((px-26)/42);
        }
        if(page==2){
            if(py>=177&&py<226)return 40+(int)((px-26)/117);
            if(py>=431&&py<528)return 50+(py<479?0:2)+(px<240?0:1);
        }
        for(int i=first(page);i<first(page)+count(page);i++){
            int t=top(i,page);
            if(py>=t-5 && py<t+49)return 60+i;
        }
        return 0;
    }
    static boolean press(double mx,double my,int button){
        action=0;
        if(!open)return false;
        if(button!=0||zoom<=0)return true;
        int r=region((mx-x)/zoom,(my-y)/zoom,tab);
        revision++;
        if(r>=60){dragging=r-60;drag(mx);}
        else if(r>=50)switch(r){
            case 50->trail=!trail;case 51->flash=!flash;case 52->shake=!shake;case 53->impact=!impact;
        }
        else if(r>=40)motion=r-40;
        else if(r>=30){metal=r-30;if(shape==0)shape=1;}
        else if(r>=20)shape=r-20;
        else if(r>=10)tab=r-10;
        else if(r==1)reset();
        else if(r>=2){
            if(r==3)apply();
            action=r;return false;
        }
        return true;
    }
    static double nativeX(double old){return !open||action==0?old:action==4?41:135;}
    static double nativeY(double old){return !open||action==0?old:action==2?257:action==3?279:296;}
    static boolean render(Gx g,int mx,int my,double[] a,Setting[] axes,int key,int binding,boolean clash){
        if(broken)return false;
        try{
            if(!open||draft!=a)start(a,axes);
            long time=System.nanoTime();
            float t=begin==0?0:clamp((time-begin)/220_000_000f,0f,1f);
            float e=GlassPrefs.on("motion")?1-(float)pow(1-t,4):1;
            zoom=min(g.h()*.94f/H,g.w()*.54f/W)*(.976f+.024f*e);
            x=g.w()*(.022f-.012f*(1-e));y=(g.h()-H*zoom)/2f;
            int hot=region((mx-x)/zoom,(my-y)/zoom,tab);
            boolean sword=ViewModel.cat(Mc.mainHandItem())==1;
            if(code!=key||hover!=hot||bind!=binding||conflict!=clash||sword!=hasSword){
                code=key;hover=hot;bind=binding;conflict=clash;hasSword=sword;revision++;
            }
            if(pending!=null&&pending.isDone()){
                byte[] bytes=pending.join();pending=null;page.load(g,bytes,PW,PH);
                if(begin==0)begin=time;
            }
            if(revision!=painted&&pending==null&&(stamp==0||time-stamp>30_000_000L)){
                painted=revision;stamp=time;
                var frame=snapshot();
                pending=CompletableFuture.supplyAsync(()->{
                    try{return encode(frame.paint());}catch(Exception ex){throw new CompletionException(ex);}
                },pool);
            }
            if(begin!=0)page.show(g,x,y,zoom*W,(int)(255*e));
            return true;
        }catch(Throwable failure){
            System.err.println("[Hit] Стандартный редактор меча: "+failure);
            broken=true;end();return false;
        }
    }
    static Frame snapshot(){
        double[] a=Arrays.copyOf(draft,12),percent=new double[12];a[11]=duration;
        for(int i=0;i<12;i++){
            var s=axis[i];
            percent[i]=clamp((a[i]-s.min)/max(1e-8,s.max-s.min),0,1);
        }
        return new Frame(tab,shape,metal,motion,new boolean[]{trail,flash,shake,impact},a,percent,code,bind,conflict,hover,hasSword);
    }
    record Frame(int page,int form,int hue,int swing,boolean[] toggled,double[] value,double[] pct,int key,int binding,boolean clash,int hot,boolean sword){
        static void box(Graphics2D g,int x,int y,int w,int h,int r,int color,int alpha){
            g.setColor(c(color,alpha));g.fillRoundRect(x,y,w,h,r*2,r*2);
        }
        void label(Graphics2D g,String name,int x,int y,int size,int rgb,boolean bold){
            text(g,name,x,y,size,bold,rgb,255);
        }
        void btn(Graphics2D g,int id,String name,int x,int y,int w,int h,boolean sel){
            boolean hover=hot==id,primary=id==3;
            box(g,x,y,w,h,12,primary?ACC:sel?ACC:0xffffff,primary?255:sel?52:hover?29:14);
            if(hover||sel){
                g.setStroke(new BasicStroke(1.15f));
                g.setColor(c(primary?0xffffff:ACC,hover?145:97));g.drawRoundRect(x,y,w,h,24,24);
            }
            int size=primary?17:id==43?14:16;g.setFont(font(size,sel||primary));
            label(g,name,x+(w-g.getFontMetrics().stringWidth(name))/2,y+h/2+6,size,primary?INK:sel?0xe0d7ff:hover?FG:0xd9d8e6,sel||primary);
        }
        void slider(Graphics2D g,int i){
            int t=top(i,page);
            boolean over=hot==60+i;
            label(g,AXES[i],30,t+17,17,over?FG:0xdeddec,false);
            String n=(i>=3&&i<6?(int)value[i]+"°":i==11?Integer.toString((int)value[i]):i==10?round(value[i]*100)+" %":String.format(java.util.Locale.US,"%.2f",value[i])+(i>=6?"×":""));
            g.setFont(font(16,true));
            label(g,n,490-g.getFontMetrics().stringWidth(n),t+17,16,ACC,true);
            int k=(int)round(448*pct[i]);
            box(g,36,t+33,448,5,3,0xffffff,26);
            g.setPaint(new GradientPaint(36,t,c(0x7d67ef,255),480,t,c(0xc4b3ff,255)));g.fillRoundRect(36,t+33,k,5,5,5);
            if(over)glow(g,36+k,t+35,23,ACC,114);
            g.setColor(c(0xebe8ff,255));g.fillOval(29+k,t+28,15,15);
            g.setColor(c(0x8770e2,255));g.fillOval(33+k,t+32,7,7);
        }
        void toggle(Graphics2D g,int n,int x,int y){
            boolean on=toggled[n];int w=n%2==0?205:253;
            box(g,x,y,w,42,11,0xffffff,hot==50+n?28:12);
            label(g,TOGGLES[n],x+12,y+27,15,FG,false);
            box(g,x+w-53,y+10,40,22,11,on?ACC:0xffffff,on?225:38);
            g.setColor(c(on?INK:FG,255));g.fillOval(x+w-50+(on?18:0),y+13,16,16);
        }
        void preview(Graphics2D g){
            int tint=form==0?0x9ca5c3:BladeSteel.STONE[hue];
            Shape old=g.getClip();var crop=new RoundRectangle2D.Float(26,144,468,81,27,27);
            g.clip(crop);box(g,26,144,468,81,14,tint,23);glow(g,135,182,154,tint,51);
            g.setColor(c(tint,29));
            for(int i=45;i<245;i+=19)line(g,i,144,i-44,225,1.15f);
            var prior=g.getTransform();g.translate(48,198);g.rotate(-.128);g.scale(1.27,1.17);
            BladeSteel.blade(g,form,hue,5);g.setTransform(prior);g.setClip(old);
            label(g,form==0?"Исходный":BladeSteel.SHAPES[form],263,180,18,FG,true);
            label(g,form==0?"Из игры или пака":"Эфес по типу меча",263,204,15,0xc0bbd8,false);
        }
        BufferedImage paint(){
            var out=img(PW,PH);var g=brush(out);g.scale(1.5,1.5);
            pane(g,1,1,W-2,H-2,27,244,ACC,42);
            mark(g,29,30,1,ACC);label(g,"Мастерская меча",77,52,25,FG,true);
            label(g,"0"+(page+1)+"   /   03",408,49,15,MUTED,true);
            for(int i=0;i<3;i++)btn(g,10+i,TABS[i],26+i*157,82,151,43,page==i);
            if(page==0){
                preview(g);
                for(int i=0;i<4;i++)btn(g,20+i,BladeSteel.SHAPES[i],26+118*i,239,113,42,form==i);
                for(int i=0;i<5;i++){
                    int cx=47+i*42;
                    if(hot==30+i||i==hue&&form!=0){
                        g.setColor(c(0xffffff,i==hue?236:96));g.setStroke(new BasicStroke(1.6f));g.drawOval(cx-17,309,34,34);
                    }
                    g.setPaint(new GradientPaint(cx,313,c(BladeSteel.STONE[i],255),cx,339,c(BladeSteel.SHADE[i],255)));
                    g.fillOval(cx-13,313,26,26);
                    g.setColor(c(0xffffff,115));g.fillOval(cx-7,317,10,5);
                }
                label(g,form==0?"Выбери материал":BladeSteel.NAMES[hue],263,332,16,MUTED,false);
            }
            if(page==2){
                label(g,"Траектория взмаха",29,162,17,FG,true);
                for(int i=0;i<4;i++)btn(g,40+i,SwordFrames.STYLES[i],26+i*118,180,113,42,swing==i);
                for(int i=0;i<4;i++)toggle(g,i,i%2==0?26:241,i<2?431:480);
            }
            for(int i=first(page);i<first(page)+count(page);i++)slider(g,i);
            g.setColor(c(0xffffff,24));line(g,26,536,494,536,1);
            String k=key>=65&&key<=90?Character.toString(key):Integer.toString(key);
            btn(g,4,binding==1?"Нажми клавишу":"Клавиша   ·   "+k,26,548,229,39,binding==1);
            btn(g,5,binding==2?"Нажми клавишу":"Переназначить чат",265,548,229,39,binding==2);
            String[] names={"Сброс","Взмах","Сохранить"};
            for(int i=0;i<3;i++)btn(g,1+i,names[i],BUTTON[i],606,BUTTON[i+1]-BUTTON[i]-(i==2?0:9),50,i==2);
            String sub=!sword?"Для взмаха возьми меч в основную руку":clash?"Чат — Shift + "+k+"     ·     Esc — отмена":"Esc — отмена     ·     Облик действует только у тебя";
            label(g,sub,29,683,15,MUTED,false);
            g.dispose();return out;
        }
    }
}
