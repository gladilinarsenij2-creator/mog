package dev.mog.client.core;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import java.nio.file.*;
import static dev.mog.client.core.GlassMenu.*;

final class Waypoints {
    static final class Wp{String name="";boolean visible=true;double x,z;int color;}
    static final List<Wp> list=new ArrayList<>();
    static List<Wp> here(){return list;}
    static Wp create(){Wp w=new Wp();list.add(w);return w;}
    static void save(){}
}
public class GlassTest{
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static Gx gx=new Gx();
    static void snap(String name,byte[] bytes)throws Exception{
        if(current!=null&&(name.startsWith("Live")||Set.of("Glass","Modules","Navigation").contains(name)))
            bytes=GlassArt.encode(GlassTiles.capture());
        var image=ImageIO.read(new ByteArrayInputStream(bytes));
        check(image.getWidth()>1&&image.getHeight()>1,name);
        String out=System.getenv("HIT_TEST_SNAP");
        if(out!=null)Files.write(Path.of(out,name+".png"),bytes);
    }
    static void press(PulseGui p,int x,int y){
        check(p.click(left+x*zoom,top+y*zoom,0),"click");p.released();painted=0;p.render(gx,22,22);
    }
    public static void main(String[] args)throws Exception{
        FrontTest.run(args[0]);
        int[] done={0};
        var p=new PulseGui(()->done[0]++);
        opened=System.nanoTime()-1_000_000_000L;p.render(gx,0,0);
        check(current==p&&gx.blits>0,"Glass Shift menu not open");snap("Glass",gx.drawn);
        press(p,282,253);check(GlassPrefs.get("accent")==0,"ice palette");
        press(p,332,253);check(GlassPrefs.get("accent")==1,"palette");
        press(p,428,332);check(GlassPrefs.get("opacity")>=60&&GlassPrefs.get("opacity")<72,"alpha");
        press(p,84,523);check(tab==1&&chosen!=null&&chosen.id.equals("custom_hand"),"weapon link");
        press(p,120,202);check(tab==1&&visible().size()>0,"visuals");snap("Modules",gx.drawn);
        press(p,890,41);p.chr("Всплеск");painted=0;p.render(gx,0,0);
        check(tab==5&&visible().stream().anyMatch(m->m.id.equals("hit_burst")),"search");
        check(p.key(256)&&current==p&&!typing,"esc search");
        GlassMenu.jump(1);GlassMenu.chosen=Modules.get("hit_burst");GlassMenu.layout();
        boolean before=GlassMenu.chosen.on();press(p,1081,120);
        check(GlassMenu.chosen.on()!=before,"module change");
        press(p,1081,120);check(GlassMenu.chosen.on()==before,"module undo");
        for(var m:Modules.ALL){
            GlassMenu.jump(5);GlassMenu.chosen=m;offset=0;
            GlassMenu.layout();
        }
        press(p,140,313);check(tab==3,"map");press(p,803,248);
        check(GlassMap.pins(0,0,true).size()==1,"base");
        var hidden=Waypoints.create();hidden.name="Дом";hidden.visible=false;
        var excluded=Waypoints.create();excluded.name="Маяк";
        check(GlassMap.pins(0,0,true).size()==1,"visibility");
        press(p,1020,255);check(GlassPrefs.on("bases")&&message.contains("База"),"navigation");
        snap("Navigation",gx.drawn);GlassMap.render(gx);GlassMap.pending.get();GlassMap.render(gx);
        snap("Map",gx.drawn);check(!GlassArt.mapFailed,"map load");
        check(p.key(344)&&done[0]==1,"right shift close");
        check(Files.readString(GlassPrefs.FILE).contains("bases=1"),"save");
        check(GlassArt.loading(gx,1f),"loading");snap("Jewel",(byte[])GlassArt.logo.tex);
        check(GlassArt.card(gx,10,10,120,38),"hud");
        check(!GlassArt.card(gx,10,10,-10,38),"invalid hud");
        GlassPrefs.set("motion",0);
        var next=new PulseGui(()->{},PulseGui.Page.MODULES);next.render(gx,0,0);
        check(current==next,"direct open");next.closed();check(current==null,"close");
        new PulseGui(()->{},PulseGui.Page.ACCOUNTS);check(current==null,"normal pages");
        var live=new PulseGui(()->{},PulseGui.Page.MODULES);live.render(gx,0,0);
        press(live,88,465);check(tab==6,"session entry");snap("LiveSession",gx.drawn);
        var f=GlassFriends.FILE;
        Files.createDirectories(f.getParent());
        Files.writeString(f,System.currentTimeMillis()+"\nApril\tplaying\tИграет на Мир\nPolar\tonline\tВ сети\nMint\toffline\tНе в сети");
        press(live,405,43);check(tab==7,"friends open");
        GlassFriends.accept(GlassFriends.read(System.currentTimeMillis()));
        check(GlassFriends.rows.size()==3&&dev.mog.client.MogSettings.friends.contains("april"),"friends list");
        repaint=true;live.render(gx,22,22);snap("LiveFriends",gx.drawn);
        Files.writeString(f,System.currentTimeMillis()+"\nMint\tonline\tВ сети");
        GlassFriends.accept(GlassFriends.read(System.currentTimeMillis()));
        check(GlassFriends.rows.size()==1&&!dev.mog.client.MogSettings.friends.contains("april"),"friend removed");
        check(GlassFriends.read(System.currentTimeMillis()+31000)==null,"expired friends");
        Files.delete(f);
        press(live,405,43);check(tab==6,"session back");
        press(live,780,308);check(tab==4&&chosen==Modules.get("voice"),"voice controls");
        press(live,88,465);press(live,311,602);check(tab==0,"settings");
        press(live,88,465);press(live,797,602);check(GlassChat.open,"chat in session");
        GlassChat.leave();jump(6);repaint=true;live.render(gx,0,0);
        check(live.click(left+320*zoom,top+309*zoom,0),"music click");
        var page=PulseGui.class.getDeclaredField("page");page.setAccessible(true);
        check(current==null&&page.get(null)==PulseGui.Page.MUSIC,"native music");
        live.closed();
        System.out.println("GLASS PASS "+args[0]);
    }
}
