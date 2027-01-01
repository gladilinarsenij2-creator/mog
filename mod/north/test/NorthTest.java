package dev.mog.client.core;
import java.io.*;
import java.util.*;
import java.nio.file.*;
import javax.imageio.ImageIO;

public final class NorthTest {
    static void expect(boolean ok, String label) {
        if(!ok)throw new AssertionError(label);
    }
    static void texture(String id,int w,int h)throws Exception{
        try(var stream=NorthTest.class.getResourceAsStream("/assets/moglauncher/textures/north/"+id+".png")){
            var image=ImageIO.read(stream);
            expect(image.getWidth()==w&&image.getHeight()==h,id);
        }
    }
    public static void main(String[] args)throws Exception{
        for(String name:new String[]{"TitleGui","PauseGui","Labels","NorthFX","Loadout","ReviewFx","Expedition","SeasonMenu"})
            Class.forName("dev.mog.client.core."+name,false,NorthTest.class.getClassLoader());
        texture("winter",1672,941);
        texture("atlas",1536,1024);
        texture("eclipse",1672,941);
        var title=new TitleGui("Test");
        SeasonMenu.w=640;
        expect(SeasonMenu.theme==SeasonMenu.PRISM,"prism default");
        title.click(355.,10.);
        expect(SeasonMenu.theme==0&&SeasonMenu.read()==0,"winter");
        title.click(355.,10.);
        expect(SeasonMenu.theme==1&&SeasonMenu.read()==1,"next");
        title.click(280.,10.);
        expect(SeasonMenu.theme==0&&SeasonMenu.read()==0,"prev");
        title.click(280.,10.);
        expect(SeasonMenu.theme==SeasonMenu.PRISM&&SeasonMenu.read()==SeasonMenu.PRISM,"prism");
        title.click(280.,10.);
        expect(SeasonMenu.theme==4&&!SeasonMenu.click(280,24),"classic");
        new PauseGui(new Runnable[12]);
        var profile=new Expedition();
        profile.roll(1);profile.step(700,false);profile.step(Double.NaN,false);
        expect(profile.today[0]==0&&profile.xp()==0,"teleport");
        for(int i=0;i<4798;i++)profile.step(i<180?1:0,i<12);
        profile.today[2]=8;
        expect(profile.xp()==308&&profile.today[3]==240,"daily");
        var props=new Properties();
        props.load(new StringReader(profile.encode()));
        var copy=new Expedition();
        copy.decode(props);expect(copy.encode().equals(profile.encode()),"reload");
        copy.roll(2);copy.roll(2);
        expect(copy.xp()==308&&Arrays.stream(copy.today).sum()==0,"daily rollover");
        copy.today[0]=100000;expect(copy.xp()==3500,"cap");
        props.setProperty("walk","-1");
        try{copy.decode(props);throw new AssertionError("corrupt");}catch(IllegalArgumentException expected){}
        expect(Modules.get("hit_burst").s("shape").modes.length==17,"shapes");
        expect(Modules.get("north_steps").s("element").modes.length==5,"elements");
        expect(Modules.get("north_capture").action!=null&&Modules.get("north_kit").s("page").modes.length==3,"loadouts");
        expect(Modules.ALL.stream().filter(m->m.id.startsWith("north_")).count()==3,"duplicate");
        Gx g=new Gx();
        for(int mode=0;mode<SeasonMenu.names.length;mode++){
            SeasonMenu.theme=mode;
            title.render(g,5,5);
        }
        expect(g.images==5,"panoramas");
        for(int mode=12;mode<=16;mode++){
            int old=g.marks;
            for(int t=0;t<100;t++){
                NorthFX.mark(g,mode,12,23,48,t/100.,1-t/100.,14,t%2==0,true,355);
            }
            expect(g.marks>old,"hit effect "+mode);
        }
        Modules.get("north_steps").set(true);
        for(int i=0;i<120;i++){
            Mc.x+=.25;
            Expedition.tick();
            if(i==32)Expedition.attack(Mc.self);
        }
        Mc.playing=false;Expedition.tick();Mc.playing=true;
        expect(Expedition.active.today[0]==29&&Expedition.active.today[2]==1&&Mc.dust>0,"walk/attack/trail");
        for(int i=0;i<80;i++){
            if(Files.exists(Expedition.file)&&Files.readString(Expedition.file).equals(Expedition.active.encode()))break;
            Thread.sleep(25);
        }
        expect(Files.readString(Expedition.file).equals(Expedition.active.encode()),"pause save");
        var pause=new PauseGui(new Runnable[12]);
        pause.render(g,320,92);expect(g.texts.contains("Задания дня"),"pause hover");
        g.texts.clear();pause.render(g,2,2);expect(!g.texts.contains("Задания дня"),"pause leave");
        Mc.stock.addAll(List.of("Хлеб","Хлеб","Факел"));
        Loadout.capture();Mc.stock.remove(0);
        Modules.get("north_kit").set(true);
        g.texts.clear();Loadout.hud(g);
        expect(g.texts.contains("1 × Хлеб")&&!g.texts.contains("1 × Факел"),"inventory delta");
        System.out.println("PASS "+args[0]);
    }
}
