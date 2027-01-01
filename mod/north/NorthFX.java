package dev.mog.client.core;
import java.util.*;
import static java.lang.Math.*;

/** All particles live on the client. Never alters combat or player state. */
final class NorthFX {
    static void register(){
        Modules.ALL.add(new Module("north_steps","След стихии",Module.Cat.VISUALS,false,"Частицы при движении и кольцо при приземлении.")
            .add(Setting.mode("element","Стихия",0,"Мороз","Глубина","Угли","Эфир","Цветение"))
            .add(Setting.num("density","Плотность",2,1,4,1))
            .add(Setting.bool("land","Кольцо при посадке",true)));
        Loadout.register();
    }
    static boolean falling;
    static String[] keys={"snow","soul","flame","end_rod","cherry"};
    static void trail(double[] p,double d,int frame){
        if(!Modules.on("north_steps")){falling=false;return;}
        var m=Modules.get("north_steps");String type=keys[m.s("element").mode];
        boolean landed=Mc.onGround()&&falling;
        falling=Mc.yVel()<-.14;
        int n=(int)m.s("density").num;
        if(GameApi.fps()<45)n=1;
        if(landed&&m.s("land").bool){
            for(int i=0;i<6*n;i++){
                double a=i*PI/(3*n),dx=cos(a),dz=sin(a);
                Mc.particle(type,p[0]+dx*.5,p[1]+.09,p[2]+dz*.5,.07*dx,.018,.07*dz);
            }
        }
        if(d<.03||d>1.6||frame%2!=0)return;
        for(int i=0;i<n;i++){
            double a=frame*.32+i*2*PI/n;
            Mc.particle(type,p[0]+.31*cos(a),p[1]+.08+.07*i,p[2]+.31*sin(a),.008*cos(a),.017,.008*sin(a));
        }
    }
    static void mark(Gx g,int mode,double x,double y,double r,double t,double fade,int n,boolean low,boolean glow,int seed){
        double u=1-pow(1-t,3),ease=fade*fade;
        int c=switch(mode){case 12->0xffad43;case 13->0xdf69ff;case 14->0x718aff;case 15->0x67e9f9;default->0xd6e0ff;};
        if(glow)dot(g,0,x,y,r*1.95,c,.6*ease);
        switch(mode){
        case 12:
            for(int i=0;i<n;i++){
                double a=i*2.399+seed*.0001,dist=r*u*(.5+(i%5)*.24);
                double px=x+cos(a)*dist,py=y+sin(a)*dist+r*(1.55*t*t-.92*t);
                if(glow&&!low)dot(g,0,px,py,15*fade,c,.76*fade);
                dot(g,i%3==0?1:13,px,py,3+6*ease,i%2==0?0xffefb6:c,fade);
            }break;
        case 13:
            for(int i=10;i<=11;i++){
                double size=2.1*r*(.30+u);
                if(glow)dot(g,i,x,y,size,c,fade);
                dot(g,i,x,y,size*.8,0xffdbff,ease);
            }
            for(int i=0;i<n;i++){
                double d=r*(i%2==0?-1:1)*(.35+u)*(.27+.6*((i*7)%n)/n);
                dot(g,1,x+d,y+(i%4<2?d:-d)+sin(i*4.+t)*4,7*fade,c,fade);
            }break;
        case 14:
            for(int i=0;i<(low?1:3);i++){
                double px=x+(i==0?0:(i==1?1:-1)*r*.28);
                int id=6+((int)(t*13+seed%8+i)&3);
                dot(g,id,px,y-1.42*r,3.2*r,i==0?0xe0f7ff:c,ease*(i==0?1:.74));
            }
            if(t<.68)dot(g,21,x,y,2.4*r*u,0xacebff,1-t/.68);
            break;
        case 15:
            int steps=low?12:Math.clamp(n*2,16,42);
            for(int i=0;i<steps;i++){
                double a=t*7.8+i*PI*2/steps;
                double b=r*(.55+.45*u+.1*sin(a*3+9*t));
                double px=x+b*cos(a),py=y+b*(.21*sin(a)+.11*sin(3*a-t*6))+.26*r*(1-t*2);
                dot(g,13,px,py,r*(low?.37:.25)*(1+.45*cos(a*3)),i%6==0?0xffffff:c,fade);
            }break;
        default:
            for(int i=0;i<n;i++){
                double a=seed*.001+i*2.4,dr=r*(.07+u*(.21+(i%5)*.14)),py=y-r*t*(1.2+.22*(i%3));
                dot(g,0,x+dr*cos(a),py+dr*sin(a),r*(.5+1.1*t),i%2==0?0x7787aa:c,fade*.33);
            }
        }
    }
    static void dot(Gx g,int id,double x,double y,double size,int rgb,double a){
        Sprites.draw(g,id,x,y,size,Labels.tint(rgb,a));
    }
}
