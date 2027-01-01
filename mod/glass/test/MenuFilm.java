package dev.mog.client.core;
import java.awt.image.*;
import java.util.*;
import java.io.*;
import java.nio.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/** Renders the real menu controllers on a test graphics surface. Does not launch Minecraft. */
final class MenuFilm {
    static long now;
    static final int W=1280,H=720;
    static final ByteBuffer out=ByteBuffer.allocate(W*H*4).order(ByteOrder.LITTLE_ENDIAN);
    static BufferedImage winter;
    static class Frame extends Gx {
        @Override void image(String name,int x,int y,int w,int h,float u,float v,int sw,int sh,int tw,int th){
            if(winter==null)try(var in=getClass().getResourceAsStream("/assets/moglauncher/"+name)){
                winter=ImageIO.read(in);
            }catch(IOException e){throw new AssertionError(e);}
            var base=ctx.getTransform();
            ctx.scale(w/(double)sw,h/(double)sh);ctx.translate(-u,-v);
            ctx.drawImage(winter,0,0,null);ctx.setTransform(base);
        }
    }
    static void send(Gx g)throws IOException{
        int[] pixels=((DataBufferInt)g.canvas.getRaster().getDataBuffer()).getData();
        out.asIntBuffer().put(pixels);System.out.write(out.array());
    }
    public static void main(String[] args)throws Exception{
        Frame g=new Frame();g.begin(W,H);now=60_000_000_000L;
        var gui=new TitleGui("26.2");SeasonMenu.changed=0;
        GlassPortrait.start();GlassPortrait.job.get();
        PulseGui studio=null;
        for(int i=0;i<236;i++){
            now=60_000_000_000L+i*1_000_000_000L/30;
            if(i>=50){
                int y=i<93?-1:i<109?0:i<119?1:i<139?2:-1;
                gui.render(g,y<0?-1:127,y<0?-1:300+48*y);
                if(GlassFront.broken||GlassPortrait.failed)throw new AssertionError("scene");
            }
            if(i<64){
                float p=min(1f,(i+2)/48f); LoadFx.progress=1-(1-p)*(1-p);
                float fade=1f-Math.clamp((i-50)/14f,0f,1f);
                if(!GlassArt.loading(g,fade))throw new AssertionError("loading");
            }
            if(i==139){
                if(gui.click(127,396)!=TitleGui.Act.VISUALS)throw new AssertionError("menu hit");
                studio=new PulseGui(()->{},PulseGui.Page.MODULES);
            }
            if(studio!=null){
                int x=(int)(GlassMenu.left+98*GlassMenu.zoom),y=(int)(GlassMenu.top+208*GlassMenu.zoom);
                if(i==190){studio.click(x,y,0);studio.released();}
                studio.render(g,i>=181&&i<202?x:-1,y);
                if(GlassMenu.current!=studio)throw new AssertionError("glass");
            }
            send(g);
        }
        g.ctx.dispose();System.out.flush();
    }
}
