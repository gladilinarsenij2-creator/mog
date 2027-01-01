package dev.mog.client.core;

import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import static dev.mog.client.core.GlassTest.*;
import static dev.mog.client.core.GlassPrefs.*;

public class LiveTest{
    static void await(BooleanSupplier done,String why)throws Exception{
        long until=System.currentTimeMillis()+12_000;
        while(!done.getAsBoolean()){
            GlassLive.tick();
            if(System.currentTimeMillis()>until)throw new AssertionError(why);
            Thread.sleep(25);
        }
    }
    static void reject(String invalid){
        try{GlassLive.parse(invalid);throw new AssertionError(invalid);}
        catch(IllegalArgumentException correct){}
    }
    static void waitReply(PulseGui p)throws Exception{
        await(()->GlassLive.pending==null,"no reply");
        p.render(gx,0,0);
    }
    static void question(PulseGui p,String q)throws Exception{
        p.chr(q);check(p.key(257),"enter");waitReply(p);
    }
    static void menu(String mc)throws Exception{
        int[] closes={0};
        var p=new PulseGui(()->closes[0]++);
        GlassMenu.opened=System.nanoTime()-1_000_000_000L;p.render(gx,0,0);
        snap("LiveGlass",gx.drawn);
        press(p,551,46);check(GlassChat.open,"assistant");snap("LiveWelcome",gx.drawn);
        p.chr("Ёж 🐱");p.key(259);check(GlassChat.draft.equals("Ёж "),"Unicode erase");
        p.key(268);p.key(261);p.key(262);p.chr("Ё");
        check(GlassChat.draft.equals("жЁ "),"Unicode cursor");
        for(int i=0;i<5;i++)p.key(259);
        check(!GlassMenu.typing&&GlassMenu.query.isEmpty(),"no leak to search");
        GlassChat.choose("");
        question(p,"Как изменить меч и эффект удара?");
        check(GlassChat.proposal==null&&GlassChat.history.size()==2,"sword help");
        String answer=String.join(" ",GlassChat.history.getLast().lines());
        check(answer.contains("Удар")||answer.contains("взмах")||answer.contains("меч"),"sword response "+answer);
        press(p,147,167);check(GlassChat.draft.length()>12,"sample");press(p,1081,599);
        waitReply(p);
        check(GlassChat.proposal!=null&&get("accent")==1,"preview before apply "+GlassChat.history.getLast());
        snap("LivePreview",gx.drawn);
        p.key(257);p.key(335);p.chr("T");check(GlassChat.draft.isEmpty()&&get("accent")==1,"no accidental acceptance");
        press(p,154,623);check(GlassChat.proposal==null&&get("accent")==1,"cancel");
        question(p,GlassChat.prompts[0]);press(p,157,570);
        check(GlassChat.proposal==null&&get("accent")==2&&get("opacity")==80&&get("scale")==110,"accept");
        check(Files.readString(FILE).contains("accent=2"),"persist");
        snap("LiveApplied",gx.drawn);
        int prior=GlassChat.history.size();p.key(266);
        check(GlassChat.pixelScroll>0,"scroll");p.key(267);
        question(p,GlassChat.prompts[1]);check(GlassChat.proposal!=null,"map");
        set("corner",3);press(p,157,570);check(get("corner")==3,"stale proposal rejected");
        check(GlassChat.history.getLast().tone()==GlassChat.WARN,"stale status");
        p.key(256);check(!GlassChat.open&&GlassMenu.current==p&&closes[0]==0,"esc");
        p.render(gx,0,0);press(p,554,45);check(GlassChat.history.size()>prior,"history");
        p.chr("Как поднять FPS?");p.key(257);p.key(344);
        check(!GlassChat.open&&GlassLive.pending==null&&GlassMenu.current==null&&closes[0]==1,"shift");
    }
    public static void main(String[] args)throws Exception{
        check(!Files.exists(FILE),"isolated profile");
        check(get("shine")==55&&GlassMenu.current==null,"default");
        await(()->get("shine")==67,"launcher apply while menu closed");
        check(get("opacity")==72&&GlassMenu.current==null,"only requested");
        await(()->Files.exists(Path.of("launcher-confirmed")),"no ack");
        menu(args[0]);
        reject("command=1");reject("opacity=1");reject("opacity=72,opacity=75");reject("map=2");reject("shine=2.5");reject("scale=120");
        long old=System.currentTimeMillis()-10000;
        GlassLive.receive(GlassLive.pinned,new GlassLive.Packet(GlassLive.id(),old,new String[]{"","","","shine=67","shine=27"}),System.currentTimeMillis());
        check(get("shine")==67,"ttl");
        var plan=GlassLive.plan(GlassLive.parse("shine=67"),GlassLive.parse("shine=55"));
        Path saved=FILE.resolveSibling("original.properties");Files.move(FILE,saved);Files.createDirectory(FILE);
        check(!GlassLive.apply(plan).ok()&&get("shine")==67,"rollback");Files.delete(FILE);Files.move(saved,FILE);
        Path sid=GlassLive.DIR.resolve("session.txt");String session=Files.readString(sid);Files.delete(sid);
        try{
            var p=new PulseGui(()->{});
            GlassMenu.opened=System.nanoTime()-1_000_000_000L;p.render(gx,0,0);
            press(p,552,43);question(p,"Как изменить меч?");
            check(!GlassLive.connected&&GlassChat.proposal==null&&GlassChat.history.getLast().lines().getFirst().contains("справка"),"offline");
            var before=new LinkedHashMap<>(data);
            var proposed=new LinkedHashMap<>(data);proposed.put("scale",100);
            GlassChat.reply("Проверь настройки.","",GlassLive.plan(before,proposed));
            p.render(gx,0,0);
            check(!GlassChat.reviewed,"large preview guarded");
            press(p,122,574);check(get("scale")==110,"no hidden changes");
            for(int i=0;i<20;i++)GlassChat.scroll(140,1);
            p.render(gx,0,0);check(GlassChat.reviewed,"review after scroll");
            press(p,151,625);check(get("scale")==110&&GlassChat.proposal==null,"cancel reviewed");
            p.key(344);
        }finally{Files.writeString(sid,session);}
        System.out.println("LIVE PASS "+args[0]+" (launcher -> game, chat -> launcher -> confirm, stale, cancel, TTL and rollback)");
    }
}
