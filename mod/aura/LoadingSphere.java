package dev.mog.client.core;

final class LoadingSphere {
    static boolean draw(Gx g,float opacity){
        if(!Modules.get("hud_style").s("sphere14").bool)return false;
        int width=g.w(),height=g.h(),cx=width/2,cy=height/2;
        int radius=Math.max(18,Math.min(width,height)/6);
        double time=System.nanoTime()*1e-9;
        g.fill(0,0,width,height,Labels.tint(0x090910,opacity));
        for(int i=0;i<430;i++){
            double y=1-(i+.5)/215, a=i*2.39996323+time*.52;
            double r=Math.sqrt(1-y*y),z=r*Math.sin(a);
            int x=cx+(int)(radius*r*Math.cos(a));
            int py=cy+(int)(radius*(y*.95+.312*z));
            g.fill(x,py,x+1,py+1,Labels.tint(0xffffff,opacity*(.61+.38*z)));
        }
        for(int i=1;i<=88;i++){
            int x=(int)((time*(14+i%23)+i*191)%width);
            int y=(i*137)%height;
            g.fill(x,y,x+1+i%5,y+1,Labels.tint(0xffffff,opacity*(.18+.09*(i%6))));
        }
        return true;
    }
}
