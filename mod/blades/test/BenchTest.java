package dev.mog.client.core;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import java.nio.file.*;
import java.util.zip.ZipFile;
import static dev.mog.client.core.BladeDesk.*;

final class Gx{
    byte[] drawn;
    int marks;
    int w(){return 685;}
    int h(){return 324;}
    Object texPng(String id,byte[] buf){return buf;}
    void texRelease(Object id){}
    void texBlit(Object o,float x,float y,int w,int h,float scale,int rgb){drawn=(byte[])o;}
}
final class Mc{
    static Object self=new Object();
    static boolean visible=true;
    static float hp=20;
    static boolean inGame(){return true;}
    static boolean screenFree(){return true;}
    static boolean isMe(Object e){return self==e;}
    static boolean isPlayer(Object e){return true;}
    static boolean canSee(Object e){return visible;}
    static boolean alive(Object e){return hp>0;}
    static Object mainHandItem(){return "diamond_sword";}
    static float entityHp(Object e){return hp;}
    static double[] lerpPos(Object e){return new double[]{1,2,3};}
    static double[] project(double x,double y,double z){return new double[]{200,200};}
    static double entityHeight(Object e){return 1.8;}
    static void notify(String s){throw new AssertionError(s);}
}
final class GameApi{
    static List<String> selected;
    static Path dir(){return Path.of("packs");}
    static boolean visible(Object e){return Mc.visible;}
    static java.util.concurrent.CompletableFuture<?> apply(List<String> ids,List<String> owned){
        selected=ids;
        if(!owned.containsAll(ids))throw new AssertionError();
        return java.util.concurrent.CompletableFuture.completedFuture(null);
    }
}
final class ViewModel{ static int cat(Object stack){return 1;} }
final class Sprites{
    static boolean draw(Gx g,int style,double x,double y,double size,int argb){
        if(!Double.isFinite(size+x+y)||size<0)throw new AssertionError("sprite");g.marks++;return true;
    }
}
public class BenchTest{
    static void assertOK(boolean b,String m){if(!b)throw new AssertionError(m);}
    static void capture(String name)throws Exception{
        var content=GlassArt.encode(snapshot().paint());
        String dir=System.getenv("HIT_TEST_SNAP");
        if(dir!=null)Files.write(Path.of(dir,"Blade"+name+".png"),content);
    }
    static boolean click(int px,int py){return press(x+zoom*px,y+zoom*py,0);}
    public static void main(String[] args)throws Exception{
        Module active=Modules.get("custom_hand");active.set(true);
        var g=new Gx();
        Setting[] axes=new Setting[11];
        for(int i=0;i<11;i++)axes[i]=Setting.num("blade"+i,"test",0,i<3?-2:i<6?-180:i==10?0:.3,i<3?2:i<6?180:i==10?1:2,.01);
        double[] a={0,0,0,0,0,0,1,1,1,.85,.92};
        start(a,axes);
        reset();
        assertOK(render(g,0,0,a,axes,84,0,true),"paint");
        for(int i=0;i<120&&g.drawn==null;i++){
            Thread.sleep(22);render(g,0,0,a,axes,84,0,true);
        }
        assertOK(g.drawn!=null&&open,"texture uploaded");
        assertOK(click(295,249)&&shape==2,"sabre");
        assertOK(click(44,331)&&metal==0,"color");
        capture("Steel");
        click(243,96);assertOK(tab==1,"tab");
        click(445,185);assertOK(a[0]>1,"axis");
        drag(x+zoom*230);release();assertOK(a[0]<0,"drag");
        capture("Pose");
        click(440,102);assertOK(tab==2,"impact");
        click(302,196);assertOK(motion==2,"motion");
        click(82,490);assertOK(shake,"shake");
        click(51,408);release();assertOK(duration>=120&&duration<190,"pulse length");
        capture("Impact");
        assertOK(!click(92,563)&&nativeX(0)<97&&nativeY(0)==296,"keybind");
        assertOK(!click(335,563)&&nativeX(0)>97&&nativeY(0)==296,"chat");
        assertOK(!click(228,642)&&nativeY(0)==257,"preview");
        assertOK(SwordFrames.form.mode==0,"no early persistence");
        assertOK(!click(360,642)&&nativeX(0)>97&&nativeY(0)==279,"save");
        assertOK(SwordFrames.form.mode==2,"style saved");
        end();
        start(a,axes);click(303,96);click(308,252);end();
        assertOK(SwordFrames.form.mode==2,"cancel");
        for(int s=1;s<4;s++)for(int m=0;m<5;m++){
            var ids=BladeSteel.write(GameApi.dir(),s,m);
            assertOK(BladeSteel.OWN.containsAll(ids),"id");
            try(var z=new ZipFile(GameApi.dir().resolve(BladeSteel.name(s,m)).toFile())){
                assertOK(z.size()==9,"pack entries");
                for(String grade:BladeSteel.GRADE){
                    var e=z.getEntry("assets/minecraft/textures/item/"+grade+"_sword.png");
                    var im=ImageIO.read(z.getInputStream(e));
                    assertOK(im.getWidth()==128&&im.getHeight()==128,"texture");
                    assertOK(im.getRGB(0,0)==0&&im.getRGB(127,0)==0,"alpha");
                }
            }
        }
        assertOK(BladeSteel.write(GameApi.dir(),0,0).isEmpty(),"disable");
        for(int kind=1;kind<=3;kind++)for(int ax=0;ax<3;ax++){
            float prev=0;
            for(int i=0;i<=600;i++){
                float angle=SwordFrames.angle(kind,ax,i/600f);
                assertOK(Math.abs(prev-angle)<1.2&&Math.abs(angle)<55,"keyframe continuity");
                prev=angle;
            }
            assertOK(prev==0,"rest");
        }
        SwordFrames.ms.num=500;
        var target=new Object();SwordFrames.attack(target);
        SwordFrames.tick();assertOK(SwordFrames.glow(target)==0,"no impact before health falls");
        Mc.hp=16;SwordFrames.tick();assertOK(SwordFrames.glow(target)>0,"confirmed glow");
        SwordFrames.draw(g);assertOK(g.marks>=8,"spark burst");
        Mc.visible=false;assertOK(SwordFrames.glow(target)==0,"visible only");
        SwordFrames.tick();Mc.visible=true;assertOK(SwordFrames.glow(target)==0,"clear");
        SwordFrames.attack(target);Mc.hp=12;SwordFrames.tick();SwordFrames.lit-=700_000_000;
        assertOK(SwordFrames.glow(target)==0,"timeout");
        SwordFrames.trail.bool=true;SwordFrames.phase=.52f;SwordFrames.hand=1;SwordFrames.stamp=System.nanoTime();
        g.marks=0;SwordFrames.draw(g);assertOK(g.marks>=16,"trail");
        BladeSteel.changed=0;
        for(int i=0;i<50&&BladeSteel.applied!=20;i++){SwordFrames.tick();Thread.sleep(8);}
        assertOK(BladeSteel.applied==20&&GameApi.selected.size()==1,"apply resource pack");
        System.out.println("BLADE PASS "+args[0]);
    }
}
