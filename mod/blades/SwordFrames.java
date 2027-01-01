package dev.mog.client.core;

import org.joml.Quaternionf;
import static java.lang.Math.*;

/** Per-hand smooth keyframes and a short local, visibility-gated hit pulse. */
final class SwordFrames {
    static Setting style,trail,flash,shake,form,metal,impact,ms;
    static int[] particles;
    static float phase,hand;
    static long stamp;
    static final String[] STYLES={"Обычный","Дуга","Срез","Восходящий"};
    static void register(){
        Modules.get("custom_hand")
            .add(style=Setting.mode("hitSwing","Движение меча",0,STYLES))
            .add(trail=Setting.bool("hitTrail","Шлейф меча",false))
            .add(flash=Setting.bool("hitFlash","Блик клинка",false))
            .add(shake=Setting.bool("hitShake","Качание руки",false))
            .add(form=Setting.mode("hiltForm","Форма клинка",0,BladeSteel.SHAPES))
            .add(metal=Setting.mode("hiltMetal","Материал клинка",0,BladeSteel.NAMES))
            .add(impact=Setting.bool("hiltHit","Подсветка попадания",true))
            .add(ms=Setting.num("hiltMs","Подсветка, мс",310,120,600,10));
    }
    static int choice(){return BladeDesk.open?BladeDesk.motion:style.mode;}
    static int hue(){
        if(BladeDesk.open)return BladeSteel.STONE[BladeDesk.metal];
        return form.mode==0 && particles!=null?particles[0]:BladeSteel.STONE[clamp(metal.mode,0,4)];
    }
    static final float[] TIMES={0,.17f,.34f,.49f,.65f,.83f,1};
    static final float[][][] POSES={
        {{0,0,0},{-14,11,14},{3,0,-9},{29,-25,-47},{15,-20,-31},{4,-6,-5},{0,0,0}},
        {{0,0,0},{-20,12,-16},{4,10,12},{43,5,25},{21,-4,9},{3,1,1},{0,0,0}},
        {{0,0,0},{20,-15,-15},{1,-5,1},{-32,14,39},{-17,9,23},{-2,4,4},{0,0,0}}
    };
    static float angle(int type,int axis,float t){
        if(t<=0||t>=1||type==0)return 0;
        var row=POSES[clamp(type-1,0,2)];
        int i=0;
        while(i<5&&t>TIMES[i+1])i++;
        float d=TIMES[i+1]-TIMES[i],u=(t-TIMES[i])/d;
        float a=row[i][axis],b=row[i+1][axis];
        float v0=i==0?0:d*(b-row[i-1][axis])/(TIMES[i+1]-TIMES[i-1]);
        float v1=i==5?0:d*(row[i+2][axis]-a)/(TIMES[i+2]-TIMES[i]);
        return a+(b-a)*u*u*(3-2*u)+u*(1-u)*((1-u)*v0-u*v1);
    }
    static Quaternionf pose(float t,float side,float gain){
        int n=choice();
        float k=(float)toRadians(gain);
        float tilt=(BladeDesk.open?BladeDesk.shake:shake.bool)?(float)(sin(t*22)*pow(sin(t*PI),2)*2.3):0;
        return new Quaternionf().rotateXYZ((angle(n,0,t)+tilt)*k,angle(n,1,t)*k*side,angle(n,2,t)*k*side);
    }
    static Object target;
    static float health;
    static long pending,lit;
    static boolean visible(Object e){
        return e!=null && Mc.inGame() && !Mc.isMe(e) && Mc.isPlayer(e) && Mc.alive(e) && GameApi.visible(e) && Mc.canSee(e);
    }
    static boolean active(){return impact!=null && impact.bool && Modules.on("custom_hand");}
    static float hp(Object e){return Mc.entityHp(e)+BladeScreen.absorption(e);}
    static void attack(Object e){
        if(!active() || !visible(e) || ViewModel.cat(Mc.mainHandItem())!=1)return;
        if(target!=e)lit=0;
        target=e;health=hp(e);pending=System.nanoTime();
    }
    static void tick(){
        if(!Mc.inGame()){target=null;return;}
        if(form!=null)BladeSteel.tick();
        if(target==null)return;
        long now=System.nanoTime();
        if(!active() || !visible(target)){target=null;return;}
        if(pending!=0){
            if(now-pending>425_000_000L)pending=0;
            else if(hp(target)<health-.001f){pending=0;lit=now;}
        }
        if(lit!=0&&now-lit>ms.num*1e6)lit=0;
        if(lit==0&&pending==0)target=null;
    }
    static double intensity(long now){
        if(target==null||lit==0||!active())return 0;
        double t=(now-lit)/(ms.num*1e6);
        return (t<0||t>=1)?0:pow(1-t,1.35);
    }
    static int glow(Object e){
        if(e==null||e!=target)return 0;
        double a=intensity(System.nanoTime());
        if(a<=0||!visible(e))return 0;
        int rgb=hue();
        double white=.45*pow(a,6),level=.4+.6*a;
        int col=0;
        for(int i=0;i<24;i+=8){
            int c=(rgb>>i)&255;
            col|=((int)((c+(255-c)*white)*level))<<i;
        }
        return col;
    }
    static int tint(int rgb,double a){return (clamp((int)(a*255),0,255)<<24)|(rgb&0xffffff);}
    static void draw(Gx g){
        long now=System.nanoTime();
        double w=g.w(),h=g.h(),hit=intensity(now);
        if(hit>0&&visible(target)){
            int color=hue();
            double[] p=Mc.lerpPos(target);
            if(p!=null){
                double[] xy=Mc.project(p[0],p[1]+Mc.entityHeight(target)*.68,p[2]);
                if(xy!=null && xy[0]>=0&&xy[0]<w&&xy[1]>=0&&xy[1]<h){
                    double x=xy[0],y=xy[1],t=1-hit;
                    Sprites.draw(g,0,x,y,min(h*.19,60),tint(color,hit*.48));
                    for(int i=0;i<9;i++){
                        double a=i*2.39996+.21*t,r=h*(.011+.068*t)*(i%2==0?1:.72);
                        Sprites.draw(g,1,x+cos(a)*r,y+sin(a)*r+t*t*h*.033,min(13,h*.037)*(.4+.6*hit),tint(i%3==0?0xffffff:color,hit*.93));
                    }
                }
            }
        }
        if(stamp==0||now-stamp>84_000_000L||phase<=0||phase>=1)return;
        int color=hue(),mode=choice();
        if((BladeDesk.open?BladeDesk.trail:trail.bool)){
            for(int i=0;i<16;i++){
                double t=max(0,phase-i*.009),k=1-i/16.,wave=sin(t*PI);
                double x=w*(.5+hand*(.38-wave*(mode==2?.115:.234)));
                double y=h*(mode==3?.76-.38*t:.31+.42*t);
                double r=min(32,h*.096)*(.34+.66*k);
                Sprites.draw(g,0,x,y,r,tint(color,k*wave*.24));
                if(i%3==0)Sprites.draw(g,1,x,y,r*.33,tint(0xffffff,k*wave*.51));
            }
        }
        if((BladeDesk.open?BladeDesk.flash:flash.bool)&&phase>.32&&phase<.62)
            Sprites.draw(g,1,w*(.5+.15*hand),h*.53,min(54,h*.17),tint(color,sin((phase-.32)*10.47)*.76));
    }
}
