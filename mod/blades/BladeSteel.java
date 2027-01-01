package dev.mog.client.core;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import java.util.List;
import java.util.zip.*;
import java.util.concurrent.*;
import static dev.mog.client.core.GlassArt.*;

/** One source of geometry for the workbench card and Minecraft's extruded handheld item. */
final class BladeSteel {
    static final String[] SHAPES={"Исходный","Рапира","Сабля","Палаш"};
    static final String[] NAMES={"Аметист","Лёд","Янтарь","Нефрит","Сталь"};
    static final int[] STONE={0xad9aff,0x82e0ff,0xffac5e,0x66efbd,0xdbe3fa};
    static final int[] SHADE={0x5842c3,0x2573bc,0xc64421,0x078580,0x526188};
    static final String[] GRADE={"wooden","stone","copper","iron","golden","diamond","netherite"};
    static final int[] EDGE={0xc28754,0x909db2,0xf79767,0xddecff,0xffc460,0x73efe5,0xa18cae};
    static Path2D.Double polygon(double... points) {
        var p=new Path2D.Double();p.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2)p.lineTo(points[i],points[i+1]);
        p.closePath();return p;
    }
    static void cut(Graphics2D g,Shape p,int rgb,int stroke){
        if(stroke>0){g.setStroke(new BasicStroke(stroke,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.setColor(c(0x12142c,255));g.draw(p);}
        g.setColor(c(rgb,255));g.fill(p);
    }
    // Local blade axis is +X. Origin at the pommel, tip at 150.
    static void blade(Graphics2D graphics,int shape,int metal,int grade){
        Graphics2D g=(Graphics2D)graphics.create();
        int a=STONE[metal],b=SHADE[metal],h=EDGE[grade],ink=0x14182f;
        if(shape==0){a=0xc9d1df;b=0x66728c;}
        var p=new Path2D.Double();var ridge=new Path2D.Double();
        if(shape==2){
            p.moveTo(36,-6);p.curveTo(84,-3,120,-7,145,-20);p.curveTo(136,-1,105,14,36,6);p.closePath();
            ridge.moveTo(36,-1);ridge.curveTo(80,3,118,-4,145,-20);ridge.lineTo(144,15);ridge.lineTo(36,15);ridge.closePath();
        }else{
            int w=shape==1?4:shape==3?11:7;
            p=shape==3?polygon(36,-7,55,-11,60,-8,64,-10,127,-9,151,0,127,9,64,10,60,8,55,11,36,7):
                polygon(36,-w,120,-w*.75,150,0,120,w*.75,36,w);
            ridge=polygon(36,-.9,150,0,142,15,36,15);
        }
        cut(g,p,b,3);
        Shape old=g.getClip();g.clip(p);
        g.setPaint(new LinearGradientPaint(35,-7,147,7,new float[]{0,.12f,.4f,.55f,.81f,1},new Color[]{c(a,255),c(0xfafaff,255),c(a,255),c(0xffffff,255),c(a,255),c(0xffffff,255)}));
        g.fill(p);
        g.setPaint(new GradientPaint(55,0,c(b,255),113,7,c(a,255)));
        g.fill(ridge);
        g.setColor(c(0xffffff,155));g.setStroke(new BasicStroke(.96f));g.draw(p);
        for(int i=0;i<3;i++)cut(g,polygon(76+i*4,-12,78+i*4,-12,70+i*4,11,68+i*4,11),0xf0f0ff,0);
        g.setClip(old);
        cut(g,new RoundRectangle2D.Double(4,-3.6,33,7.2,3,3),0x302a4b,3);
        g.setColor(c(0x736e91,230));for(int i=10;i<33;i+=5)line(g,i,-3,i-3,3,1.3f);
        cut(g,polygon(-2,0,4,-6,9,0,4,6),h,2);
        cut(g,polygon(1,0,4,-3,7,0,4,3),b,0);
        if(shape==1||shape==2){
            Path2D loop=new Path2D.Double();loop.moveTo(37,shape==1?-12:-5);
            loop.curveTo(13,-31,10,-10,29,-1);loop.curveTo(42,19,14,21,6,3);
            g.setStroke(new BasicStroke(4.5f));g.setColor(c(ink,255));g.draw(loop);
            g.setStroke(new BasicStroke(2.2f));g.setColor(c(h,255));g.draw(loop);
        }
        int reach=shape==1?21:shape==3?24:17;
        cut(g,polygon(30,-3,32,-reach+4,42,-reach,38,-reach+7,40,-5,48,0,40,5,38,reach-7,42,reach,32,reach-4,30,3),h,3);
        cut(g,polygon(30,0,33,-7,45,0,33,7),ink,1);
        cut(g,polygon(32,0,35,-4,41,0,35,4),a,0);
        cut(g,polygon(35,-4,35,0,41,0),0xffffff,0);
        g.dispose();
    }
    static byte[] texture(int shape,int metal,int grade)throws Exception{
        BufferedImage im=img(128,128);var g=brush(im);g.translate(10,118);g.rotate(-Math.PI*.25);
        if(shape==2)g.scale(.90,.90);
        blade(g,shape,metal,grade);g.dispose();
        return encode(im);
    }
    static String name(int s,int m){return "Hit-Steel-v1-"+s+"-"+m+".zip";}
    static final List<String> OWN=new ArrayList<>();
    static {for(int s=1;s<SHAPES.length;s++)for(int m=0;m<NAMES.length;m++)OWN.add("file/"+name(s,m));}
    static void put(ZipOutputStream z,String key,byte[] b)throws IOException{
        z.putNextEntry(new ZipEntry(key));z.write(b);z.closeEntry();
    }
    static List<String> write(Path dir,int shape,int metal){
        if(shape==0)return List.of();
        Path f=dir.resolve(name(shape,metal));
        if(!OWN.contains("file/"+f.getFileName()))throw new IllegalArgumentException("blade");
        try{
            Files.createDirectories(dir);
            if(!Files.exists(f)){
                Path tmp=Files.createTempFile(dir,"Hit-Steel-", ".part");
                try{
                    try(var z=new ZipOutputStream(Files.newOutputStream(tmp))){
                        put(z,"pack.mcmeta",("{\"pack\":{\"description\":\"Hit | "+SHAPES[shape]+" · "+NAMES[metal]+"\",\"pack_format\":75,\"min_format\":[75,0],\"max_format\":[97,99]}}").getBytes(java.nio.charset.StandardCharsets.UTF_8));
                        for(int i=0;i<GRADE.length;i++)put(z,"assets/minecraft/textures/item/"+GRADE[i]+"_sword.png",texture(shape,metal,i));
                        put(z,"pack.png",texture(shape,metal,5));
                    }
                    Files.move(tmp,f);
                } finally{Files.deleteIfExists(tmp);}
            }
            return List.of("file/"+f.getFileName());
        }catch(Exception e){throw new CompletionException(e);}
    }
    static int wanted=-1,applied=-1,working;
    static long changed;
    static CompletableFuture<List<String>> work;
    static CompletableFuture<?> reload;
    static void tick(){
        int s=Modules.on("custom_hand")?Math.clamp(SwordFrames.form.mode,0,3):0;
        int m=Math.clamp(SwordFrames.metal.mode,0,4);
        int target=s==0?0:10*s+m;
        long now=System.nanoTime();
        if(wanted!=target){wanted=target;changed=now;}
        if(reload!=null&&!reload.isDone() || Packs.reload!=null&&!Packs.reload.isDone())return;
        try{
            if(reload!=null){var done=reload;reload=null;done.join();applied=working;}
            if(work!=null){
                if(!work.isDone())return;
                var done=work;work=null;
                if(wanted==working)reload=GameApi.apply(done.join(),OWN);
                return;
            }
            if(applied==target || now-changed<450_000_000L || !Mc.screenFree())return;
            working=target;
            var dir=GameApi.dir();
            work=CompletableFuture.supplyAsync(()->write(dir,s,m));
        }catch(Exception ex){
            applied=working;System.err.println("[Hit] Облик: "+ex);
            Mc.notify("Не удалось обновить облик. Проверь папку ресурс-паков.");
        }
    }
}
