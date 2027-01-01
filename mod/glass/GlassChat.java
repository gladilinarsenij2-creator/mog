package dev.mog.client.core;

import java.awt.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import static java.lang.Math.*;
import static dev.mog.client.core.GlassArt.*;
import static dev.mog.client.core.GlassMenu.*;
import static dev.mog.client.core.GlassPrefs.*;

/** Local client screen. A reply is text and an optional proposal, never a command. */
final class GlassChat {
    static final int INPUT_LIMIT=1000,MAX_HISTORY=32,ROWS=7;
    static final int OK=0x75dfc5,WARN=0xffbc99;
    static final String[] topics={"Оформление","Мини-карта","Мастерская","Быстродействие"};
    static final String[] prompts={"Сделай стекло мятным, плотность 80%, размер меню 110%","Перенеси мини-карту в левый верхний угол","Как изменить меч и эффект удара?","Как поднять FPS?"};
    static final int[] icons={0,3,1,4};
    record Entry(boolean user,List<String> lines,int width,int tone){}
    static final List<Entry> history=new ArrayList<>();
    static boolean open,reviewed,clearing;
    static int cursor,pixelScroll,maxScroll,planRow,begin;
    static String draft="";
    static GlassLive.Plan proposal;
    static void invalidate(){
        repaint=true;targets.clear();focus=null;dragging=null;typing=false;
    }
    static void enter(){
        open=true;clearing=false;pixelScroll=0;switchedAt=System.nanoTime();invalidate();
    }
    static void leave(){
        if(!open)return;
        if(GlassLive.pending!=null||proposal!=null)append(false,"Отменено. Настройки не изменены.",DIM);
        GlassLive.cancel();proposal=null;open=false;switchedAt=System.nanoTime();invalidate();
    }
    static void cancel(){
        if(GlassLive.pending==null&&proposal==null)return;
        GlassLive.cancel();proposal=null;
        append(false,"Отменено. Настройки не изменены.",DIM);invalidate();
    }
    static void choose(String question){
        if(proposal!=null||GlassLive.pending!=null)return;
        draft=question;begin=0;cursor=question.length();clearing=false;repaint=true;
    }
    static void send(){
        if(draft.isBlank()||proposal!=null||GlassLive.pending!=null)return;
        String q=draft.strip();clearing=false;choose("");
        append(true,q,WHITE);GlassLive.ask(q);invalidate();
    }
    static void reply(String answer,String details,GlassLive.Plan plan){
        if(!open)return;
        proposal=plan;planRow=0;reviewed=plan!=null&&plan.next().size()<=ROWS;
        append(false,answer+(plan==null||details.isBlank()||answer.contains(details)?"":"\n\n"+details),WHITE);
        invalidate();
    }
    static void accept(GlassLive.Plan expected){
        if(!open||proposal==null||proposal!=expected||!reviewed)return;
        proposal=null;
        var result=GlassLive.apply(expected);
        append(false,result.message(),result.ok()?OK:WARN);invalidate();
    }
    static void offline(String question,boolean failed){
        String q=question.toLowerCase(Locale.ROOT);
        String guide;
        if(q.matches(".*(меч|клин|удар|взмах|sword|blade|hit).*"))
            guide="Закрой меню и нажми "+shortcut()+". В мастерской выбери клинок, настрой взмах и подсветку попаданий. Сохрани изменения.";
        else if(q.matches(".*(карт|баз|метк|точк|map).*"))
            guide="Вернись в «Мини-карту». Под «Положением» выбери угол, а ползунком «Радиус» настрой обзор. Здесь же можно отметить свою базу.";
        else if(q.matches(".*(fps|фпс|лаг|плавн|пинг).*"))
            guide="В «Оформлении» отключи плавные переходы. Для повышения FPS попробуй снизить дальность прорисовки в игре. Задержка сети зависит от маршрута до сервера.";
        else guide="Открой «Оформление», выбери цвет и настрой плотность стекла. Другие эффекты доступны в «Визуалах» и поиске по модулям.";
        reply((failed?"Не удалось прочитать ответ. ":"Лаунчер не подключён. ")+"Доступна краткая справка.\n\n"+guide,"",null);
    }
    static void append(boolean user,String text,int tone){
        FontMetrics fm=ToolkitHolder.metrics;
        var lines=new ArrayList<String>();int w=0;
        for(String paragraph:text.split("\n",-1)){
            if(paragraph.isEmpty()){lines.add("");continue;}
            for(int start=0;start<paragraph.length();){
                int end=start,lastSpace=-1,width=0;
                while(end<paragraph.length()){
                    int cp=paragraph.codePointAt(end);
                    width+=fm.charWidth(cp);
                    if(width>625&&end>start)break;
                    end+=Character.charCount(cp);
                    if(Character.isWhitespace(cp))lastSpace=end;
                }
                if(end<paragraph.length()&&lastSpace>start)end=lastSpace;
                String s=paragraph.substring(start,end).stripTrailing();
                lines.add(s);w=max(w,fm.stringWidth(s));start=end;
            }
        }
        history.add(new Entry(user,lines,w,tone));
        if(history.size()>MAX_HISTORY)history.remove(0);
        pixelScroll=0;repaint=true;
    }
    static class ToolkitHolder {
        static final FontMetrics metrics;
        static{
            var brush=brush(img(1,1));metrics=brush.getFontMetrics(font(17,false));brush.dispose();
        }
    }
    static void scroll(double x,int by){
        if(proposal!=null&&x<315){
            planRow=Math.clamp(planRow+by,0,max(0,proposal.next().size()-ROWS));
            if(planRow+ROWS>=proposal.next().size())reviewed=true;
        }else pixelScroll=Math.clamp(pixelScroll-by*66,0,maxScroll);
        repaint=true;
    }
    static void insert(String s){
        if(s==null||GlassLive.pending!=null||proposal!=null)return;
        var sb=new StringBuilder();int space=INPUT_LIMIT-draft.length();
        for(int i=0;i<min(s.length(),4096);){
            int cp=s.codePointAt(i);i+=Character.charCount(cp);
            if(cp=='\r'||cp=='\n'||cp=='\t')cp=' ';
            if(Character.isISOControl(cp)||Character.getType(cp)==Character.FORMAT||Character.getType(cp)==Character.SURROGATE)continue;
            if(sb.length()+Character.charCount(cp)>space)break;
            sb.appendCodePoint(cp);
        }
        draft=draft.substring(0,cursor)+sb+draft.substring(cursor);cursor+=sb.length();clearing=false;repaint=true;
    }
    static void key(int key){
        if(key==256){if(clearing){clearing=false;invalidate();}else leave();return;}
        if(key==266||key==267){pixelScroll=Math.clamp(pixelScroll+(key==266?345:-345),0,maxScroll);repaint=true;return;}
        if(GlassLive.pending!=null||proposal!=null)return;
        switch(key){
            case 257,335 -> send();
            case 259 -> {if(cursor>0){int i=draft.offsetByCodePoints(cursor,-1);draft=draft.substring(0,i)+draft.substring(cursor);cursor=i;}}
            case 261 -> {if(cursor<draft.length())draft=draft.substring(0,cursor)+draft.substring(draft.offsetByCodePoints(cursor,1));}
            case 263 -> {if(cursor>0)cursor=draft.offsetByCodePoints(cursor,-1);}
            case 262 -> {if(cursor<draft.length())cursor=draft.offsetByCodePoints(cursor,1);}
            case 268 -> cursor=0;
            case 269 -> cursor=draft.length();
            case 86 -> {if(Mc.keyDown(341)||Mc.keyDown(345))insert(Mc.clip());}
            default -> {return;}
        }
        begin=0;repaint=true;
    }
    static void star(float x,float y,float r,int rgb){
        var saved=g.getTransform();g.translate(x,y);g.scale(r,r);
        var p=new Path2D.Float();
        p.moveTo(0,-1);
        p.curveTo(.18,-.34,.27,-.19,1,0);
        p.curveTo(.30,.16,.17,.29,0,1);
        p.curveTo(-.17,.29,-.30,.16,-1,0);
        p.curveTo(-.27,-.19,-.18,-.34,0,-1);
        g.setPaint(new GradientPaint(-.5f,-.79f,c(0xf8f2ff,255),.58f,.81f,c(rgb,255)));g.fill(p);
        g.setTransform(saved);
    }
    static void spark(int x,int y,float r,int rgb){
        star(x-r*.12f,y+r*.08f,r*.92f,rgb);
        star(x+r*.60f,y-r*.56f,r*.34f,MINT);
    }
    static void button(){
        int rgb=color();fill(483,24,159,45,14,rgb,28);
        g.setStroke(new BasicStroke(1f));g.setColor(c(rgb,70));g.drawRoundRect(483,24,158,44,28,28);
        spark(508,46,13.2f,rgb);label("Помощник",531,52,16,true,WHITE);
        hit(483,24,159,45,GlassChat::enter);
    }
    static String name(String k){
        return switch(k){
            case "accent"->"Оттенок";case "opacity"->"Плотность";case "shine"->"Блики";
            case "radius"->"Скругление";case "blur"->"Размытие";case "speed"->"Скорость";case "motion"->"Переходы";
            case "hud"->"Плашки";case "loading"->"Загрузка";case "menu"->"Меню Hit";
            case "map"->"Мини-карта";case "range"->"Радиус";case "size"->"Размер карты";
            case "corner"->"Положение";case "follow"->"Вращение";case "trail"->"След";
            case "bases"->"Только базы";case "coords"->"Координаты";case "scale"->"Масштаб меню";
            default->k;
        };
    }
    static String value(String k,int v){
        return switch(k){
            case "accent"->NAMES[v];case "corner"->corners[v];case "range"->v+" м";
            case "opacity","shine","speed","size","scale"->v+"%";
            default->limits.get(k)[2]==1?v==1?"Вкл.":"Выкл.":""+v;
        };
    }
    static void sidebar(){
        int rgb=color();
        fill(27,26,273,50,13,WHITE,13);
        g.setColor(c(rgb,255));line(g,46,51,61,51,2);line(g,46,51,52,45,2);line(g,46,51,52,57,2);
        label("Hit Studio",75,57,17,true,WHITE);side("Esc",281,56,14,DIM);
        hit(27,26,273,50,GlassChat::leave);
        if(proposal!=null){
            var plan=proposal;int total=plan.next().size();
            label("Изменения",39,119,21,true,WHITE);
            side(total<=ROWS?""+total:(planRow+1)+"–"+min(total,planRow+ROWS)+" из "+total,286,118,14,rgb);
            int i=0;
            for(var e:plan.next().entrySet()){
                if(i++<planRow)continue;if(i>planRow+ROWS)break;
                String key=e.getKey();int y=148+(i-1-planRow)*53;
                label(name(key),39,y+6,14,false,DIM);
                label(value(key,plan.old().get(key))+"  →  "+value(key,e.getValue()),39,y+28,15,true,WHITE);
                g.setColor(c(WHITE,17));line(g,39,y+40,283,y+40,1);
            }
            if(total>ROWS)bar(297,138,363,planRow,total-ROWS,ROWS);
            label(reviewed?"Настройки пока не менялись":"Прокрути список до конца",39,528,14,false,reviewed?DIM:rgb);
            if(reviewed)btn("Применить в игре",29,549,269,46,true,()->accept(plan));
            else {fill(29,549,269,46,12,WHITE,8);label("Применить в игре",91,578,15,true,DIM);}
            btn("Отменить",29,605,269,46,false,GlassChat::cancel);
            return;
        }
        label("БЫСТРЫЕ ВОПРОСЫ",39,122,13,true,DIM);
        for(int i=0;i<topics.length;i++){
            int y=146+i*60,index=i;icon(icons[i],40,y+14,true);
            label(topics[i],75,y+30,16,false,WHITE);g.setColor(c(DIM,152));
            line(g,273,y+20,278,y+25,1.5f);line(g,278,y+25,273,y+30,1.5f);
            hit(29,y,268,49,()->choose(prompts[index]));
        }
        g.setColor(c(WHITE,21));line(g,37,412,285,412,1);
        label("УПРАВЛЕНИЕ",39,448,13,true,DIM);
        String[] tip={"Отправить","История","Закрыть меню"},keys={"Enter","PgUp / PgDn","Правый Shift"};
        for(int i=0;i<tip.length;i++){
            label(tip[i],39,487+i*36,15,false,DIM);side(keys[i],285,487+i*36,15,WHITE);
        }
        if(!history.isEmpty()&&GlassLive.pending==null){
            if(clearing){
                btn("Отмена",29,604,122,45,false,()->{clearing=false;invalidate();});
                btn("Очистить",160,604,138,45,true,()->{history.clear();maxScroll=pixelScroll=0;clearing=false;invalidate();});
            }else btn("Очистить диалог",29,604,269,45,false,()->{clearing=true;invalidate();});
        }else {prism(g,40,607,.82f,rgb);label("Hit   /   2.88.0",79,627,14,true,DIM);}
    }
    static void bar(int x,int y,int h,int pos,int max,int page){
        if(max<=0)return;int n=Math.max(24,h*page/(page+max));
        fill(x,y,4,h,2,WHITE,20);fill(x,y+pos*(h-n)/max,4,n,2,color(),160);
    }
    static void conversation(){
        if(history.isEmpty()){
            glow(g,730,234,160,color(),53);
            spark(730,227,48,color());
            center("Что настроим?",730,326,31,true,WHITE);
            center("Спроси про игру или опиши, как изменить интерфейс.",730,365,17,false,DIM);
            center("Перед применением ты увидишь все изменения.",730,392,17,false,DIM);
            return;
        }
        int height=0;
        for(var e:history)height+=e.lines.size()*24+57;
        maxScroll=max(0,height-444);pixelScroll=min(pixelScroll,maxScroll);
        int y=101-maxScroll+pixelScroll;
        var clip=g.getClip();g.setClip(337,99,773,447);
        for(var e:history){
            int h=e.lines.size()*24+30;
            if(y+h>98&&y<546){
                int w=min(700,e.width+38);int x=e.user?1101-w:390;
                if(!e.user)spark(359,y+24,14,color());
                fill(x,y,w,h,16,e.user?color():WHITE,e.user?45:13);
                int start=max(0,(86-y)/24),end=min(e.lines.size(),(546-y)/24+1);
                for(int i=start;i<end;i++)label(e.lines.get(i),x+19,y+31+i*24,17,false,e.tone);
            }
            y+=h+27;
        }
        g.setClip(clip);bar(1120,101,439,maxScroll-pixelScroll,maxScroll,444);
    }
    static void center(String s,int x,int y,int size,boolean bold,int rgb){
        label(s,x-GlassFront.tw(g,s,size,bold)/2,y,size,bold,rgb);
    }
    static void composer(){
        int rgb=color();
        fill(341,565,775,65,19,WHITE,16);
        g.setColor(c(rgb,90));g.setStroke(new BasicStroke(1f));g.drawRoundRect(341,565,774,64,38,38);
        if(proposal!=null||GlassLive.pending!=null){
            boolean ready=proposal!=null;
            label(ready?"Применить предложенные настройки?":"Ожидаю ответ лаунчера…",364,604,17,false,WHITE);
            if(!ready)btn("Отменить",965,576,140,43,false,GlassChat::cancel);
            side(ready?"Esc отменит предложение":"Запрос отправлен",1110,657,14,DIM);return;
        }
        boolean canSend=!draft.isBlank();
        fill(1058,575,47,45,14,rgb,canSend?249:53);
        g.setColor(c(canSend?0x171629:WHITE,235));line(g,1081,607,1081,588,2.4f);
        line(g,1073,596,1081,588,2.4f);line(g,1081,588,1089,596,2.4f);
        if(canSend)hit(1058,575,47,45,GlassChat::send);
        label("История хранится в памяти до выхода из игры",353,657,14,false,DIM);
    }
    static void inputLine(){
        int rgb=color();
        var fm=ToolkitHolder.metrics;
        begin=0;int width=0;
        for(int i=cursor;i>0;){
            int cp=draft.codePointBefore(i);
            width+=fm.charWidth(cp);
            if(width>630){begin=i;break;}
            i-=Character.charCount(cp);
        }
        var clip=g.getClip();g.setClip(358,573,673,51);
        if(draft.isEmpty())label("Напиши сообщение",369,604,17,false,DIM);
        else label(draft.substring(begin),365,604,17,false,WHITE);
        int x=365+fm.stringWidth(draft.substring(begin,cursor));g.setColor(c(rgb,255));line(g,x,587,x,608,1.7f);
        g.setClip(clip);
        int start=begin;
        String shown=draft;
        targets.add(new Hit(348,567,697,61,fraction->{
            if(!draft.equals(shown))return;
            double distance=fraction*697-17;
            int idx=start;
            while(idx<draft.length()){
                int cp=draft.codePointAt(idx),advance=fm.charWidth(cp);
                if(distance<advance*.5)break;
                distance-=advance;
                idx+=Character.charCount(cp);
            }
            cursor=idx;repaint=true;
        },false));
    }
    static void paint(){
        boolean waiting=GlassLive.pending!=null;
        Object plan=proposal==null?"":proposal;
        GlassTiles.slot("chatNav",22,20,284,641,List.of(plan,planRow,reviewed,clearing,history.isEmpty(),waiting),GlassChat::sidebar);
        GlassTiles.part("chatTitle",335,20,792,71,GlassLive.connected,GlassChat::heading);
        GlassTiles.slot("messages",332,96,798,454,List.of(pixelScroll,List.copyOf(history)),GlassChat::conversation);
        GlassTiles.part("composer",332,551,792,118,List.of(proposal!=null,waiting,draft.isBlank()),GlassChat::composer);
        if(proposal==null&&!waiting){
            GlassTiles.slot("draft",354,572,684,54,List.of(draft,cursor),GlassChat::inputLine);
            GlassTiles.slot("count",970,638,145,28,draft.length(),()->side(draft.length()+" / "+INPUT_LIMIT,1107,657,14,DIM));
        }
    }
    static void heading(){
        spark(364,52,18,color());label("Помощник Hit",397,60,23,true,WHITE);
        String status=GlassLive.connected?"Лаунчер подключён":"Локальная справка";
        int x=1109-GlassFront.tw(g,status,14,false);
        g.setColor(c(GlassLive.connected?OK:DIM,255));g.fillOval(x-18,48,8,8);
        label(status,x,57,14,false,DIM);
        g.setColor(c(WHITE,25));line(g,342,83,1118,83,1);
    }
}
