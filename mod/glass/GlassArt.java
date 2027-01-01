package dev.mog.client.core;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import static java.lang.Math.*;
import static dev.mog.client.core.GlassPrefs.*;

final class GlassArt {
    private static final class Face{
        static final Font family=load();
        private static Font load(){
            try(InputStream in=GlassArt.class.getResourceAsStream("/assets/hit/glass/inter.ttf")){
                return Font.createFont(Font.TRUETYPE_FONT,in);
            }catch(Exception e){return new Font("SansSerif",Font.PLAIN,14);}
        }
    }
    static Font font(float size,boolean bold){
        return Face.family.deriveFont(bold?Font.BOLD:Font.PLAIN,size);
    }
    static Color c(int rgb,int alpha){return new Color((rgb&0xffffff)|(Math.clamp(alpha,0,255)<<24),true);}
    static Graphics2D brush(BufferedImage b){
        var g=b.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        return g;
    }
    static BufferedImage img(int w,int h){return new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);}
    static void text(Graphics2D g,String s,float x,float y,float size,boolean bold,int rgb,int a){
        g.setFont(font(size,bold));g.setColor(c(rgb,a));g.drawString(s,x,y);
    }
    static void line(Graphics2D g,double x,double y,double x2,double y2,float stroke){
        g.setStroke(new BasicStroke(stroke,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.draw(new Line2D.Double(x,y,x2,y2));
    }
    static void glow(Graphics2D g,int x,int y,int r,int rgb,int a){
        g.setPaint(new RadialGradientPaint(x,y,r,new float[]{0,.48f,1},new Color[]{c(rgb,a),c(rgb,a/3),c(rgb,0)}));
        g.fillOval(x-r,y-r,2*r,2*r);
    }
    static void pane(Graphics2D g,int x,int y,int w,int h,int radius,int a,int accent,int shine){
        int arc=Math.min(Math.min(w,h)-1,2*radius);
        Shape shape=new RoundRectangle2D.Float(x+.65f,y+.65f,w-1.3f,h-1.3f,arc,arc);
        g.setPaint(new GradientPaint(x,y,c(0x181921,a),x+w*.64f,y+h,c(0x0b0c12,a)));g.fill(shape);
        g.setPaint(new GradientPaint(x,y,c(accent,shine*20/100),x+w*.6f,y+h*.7f,c(accent,0)));g.fill(shape);
        g.setPaint(new LinearGradientPaint(x,y,x+w*.35f,y+h,new float[]{0,.15f,.72f,1},new Color[]{
            c(0xffffff,32+shine/2),c(0xffffff,12+shine/4),c(0xffffff,10+shine/6),c(accent,18+shine/3)}));
        g.setStroke(new BasicStroke(1.2f));g.draw(shape);
    }
    static final Path2D leftRibbon=ribbon(new int[]{16,6,31,6,25,29,44,21,40,35,21,43,17,58,2,58});
    static final Path2D rightRibbon=ribbon(new int[]{48,6,63,6,49,58,34,58});
    static Path2D ribbon(int[] points){
        Path2D p=new Path2D.Float();p.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2)p.lineTo(points[i],points[i+1]);
        p.closePath();return p;
    }
    static void mark(Graphics2D g,int x,int y,float k,int color){
        var t=g.getTransform();g.translate(x,y);g.scale(k*.5,k*.5);g.setColor(c(color,255));
        g.fill(leftRibbon);g.fill(rightRibbon);g.setTransform(t);
    }
    static void prism(Graphics2D g,int x,int y,float k,int rgb){
        var t=g.getTransform();g.translate(x,y);g.scale(k*.5,k*.5);
        var stroke=g.getStroke();
        boolean purple=rgb==0xac99ff||rgb==0xad9aff;
        g.setPaint(new GradientPaint(14,6,c(purple?0xc8bdff:rgb,255),25,58,purple?c(0x8363f4,255):c(rgb,255).darker()));
        g.fill(leftRibbon);
        g.setPaint(new GradientPaint(45,5,c(0xe4ddff,255),48,57,c(purple?0x9b84fc:rgb,255)));
        g.fill(rightRibbon);g.setColor(c(0xffffff,145));
        line(g,25,29.8,43,22.2,1.3f);
        g.setColor(c(0x392184,81));line(g,21,42,39,34,1.35f);
        g.setTransform(t);g.setStroke(stroke);
    }
    // Straight alpha, one scanline at a time. Avoid ImageIO disk cache and per-pixel allocation.
    static void chunk(DataOutputStream out,String name,byte[] bytes)throws IOException{
        var crc=new CRC32();byte[] n=name.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        out.writeInt(bytes.length);out.write(n);out.write(bytes);crc.update(n);crc.update(bytes);out.writeInt((int)crc.getValue());
    }
    static byte[] encode(BufferedImage b)throws IOException{
        int w=b.getWidth(),h=b.getHeight();
        var out=new ByteArrayOutputStream();var png=new DataOutputStream(out);
        png.writeLong(0x89504e470d0a1a0aL);
        chunk(png,"IHDR",java.nio.ByteBuffer.allocate(13).putInt(w).putInt(h).put((byte)8).put((byte)6).array());
        int[] pixels=((DataBufferInt)b.getRaster().getDataBuffer()).getData();
        var idat=new ByteArrayOutputStream();byte[] row=new byte[1+w*4];
        Deflater def=new Deflater(1);
        try(var z=new DeflaterOutputStream(idat,def,32768)){
            int p=0;for(int y=0;y<h;y++){
                for(int i=1;i<row.length;i+=4){int v=pixels[p++];row[i]=(byte)(v>>16);row[i+1]=(byte)(v>>8);row[i+2]=(byte)v;row[i+3]=(byte)(v>>>24);}
                z.write(row);
            }
        }finally{def.end();}
        chunk(png,"IDAT",idat.toByteArray());chunk(png,"IEND",new byte[0]);return out.toByteArray();
    }
    static class Layer {
        Object tex;int w,h;String name;int flip;
        Layer(String n){name="glass_"+n;}
        void load(Gx g,BufferedImage im)throws Exception{load(g,encode(im),im.getWidth(),im.getHeight());}
        void load(Gx g,byte[] bytes,int width,int height)throws Exception{
            Object newer=g.texPng(name+"_"+(flip++&1),bytes);release(g);tex=newer;w=width;h=height;
        }
        void release(Gx g){if(tex!=null){g.texRelease(tex);tex=null;}}
        void show(Gx g,float x,float y,float width,int alpha){
            if(tex!=null&&alpha>0&&width>0)g.texBlit(tex,x,y,w,h,w/width,(Math.min(255,alpha)<<24)|0xffffff);
        }
    }
    static final Map<Long,Layer> cards=new LinkedHashMap<>(40,.75f,true);
    static boolean cardFailed,loaderFailed,mapFailed;
    static int sequence;
    static void round(Gx g,int x,int y,int w,int h,int argb){
        int rgb=argb&0xffffff,alpha=argb>>>24;
        boolean accent=rgb==0x7c5cff||rgb==0x8b6bff;
        boolean highlight=rgb==0x302f3c||rgb==0x8b6bff;
        int kind=(accent?2:0)+(highlight?1:0);
        if(!surface(g,x,y,w,h,kind,min(255,alpha*255/(accent?192:176))))g.round(x,y,w,h,argb);
    }
    static boolean card(Gx g,int x,int y,int w,int h){return surface(g,x,y,w,h,0,255);}
    static boolean surface(Gx g,int x,int y,int w,int h,int kind,int alpha){
        if(!on("hud")||cardFailed||w<5||h<5||w>600||h>420)return false;
        try{
            int scale=3;
            long key=((long)get("accent")<<50)|((long)get("radius")<<44)|((long)get("shine")<<36)|((long)get("opacity")<<28)|((long)kind<<24)|((long)w<<12)|h;
            Layer l=cards.get(key);
            if(l==null){
                if(cards.size()>=40){
                    var it=cards.entrySet().iterator();var oldest=it.next();it.remove();oldest.getValue().release(g);
                }
                var b=img(w*scale,h*scale);var a=brush(b);
                int radius=min(min(w*scale,h*scale)/2,get("radius")*3/5);
                pane(a,0,0,w*scale,h*scale,radius,get("opacity")*255/100,color(),get("shine"));
                if(kind!=0){
                    a.setColor(c(color(),new int[]{0,48,77,125}[kind]));
                    a.fillRoundRect(1,1,w*scale-2,h*scale-2,2*radius,2*radius);
                }
                a.dispose();
                l=new Layer("hud_"+sequence++);l.load(g,b);cards.put(key,l);
            }
            l.show(g,x,y,w,alpha);return true;
        }catch(Throwable e){cardFailed=true;System.err.println("[Hit] Панели: "+e);return false;}
    }
    static boolean effects(Gx g){
        if(!mapFailed&&on("map"))try{GlassMap.render(g);}catch(Throwable e){mapFailed=true;System.err.println("[Hit] Карта: "+e);}
        return false;
    }
    /** Monogram on transparent graphite. Stored as a single texture for both the title and loading screens. */
    static BufferedImage jewel(int rgb){
        var b=img(640,640);var g=brush(b);
        glow(g,320,314,288,rgb,43);glow(g,334,354,192,0x623fff,29);
        mark(g,186,195,8.3f,0x15151f);
        prism(g,186,183,8.3f,rgb);
        g.dispose();return b;
    }
    static final Layer logo=new Layer("loading"),track=new Layer("track"),bar=new Layer("fill"),light=new Layer("tip");
    static int lastColor;
    static long lastFrame;
    static float shown;
    static void loadingArt(Gx g,int rgb)throws Exception{
        logo.load(g,jewel(rgb));
        var b=img(960,24);var a=brush(b);
        a.setColor(c(0xe8e5ff,28));a.fillRoundRect(0,0,960,24,24,24);a.dispose();track.load(g,b);
        b=img(960,24);a=brush(b);
        a.setPaint(new GradientPaint(0,0,c(0x6246df,255),932,0,c(rgb,255)));a.fillRoundRect(0,0,960,24,24,24);
        a.dispose();bar.load(g,b);
        b=img(120,120);a=brush(b);glow(a,60,60,59,rgb,95);a.setColor(c(rgb,255));a.fillOval(48,48,24,24);a.dispose();light.load(g,b);
        lastColor=rgb;
    }
    static boolean loading(Gx g,float opacity){
        if(!on("loading")||loaderFailed)return false;
        try{
            int alpha=Math.clamp((int)(opacity*255),0,255);
            if(alpha<4)return true;
            int w=g.w(),h=g.h(),rgb=color();
            if(logo.tex==null||lastColor!=rgb)loadingArt(g,rgb);
            long now=System.nanoTime();double dt=(now-lastFrame)*1e-9;
            if(dt>1.5||LoadFx.progress<.01&&shown>.98f)shown=0;
            lastFrame=now;
            float target=Float.isFinite(LoadFx.progress)?Math.clamp(LoadFx.progress,0f,1f):0;
            boolean motion=on("motion");
            shown=motion?(float)(shown+(target-shown)*(1-exp(-Math.min(.1,dt)*22))):target;
            if(abs(shown-target)<.002||target>=1)shown=target;
            double t=motion?now*1e-9*get("speed")/100.:0;
            float cx=w*.5f,cy=h*.426f,d=(float)(min(w*.39,h*.468)*(1+.017*sin(t*2.35)));
            g.grad(0,0,w,h,(alpha<<24)|0x111016,(alpha<<24)|0x101014);
            logo.show(g,cx-d/2,cy-d/2,d,alpha);
            float length=min(w*.339f,h*.65f),tx=cx-length*.5f,ty=h*.702f,r=length*.125f;
            track.show(g,tx,ty,length,alpha);
            if(shown>0){
                int end=(int)ceil(tx+length*shown);
                g.scissor((int)tx,(int)ty-1,end,(int)ceil(ty+length*.025f)+1);
                try{bar.show(g,tx,ty,length,alpha);}finally{g.unscissor();}
                light.show(g,min(tx+length-r*.1f,tx+length*shown)-r*.5f,ty-r*.4f,r,alpha);
            }
            return true;
        }catch(Throwable e){loaderFailed=true;System.err.println("[Hit] Экран загрузки: "+e);return false;}
    }
}
