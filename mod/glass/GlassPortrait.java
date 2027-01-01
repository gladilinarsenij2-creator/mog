package dev.mog.client.core;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.nio.file.*;
import java.util.concurrent.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;
import static dev.mog.client.core.GlassArt.*;

/** Local avatar drawn from the 64×64 Hit wardrobe skin. Each visible face has its own UVs.
 * Only immutable image data enters the background thread. Texture registration stays on the client thread. */
final class GlassPortrait {
    static final Layer body=new Layer("pose"),face=new Layer("head"),sword=new Layer("blade"),
        wisp=new Layer("pet"),shadow=new Layer("shadow");
    static final Layer[] layers={body,face,sword,wisp,shadow};
    static final int[][] dims={{384,604},{384,604},{360,504},{524,416},{440,96}};
    static CompletableFuture<byte[][]> job;
    static boolean failed;
    static volatile BufferedImage avatar;
    static long arrived;
    static BufferedImage read(String asset)throws Exception{
        try(var in=GlassPortrait.class.getResourceAsStream("/assets/hit/glass/"+asset+".png")){
            return in==null?null:ImageIO.read(in);
        }
    }
    static BufferedImage skin()throws Exception{
        var f=Path.of("config","moglauncher-skin.txt");
        try{
            if(Files.isRegularFile(f)&&Files.size(f)<=6100){
                int[] p=SkinShare.decode(Files.readString(f).trim());
                if(p!=null&&p.length==4096){
                    var b=img(64,64);b.setRGB(0,0,64,64,p,0,64);return b;
                }
            }
        }catch(Exception e){System.err.println("[Hit] Не удалось прочитать скин, использую стандартный.");}
        var fallback=read("hit-prism");
        return fallback!=null?fallback:read("hit-winter");
    }
    static BufferedImage badge(BufferedImage skin){
        var b=img(64,64);var g=brush(b);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(skin,0,0,64,64,8,8,16,16,null);
        g.drawImage(skin,0,0,64,64,40,8,48,16,null);
        g.dispose();return b;
    }
    /** Oblique camera with fixed light direction and a raised outer skin layer. */
    static void limb(Graphics2D g,BufferedImage skin,int u,int v,int u2,int v2,int width,int height,int d,
                     double x,double y,double roll,double yaw){
        var tf=g.getTransform();
        g.translate(192+x*16,51+y*16);
        g.rotate(roll);
        double angle=.18,sd=sin(yaw),cd=cos(yaw);
        double dx=16*cd,dy=16*sd*sin(angle),dz=16*sd,dzy=-16*cd*sin(angle),hy=16*cos(angle);
        double left=-width*dx/2-d*dz/2,top=(-width*dy-d*dzy)/2;
        for(int i=0;i<2;i++){
            boolean outer=i==1;
            var old=g.getTransform();
            if(outer){g.translate(0,-hy*.23);g.scale(1+.45/width,1+.46/height);}
            int a=outer?u2:u,b=outer?v2:v;
            cloth(g,skin,a+d,b,width,d,new AffineTransform(dx,dy,-dz,-dzy,left+d*dz,top+d*dzy),1.11);
            cloth(g,skin,a+d+width,b+d,d,height,new AffineTransform(dz,dzy,0,hy,left+width*dx,top+width*dy),.71);
            cloth(g,skin,a+d,b+d,width,height,new AffineTransform(dx,dy,0,hy,left,top),1.0);
            g.setTransform(old);
        }
        g.setTransform(tf);
    }
    static void cloth(Graphics2D g,BufferedImage skin,int x,int y,int w,int h,AffineTransform pose,double light){
        var part=img(w,h);
        for(int i=0;i<w;i++)for(int j=0;j<h;j++){
            int p=skin.getRGB(x+i,y+j);
            float k=(float)(light*(1-.09*j/h));int r=(p>>16)&255,gr=(p>>8)&255,b=p&255;
            part.setRGB(i,j,(p&0xff000000)|(min(255,(int)(r*k))<<16)|(min(255,(int)(gr*k+2))<<8)|min(255,(int)(b*k+12)));
        }
        g.drawImage(part,pose,null);
    }
    static byte[][] prepare(){
        try{
            byte[][] frames=new byte[layers.length][];
            var tex=skin();
            if(tex!=null){
                avatar=badge(tex);
                var torso=img(384,604);var g=brush(torso);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                limb(g,tex,32,48,48,48,4,12,4,5.68,7.88,-.09,.34);
                limb(g,tex,16,48,0,48,4,12,4,1.92,20,-.041,.32);
                limb(g,tex,0,16,0,32,4,12,4,-1.89,20,.065,.30);
                limb(g,tex,16,16,16,32,8,12,4,0,8,0,.32);
                limb(g,tex,40,16,40,32,4,12,4,-5.75,8.05,.112,.32);g.dispose();
                frames[0]=encode(torso);
                var head=img(384,604);g=brush(head);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                limb(g,tex,0,0,32,0,8,8,8,0,0,-.041,.16);g.dispose();frames[1]=encode(head);
            }
            var blade=img(360,504);var g=brush(blade);
            glow(g,180,205,173,0x9c92ff,59);glow(g,180,308,148,0x72e4ce,34);
            g.rotate(-.27,180,252);
            g.drawImage(read("frostblade"),60,18,240,470,null);g.dispose();frames[2]=encode(blade);
            try(var in=GlassPortrait.class.getResourceAsStream("/assets/hit/glass/wisp.png")){frames[3]=in.readAllBytes();}
            var shade=img(440,96);g=brush(shade);g.scale(1,.217);
            glow(g,220,220,219,0x222250,160);glow(g,220,220,131,0x252955,137);g.dispose();frames[4]=encode(shade);
            return frames;
        }catch(Exception e){throw new CompletionException(e);}
    }
    static void start(){
        if(job==null&&shadow.tex==null&&!failed)job=CompletableFuture.supplyAsync(GlassPortrait::prepare);
    }
    static void draw(Gx g,boolean motion,double t){
        if(failed)return;
        start();
        try{
            if(job!=null){
                if(!job.isDone())return;
                var pixels=job.join();job=null;
                for(int i=0;i<layers.length;i++)if(pixels[i]!=null)layers[i].load(g,pixels[i],dims[i][0],dims[i][1]);
                arrived=System.nanoTime();
            }
            float a=motion?GlassFront.ease((System.nanoTime()-arrived)/360_000_000f):1;
            int opacity=(int)(255*a);
            boolean prism=SeasonMenu.theme==SeasonMenu.PRISM;
            float h=g.h(),x=g.w()*.51f;
            float y=h*(prism?.883f:.797f)+(1-a)*.018f*h;
            float k=min(h*(prism?1.167f:1),g.w()*.77f);
            if(body.tex!=null){
                shadow.show(g,x-k*.131f,y-k*.026f,k*.264f,opacity);
                shadow.show(g,x-k*.081f,y-k*.019f,k*.162f,opacity);
                body.show(g,x-k*.117f,y-k*.342f,k*.234f,opacity);
                face.show(g,x-k*.117f,y-k*.342f+(float)sin(t*1.98)*k*.0015f,k*.234f,opacity);
            }
            float sx=body.tex==null?x:x-k*.17f;
            shadow.show(g,sx-.043f*k,y-.003f*k,.096f*k,opacity);
            sword.show(g,sx-.096f*k,y-.177f*k,k*.144f,opacity);
            float px=x+k*(.107f+.008f*(float)sin(t*1.7)),py=y-k*(.255f+.012f*(float)sin(t*2.35));
            shadow.show(g,px,y-.007f*k,k*.115f,(int)(opacity*.33f));
            wisp.show(g,px,py,k*.112f,opacity);
        }catch(Throwable e){failed=true;System.err.println("[Hit] Аватар: "+e);}
    }
}
