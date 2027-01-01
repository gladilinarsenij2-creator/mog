package dev.mog.client.core;

import org.joml.Quaternionf;

/** Ключевые позы меча. Углы указаны в градусах, время нормировано. */
final class SwordFrames {
    private static final float[] TIMES={0,.18f,.48f,.72f,1};
    private static final float[][][] POSES={
        {{0,0,0},{-14,10,15},{30,-24,-48},{18,-14,-26},{0,0,0}},
        {{0,0,0},{-20,12,-16},{45,5,21},{12,8,7},{0,0,0}},
        {{0,0,0},{21,-12,-15},{-32,14,39},{-17,7,17},{0,0,0}}
    };
    static Setting style,trail,flash,shake;
    static int[] particles;
    static void register(){
        Modules.get("custom_hand")
            .add(style=Setting.mode("hitSwing","Движение меча",0,"Обычный","Дуга","Срез","Восходящий"))
            .add(trail=Setting.bool("hitTrail","Шлейф меча",false))
            .add(flash=Setting.bool("hitFlash","Блик клинка",false))
            .add(shake=Setting.bool("hitShake","Качание руки",false));
    }
    static Quaternionf pose(float t,float side,float gain){
        float[][] frames=POSES[Math.clamp(style.mode-1,0,2)];
        int i=0;
        while(i<3 && t>TIMES[i+1])i++;
        float f=Math.clamp((t-TIMES[i])/(TIMES[i+1]-TIMES[i]),0,1);
        f=f*f*(3-2*f);
        float[] p=frames[i],q=frames[i+1];
        float unit=.017453293f*gain;
        float kick=shake.bool?(float)(Math.sin(t*37)*Math.sin(t*Math.PI)*1.6):0;
        return new Quaternionf().rotateXYZ((p[0]+(q[0]-p[0])*f+kick)*unit,
          (p[1]+(q[1]-p[1])*f)*unit*side,(p[2]+(q[2]-p[2])*f)*unit*side);
    }
    static float phase,hand;
    static long stamp;
    static void draw(Gx g){
        if(stamp==0 || System.nanoTime()-stamp>100_000_000L || phase<=0 || phase>=1)return;
        int color=particles==null?0xa9d9ff:particles[0];
        double w=g.w(),h=g.h(),a=Math.sin(phase*Math.PI);
        if(trail.bool)for(int i=0;i<11;i++){
            double t=Math.max(0,phase-i*.014),x=w*(.5+hand*(.38-.24*Math.sin(t*Math.PI)));
            double y=h*(.34+.42*t);
            Sprites.draw(g,0,x,y,Math.min(38,h*.12),Labels.tint(color,a*(11-i)*.024));
        }
        if(flash.bool && phase>.31 && phase<.61)
            Sprites.draw(g,1,w*(.5+.15*hand),h*.53,Math.min(54,h*.17),Labels.tint(color,Math.sin((phase-.31)*10.47)*.76));
    }
}
