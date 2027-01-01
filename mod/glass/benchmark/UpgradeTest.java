package dev.mog.client.core;

import java.nio.file.*;
import static dev.mog.client.core.GlassPrefs.*;

public class UpgradeTest {
    static void check(boolean value,String reason){if(!value)throw new AssertionError(reason);}
    public static void main(String[] args)throws Exception{
        boolean legacy=args[1].equals("off");
        if(args[0].equals("create")){
            check(on("menu"),"default on");
            set("radius",17);set("accent",4);
            if(legacy)set("menu",0);
            check(save(),"write");return;
        }
        check(get("radius")==17&&get("accent")==4,"custom preferences");
        check(on("menu")!=legacy,"remembered choice");
        var p=new PulseGui(()->{},PulseGui.Page.MODULES);
        var gx=new Gx();
        if(legacy){
            check(GlassMenu.current==null,"legacy");
            // A confirmed change from the launcher uses this same apply path in StudioTick.
            var result=GlassLive.apply(GlassLive.plan(GlassLive.parse("menu=0"),GlassLive.parse("menu=1")));
            check(result.ok()&&Files.readString(FILE).contains("menu=1"),"restore");
            p=new PulseGui(()->{});
        }
        check(GlassMenu.current==p,"studio");
        p.render(gx,0,0);check(gx.uploads>0,"visible");
        p.click(GlassMenu.left+108*GlassMenu.zoom,GlassMenu.top+587*GlassMenu.zoom,0);
        check(GlassMenu.current==null&&on("menu"),"one-time legacy switch");
        p=new PulseGui(()->{});
        check(GlassMenu.current==p,"return");
        System.out.println("UPGRADE PASS "+args[1]);
    }
}
