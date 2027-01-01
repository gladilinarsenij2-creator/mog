package dev.mog.client.core;
import dev.mog.client.MogSettings;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;
import static dev.mog.client.core.GlassMenu.*;
import static dev.mog.client.core.GlassArt.*;
import static dev.mog.client.core.GlassPrefs.*;

final class GlassFriends {
    static final Path FILE=GlassPrefs.FILE.resolveSibling("friends.tsv");
    static final Pattern NAME=Pattern.compile("[a-zA-Z0-9_]{3,16}");
    static final Set<String> MODES=Set.of("playing","online","offline","unknown");
    static final int PAGE=7;
    record Row(String name,String mode,String text){}
    static List<Row> rows=List.of();
    static CompletableFuture<List<Row>> job;
    static long next;
    static boolean linked;
    // All disk I/O runs on the live worker. Older launchers can keep their existing roster.
    static List<Row> read(long now){
        try{
            if(!Files.isRegularFile(FILE)||Files.size(FILE)>2_000_000)return null;
            var lines=Files.readAllLines(FILE);
            long age=now-Long.parseLong(lines.get(0));
            if(age< -3000||age>30000)return null;
            var list=new ArrayList<Row>();
            for(int i=1;i<lines.size();i++){
                String[] p=lines.get(i).split("\\t",-1);
                if(p.length!=3||!NAME.matcher(p[0]).matches()||!MODES.contains(p[1])||p[2].length()>100)return null;
                list.add(new Row(p[0],p[1],p[2]));
            }
            return List.copyOf(list);
        }catch(Exception e){return null;}
    }
    static void accept(List<Row> data){
        if((data!=null)==linked&&Objects.equals(rows,data==null?List.of():data))return;
        linked=data!=null;
        rows=linked?data:List.of();
        if(linked){
            var names=new HashSet<String>();
            for(Row r:rows)names.add(r.name.toLowerCase(Locale.ROOT));
            MogSettings.friends=names;
        }
        if(tab==7){
            from=Math.min(from,maxPage());repaint=true;
        }
    }
    static void tick(long time){
        if(job!=null){
            if(!job.isDone())return;
            accept(job.getNow(null));job=null;
        }
        if(next>time&&next-time<=1100)return;
        next=time+1000;
        job=CompletableFuture.supplyAsync(()->read(System.currentTimeMillis()),GlassLive.worker);
    }
    static int maxPage(){return Math.max(0,(rows.size()-1)/PAGE);}
    static void page(int by){from=Math.clamp(from+by,0,maxPage());repaint=true;}
    static void paint(){
        from=Math.clamp(from,0,maxPage());
        GlassTiles.slot("friends",242,90,891,566,List.of(rows,from,linked,get("radius")),()->{
            long on=rows.stream().filter(r->r.mode.equals("online")||r.mode.equals("playing")).count();
            label("Мои друзья",274,136,21,true,WHITE);
            if(linked)side("В сети   "+on+" / "+rows.size(),1099,135,16,MINT);
            if(rows.isEmpty()){
                label(linked?"Список пуст":"Нет свежих данных",278,311,23,true,WHITE);
                label(linked?"Добавь друга по нику или коду в лаунчере.":"Проверь, открыт ли Hit Launcher.",279,350,17,false,DIM);
                return;
            }
            for(int i=0;i<PAGE&&from*PAGE+i<rows.size();i++){
                Row r=rows.get(from*PAGE+i);int y=156+i*61;
                int tint=switch(r.mode){case "playing"->color();case "online"->MINT;case "unknown"->0xf5c38e;default->0x9898ae;};
                fill(265,y,845,54,12,WHITE,11);
                fill(276,y+8,38,38,11,tint,35);
                label(r.name.substring(0,1).toUpperCase(Locale.ROOT),288,y+34,18,true,tint);
                label(r.name,334,y+33,17,true,WHITE);
                fill(693,y+23,9,9,5,tint,239);
                label(fit(r.text,16,false,378),716,y+33,16,false,tint);
            }
            label("Страница  "+(from+1)+" / "+(maxPage()+1),276,622,14,false,DIM);
            if(from>0)btn("Назад",816,590,137,44,false,()->page(-1));
            if(from<maxPage())btn("Далее",963,590,138,44,false,()->page(1));
        });
    }
}
