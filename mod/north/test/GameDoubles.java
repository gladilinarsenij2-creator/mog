package dev.mog.client.core;
import java.util.*;

// These test doubles are compiled in a temporary directory, never in the distributed mod.
class Gx {
    byte[] drawn;
    int blits;
    int sw=640,sh=360;
    java.awt.image.BufferedImage canvas;
    java.awt.Graphics2D ctx;
    final java.util.IdentityHashMap<Object,java.awt.image.BufferedImage> decoded=new java.util.IdentityHashMap<>();
    public void begin(int w,int h){
        sw=w;sh=h;
        if(ctx!=null)ctx.dispose();
        canvas=GlassArt.img(w,h);ctx=GlassArt.brush(canvas);
    }
    void scissor(int x,int y,int x1,int y1){if(ctx!=null)ctx.setClip(x,y,x1-x,y1-y);}
    void unscissor(){if(ctx!=null)ctx.setClip(null);}
    long uploads,uploadBytes,uploadPixels;
    Object texPng(String id,byte[] buf){
        uploads++;uploadBytes+=buf.length;
        var b=java.nio.ByteBuffer.wrap(buf);
        uploadPixels+=(long)b.getInt(16)*b.getInt(20);
        return buf;
    }
    void texRelease(Object id){decoded.remove(id);}
    void texBlit(Object o,float x,float y,int w,int h,float scale,int rgb){
        blits++;drawn=(byte[])o;
        if(ctx!=null)try{
            if(!decoded.containsKey(o))decoded.put(o,javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(drawn)));
            var prior=ctx.getComposite();
            ctx.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER,(rgb>>>24)/255f));
            var tx=java.awt.geom.AffineTransform.getTranslateInstance(x,y);tx.scale(1./scale,1./scale);
            ctx.drawImage(decoded.get(o),tx,null);ctx.setComposite(prior);
        }catch(Exception e){throw new AssertionError(e);}
    }
    int images,marks; List<String> texts=new ArrayList<>();
    int w(){return sw;} int h(){return sh;}
    void push(float k){} void pushAt(float k,float x,float y){} void pop(){}
    void center(String s,int x,int y,int c){texts.add(s);}
    void round(int x,int y,int w,int h,int c){}
    void text(String s,int x,int y,int c){texts.add(s);}
    int width(String s){return s.length()*6;}
    void fill(int x,int y,int x1,int y1,int c){if(ctx!=null){ctx.setColor(new java.awt.Color(c,true));ctx.fillRect(x,y,x1-x,y1-y);}}
    void grad(int x,int y,int x1,int y1,int a,int b){if(ctx!=null){ctx.setPaint(new java.awt.GradientPaint(0,y,new java.awt.Color(a,true),0,y1,new java.awt.Color(b,true)));ctx.fillRect(x,y,x1-x,y1-y);}}
    void image(String name,int x,int y,int w,int h,float u,float v,int sw,int sh,int tw,int th){
        if(u<0||v<0||u+sw>tw||v+sh>th)throw new AssertionError("atlas crop");
        images++;
        if(ctx!=null)try(var stream=Gx.class.getResourceAsStream("/assets/moglauncher/"+name)){
            var b=javax.imageio.ImageIO.read(stream);
            ctx.drawImage(b,x,y,x+w,y+h,(int)u,(int)v,(int)u+sw,(int)v+sh,null);
        }catch(Exception e){throw new AssertionError(e);}
    }
}
final class Brand {static void flame(Gx g,float a,float b,float c,int d,float e){}}
final class Icons { static void draw(Gx g,String icon,int a,int b,int c){} }
final class Backdrop {
    static void draw(Gx g,float alpha){}
    static void wordmark(Gx g,float a,float b,float c,float d,float e){}
}
final class Mc {
    static boolean playing=true;
    static boolean keyDown(int code){return false;}
    static String clip(){return "";}
    static List<Object> stock=new ArrayList<>();
    static Object self=new Object();
    static double x;
    static String serverId(){return "test-world";}
    static float myYaw(){return 90f;}
    static boolean inNether(){return false;}
    static int dust;
    static Object player(){return self;}
    static boolean inGame(){return true;}
    static boolean screenFree(){return playing;}
    static boolean onGround(){return true;}
    static double yVel(){return 0;}
    static double[] myPos(){return new double[]{x,64,0};}
    static void notify(String s){}
    static int guiScale(){return 2;}
    static int textWidth(String s){return s.length()*6;} static String userName(){return "Test";}
    static List<Object> inventory(){return stock;}
    static String itemName(Object i){return i.toString();}
    static String itemKey(Object i){return i.toString();}
    static int count(Object item){return 1;}
    static boolean empty(Object item){return item==null;}
    static void particle(String id,double x,double y,double z,double vx,double vy,double vz){dust++;}
}
final class GameApi {static int fps(){return 90;}}
final class Sprites {
    static boolean draw(Gx g,int sprite,double x,double y,double size,int argb){
        if(!Double.isFinite(size+x+y)||size<0)throw new AssertionError("sprite");
        if(g.ctx!=null){
            g.ctx.setColor(new java.awt.Color(argb,true));
            double r=size*.205;
            g.ctx.fill(new java.awt.geom.Ellipse2D.Double(x-r,y-r,r*2,r*2));
        }
        g.marks++;return true;
    }
}
