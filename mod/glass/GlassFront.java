package dev.mog.client.core;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Objects;
import static dev.mog.client.core.GlassArt.*;
import static dev.mog.client.core.GlassPrefs.*;
import static dev.mog.client.core.TitleGui.Act.*;
import static java.lang.Math.*;

/** The title screen uses the existing ten actions on all game versions.
 * Text and icons are rasterised at double resolution only when the layout changes.
 * Mouse feedback, menu entrance and atmospheric effects use cached textures. */
final class GlassFront {
    static final int PAPER=0xf9f8ff, SUB=0xc6cad8;
    static final String[] MENU={"Одиночная игра","Сетевая игра","Студия","Настройки","Выход"};
    static final TitleGui.Act[] ACTIONS={SINGLE,MULTI,VISUALS,OPTIONS,QUIT,LANGUAGE,MODS,FRIENDS,ACCOUNT,COSMETICS,MULTI};
    static final String[] TIPS={"Язык","Конфиги","Клавиши","Профиль","Косметика","Выбрать сервер"};
    static final int[] SEASONS={SeasonMenu.PRISM,0,1,2,3,4};
    static final int[] SEG={0,95,174,257,334,419,535};
    static final int CHAT=11+SEASONS.length;
    static long chatUntil;
    static boolean takeChat(){
        boolean allowed=chatUntil!=0&&System.nanoTime()<=chatUntil;
        chatUntil=0;return allowed;
    }
    static BufferedImage badge;
    static final Layer[] ui=new Layer[15], highlight=new Layer[6],tip=new Layer[TIPS.length];
    static final float[] hover=new float[CHAT+1];
    static {for(int i=0;i<ui.length;i++)ui[i]=new Layer("scene_"+i);
        for(int i=0;i<6;i++){highlight[i]=new Layer("light_"+i);tip[i]=new Layer("tip_"+i);}}
    static boolean broken;
    static String name="",minecraft="";
    static int palette,theme=-1,headerW,redraw,selected=-1;
    static float size,screenW,screenH,menuX,menuY,headerEnd;
    static TitleGui owner;
    static long created,frame,nextCheck;
    static Server server;
    static final Server EMPTY=new Server("Сетевая игра","Выбрать сервер",0xbfc6db);
    record Server(String title,String status,int lamp){}
    static Server snapshot(){
        Path file=GlassPrefs.FILE.resolveSibling("server.txt");
        try{
            if(!Files.isRegularFile(file)||Files.size(file)>2048)return EMPTY;
            var data=Files.readAllLines(file);
            if(data.size()!=4||data.get(0).isBlank())return EMPTY;
            String title=data.get(0).replaceAll("[\\p{Cntrl}\\p{Cf}]","").strip();
            if(title.isEmpty())return EMPTY;
            long time=Long.parseLong(data.get(3)),age=System.currentTimeMillis()-time;
            if(age< -60_000 || age>300_000)return new Server(title,"Нет свежих данных",0xabb7d5);
            int ms=Integer.parseInt(data.get(2).trim());
            return switch(data.get(1)){
                case "online"->new Server(title,"В сети"+(ms>=0&&ms<=9999?"   ·   "+ms+" мс":""),0x6aebbb);
                case "offline"->new Server(title,"Нет ответа",0xf5ab89);
                default->new Server(title,"Статус неизвестен",0xbfc6db);
            };
        }catch(Exception e){return EMPTY;}
    }
    static boolean active(TitleGui gui){return gui==owner&&!broken;}
    static int at(double x,double y){
        if(y>=16&&y<80){
            if(abs(x-screenW/2)<142)return 10;
            if(x>=headerEnd-367&&x<headerEnd-164)return 8;
            for(int i=0;i<3;i++)if(abs(x-(headerEnd-135+44*i))<20)return 5+i;
        }
        if(x>=menuX&&x<menuX+231&&y>=menuY&&y<menuY+5*55&&(y-menuY)%55<46)
            return (int)((y-menuY)/55);
        if(on("menu")&&x>=menuX&&x<menuX+231&&y>=menuY+289&&y<menuY+335)return CHAT;
        if(y>=screenH-76&&y<screenH-25){
            if(x>=screenW-183&&x<screenW-27)return 9;
            double u=x-(screenW-742);
            for(int i=0;i<SEASONS.length;i++)if(u>=SEG[i]&&u<SEG[i+1])return i+11;
        }
        return -1;
    }
    static TitleGui.Act click(double x,double y){
        int i=at(x/size,y/size);
        chatUntil=0;
        if(i==CHAT){chatUntil=System.nanoTime()+1_500_000_000L;return VISUALS;}
        if(i>=11)SeasonMenu.pick(SEASONS[i-11]);
        return i<0||i>=11?null:ACTIONS[i];
    }
    static boolean render(TitleGui gui,String version,Gx g,int mx,int my){
        if(broken||g.w()<32||g.h()<32)return false;
        try{
            GlassTiles.warm();
            long now=System.nanoTime();
            boolean fresh=gui!=owner||now-frame>1_300_000_000L;
            if(fresh){created=frame=now;nextCheck=0;owner=gui;java.util.Arrays.fill(hover,0f);}
            boolean motion=on("motion");
            float rate=get("speed")/100f;
            float dt=Math.clamp((now-frame)*1e-9f,0f,.12f);
            float seconds=motion?(now-created)*1e-9f*rate:1;
            frame=now;
            size=min(g.w()/1090f,g.h()/818f);
            screenW=g.w()/size;screenH=g.h()/size;
            menuX=max(42f,max(screenW*.035f,(screenW-2016)/2+42));menuY=screenH*.50f-100;
            SeasonMenu.background(g,1f);
            GlassPortrait.draw(g,motion,motion?now*1e-9*rate:0);
            int newW=min(2016,Math.round(screenW));
            headerEnd=(screenW+newW)/2;
            var status=server;
            if(now>=nextCheck){nextCheck=now+15_000_000_000L;status=snapshot();}
            var user=Mc.userName();if(user==null||user.isBlank())user="Игрок";
            var icon=GlassPortrait.avatar;
            boolean all=ui[0].tex==null||palette!=color()||redraw!=revision;
            boolean dock=all||theme!=SeasonMenu.theme;
            boolean header=all||headerW!=newW||badge!=icon||!Objects.equals(user,name)
                ||!Objects.equals(version,minecraft)||!Objects.equals(server,status);
            name=user;minecraft=version;headerW=newW;palette=color();server=status;
            redraw=revision;theme=SeasonMenu.theme;badge=icon;
            if(all)controls(g);
            if(header)makeHeader(g);
            if(dock)makeDock(g);
            selected=at(mx/size,my/size);
            for(int i=0;i<hover.length;i++){
                float target=selected==i?1:0;
                hover[i]+=motion?(target-hover[i])*(1-(float)exp(-dt*rate*16)):target-hover[i];
            }
            // The broad left-hand shadow fades to transparent before the centre.
            draw(ui[9],g,0,0,screenH*.72f,1);
            float eased=ease(seconds/.32f);
            draw(ui[0],g,screenW/2-headerW/2f,-11*(1-eased),headerW,eased);
            draw(ui[1],g,menuX-10-25*(1-eased),menuY-87,255,eased);
            for(int i=0;i<5;i++){
                float step=ease((seconds-.044f*i)/.34f);
                float left=menuX-12-29*(1-step)+4*hover[i];
                draw(ui[2+i],g,left,menuY+55*i-11,255,step);
                draw(highlight[0],g,left,menuY+55*i-11,255,step*hover[i]);
            }
            if(on("menu")){
                float step=ease((seconds-.22f)/.34f);
                float left=menuX-12-29*(1-step)+4*hover[CHAT];
                draw(ui[10],g,left,menuY+278,255,step);
                draw(highlight[0],g,left,menuY+278,255,step*hover[CHAT]);
            }
            float bottom=screenH-88+17*(1-eased);
            draw(ui[7],g,screenW-758,bottom,745,eased);
            draw(ui[8],g,menuX-6,bottom+16,298,eased);
            for(int i=5;i<CHAT;i++){
                float opacity=hover[i]*eased;
                if(opacity<.003f)continue;
                if(i<11){
                    float cx=i<8?headerEnd-135+44*(i-5):i==8?headerEnd-265:i==9?screenW-105:screenW/2;
                    float cy=i==9?bottom+37:48-11*(1-eased);
                    float ww=i<8?42:i==8?202:i==9?157:293;
                    draw(highlight[i<8?1:i-6],g,cx-ww/2,cy-21,ww,opacity);
                    if(opacity>.34f){
                        float tw=tip[i-5].w*.5f;
                        draw(tip[i-5],g,min(cx-tw/2,screenW-tw-17),i==9?cy-70:cy+32,tw,ease((opacity-.34f)/.66f));
                    }
                }else if(SEASONS[i-11]!=theme){
                    int j=i-11;
                    int width=SEG[j+1]-SEG[j];
                    draw(highlight[5],g,screenW-742+SEG[j],bottom+37-width*.19f,width,opacity);
                }
            }
            return true;
        }catch(Throwable failure){
            broken=true;owner=null;System.err.println("[Hit] Стандартное меню: "+failure);return false;
        }
    }
    static float ease(float t){t=1-Math.clamp(t,0f,1f);return 1-t*t*t;}
    static void draw(Layer l,Gx g,float x,float y,float width,float alpha){
        if(alpha>.001f)l.show(g,x*size,y*size,width*size,(int)(255*alpha));
    }
    interface Paint {void draw(Graphics2D g);}
    static void set(Layer l,Gx gx,int w,int h,Paint action)throws Exception{
        BufferedImage b=img(w*2,h*2);var g=brush(b);g.scale(2,2);
        action.draw(g);g.dispose();l.load(gx,b);
    }
    static void plate(Graphics2D g,int x,int y,int w,int h,int radius){
        for(int i=10;i>=1;i--){
            g.setColor(c(0x02030a,5+(10-i)/2));
            g.fillRoundRect(x-i,y+4-i,w+2*i,h+2*i,2*radius+i,2*radius+i);
        }
        pane(g,x,y,w,h,radius,Math.clamp(126+get("opacity"),174,235),palette,get("shine"));
    }
    static int tw(Graphics2D g,String s,int size,boolean bold){
        g.setFont(font(size,bold));return g.getFontMetrics().stringWidth(s);
    }
    static String fit(Graphics2D g,String s,int size,int limit){
        if(tw(g,s,size,true)<=limit)return s;
        while(s.length()>1&&tw(g,s+"…",size,true)>limit)s=s.substring(0,s.offsetByCodePoints(s.length(),-1));
        return s+"…";
    }
    static void gradMark(Graphics2D g,int x,int y,float scale){
        glow(g,x+(int)(16*scale),y+(int)(16*scale),(int)(32*scale),palette,76);
        prism(g,x,y,scale,palette);
    }
    static void makeHeader(Gx gx)throws Exception{
        set(ui[0],gx,headerW,96,g->{
            int w=headerW,mid=w/2;
            plate(g,19,17,w-38,62,min(23,get("radius")));
            gradMark(g,43,35,.93f);text(g,"Hit",84,55,22,true,PAPER,255);
            divider(g,131);text(g,"Minecraft "+minecraft,150,54,15,false,SUB,255);
            String title=fit(g,server.title(),16,252);int width=tw(g,title,16,true);
            text(g,title,mid-width*.5f,45,16,true,PAPER,255);
            String state=server.status();int stat=tw(g,state,13,false);
            int x=mid-stat/2-8;
            glow(g,x,59,11,server.lamp(),74);g.setColor(c(server.lamp(),248));g.fillOval(x-3,56,6,6);
            text(g,state,x+11,64,13,false,SUB,255);
            int user=w-355;
            g.setPaint(new GradientPaint(user,30,c(palette,180),user+28,76,c(0x333756,200)));
            g.fillRoundRect(user,31,34,34,15,15);g.setColor(c(PAPER,60));g.setStroke(new BasicStroke(1));g.drawRoundRect(user,31,34,34,15,15);
            if(badge!=null){
                Shape clip=g.getClip();
                g.clip(new RoundRectangle2D.Float(user+1,32,32,32,13,13));
                g.drawImage(badge,user+1,32,32,32,null);g.setClip(clip);
            }else{
                String monogram=name.substring(0,name.offsetByCodePoints(0,1)).toUpperCase(java.util.Locale.ROOT);
                text(g,monogram,user+17-tw(g,monogram,16,true)*.5f,54,16,true,PAPER,255);
            }
            text(g,fit(g,name,15,130),user+45,54,15,true,PAPER,255);
            divider(g,w-162);
            for(int i=0;i<3;i++)icon(g,i+5,w-135+i*44,48,18,SUB);
        });
    }
    static void divider(Graphics2D g,int x){
        g.setPaint(new GradientPaint(x,31,c(PAPER,0),x,49,c(PAPER,80),true));line(g,x,30,x,66,.85f);
    }
    static void makeDock(Gx gx)throws Exception{
        set(ui[7],gx,745,78,g->{
            plate(g,10,12,547,50,21);
            for(int i=0;i<SEASONS.length;i++){
                int id=SEASONS[i],x=16+SEG[i],w=SEG[i+1]-SEG[i];
                if(id==theme){g.setColor(c(palette,68));g.fillRoundRect(x,18,w,38,28,28);g.setColor(c(palette,104));g.setStroke(new BasicStroke(.9f));g.drawRoundRect(x,18,w,38,28,28);}
                String title=SeasonMenu.names[id];
                int x1=x+(w-tw(g,title,14,id==theme)-21)/2;
                icon(g,id+10,x1+7,37,15,id==theme?PAPER:SUB);
                text(g,title,x1+21,42,14,id==theme,id==theme?PAPER:SUB,255);
            }
            plate(g,575,12,156,50,21);
            g.setPaint(new GradientPaint(575,14,c(0x6046bc,238),698,72,c(palette,191)));g.fillRoundRect(576,13,154,48,40,40);
            icon(g,9,599,37,18,PAPER);text(g,"Косметика",617,42,15,true,PAPER,255);
        });
    }
    static void controls(Gx gx)throws Exception{
        set(ui[1],gx,255,83,g->{
            gradMark(g,11,23,1.32f);
            text(g,"Hit Studio",67,54,31,true,PAPER,255);
        });
        for(int i=0;i<MENU.length;i++){
            int n=i;
            set(ui[2+i],gx,255,68,g->{
                int r=min(23,get("radius"));
                plate(g,12,11,231,46,r);
                icon(g,n,40,34,18,n==2?palette:PAPER);
                text(g,MENU[n],63,40,16,true,PAPER,255);
            });
        }
        set(ui[10],gx,255,68,g->{
            int r=min(23,get("radius"));
            plate(g,12,11,231,46,r);
            g.setPaint(new GradientPaint(14,32,c(palette,54),239,32,c(0x72e4ce,19)));
            g.fillRoundRect(13,12,229,44,2*r,2*r);
            glow(g,40,34,25,palette,91);
            icon(g,16,40,34,23,0xd5ccff);
            text(g,"Помощник",63,40,16,true,PAPER,255);
        });
        set(highlight[0],gx,255,68,g->{
            int r=min(23,get("radius"))*2;
            g.setPaint(new GradientPaint(10,32,c(palette,76),235,30,c(palette,19)));g.fillRoundRect(12,11,231,46,r,r);
            g.setColor(c(palette,172));g.setStroke(new BasicStroke(1f));g.drawRoundRect(12,11,231,46,r,r);
            icon(g,8,219,34,15,PAPER);
        });
        for(int i=0;i<6;i++){
            String label=TIPS[i];int width=label.length()*9+24;
            set(tip[i],gx,width,42,g->{
                pane(g,1,1,width-2,39,13,229,palette,42);
                text(g,label,(width-tw(g,label,14,false))*.5f,25,14,false,PAPER,255);
            });
        }
        for(int i=1;i<=5;i++){
            int w=new int[]{0,42,202,157,293,100}[i],h=i!=5?42:38;
            set(highlight[i],gx,w,h,g->{g.setColor(c(palette,44));g.fillRoundRect(1,1,w-2,h-2,28,28);});
        }
        set(ui[8],gx,298,44,g->{text(g,"Hit Launcher   /   2.88.0",7,26,14,false,PAPER,204);});
        set(ui[9],gx,144,200,g->{
            g.setPaint(new LinearGradientPaint(0,0,144,0,new float[]{0,.42f,1},new Color[]{c(0x020411,167),c(0x050815,100),c(0x0b1020,0)}));
            g.fillRect(0,0,144,200);
        });
    }
    static void path(Graphics2D g,int... points){
        Path2D p=new Path2D.Float();p.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2)p.lineTo(points[i],points[i+1]);g.draw(p);
    }
    static void spark(Graphics2D g,double x,double y,double r){
        var t=g.getTransform();g.translate(x,y);g.scale(r,r);
        var p=new Path2D.Float();p.moveTo(0,-1);
        p.curveTo(.17,-.28,.28,-.17,1,0);p.curveTo(.28,.17,.17,.28,0,1);
        p.curveTo(-.17,.28,-.28,.17,-1,0);p.curveTo(-.28,-.17,-.17,-.28,0,-1);
        g.fill(p);g.setTransform(t);
    }
    /** Each icon is a vector path in the same 24-unit view box. */
    static void icon(Graphics2D g,int id,int cx,int cy,int d,int rgb){
        var old=g.getTransform();g.translate(cx,cy);g.scale(d/24.,d/24.);g.translate(-12,-12);
        g.setStroke(new BasicStroke(1.95f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.setColor(c(rgb,248));
        switch(id){
            case 0->{path(g,12,2,22,7,22,17,12,22,2,17,2,7,12,2);path(g,2,7,12,12,22,7);path(g,12,12,12,22);}
            case 1->{for(int y=3;y<=14;y+=11){g.drawRoundRect(2,y,20,7,4,4);g.fillOval(5,y+2,3,3);path(g,12,y+3,17,y+3);}}
            case 2->{path(g,12,2,22,7,12,12,2,7,12,2);path(g,2,12,12,17,22,12);path(g,2,17,12,22,22,17);}
            case 3->{g.drawOval(8,8,8,8);for(int i=0;i<8;i++){path(g,12,1,12,4);g.rotate(PI/4,12,12);}g.drawOval(4,4,16,16);}
            case 4->{path(g,12,2,12,11);g.drawArc(3,3,18,18,126,288);}
            case 5->{g.drawOval(2,2,20,20);g.drawOval(8,2,8,20);path(g,2,12,22,12);}
            case 6->{for(int i=0;i<3;i++){int y=5+7*i,x=i==1?16:7;path(g,2,y,x-3,y);path(g,x+3,y,22,y);g.drawOval(x-2,y-2,4,4);}}
            case 7->{g.drawRoundRect(1,5,22,14,5,5);for(int j=0;j<2;j++)for(int i=0;i<5;i++)g.fillRect(5+i*3,8+j*3,2,2);path(g,7,16,17,16);}
            case 8->path(g,9,5,16,12,9,19);
            case 9->path(g,8,3,10,6,14,6,16,3,22,6,20,12,17,11,17,21,7,21,7,11,4,12,2,6,8,3);
            case 10->{for(int i=0;i<6;i++){path(g,12,1,12,12);path(g,9,4,12,7,15,4);g.rotate(PI/3,12,12);}}
            case 11->{for(int i=0;i<5;i++){g.drawOval(9,1,6,7);g.rotate(PI*2/5,12,12);}g.drawOval(9,9,6,6);}
            case 12->{g.drawOval(7,7,10,10);for(int i=0;i<8;i++){path(g,12,1,12,4);g.rotate(PI/4,12,12);}}
            case 13->{g.draw(new CubicCurve2D.Float(4,18,2,6,12,7,21,2));g.draw(new CubicCurve2D.Float(4,18,15,24,21,12,21,2));path(g,2,22,15,10);}
            case 14->{path(g,2,19,8,6,14,19,2,19);path(g,11,11,16,4,23,19,14,19);}
            case 15->{path(g,12,2,22,20,2,20,12,2);path(g,12,2,14,20);}
            case 16->{spark(g,10.5,13.3,9.7);g.setColor(c(0x72e4ce,255));spark(g,19.5,4.7,4.3);}
        }
        g.setTransform(old);
    }
}
