package dev.mog.client.core;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** Counters are local to the current game directory. No chat, server, name or input history. */
final class Expedition {
    static final int CAP=3500;
    final int[] goals={180, 12, 8, 240}, bonuses={80, 65, 75, 55};
    final int[] today=new int[4];
    int bank,day=-1;
    double remainder;
    int seconds;
    static final Expedition active=new Expedition();
    static final Path folder=Path.of("config","hit-north");
    static final Path file=folder.resolve("travel.properties");
    private static final ExecutorService io=Executors.newSingleThreadExecutor(r->{
        Thread t=new Thread(r,"Hit • local progress"); t.setDaemon(true);return t;
    });
    private static final AtomicReference<String> pending=new AtomicReference<>();
    private static volatile boolean writing=false;
    private static boolean loaded,failed,playing,ground;
    private static Object player;
    private static double lastX,lastZ;
    private static long prevHit,lastTick;
    private static int frame,level;
    private static volatile String last;
    int xp(){
        int v=bank + today[0]/20 + today[1]/3 + today[2]/2 + today[3]/15;
        for(int i=0;i<4;i++)if(today[i]>=goals[i])v+=bonuses[i];
        return Math.min(CAP,v);
    }
    void roll(int date){
        if(day==date)return;
        bank=xp();day=date;Arrays.fill(today,0);remainder=0;seconds=0;
    }
    void step(double distance, boolean jump) {
        if(Double.isFinite(distance)&&distance>=0&&distance<2.1){
            remainder+=distance;int add=(int)remainder;
            today[0]+=add;remainder-=add;
        }
        if(jump)today[1]++;
        if(++seconds==20){today[3]++;seconds=0;}
    }
    String encode(){
        return "day="+day+"\nbank="+bank+"\nwalk="+today[0]+"\njump="+today[1]+
            "\nhit="+today[2]+"\ntime="+today[3]+"\nxp="+xp()+"\n";
    }
    void decode(Properties p){
        int[] a=Arrays.stream("day bank walk jump hit time".split(" ")).mapToInt(k->Integer.parseInt(p.getProperty(k))).toArray();
        for(int v:a)if(v<0||v>10000000)throw new IllegalArgumentException("Invalid counter");
        day=a[0];bank=Math.min(CAP,a[1]);System.arraycopy(a,2,today,0,4);
    }
    static void init(){
        if(loaded)return;
        loaded=true;
        try{
            if(Files.exists(file)){
                if(Files.size(file)>4096)throw new IOException("Progress too large");
                Properties p=new Properties();
                try(Reader r=Files.newBufferedReader(file)){p.load(r);}
                active.decode(p);
            }
            active.roll(date());last=active.encode();level=active.xp()/100;
            Runtime.getRuntime().addShutdownHook(new Thread(()->{
                io.shutdown();try{if(io.awaitTermination(2,TimeUnit.SECONDS)&&last!=null)write(last);}
                catch(InterruptedException e){Thread.currentThread().interrupt();}
            },"Hit • progress"));
        }catch(Exception e){failed=true;System.err.println("[Hit North] Cannot load progress: "+e);}
    }
    static int date(){return (int)LocalDate.now().toEpochDay();}
    private static void write(String snapshot){
        try{
            Files.createDirectories(folder);var tmp=Files.createTempFile(folder,"travel-",".tmp");
            try{
                Files.writeString(tmp,snapshot);
                try{Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
                catch(AtomicMoveNotSupportedException e){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}
            }finally{Files.deleteIfExists(tmp);}
        }catch(IOException e){System.err.println("[Hit North] Cannot save progress: "+e);}
    }
    private static synchronized void flush(){
        if(failed||!loaded)return;
        last=active.encode();pending.set(last);
        if(writing||io.isShutdown())return;
        writing=true;
        io.execute(()->{
            for(;;){
                String next;
                synchronized(Expedition.class){
                    next=pending.getAndSet(null);if(next==null){writing=false;return;}
                }
                write(next);
            }
        });
    }
    static void attack(Object entity){
        long now=System.nanoTime();
        if(entity!=null && playing && now-prevHit>160_000_000L){
            active.today[2]++;prevHit=now;
        }
    }
    static void tick(){
        if(!Mc.inGame()||Mc.player()==null||!Mc.screenFree()){
            if(playing)flush();
            playing=false;player=null;return;
        }
        init();
        if(frame%20==0)active.roll(date());
        long now=System.nanoTime();double[] p=Mc.myPos();
        boolean floor=Mc.onGround();
        if(!playing||player!=Mc.player()||now-lastTick>500_000_000L){
            playing=true;player=Mc.player();lastX=p[0];lastZ=p[2];ground=floor;
        }
        int before=level;
        double distance=Math.hypot(p[0]-lastX,p[2]-lastZ);
        active.step(distance,ground&&!floor&&Mc.yVel()>.18);
        lastX=p[0];lastZ=p[2];lastTick=now;ground=floor;
        NorthFX.trail(p,distance,frame);
        level=active.xp()/100;
        if(++frame%80==0||level>before)flush();
        if(level>before&&!failed)Mc.notify("Северный путь • Уровень "+active.xp()/100);
    }
    static final String[] tasks={"Пройди блоки","Прыгни","Атакуй","Играй, сек."};
    static void pause(Gx g,int mouseX,int mouseY){
        if(!loaded||failed||g.h()<208||g.w()<254)return;
        if(PauseGui.warn!=null&&System.currentTimeMillis()<PauseGui.warnUntil)return;
        int xp=active.xp(),x=g.w()/2-120,y=g.h()/2-94;
        boolean hover=mouseX>=x&&mouseX<x+240&&mouseY>=y&&mouseY<y+18;
        g.round(x,y,240,18,hover?0xfa14364a:0xdf0a152c);
        String label="Северный путь   •   "+xp/100+" ур.";
        String s=xp>=CAP?"Финиш":xp%100+" / 100 XP";
        if(g.width(label)+g.width(s)>214)label="Уровень "+xp/100;
        g.text(label,x+7,y+4,0xffd0fff5);
        g.text(s,x+232-g.width(s),y+4,0xffaff3ff);
        g.fill(x+7,y+14,x+233,y+15,0x55ffffff);
        int n=xp>=CAP?226:226*(xp%100)/100;
        if(n>0)g.fill(x+7,y+14,x+7+n,y+15,0xff62efce);
        if(!hover)return;
        y+=20;
        g.round(x,y,240,124,0xfe0c172d);
        g.text("Задания дня",x+10,y+8,0xff92fadc);
        String total=xp+" / 3500 XP";g.text(total,x+230-g.width(total),y+8,0xff9caec9);
        for(int i=0;i<4;i++){
            int goal=active.goals[i],v=Math.min(goal,active.today[i]),row=y+26+19*i;
            int color=v==goal?0xff8df2c9:0xffbfd8ff;
            String value=v+" / "+goal+"    +"+active.bonuses[i]+" XP";
            g.text(tasks[i],x+10,row,0xfff0f8ff);
            g.text(value,x+230-g.width(value),row,color);
            g.fill(x+10,row+11,x+230,row+12,0xff24304b);
            if(v>0)g.fill(x+10,row+11,x+10+220*v/goal,row+12,color);
        }
        g.text("Награды в лаунчере  •  Студия / Сезон",x+10,y+108,0xff91b7db);
    }
}
