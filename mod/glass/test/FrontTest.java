package dev.mog.client.core;
import java.nio.file.*;
import static dev.mog.client.core.GlassTest.check;
import static dev.mog.client.core.GlassFront.*;
import static dev.mog.client.core.TitleGui.Act.*;
final class FrontTest {
    static void clickTest(TitleGui gui,double x,double y, TitleGui.Act action) {
        check(gui.click(x*size,y*size)==action,"title "+action);
    }
    static void run(String mc)throws Exception{
        var g=new Gx();var gui=new TitleGui(mc);
        GlassPrefs.set("motion",0);
        check(SeasonMenu.theme==SeasonMenu.PRISM&&SeasonMenu.read()==SeasonMenu.PRISM,"new profile");
        SeasonMenu.changed=0;
        GlassPortrait.start();GlassPortrait.job.get();
        g.begin(1600,900);
        gui.render(g,-1,-1);
        check(active(gui)&&!GlassPortrait.failed&&GlassPortrait.body.tex!=null,"front failed");
        GlassTest.snap("Title-"+mc,GlassArt.encode(g.canvas));
        g.ctx.dispose();g.ctx=null;
        check(badge!=null&&badge.getWidth()==64,"avatar badge");
        clickTest(gui,menuX+54,menuY+312,VISUALS);
        var helper=new PulseGui(()->{},PulseGui.Page.MODULES);
        check(GlassChat.open&&!takeChat(),"open assistant once");
        helper.closed();
        clickTest(gui,menuX+54,menuY+132,VISUALS);
        var normal=new PulseGui(()->{},PulseGui.Page.MODULES);
        check(!GlassChat.open,"modules stay independent");normal.closed();
        for(int[] res:new int[][]{{320,240},{1280,720},{2560,1080},{3440,1080},{640,360},{900,1280}}){
            g.sw=res[0];g.sh=res[1];gui.render(g,5,5);
            for(int i=0;i<5;i++)clickTest(gui,menuX+61,menuY+i*55+23,ACTIONS[i]);
            for(int i=5;i<8;i++)clickTest(gui,headerEnd-135+44*(i-5),48,ACTIONS[i]);
            clickTest(gui,headerEnd-218,48,ACCOUNT);clickTest(gui,screenW-61,screenH-40,COSMETICS);
            clickTest(gui,screenW/2,41,MULTI);clickTest(gui,screenW/2,screenH/2,null);
            for(int i=0;i<SEASONS.length;i++){
                clickTest(gui,screenW-742+SEG[i]+24,screenH-40,null);
                check(SeasonMenu.theme==SEASONS[i]&&SeasonMenu.read()==SEASONS[i],"season "+i);
            }
            SeasonMenu.pick(SeasonMenu.PRISM);
        }
        var status=GlassPrefs.FILE.resolveSibling("server.txt");
        Files.createDirectories(status.getParent());
        Files.writeString(status,"Test\nonline\n34\n"+System.currentTimeMillis());
        check(snapshot().status().contains("34 мс"),"server response");
        Files.writeString(status,"Test\nonline\n34\n999");
        check(snapshot().status().contains("Нет свежих данных"),"stale response");
        Files.delete(status);
        g.begin(1600,900);LoadFx.progress=.76f;
        check(GlassArt.loading(g,1f)&&Math.abs(GlassArt.shown-.76f)<.001f,"real progress");
        GlassTest.snap("Loading",GlassArt.encode(g.canvas));g.ctx.dispose();
        GlassPrefs.set("motion",1);
    }
}
