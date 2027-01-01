package dev.mog.client.core;
import java.io.*;
import java.nio.file.*;
import java.util.*;

final class GlassPrefs {
    static final int[] ACCENTS={0x99deff,0xac99ff,0x68e6c1,0xf5c38e,0xffa4be,0xd7e3ef};
    static final String[] NAMES={"Лёд","Сирень","Мята","Янтарь","Роза","Серебро"};
    static final Path FILE=Path.of("config","hit-glass","style.properties");
    static final Map<String,int[]> limits=new LinkedHashMap<>();
    static final Map<String,Integer> data=new LinkedHashMap<>();
    static int revision; static boolean dirty, broken;
    static {
        add("accent",1,0,5); add("opacity",72,38,96); add("shine",55,0,100);
        add("radius",22,8,32); add("blur",24,0,40);add("speed",100,45,160);
        add("motion",1,0,1);add("hud",1,0,1);add("loading",1,0,1);add("menu",1,0,1);
        add("map",1,0,1);add("range",96,32,256);add("size",100,70,140);
        add("corner",1,0,3);add("follow",0,0,1);add("trail",1,0,1);
        add("bases",0,0,1);add("coords",1,0,1);add("scale",100,80,115);
        try{
            if(Files.exists(FILE)){
                if(!Files.isRegularFile(FILE)||Files.size(FILE)>4096)throw new IOException("size");
                Properties p=new Properties();
                try(Reader in=Files.newBufferedReader(FILE)){p.load(in);}
                for(String k:limits.keySet())if(p.containsKey(k))set(k,Integer.parseInt(p.getProperty(k)));
            }
        }catch(Exception e){broken=true;System.err.println("[Hit] Ошибка чтения профиля стекла "+e);}
        dirty=false;
    }
    static void add(String k,int d,int lo,int hi){limits.put(k,new int[]{d,lo,hi});data.put(k,d);}
    static int get(String k){return data.get(k);}
    static boolean on(String k){return get(k)!=0;}
    static int color(){return ACCENTS[get("accent")];}
    static void set(String k,int n){
        int[] m=limits.get(k);int v=Math.clamp(n,m[1],m[2]);
        if(get(k)!=v){data.put(k,v);dirty=true;revision++;}
    }
    static void preset(int i){
        int[] t=switch(i){case 1->new int[]{1,87,28,18,32,75};case 2->new int[]{2,65,66,28,18,115};default->new int[]{0,72,55,22,24,100};};
        int n=0;for(String k:new String[]{"accent","opacity","shine","radius","blur","speed"})set(k,t[n++]);
    }
    static boolean save(){
        if(!dirty)return !broken;
        try{
            Files.createDirectories(FILE.getParent());
            if(broken&&Files.exists(FILE))Files.copy(FILE,FILE.resolveSibling("style.bak"),StandardCopyOption.REPLACE_EXISTING);
            Path tmp=Files.createTempFile(FILE.getParent(),"glass",".tmp");
            try{
                StringBuilder s=new StringBuilder();data.forEach((k,v)->s.append(k).append('=').append(v).append('\n'));
                Files.writeString(tmp,s);
                try{Files.move(tmp,FILE,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
                catch(AtomicMoveNotSupportedException e){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}
            }finally{Files.deleteIfExists(tmp);}
            broken=dirty=false;return true;
        }catch(Exception e){System.err.println("[Hit] Ошибка записи профиля стекла "+e);return false;}
    }
}
