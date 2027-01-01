package dev.mog.client.core;

import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import static dev.mog.client.core.GlassMenu.*;
import static dev.mog.client.core.GlassArt.*;
import static dev.mog.client.core.GlassPrefs.*;

/**
 * Retained menu surfaces. Only a new or changed part gets a PNG and Gx texture.
 * No object referring to Gx, input targets or a live module goes to the worker.
 */
final class GlassTiles {
    static final int CAP=6_000_000;
    record Key(String id,int color,int x,int y,int w,int h,Object state){}
    record Style(int rgb,int radius,int opacity,int shine,int kind){}
    static final class Part {
        final Key key;
        final byte[] png;
        final int width,height;
        final Layer layer;
        final List<Hit> actions;
        Part(Key key,BufferedImage image,List<Hit> actions){
            this(key,new Encoded(image),actions);
        }
        Part(Key key,Encoded encoded,List<Hit> actions){
            this.key=key;png=encoded.png;width=encoded.width;height=encoded.height;this.actions=actions;
            layer=new Layer("studio_"+(sequence++));
        }
        int area(){return width*height;}
    }
    static final class Encoded {
        final byte[] png;
        final int width,height;
        Encoded(BufferedImage b){
            width=b.getWidth();height=b.getHeight();
            try{png=encode(b);}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
        }
    }
    static int sequence,area;
    static final LinkedHashMap<Key,Part> saved=new LinkedHashMap<>(64,.75f,true);
    static final ArrayList<Part> frame=new ArrayList<>(32),retired=new ArrayList<>();
    static Style shown;
    static CompletableFuture<Encoded> first,hero;
    static Style initial;
    static boolean warmed;
    static void warm(){
        if(warmed)return;
        warmed=true;
        var style=initial=style(0);
        first=CompletableFuture.supplyAsync(()->{
            var b=base(style);
            var f=brush(img(1,1));
            f.setFont(font(16,false));f.getFontMetrics().stringWidth("Интерфейс Hit");
            f.dispose();return new Encoded(b);
        });
        hero=first.thenApplyAsync(ignored->new Encoded(preview(style)));
    }
    static Style style(int kind){return new Style(color(),get("radius"),96,get("shine"),kind);}
    static void begin(){
        targets.clear();frame.clear();
        int kind=GlassChat.open?3:tab==0?0:tab==3?1:tab==6?4:tab==7?5:2;
        if(dragging==null||shown==null||shown.kind!=kind)shown=style(kind);
        var key=new Key("base",0,-36,-36,W+72,H+72,shown);
        Part part=saved.get(key);
        if(part==null){
            var b=shown.equals(initial)&&first!=null&&!first.isCompletedExceptionally()?first.getNow(null):null;
            first=null;
            part=new Part(key,b==null?new Encoded(base(shown)):b,List.of());
            add(part);
        }
        frame.add(part);
    }
    static BufferedImage preview(Style style){
        int rgb=style.rgb;
        var bitmap=img(456,307);
        Graphics2D g=brush(bitmap);g.translate(-678,-89);
        var clip=g.getClip();int radius=style.radius();
        g.setClip(new RoundRectangle2D.Float(679,90,454,305,radius*2,radius*2));
        glow(g,905,225,164,rgb,76);
        glow(g,971,179,128,MINT,28);
        g.setStroke(new BasicStroke(1.0f));
        for(int i=0;i<3;i++){
            int r=82+13*i;
            g.setColor(c(rgb,49-i*11));g.drawOval(905-r,217-r,2*r,2*r);
        }
        g.setColor(c(MINT,230));g.fillOval(989,151,6,6);g.setColor(c(rgb,203));g.fillOval(821,264,5,5);
        mark(g,854,171,3.2f,0x15151f);prism(g,854,166,3.2f,rgb);
        text(g,"Предпросмотр",701,123,15,false,DIM,255);
        g.setClip(clip);g.dispose();return bitmap;
    }
    static void preview(){
        var key=new Key("preview",shown.rgb,678,89,456,307,shown.radius);
        Part part=saved.get(key);
        if(part==null){
            var b=shown.equals(initial)&&hero!=null&&!hero.isCompletedExceptionally()?hero.getNow(null):null;
            hero=null;
            part=new Part(key,b==null?new Encoded(preview(shown)):b,List.of());
            add(part);
        }
        frame.add(part);
    }
    static void add(Part p){area+=p.area();saved.put(p.key,p);}
    static void remove(Part p){
        area-=p.area();
        if(p.layer.tex!=null)retired.add(p);
    }
    static void part(String id,int x,int y,int w,int h,Object state,Runnable painter){
        piece(id,x,y,w,h,state,painter,false);
    }
    // A replacement slot never retains drafts, chat messages or earlier slider positions.
    static void slot(String id,int x,int y,int w,int h,Object state,Runnable painter){
        piece(id,x,y,w,h,state,painter,true);
    }
    static void piece(String id,int x,int y,int w,int h,Object state,Runnable painter,boolean replace){
        var key=new Key(id,color(),x,y,w,h,state);
        Part part=saved.get(key);
        if(part==null){
            if(replace)discard(id);
            int start=targets.size();
            var b=img(w,h);g=brush(b);g.translate(-x,-y);
            try{painter.run();}
            finally{g.dispose();g=null;}
            part=new Part(key,b,List.copyOf(targets.subList(start,targets.size())));
            add(part);
        }else targets.addAll(part.actions);
        frame.add(part);
    }
    static void discard(String id){
        var it=saved.values().iterator();
        while(it.hasNext()){
            var old=it.next();
            if(old.key.id.equals(id)){it.remove();remove(old);}
        }
    }
    static void finish(){
        var it=saved.values().iterator();
        while((saved.size()>96||area>CAP)&&it.hasNext()){
            Part part=it.next();
            if(!frame.contains(part)){it.remove();remove(part);}
        }
    }
    static void release(Gx ctx){
        for(int i=0;i<retired.size();i++)retired.get(i).layer.release(ctx);
        retired.clear();
    }
    static int alpha(Key key,int opacity){
        return switch(key.id){
            case "base"->opacity*(157+get("opacity"))/253;
            case "sample"->opacity*get("opacity")/96;
            default->opacity;
        };
    }
    static void show(Gx ctx,int opacity)throws Exception{
        if(!retired.isEmpty())release(ctx);
        for(int i=0;i<frame.size();i++){
            Part p=frame.get(i);Key k=p.key;
            if(p.layer.tex==null)p.layer.load(ctx,p.png,p.width,p.height);
            int alpha=alpha(k,opacity);
            p.layer.show(ctx,left+k.x*zoom,top+k.y*zoom,k.w*zoom,alpha);
        }
    }
    static BufferedImage capture(){
        var b=img(W,H);var a=brush(b);
        for(Part p:frame){
            Key k=p.key;
            try{
                a.setComposite(AlphaComposite.SrcOver.derive(alpha(k,255)/255f));
                var image=javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(p.png));
                a.drawImage(image,k.x,k.y,k.w,k.h,null);
                a.setComposite(AlphaComposite.SrcOver);
            }catch(java.io.IOException failure){throw new java.io.UncheckedIOException(failure);}
        }
        a.dispose();return b;
    }
    static BufferedImage base(Style st){
        var b=img((W+72)/2,(H+72)/2);var a=brush(b);
        a.translate(18,18);a.scale(.5,.5);
        int radius=st.radius+8;
        a.setComposite(AlphaComposite.Src);
        for(int i=7;i>=1;i--){
            a.setColor(c(0x03030c,(8-i)*(8-i)*2));a.fillRoundRect(-4*i,4-4*i,W+8*i,H+8*i,2*radius+i*7,2*radius+i*7);
        }
        int alpha=Math.min(248,111+st.opacity*3/2);
        a.setPaint(new GradientPaint(0,0,c(0x1b1b28,alpha),W*.83f,H,c(0x0d0e16,alpha)));
        a.fillRoundRect(0,0,W,H,2*radius,2*radius);
        a.setComposite(AlphaComposite.SrcOver);
        a.setStroke(new BasicStroke(1.7f));a.setColor(c(0xdcd9ff,46));a.drawRoundRect(0,0,W,H,2*radius,2*radius);
        if(st.kind==3)plate(a,14,14,299,656,st,true);
        else{
            plate(a,14,14,211,656,st,true);
            if(st.kind==5){
                plate(a,241,89,893,568,st,false);
            }else if(st.kind==4){
                for(int i=0;i<4;i++)plate(a,241+(i%2)*455,89+(i/2)*292,438,276,st,false);
            }else if(st.kind==0){
                plate(a,241,89,421,568,st,false);plate(a,678,89,456,307,st,false);plate(a,678,411,456,246,st,false);
            }else if(st.kind==1){
                plate(a,241,89,442,568,st,false);plate(a,700,89,434,568,st,false);
            }else{
                plate(a,241,89,313,568,st,false);plate(a,570,89,564,568,st,false);
            }
        }
        a.dispose();return b;
    }
    static void plate(Graphics2D a,int x,int y,int w,int h,Style st,boolean nav){
        int r=Math.min(24,st.radius)*2;
        a.setColor(c(nav?0x10111b:0x1a1b28,Math.min(243,100+st.opacity)));a.fillRoundRect(x,y,w,h,r,r);
        a.setColor(c(0xe4ddff,13+st.shine/4));a.setStroke(new BasicStroke(1.5f));a.drawRoundRect(x+1,y+1,w-2,h-2,r,r);
        a.setColor(c(st.rgb,24+st.shine/2));line(a,x+r/2,y+1,x+w*.38,y+1,1.3f);
    }
}
