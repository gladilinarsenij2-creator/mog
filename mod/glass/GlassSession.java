package dev.mog.client.core;

import java.awt.BasicStroke;
import static dev.mog.client.core.GlassMenu.*;
import static dev.mog.client.core.GlassArt.*;
import static dev.mog.client.core.GlassPrefs.*;
import static dev.mog.client.core.GlassTiles.part;

/** Right Shift shortcuts. Parts are cached with the rest of the menu. */
final class GlassSession {
    private static void voice(){
        jump(4);
        chosen=Modules.get("voice");
        from=Math.max(0,visible().indexOf(chosen)-3);
    }
    private static void music(){
        PulseGui owner=(PulseGui)current;
        Runnable done=close;
        closed(owner);
        // All three supported PulseGui versions share the static page and scroll state.
        // Its public constructor selects MUSIC without replacing the Minecraft screen.
        new PulseGui(done,PulseGui.Page.MUSIC);
    }
    static void paint(){
        part("music",242,90,436,274,get("radius"),()->card(0,241,89,"Музыка",
            "Ищите треки и управляйте воспроизведением","прямо в игровом меню.",
            "Плеер",GlassSession::music,"Медиатека на ПК",()->Bridge.command("show")));
        part("voice",697,90,436,274,get("radius"),()->card(1,696,89,"Голос",
            "Выберите клавишу для разговора и настройте","слышимость других игроков.",
            "Голосовой чат",GlassSession::voice,"Микрофон на ПК",()->Bridge.command("hit:voice")));
        part("settings",242,382,436,274,get("radius"),()->card(2,241,381,"Настройки",
            "Настройте цвет, прозрачность, анимации","и игровые модули.",
            "Оформление",()->jump(0),"Все модули",()->jump(5)));
        part("assistant",697,382,436,274,get("radius"),()->card(3,696,381,"Помощник",
            "Опишите, что хотите изменить. Проверьте","предложение перед применением.",
            "Открыть чат",GlassChat::enter,"Чат на ПК",()->Bridge.command("hit:assistant")));
    }
    private static void card(int id,int x,int y,String title,String first,String second,
                              String action,Runnable primary,String alt,Runnable secondary){
        int rgb=(id==0||id==3)?color():MINT;
        glow(g,x+54,y+57,65,rgb,37);
        fill(x+26,y+30,54,54,16,rgb,27);
        var tr=g.getTransform();g.translate(x+53,y+57);
        g.setColor(c(rgb,255));g.setStroke(new BasicStroke(2.2f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        switch(id){
            case 0 -> {g.drawLine(-6,8,-6,-8);g.drawLine(-6,-8,10,-11);g.drawLine(10,-11,10,5);g.fillOval(-13,4,9,8);g.fillOval(3,1,9,8);}
            case 1 -> {g.drawRoundRect(-5,-13,10,17,10,10);g.drawArc(-10,-10,20,19,180,180);g.drawLine(0,9,0,13);g.drawLine(-5,13,5,13);}
            case 2 -> {for(int i=-1;i<=1;i++){int a=i==0?-5:5;g.drawLine(-12,i*9,a-3,i*9);g.drawLine(a+3,i*9,12,i*9);g.drawOval(a-3,i*9-3,6,6);}}
            case 3 -> {GlassChat.star(-2,1,13,rgb);GlassChat.star(9,-9,5,rgb);}
        }
        g.setTransform(tr);
        label(title,x+98,y+65,23,true,WHITE);
        label(first,x+27,y+126,15,false,DIM);
        label(second,x+27,y+150,15,false,DIM);
        btn(action,x+26,y+199,183,48,true,primary);
        btn(alt,x+220,y+199,191,48,false,secondary);
    }
}
