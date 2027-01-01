package dev.mog.client.core;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.concurrent.locks.LockSupport;
import static dev.mog.client.core.GlassMenu.*;

public class MenuTime {
    static PulseGui owner;
    static final Gx gx=new Gx();
    static final java.lang.management.ThreadMXBean CPU=java.lang.management.ManagementFactory.getThreadMXBean();
    static long clock(){return CPU.isCurrentThreadCpuTimeSupported()?CPU.getCurrentThreadCpuTime():-1;}
    static void frame(){
        owner.render(gx,0,0);
        if(current!=owner)throw new AssertionError("glass fallback");
    }
    static void openMenu(){
        owner=new PulseGui(()->{});
        opened=System.nanoTime()-1_000_000_000L;
        frame();
    }
    static void press(int x,int y){
        owner.click(left+x*zoom,top+y*zoom,0);owner.released();frame();
    }
    static void phase(String name,int count,boolean timed,IntConsumer action){
        long pixels=gx.uploadPixels,bytes=gx.uploadBytes,uploads=gx.uploads;
        int draws=gx.blits;
        long[] times=new long[count];long cpu=0;
        for(int i=0;i<count;i++){
            long start=clock(),now=System.nanoTime();
            action.accept(i);
            times[i]=System.nanoTime()-now;cpu+=clock()-start;
            if(timed)LockSupport.parkNanos(Math.max(0,40_000_000L-times[i]));
        }
        Arrays.sort(times);
        System.out.printf(Locale.ROOT,"%s,%d,%.4f,%.4f,%.4f,%d,%d,%d,%d,%.4f%n",name,count,
            Arrays.stream(times).average().orElseThrow()/1e6,times[count/2]/1e6,times[(int)(.95*count)]/1e6,
            gx.uploads-uploads,gx.uploadPixels-pixels,gx.uploadBytes-bytes,gx.blits-draws,clock()<0?-1:cpu/1e6/count);
    }
    static void dragStart(){
        owner.click(left+280*zoom,top+332*zoom,0);frame();
        if(dragging==null)throw new AssertionError("slider");
    }
    public static void main(String[] args)throws Exception{
        GlassPrefs.set("motion",0);
        System.out.println("phase,n,mean_ms,median_ms,p95_ms,uploads,pixels,png_bytes,draws,java_thread_cpu_ms");
        if(Boolean.getBoolean("hit.cold")){
            phase("cold",1,false,i->openMenu());return;
        }
        // Both versions first visit the production title screen, including normal font loading.
        var title=new TitleGui("26.2");GlassPortrait.start();GlassPortrait.job.get();
        title.render(gx,-1,-1);
        if(GlassFront.broken)throw new AssertionError("title");
        phase("first",1,false,i->openMenu());
        for(int j=0;j<2;j++){
            press(110,205);press(320,218);press(110,315);press(110,157);
            press(527,46);owner.chr("Привет");frame();owner.key(256);frame();GlassChat.choose("");
        }
        frame();
        phase("motion",500,false,i->owner.render(gx,(int)(left+(700+i*91%370)*zoom),(int)(top+(87+i%6)*zoom)));
        phase("idle",1200,false,i->frame());
        phase("reopen",10,false,i->{owner.closed();openMenu();});
        phase("hover",60,false,i->owner.render(gx,(int)(left+(i%2==0?81:770)*zoom),(int)(top+(i%2==0?210:42)*zoom)));
        phase("tabs",24,false,i->press(90,156+(1+i)%6*52));
        press(90,156);dragStart();
        phase("drag",36,true,i->{owner.dragged(left+(296+8*i)*zoom,top+332*zoom);frame();});
        phase("release",1,false,i->{owner.released();frame();});
        if(GlassPrefs.get("opacity")<84)throw new AssertionError("drag");
        press(90,206);
        phase("modules",24,false,i->press(349,168+(i%8)*48));
        phase("scroll",16,false,i->{owner.scrolled(left+349*zoom,top+343*zoom,i<8?-1:1);frame();});
        press(774,43);
        String q="всплеск";
        phase("search",28,false,i->{int j=i%(q.length()*2);if(j<q.length())owner.chr(q.substring(j,j+1));else owner.key(259);frame();});
        owner.key(256);frame();press(533,43);
        if(!GlassChat.open)throw new AssertionError("chat");
        phase("input",32,false,i->{owner.chr("а");frame();});
        if(GlassChat.draft.length()!=32)throw new AssertionError("input");
        owner.key(344);
    }
}
