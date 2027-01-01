package dev.mog.client.core;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.LinkedHashMap;
import static dev.mog.client.core.GlassTiles.part;
import static dev.mog.client.core.GlassTiles.slot;
import java.util.function.*;
import static java.lang.Math.*;
import static dev.mog.client.core.GlassArt.*;
import static dev.mog.client.core.GlassPrefs.*;

/** Hit's Right Shift overlay. All edit targets use the original module instances. */
final class GlassMenu {
    static final int W=1152,H=684,WHITE=0xf5f5ff,DIM=0xb9bbcf,MINT=0x72e4ce;
    static final String[] pages={"Оформление","Визуалы","Интерфейс","Мини-карта","Утилиты","Все модули","В игре"};
    static final String[] themes={"Лёд","Сумерки","Лагуна"};
    static final String[] corners={"Вверху слева","Вверху справа","Внизу слева","Внизу справа"};
    static final LinkedHashMap<Long,Layer> lights=new LinkedHashMap<>(16,.75f,true);
    static int lightId,lastTab=-1;
    static Hit focus;
    static long focusedAt,switchedAt;

    
    static String shortcut(){
        var m=Modules.get("custom_hand");
        var code=m==null?null:m.settings.stream().filter(s->"bladeKey".equals(s.id)).findFirst().orElse(null);
        int k=code==null?84:(int)code.num;
        return k>=65&&k<=90||k>=48&&k<=57?Character.toString((char)k):Integer.toString(k);
    }
    static void weapon(){
        jump(1);chosen=Modules.get("custom_hand");
        if(chosen!=null){
            from=max(0,visible().indexOf(chosen)-3);
            offset=0;
        }
    }
    static void hover(Gx ctx,int mx,int my,long now,float alpha)throws Exception{
        double px=(mx-left)/zoom,py=(my-top)/zoom;
        Hit selected=null;
        if(!typing && dragging==null)for(int i=targets.size()-1;i>=0;i--){
            Hit h=targets.get(i);if(!h.drag && h.has(px,py)){selected=h;break;}
        }
        if(selected==null){focus=null;return;}
        if(focus==null||focus.x!=selected.x||focus.y!=selected.y)focusedAt=now;
        focus=selected;
        int w=focus.w,h=focus.h;
        long id=((long)color()<<32)|((long)get("radius")<<24)|((long)w<<12)|h;
        Layer light=lights.get(id);
        if(light==null){
            if(lights.size()>=16)lights.remove(lights.firstEntry().getKey()).release(ctx);
            light=new Layer("focus_"+lightId++);lights.put(id,light);
            var b=img(w,h);var glow=brush(b);
            int r=min(h,min(26,get("radius")+3));
            glow.setPaint(new GradientPaint(0,0,c(color(),35),w,h,c(color(),9)));glow.fillRoundRect(1,1,w-2,h-2,r,r);
            glow.setStroke(new BasicStroke(1f));glow.setColor(c(color(),82));glow.drawRoundRect(1,1,w-2,h-2,r,r);
            glow.dispose();light.load(ctx,b);
        }
        float e=on("motion")?GlassFront.ease((now-focusedAt)*get("speed")/18000000000f):1;
        light.show(ctx,left+focus.x*zoom,top+focus.y*zoom,focus.w*zoom,(int)(alpha*255*e));
    }
    static final ArrayList<Hit> targets=new ArrayList<>();
    static int tab,from,offset,limit,listMax;
    static String query="",message="";
    static Module chosen;
    static boolean typing,repaint,changedModules;
    static Object current;
    static Runnable close;
    static long opened,painted;
    static float zoom,left,top;
    static Graphics2D g;
    static Hit dragging;
    

    record Hit(int x,int y,int w,int h,DoubleConsumer set,boolean drag){
        boolean has(double px,double py){return px>=x&&px<x+w&&py>=y&&py<y+h;}
        void apply(double px){set.accept(Math.clamp((px-x)/w,0,1));repaint=true;}
    }
    static void open(PulseGui owner,Runnable done,Object p){
        if(!on("menu")||p!=null&&!(p.toString().equals("MODULES")||p.toString().equals("STUDIO")))return;
        GlassChat.leave();current=owner;close=done;opened=System.nanoTime();painted=0;repaint=true;typing=false;
        message="";dragging=null;targets.clear();query="";offset=from=0;focus=null;lastTab=tab;switchedAt=0;
        if(GlassFront.takeChat())GlassChat.enter();
    }
    static void write(){
        if(!GlassPrefs.save())message="Не удалось записать профиль";
        if(changedModules)try{Modules.save();changedModules=false;}catch(Throwable e){message="Не удалось записать модуль";}
    }
    static void closed(PulseGui owner){
        if(owner!=current)return;
        GlassChat.leave();write();current=null;dragging=null;focus=null;close=null;targets.clear();
    }
    static boolean render(PulseGui owner,Gx ctx,int mx,int my){
        if(owner!=current)return false;
        try{
            GlassLive.tick();
            long now=System.nanoTime();
            float t=on("motion")?Math.clamp((now-opened)*get("speed")/26000000000f,0f,1f):1;
            float ease=1-(1-t)*(1-t)*(1-t);
            zoom=min(ctx.w()*.98f/W,ctx.h()*.97f/H)*min(1f,get("scale")/110f)*(.968f+.032f*ease);
            left=(ctx.w()-zoom*W)/2;top=(ctx.h()-zoom*H)/2+(1-ease)*ctx.h()*.028f;
            if(lastTab!=tab){painted=0;focus=null;lastTab=tab;switchedAt=now;}
            if(repaint||GlassTiles.frame.isEmpty()){
                layout();repaint=false;painted=now;
            }
            int a=(int)(ease*120);
            if(a>3)ctx.fill(0,0,ctx.w(),ctx.h(),(a<<24)|0x030711);
            float slide=on("motion")?1-GlassFront.ease((now-switchedAt)*get("speed")/21500000000f):0;
            left+=slide*5*zoom;
            GlassTiles.show(ctx,(int)(ease*255*(1-.18f*slide)));
            hover(ctx,mx,my,now,ease);
            return true;
        }catch(Throwable failure){
            System.err.println("[Hit] Стандартный интерфейс: "+failure);
            closed(owner);return false;
        }
    }
    static boolean click(PulseGui owner,double mx,double my,int button){
        if(owner!=current)return false;if(zoom<=0||button!=0)return true;dragging=null;
        double x=(mx-left)/zoom,y=(my-top)/zoom;if(typing){typing=false;repaint=true;}
        for(int i=targets.size()-1;i>=0;i--){
            Hit h=targets.get(i);
            if(h.has(x,y)){
                if(h.drag)dragging=h;
                h.apply(x);
                if(!h.drag)write();
                break;
            }
        }
        return true;
    }
    static boolean dragged(PulseGui owner,double x,double y){
        if(owner!=current)return false;if(dragging!=null&&zoom>0)dragging.apply((x-left)/zoom);return true;
    }
    static boolean released(PulseGui owner){
        if(owner!=current)return false;if(dragging!=null){repaint=true;}dragging=null;write();return true;
    }
    static boolean scrolled(PulseGui owner,double x,double y,double n){
        if(owner!=current)return false;
        int by=n>0?-1:n<0?1:0;
        if(GlassChat.open){GlassChat.scroll((x-left)/zoom,by);return true;}
        if(tab==7){GlassFriends.page(by);return true;}
        if(tab!=0&&tab!=3&&tab!=6){
            int row=from,setting=offset;
            if((x-left)/zoom<562)from=Math.clamp(from+by,0,listMax);
            else offset=Math.clamp(offset+by,0,limit);
            if(from!=row||offset!=setting)repaint=true;
        }
        return true;
    }
    static boolean key(PulseGui owner,int key){
        if(owner!=current)return false;
        if(GlassChat.open&&key!=344){GlassChat.key(key);return true;}
        if(key==256&&typing){typing=false;query="";from=offset=0;repaint=true;return true;}
        if(key==256||key==344){Runnable call=close;closed(owner);if(call!=null)call.run();return true;}
        if(key==259&&typing&&!query.isEmpty()){query=query.substring(0,query.offsetByCodePoints(query.length(),-1));from=offset=0;repaint=true;}
        if(key==257){typing=false;repaint=true;}
        return true;
    }
    static boolean chr(PulseGui owner,String s){
        if(owner!=current)return false;
        if(GlassChat.open){GlassChat.insert(s);return true;}
        if(typing&&s!=null&&!s.isBlank()&&query.length()+s.length()<32){
            query+=s;repaint=true;from=offset=0;
        }else if(typing&&" ".equals(s)&&query.length()<30){query+=" ";repaint=true;from=offset=0;}
        return true;
    }
    static void jump(int n){tab=n;from=offset=0;chosen=null;query="";message="";typing=false;}
    static void hit(int x,int y,int w,int h,Runnable fn){targets.add(new Hit(x,y,w,h,t->fn.run(),false));}
    static void fill(int x,int y,int w,int h,int r,int rgb,int a){
        g.setColor(c(rgb,a));g.fillRoundRect(x,y,w,h,r*2,r*2);
    }
    static void label(String s,int x,int y,int size,boolean bold,int rgb){text(g,s,x,y,size,bold,rgb,255);}
    static String fit(String s,int size,boolean bold,int width){
        if(s==null||s.isEmpty()||width<8)return "";g.setFont(font(size,bold));
        if(g.getFontMetrics().stringWidth(s)<=width)return s;
        var fm=g.getFontMetrics();int left=width-fm.stringWidth("…"),i=0;
        while(i<s.length()){
            int cp=s.codePointAt(i);left-=fm.charWidth(cp);if(left<1)break;
            i+=Character.charCount(cp);
        }
        return s.substring(0,i)+"…";
    }
    static void side(String s,int x,int y,int size,int rgb){
        g.setFont(font(size,false));label(s,x-g.getFontMetrics().stringWidth(s),y,size,false,rgb);
    }
    static void btn(String s,int x,int y,int w,int h,boolean active,Runnable fn){
        int r=min(12,get("radius")/2);
        if(active){
            g.setPaint(new GradientPaint(x,y,c(color(),242),x+w*.74f,y+h,c(color(),197)));
            g.fillRoundRect(x,y,w,h,2*r,2*r);
        }else fill(x,y,w,h,r,WHITE,15);
        g.setColor(c(WHITE,active?50:17));g.setStroke(new BasicStroke(1f));g.drawRoundRect(x,y,w-1,h-1,2*r,2*r);
        String title=fit(s,15,active,w-15);g.setFont(font(15,active));
        label(title,x+(w-g.getFontMetrics().stringWidth(title))/2,y+h/2+5,15,active,active?0x0b1621:WHITE);hit(x,y,w,h,fn);
    }
    static void toggle(String title,int x,int y,int w,boolean v,Runnable fn){
        label(fit(title,16,false,w-65),x,y+20,16,false,WHITE);
        int sx=x+w-43;fill(sx,y,43,24,12,v?color():WHITE,v?214:25);
        g.setColor(c(WHITE,v?77:21));g.setStroke(new BasicStroke(1f));g.drawRoundRect(sx,y,43,24,24,24);
        int ix=sx+(v?22:4);
        g.setColor(c(0x080810,48));g.fillOval(ix,5+y,17,17);
        g.setColor(c(v?0x171323:WHITE,v?245:218));g.fillOval(ix,4+y,17,17);
        hit(x,y-6,w,37,fn);
    }
    static void flag(String k,String title,int x,int y,int w){toggle(title,x,y,w,on(k),()->set(k,on(k)?0:1));}
    static void slider(int x,int y,int w,String name,String value,double v,DoubleConsumer fn){
        label(fit(name,16,false,w-83),x,y+15,16,false,WHITE);side(value,x+w,y+15,15,color());
        int cx=x+(int)(Math.clamp(v,0,1)*w);
        fill(x,y+34,w,4,2,WHITE,37);
        g.setPaint(new GradientPaint(x,y,c(color(),157),max(x+1,cx),y,c(color(),252)));
        g.fillRoundRect(x,y+34,cx-x,4,4,4);glow(g,cx,y+36,16,color(),71);
        g.setColor(c(color(),220));g.fillOval(cx-7,y+29,14,14);
        g.setColor(c(0xffffff,255));g.fillOval(cx-5,y+31,10,10);
        targets.add(new Hit(x,y+22,w,32,fn,true));
    }
    static void range(String k,String title,String unit,int x,int y,int w){
        int[] m=limits.get(k);int v=get(k);
        slot(k,x-12,y-3,w+24,56,v,()->slider(x,y,w,title,v+unit,(v-m[1])/(double)(m[2]-m[1]),a->set(k,(int)round(m[1]+a*(m[2]-m[1])))));
    }
    static void icon(int i,int x,int y,boolean active){
        var tf=g.getTransform();g.translate(x,y);g.setColor(c(active?color():DIM,255));g.setStroke(new BasicStroke(1.7f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        switch(i){
            case 0 -> {g.drawOval(1,1,18,18);g.drawArc(5,5,10,10,74,96);}
            case 1 -> {g.drawOval(1,4,19,12);g.fillOval(8,7,6,6);}
            case 2 -> {g.drawRoundRect(1,1,19,18,5,5);line(g,7,1,7,19,1.5f);}
            case 3 -> {g.drawOval(1,1,18,18);g.fillPolygon(new int[]{14,11,5,8},new int[]{4,12,16,8},4);}
            case 4 -> {for(int j=0;j<3;j++){line(g,1,3+j*7,19,3+j*7,1.6f);g.fillOval(j==1?11:4,j*7,6,6);}}
            case 6 -> {g.drawRoundRect(1,4,19,13,7,7);line(g,5,10,10,10,1.5f);line(g,7,8,7,12,1.5f);g.fillOval(13,10,3,3);g.fillOval(16,7,2,2);}
            default -> {for(int k=0;k<4;k++)g.drawRoundRect(1+11*(k%2),1+11*(k/2),7,7,3,3);}
        }g.setTransform(tf);
    }
    static void layout(){
        GlassTiles.begin();
        if(GlassChat.open)GlassChat.paint();
        else{
            part("nav",20,21,202,641,List.of(tab,shortcut()),GlassMenu::navigation);
            part("title",239,17,409,61,tab,()->{
                label(tab==7?"Друзья":pages[tab],253,57,26,true,WHITE);
                if(tab==6||tab==7)btn(tab==6?"Друзья":"Назад",363,24,107,45,false,()->jump(tab==6?7:6));
                GlassChat.button();
            });
            slot("search",653,21,483,53,List.of(query,typing),GlassMenu::search);
            if(tab==0)appearance();else if(tab==3)mapPage();else if(tab==6)GlassSession.paint();else if(tab==7)GlassFriends.paint();else modules();
        }
        GlassTiles.finish();
    }
    static void navigation(){
        int rgb=color();
        glow(g,53,52,47,rgb,43);prism(g,34,32,1.24f,rgb);label("Hit Studio",84,60,22,true,WHITE);
        g.setColor(c(WHITE,22));line(g,35,86,203,86,1);
        label("РАЗДЕЛЫ",37,117,12,true,DIM);
        for(int i=0;i<pages.length;i++){
            int y=136+i*52;int n=i;
            if(tab==i||tab==7&&i==6){
                g.setPaint(new GradientPaint(26,y,c(rgb,57),203,y+31,c(rgb,23)));
                g.fillRoundRect(26,y,187,45,23,23);fill(26,y+12,3,21,2,MINT,212);
            }
            boolean onTab=tab==i||tab==7&&i==6;
            icon(i,40,y+12,onTab);label(pages[i],72,y+29,16,onTab,onTab?WHITE:DIM);
            hit(26,y,187,45,()->jump(n));
        }
        fill(28,509,183,42,11,rgb,26);
        label("Мастерская",42,536,15,true,WHITE);fill(162,517,35,26,7,rgb,45);
        String key=shortcut();label(key,180-GlassFront.tw(g,key,13,true)/2,535,13,true,rgb);
        hit(28,509,183,42,GlassMenu::weapon);
        btn("Прежнее меню",28,563,183,42,false,()->closed((PulseGui)current));
        label("Закрыть",38,643,14,false,DIM);side("Esc",199,643,14,WHITE);hit(28,618,183,37,()->key((PulseGui)current,344));
    }
    static void search(){
        fill(657,24,414,45,15,WHITE,typing?30:14);
        g.setColor(c(WHITE,200));g.setStroke(new BasicStroke(1.9f));g.drawOval(675,39,13,13);line(g,686,50,692,56,1.8f);
        label(fit(typing||!query.isBlank()?query+(typing?"|":""):"Поиск по модулям",16,false,348),705,52,16,false,typing?WHITE:DIM);
        hit(657,24,414,45,()->{if(tab!=5)jump(5);typing=true;});
        fill(1086,24,45,45,14,WHITE,16);g.setColor(c(WHITE,220));line(g,1102,40,1115,53,2f);line(g,1115,40,1102,53,2f);
        hit(1086,24,45,45,()->key((PulseGui)current,256));
    }
    static void appearance(){
        int rgb=color();
        part("palette",253,104,403,178,get("accent"),()->{
        label("Жидкое стекло",265,132,22,true,WHITE);
        label("Цвет и поверхность",265,159,15,false,DIM);
        for(int i=0;i<3;i++){int n=i;btn(themes[i],265+i*126,181,119,38,get("accent")==i,()->preset(n));}
        for(int i=0;i<6;i++){
            int x=282+i*50;g.setColor(c(ACCENTS[i],255));g.fillOval(x-12,252-12,24,24);
            if(i==get("accent")){g.setStroke(new BasicStroke(1.7f));g.drawOval(x-17,235,34,34);}
            int n=i;hit(x-21,231,42,42,()->set("accent",n));
        }
        side(NAMES[get("accent")],636,257,14,DIM);
        g.setColor(c(WHITE,18));line(g,265,280,635,280,1);
        });
        range("opacity","Плотность","%",265,296,370);
        range("shine","Блики","%",265,369,370);
        range("radius","Скругление","",265,442,370);
        range("scale","Размер меню","%",265,515,370);
        part("hud",253,586,400,58,get("hud"),()->flag("hud","Стеклянные плашки",265,598,370));
        var style=GlassTiles.shown;
        GlassTiles.preview();
        part("sample",705,315,401,61,style,()->pane(g,709,317,392,55,style.radius(),192,rgb,style.shine()));
        part("sampleLabel",721,327,374,38,0,()->{
            prism(g,730,331,.84f,rgb);label("Hit",765,351,17,true,WHITE);
            side("Жидкое стекло",1081,351,16,WHITE);
        });
        part("motion",690,422,426,149,List.of(get("motion"),get("loading")),()->{
            label("Движение",703,450,21,true,WHITE);
            flag("motion","Плавные переходы",703,475,403);
            flag("loading","Анимация загрузки",703,525,403);
        });
        range("speed","Скорость","%",703,578,400);
    }
    static void mapPage(){
        part("mapTop",254,100,418,103,get("map"),()->{
        label("Навигация",266,130,21,true,WHITE);
        flag("map","Показывать мини-карту",266,154,389);
        });
        range("size","Размер","%",266,207,388);range("range","Радиус"," м",266,281,388);
        part("mapControls",254,349,420,297,List.of(get("corner"),get("follow"),get("trail"),get("coords")),()->{
        label("Положение",266,375,16,false,DIM);
        for(int i=0;i<4;i++){int n=i;btn(corners[i],266+i%2*197,392+i/2*47,190,39,i==get("corner"),()->set("corner",n));}
        flag("follow","Вращать по взгляду",266,501,390);
        flag("trail","След пройденного пути",266,551,390);
        flag("coords","Координаты без меток",266,601,390);
        });
        // Waypoints may change between visits. Rebuild only this slot on entry or edits.
        slot("bases",709,98,419,547,List.of(opened,get("bases"),message,mapVersion),GlassMenu::bases);
    }
    static int mapVersion;
    static void bases(){
        label("Мои базы",724,130,21,true,WHITE);
        label("Видимые метки текущего мира",724,157,15,false,DIM);
        flag("bases","Показывать только базы",724,182,383);
        btn("Отметить здесь",724,230,182,43,true,()->{message=GlassMap.add();mapVersion++;});
        btn("Найти ближнюю",919,230,188,43,false,()->{set("bases",1);set("map",1);message=GlassMap.nearest();});
        label(fit(message.isEmpty()?"Поиск по именам «База» и «Дом»":message,15,false,385),724,307,15,false,color());
        if(Mc.inGame()&&Mc.player()!=null){
            var p=Mc.myPos();var points=GlassMap.pins(p[0],p[2],on("bases"));
            int i=0;for(var pin:points){
                int y=328+50*i;fill(723,y,384,44,12,WHITE,14);
                g.setColor(c(pin.rgb(),255));g.fillOval(739,y+16,12,12);
                label(fit(pin.name(),16,false,222),764,y+28,16,false,WHITE);
                side(round(hypot(p[0]-pin.x(),p[2]-pin.z()))+" м",1093,y+28,15,DIM);if(++i==5)break;
            }
            if(i==0)label("Пока нет подходящих меток",724,373,16,false,DIM);
        }else label("Для навигации войди в мир",724,372,16,false,DIM);
        label("Переименовать или удалить метку можно",724,604,14,false,DIM);
        label("в прежнем меню, в разделе «Метки».",724,626,14,false,DIM);
    }
    static final java.util.IdentityHashMap<Module,String> indexed=new java.util.IdentityHashMap<>();
    static String index(Module m){
        var b=new StringBuilder(m.name).append(' ').append(m.id);
        for(var s:m.settings)b.append(' ').append(s.name);
        return b.toString().toLowerCase(Locale.ROOT);
    }
    static List<Module> visible(){
        var out=new ArrayList<Module>();
        String q=query.toLowerCase(Locale.ROOT).trim();
        for(var m:Modules.ALL){
            if(tab!=5&&m.cat!=(tab==1?Module.Cat.VISUALS:tab==2?Module.Cat.HUD:Module.Cat.UTILITIES))continue;
            if(q.isEmpty()||indexed.computeIfAbsent(m,GlassMenu::index).contains(q))out.add(m);
        }
        return out;
    }
    static void modules(){
        var list=visible();listMax=max(0,list.size()-10);from=min(from,listMax);
        if(!list.isEmpty()&&!list.contains(chosen)){chosen=list.get(0);offset=0;}
        var rows=List.copyOf(list.subList(from,min(from+10,list.size())));
        int enabled=0;
        for(int i=0;i<rows.size();i++)if(rows.get(i).on())enabled|=1<<i;
        Object active=list.isEmpty()?"":chosen;
        part("list",247,101,303,540,List.of(rows,list.size(),active,enabled,from),()->moduleList(list));
        if(list.isEmpty()){limit=0;return;}
        var m=chosen;
        limit=max(0,m.settings.size()-6);offset=min(offset,limit);
        splitSettings(m);
    }
    static void moduleList(List<Module> list){
        label("Модули",262,127,18,true,WHITE);side(""+list.size(),530,127,16,color());
        if(list.isEmpty()){label("Ничего не найдено",262,180,16,false,DIM);return;}
        for(int i=0;i<min(10,list.size()-from);i++){
            var m=list.get(from+i);int y=146+i*48;
            fill(254,y,284,43,13,m==chosen?color():WHITE,m==chosen?36:8);
            label(fit(m.name,16,m==chosen,230),268,y+27,16,m==chosen,WHITE);
            g.setColor(c(m.on()?MINT:WHITE,m.on()?230:49));g.fillOval(514,y+17,10,10);
            hit(254,y,284,43,()->{chosen=m;offset=0;});
        }
        if(listMax>0)fill(544,146+from*429/listMax,3,45,2,color(),142);
    }
    static void moduleTitle(Module m){
        label(fit(m.name,22,true,357),594,132,22,true,WHITE);
        if(m.action!=null)btn("Выполнить",980,104,132,39,true,()->{m.action.run();});
        else toggle("",1052,111,55,m.on(),()->{m.toggle();changedModules=true;});
        String desc="custom_hand".equals(m.id)?shortcut()+"   ·   Мастерская меча в игре":m.desc;
        label(fit(desc,15,false,502),594,167,15,false,DIM);
        if(m.settings.isEmpty())label("Дополнительных параметров нет",594,231,16,false,DIM);
    }
    static void splitSettings(Module m){
        part("settingTitle",580,98,544,m.settings.isEmpty()?152:95,List.of(m,m.on(),shortcut(),m.settings.size()),()->moduleTitle(m));
        if(limit>0)part("more",1117,193,9,443,List.of(limit,offset),()->fill(1119,196+offset*384/limit,3,51,2,color(),142));
        for(int i=0;i<min(6,m.settings.size()-offset);i++){
            int n=i;var s=m.settings.get(offset+i);
            Runnable draw=()->setting(s,196+n*74);
            if(dragging!=null&&dragging.y==227+74*i)
                slot("activeRow",583,193+i*74,530,73,List.of(s,s.num),draw);
            else part("row",583,193+i*74,530,73,List.of(s,s.num,s.bool,s.mode),draw);
        }
    }
    static void setting(Setting s,int y){
            fill(590,y,517,66,12,0xffffff,10);
            switch(s.type){
                case BOOL->toggle(s.name,606,y+20,482,s.bool,()->{s.bool=!s.bool;change(s);});
                case MODE->{
                    label(fit(s.name,16,false,201),606,y+39,16,false,WHITE);
                    int n=s.modes.length;
                    btn("‹",815,y+12,36,41,false,()->{s.mode=(s.mode+n-1)%n;change(s);});
                    btn(s.modeName(),855,y+12,193,41,false,()->{s.mode=(s.mode+1)%n;change(s);});
                    btn("›",1052,y+12,36,41,false,()->{s.mode=(s.mode+1)%n;change(s);});
                }
                case NUM->slider(608,y+9,477,s.name,String.format(Locale.ROOT,"%.2f",s.num),(s.num-s.min)/max(.0001,s.max-s.min),v->{
                    double step=max(.00001,s.step);
                    double n=Math.clamp(s.min+round(v*(s.max-s.min)/step)*step,s.min,s.max);
                    if(s.num!=n){s.num=n;change(s);}
                });
            }
    }
    static void change(Setting s){changedModules=true;s.changed();}
}
