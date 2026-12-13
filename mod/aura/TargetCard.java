package dev.mog.client.core;

import java.util.Locale;

final class TargetCard {
    private static final int[] ACCENTS = {0xC5F47A,0x7FE7F6,0xBAA4FF,0xFF8579,0xFBD27C};
    private static final Object[] gear = new Object[5];
    private static Object tracked;
    private static long last;
    private static float visibility, health, delayed;
    private static String name="", hp="", range="";
    private static int gearCount;
    private TargetCard() {}

    static void render(Gx g, Module m, Object target) {
        long now=System.nanoTime();
        float dt=Math.clamp((now-last)*1e-9f,0f,.1f);
        boolean smooth=m.s("animate").bool && now-last < 500_000_000L;
        last=now;
        boolean preview=target==null && HudLayout.editing;
        Object actor=preview?Mc.player():target;
        boolean shown=actor!=null;
        visibility=smooth?Math.clamp(visibility+(shown?6:-7)*dt,0f,1f):shown?1:0;
        if(visibility<=0) { tracked=null; gearCount=0; return; }
        int mode=m.s("style").mode;
        if(shown) {
            float life=preview?16:Math.max(0,Mc.entityHp(actor));
            float fraction=Math.clamp(life/(preview?20:Math.max(1,Mc.entityMaxHp(actor))),0f,1f);
            if(!smooth || tracked!=actor) health=delayed=fraction;
            else {
                health+=(fraction-health)*(1-(float)Math.exp(-dt*20));
                delayed=Math.max(health,delayed+(fraction-delayed)*(1-(float)Math.exp(-dt*4)));
            }
            tracked=actor;
            name=preview && Modules.on("streamer")?"Player":Streamer.filter(Mc.entityName(actor));
            if(name==null || name.isBlank()) name="Player";
            hp=number(life);
            range=m.s("distance").bool?(preview?"3.2 м":number((float)Mc.distTo(actor))+" м"):"";
            gearCount=0;
            if(mode==0) {
                add(Mc.entityHand(actor));
                for(int i=0;i<4;i++) add(Mc.entityArmor(actor,i));
            }
        }
        boolean mini=mode==2 || mode==6;
        boolean face=mode!=6 && m.s("head").bool;
        boolean bar=m.s("bar").bool;
        int w=mini?127:154, h=mini?32:40;
        if(!face) w-=mini?23:32;
        int[] pos=HudLayout.pos("target_hud",w,h+(gearCount>0?24:0));
        int x=pos[0],y=pos[1];
        int accent=ACCENTS[m.s("accent").mode];
        if(mode==10) accent=java.awt.Color.HSBtoRGB((now%6000000000L)/6000000000f,.57f,1)&0xFFFFFF;
        if(mode==9) accent=0xE2E5EF;
        if(health<.28f) accent=0xFF6475;
        int base=switch(mode) {
            case 4 -> 0x233145;
            case 5 -> 0x141C2A;
            case 7 -> 0x301E29;
            case 8 -> 0x132A25;
            case 9 -> 0x101012;
            default -> 0x10121C;
        };
        float alpha=(float)m.s("opacity").num/100*(mode==4?.7f:mode==5?.5f:1);
        int old=RoundRect.radius;
        g.pushAt(x+w*.5f,y+h*.5f,1-.08f*(1-visibility)*(1-visibility));
        try {
            RoundRect.radius=mini?7:10;
            g.round(x,y+2,w,h,color(0x050611,alpha*.24f));
            g.round(x,y,w,h,color(base,alpha));
            int left=x+(mini?6:8),right=x+w-(mini?7:10);
            if(face) {
                int side=mini?20:26, top=y+(h-side)/2;
                RoundRect.radius=5;
                g.round(left-1,top-1,side+2,side+2,color(0xFFFFFF,.16f));
                if(Mc.isPlayer(tracked)) {
                    g.face(tracked,left,top,side);
                    for(int i=0;i<4;i++){
                        int px=left+(i%2==0?0:side-1),py=top+(i<2?0:side-1);
                        int dx=i%2==0?1:-1,dy=i<2?1:-1;
                        for(int row=0;row<3;row++){
                            int n=row==0?3:1;
                            g.fill(px+(dx<0?1-n:0),py+row*dy,px+(dx<0?1:n),py+row*dy+1,color(base,1));
                        }
                    }
                } else {
                    g.round(left,top,side,side,color(base,1));
                    String initial=name.substring(0,name.offsetByCodePoints(0,1));
                    g.textB(initial,left+(side-g.widthB(initial))/2,top+(side-8)/2,color(accent,1));
                }
                left+=side+(mini?6:9);
            }
            float weight=mini?1.06f:1.28f;
            int ty=y+(mini?6:8);
            int valueX=right-Math.round(g.widthB(hp)*weight);
            int limit=Math.max(1,(int)((valueX-left-18)/weight));
            String label=Plates.fitB(g,name,limit);
            bold(g,label,left,ty,weight,color(0xFAFAFF,1));
            bold(g,hp,valueX,ty,weight,color(0xFAFAFF,1));
            heart(g,valueX-12,ty+(mini?0:1),color(0xFF657D,1));
            int by=y+(mini?21:27),end=right;
            if(!range.isEmpty()){
                end-=g.width(range);
                g.text(range,end,by-3,color(0xD5DAE6,.95f));
                end-=7;
            }
            if(bar){
                RoundRect.radius=3;
                int width=end-left,bh=mode==5?2:mini?4:5;
                int fill=Math.round(width*health),trail=Math.round(width*delayed);
                g.round(left,by,width,bh,color(0xFFFFFF,.14f));
                if(trail>fill) g.round(left,by,trail,bh,color(0xFFFFFF,.48f));
                if(fill>0) {
                    int start=mode==9?0x989CAA:Plates.mix(accent,0x5146F8,.36);
                    g.round(left,by,fill,bh,color(accent,1));
                    if(fill>6) {
                        g.round(left,by,6,bh,color(start,1));
                        for(int i=3;i<fill-3;i+=2)
                            g.fill(left+i,by,left+Math.min(i+2,fill-3),by+bh,color(Plates.mix(start,accent,i/(double)fill),1));
                    }
                }
            }
            if(gearCount>0){
                RoundRect.radius=6;
                int width=gearCount*18+8, gx=x+(w-width)/2;
                g.round(gx,y+h+3,width,21,color(base,alpha));
                for(int i=0;i<gearCount;i++) g.item(gear[i],gx+5+i*18,y+h+5);
            }
        } finally { RoundRect.radius=old; g.pop(); }
    }

    private static void add(Object stack) {
        if(stack!=null && !Mc.empty(stack)) gear[gearCount++]=stack;
    }
    private static void bold(Gx g,String label,int x,int y,float scale,int color){
        g.pushAt(x,y,scale);
        try {g.textB(label,x,y,color);} finally {g.pop();}
    }
    static void heart(Gx g,int x,int y,int c){
        g.fill(x+1,y,x+4,y+1,c); g.fill(x+5,y,x+8,y+1,c);
        g.fill(x,y+1,x+9,y+4,c);
        for(int i=1;i<=4;i++) g.fill(x+i,y+3+i,x+9-i,y+4+i,c);
    }
    private static int color(int rgb,float alpha){
        return Math.round(255*visibility*alpha)<<24 | rgb&0xFFFFFF;
    }
    private static String number(float n){
        return n==(int)n?Integer.toString((int)n):String.format(Locale.ROOT,"%.1f",n);
    }
}
