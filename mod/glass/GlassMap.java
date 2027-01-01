package dev.mog.client.core;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import static java.lang.Math.*;
import static dev.mog.client.core.GlassArt.*;
import static dev.mog.client.core.GlassPrefs.*;

/** Local navigation only. The history contains the player's own recent footprints. */
final class GlassMap {
    record Pin(double x,double z,String name,int rgb,boolean base){}
    record Frame(String world,double x,double z,double yaw,int range,int color,int opacity,
                 boolean rotating,boolean coords,List<Pin> pins,List<Pin> route){}
    static final Deque<Pin> path=new ArrayDeque<>();
    static final ExecutorService worker=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"Hit • Навигация");t.setDaemon(true);return t;});
    static CompletableFuture<byte[]> pending;
    static final Layer layer=new Layer("map");
    static String world;
    static long next;
    static double oldX,oldZ,oldYaw;
    static int oldHash;
    static boolean base(String s){String n=s.toLowerCase(Locale.ROOT);return n.contains("баз")||n.contains("дом")||n.contains("base")||n.contains("home");}
    static List<Pin> pins(double x,double z,boolean only){
        ArrayList<Pin> list=new ArrayList<>();
        if(!Mc.inGame())return list;
        for(var p:Waypoints.here()){
            if(!p.visible||p.name==null||!Double.isFinite(p.x+p.z))continue;
            boolean home=base(p.name);if(only&&!home)continue;
            list.add(new Pin(p.x,p.z,p.name,p.color,home));
        }
        list.sort(Comparator.comparingDouble(p->hypot(p.x-x,p.z-z)));
        return list.size()>64?new ArrayList<>(list.subList(0,64)):list;
    }
    static String add(){
        if(!Mc.inGame()||Mc.player()==null)return "Сначала войди в мир";
        double[] pos=Mc.myPos();var homes=pins(pos[0],pos[2],true);
        if(!homes.isEmpty()&&hypot(homes.get(0).x-pos[0],homes.get(0).z-pos[2])<2)return "База уже отмечена";
        var w=Waypoints.create();w.name="База "+Waypoints.here().size();w.color=0xff000000|color();Waypoints.save();return "Создана метка «"+w.name+"»";
    }
    static String nearest(){
        if(!Mc.inGame()||Mc.player()==null)return "Сначала войди в мир";
        double[] pos=Mc.myPos();var homes=pins(pos[0],pos[2],true);
        if(homes.isEmpty())return "В этом мире ещё нет отмеченных баз";
        var p=homes.get(0);
        return p.name+"    "+Math.round(hypot(p.x-pos[0],p.z-pos[2]))+" м    ·    "+(int)p.x+"   "+(int)p.z;
    }
    static void render(Gx g)throws Exception{
        if(!Mc.inGame()||!Mc.screenFree()||Mc.player()==null)return;
        long now=System.nanoTime();
        if(now>=next){
            next=now+85_000_000L;
            String id=Mc.serverId()+"/"+Mc.inNether();
            double[] p=Mc.myPos();double x=p[0],z=p[2],yaw=toRadians(Mc.myYaw());
            if(!Double.isFinite(x+z+yaw))return;
            if(!id.equals(world)){
                world=id;path.clear();pending=null;layer.release(g);oldHash=-1;
            }
            if(!on("trail"))path.clear();
            else{
                var a=path.peekLast();
                double d=a==null?Double.POSITIVE_INFINITY:hypot(a.x-x,a.z-z);
                if(d>32)path.clear();
                if(d>=.8){path.addLast(new Pin(x,z,"",0,false));if(path.size()>420)path.removeFirst();}
            }
            var pins=pins(x,z,on("bases"));int hash=Objects.hash(pins,revision);
            if(pending==null&&(layer.tex==null||hypot(oldX-x,oldZ-z)>.14||abs(oldYaw-yaw)>.025||hash!=oldHash)){
                oldX=x;oldZ=z;oldYaw=yaw;oldHash=hash;
                var frame=new Frame(id,x,z,yaw,get("range"),color(),get("opacity"),on("follow"),on("coords"),pins,List.copyOf(path));
                pending=CompletableFuture.supplyAsync(()->{try{return encode(draw(frame));}catch(Exception e){throw new CompletionException(e);}},worker);
            }
        }
        if(pending!=null&&pending.isDone()){
            var done=pending;pending=null;layer.load(g,done.get(),320,384);
        }
        int side=Math.clamp((int)(g.h()*.232*get("size")/100),44,134),corner=get("corner");
        int x=corner%2==0?10:g.w()-side-10,y=corner<2?12:g.h()-(int)(1.2*side)-16;
        layer.show(g,x,y,side,255);
    }
    static BufferedImage draw(Frame f){
        var b=img(320,384);var g=brush(b);
        int rgb=f.color;
        pane(g,3,3,314,313,78,Math.min(250,44+2*f.opacity),rgb,72);
        g.setClip(new RoundRectangle2D.Float(5,5,310,309,151,151));
        glow(g,152,151,199,rgb,43);
        var original=g.getTransform();
        g.translate(160,160);
        if(f.rotating)g.rotate(PI-f.yaw);
        double k=136./f.range;
        int step=f.range<=64?16:f.range<=128?32:64;
        g.setColor(c(0xc9dcec,22));
        for(int i=-7;i<=7;i++){
            double X=(i*step-f.x%step)*k,Z=(i*step-f.z%step)*k;
            line(g,X,-230,X,230,1.3f);line(g,-230,Z,230,Z,1.3f);
        }
        for(int r:new int[]{68,134}){
            g.setColor(c(0xd6ebff,43));g.setStroke(new BasicStroke(1.4f));g.drawOval(-r,-r,r*2,r*2);
        }
        g.setColor(c(0xd6ebff,237));
        for(int i=0;i<4;i++){line(g,0,-134,0,-126,2.4f);g.rotate(PI/2);}
        text(g,"С",-7,-139,15,true,rgb,255);
        Pin last=null;int idx=0;
        for(var p:f.route){
            g.setColor(c(rgb,40+155*idx++/max(1,f.route.size())));
            if(last!=null)line(g,(last.x-f.x)*k,(last.z-f.z)*k,(p.x-f.x)*k,(p.z-f.z)*k,4f);
            last=p;
        }
        for(int i=f.pins.size()-1;i>=0;i--){
            var p=f.pins.get(i);double dx=(p.x-f.x)*k,dz=(p.z-f.z)*k,r=hypot(dx,dz);
            if(r>130&&i!=0)continue;
            if(r>130){dx*=130/r;dz*=130/r;}
            int a=(int)dx,d=(int)dz;
            glow(g,a,d,27,p.rgb,164);
            if(p.base){
                g.setColor(c(p.rgb,255));g.fillPolygon(new int[]{a-10,a,a+10,a+8,a+8,a-8,a-8},new int[]{d,d-10,d,d,d+8,d+8,d},7);
            }else{g.setColor(c(p.rgb,255));g.fillOval(a-7,d-7,14,14);}
        }
        g.setTransform(original);g.translate(160,160);if(!f.rotating)g.rotate(PI+f.yaw);
        glow(g,0,0,31,rgb,240);g.setColor(c(0xffffff,255));g.fillPolygon(new int[]{0,13,0,-13},new int[]{-21,13,7,13},4);
        g.setTransform(original);g.setClip(null);
        String s="";
        if(!f.pins.isEmpty()){
            var pin=f.pins.get(0);s=pin.name.substring(0,min(pin.name.length(),11))+" · "+Math.round(hypot(pin.x-f.x,pin.z-f.z))+" м";
        }
        if(f.coords&&s.isEmpty())s="X "+(int)floor(f.x)+"    Z "+(int)floor(f.z);
        if(!s.isEmpty()){
            pane(g,9,323,302,52,24,213,rgb,50);g.setFont(font(20,true));
            while(g.getFontMetrics().stringWidth(s)>279)s=s.substring(1);
            text(g,s,160-g.getFontMetrics().stringWidth(s)*.5f,356,20,true,0xffffff,245);
        }
        g.dispose();return b;
    }
}
