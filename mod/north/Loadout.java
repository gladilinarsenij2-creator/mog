package dev.mog.client.core;

import java.util.*;
import java.nio.file.*;
import java.io.*;

/** Three named-by-number local templates. Shows deficits only; never moves stacks. */
final class Loadout {
    private static Module check;
    private static int prev=-1;
    private static Properties stored;
    private static long next;
    private static String[] rows={};
    static void register(){
        check=new Module("north_kit","Проверка набора",Module.Cat.UTILITIES,false,"Сравнить предметы в 36 слотах с шаблоном, без перекладывания.")
            .add(Setting.mode("page","Шаблон",0,"Первый","Второй","Третий"))
            .add(Setting.bool("match","Учитывать название",true));
        Modules.ALL.add(check);
        var save=new Module("north_capture","Запомнить набор",Module.Cat.UTILITIES,false,"Записать инвентарь в выбранный шаблон. Нажми ещё раз для замены.");
        save.action=Loadout::capture; Modules.ALL.add(save);
    }
    static Path file(int i){return Expedition.folder.resolve("kit-"+i+".txt");}
    static String key(Object item){return Mc.itemKey(item)+(check.s("match").bool?("|"+Mc.itemName(item)):"");}
    private static int confirming=-1;
    private static long until;
    static void capture(){
        if(!Mc.inGame())return;
        int page=check.s("page").mode;
        if(Files.exists(file(page)) && (confirming!=page||System.nanoTime()>until)){
            confirming=page;until=System.nanoTime()+4000000000L;Mc.notify("Замена набора • нажми ещё раз");return;
        }
        Properties data=new Properties();int i=0;
        for(Object item:Mc.inventory()){
            if(!Mc.empty(item)){
                data.setProperty("k"+i,Mc.itemKey(item));
                data.setProperty("n"+i,Mc.itemName(item));
                data.setProperty("c"+i,""+Mc.count(item));
            }i++;
        }
        if(data.isEmpty()){Mc.notify("Инвентарь пуст");return;}
        try{
            Files.createDirectories(Expedition.folder);
            Path tmp=Files.createTempFile(Expedition.folder,"kit",".tmp");
            try(Writer w=Files.newBufferedWriter(tmp)){data.store(w,null);}
            Files.move(tmp,file(page),StandardCopyOption.REPLACE_EXISTING);
            prev=-1;next=0;confirming=-1;Mc.notify("Набор "+(page+1)+" сохранён");
        }catch(IOException e){Mc.notify("Не удалось сохранить набор");}
    }
    static void refresh(){
        var stock=new HashMap<String,Integer>();
        for(Object item:Mc.inventory())if(!Mc.empty(item))stock.merge(key(item),Mc.count(item),Integer::sum);
        int page=check.s("page").mode;
        if(prev!=page){
            stored=new Properties();prev=page;
            try{if(Files.isRegularFile(file(page))&&Files.size(file(page))<65536)
                try(Reader r=Files.newBufferedReader(file(page))){stored.load(r);}
            }catch(Exception e){stored.clear();}
        }
        var missing=new LinkedHashMap<String,Integer>();
        for(int i=0;i<36;i++){
            String id=stored.getProperty("k"+i); if(id==null)continue;
            String name=stored.getProperty("n"+i,id),k=id+(check.s("match").bool?"|"+name:"");
            int need;
            try{need=Integer.parseInt(stored.getProperty("c"+i));}catch(Exception e){continue;}
            int have=stock.getOrDefault(k,0);stock.put(k,Math.max(0,have-need));
            if(need>have)missing.merge(name,need-have,Integer::sum);
        }
        if(stored.isEmpty()){rows=new String[]{"Сначала запомни набор"};return;}
        rows=missing.entrySet().stream().map(e->e.getValue()+" × "+e.getKey()).toArray(String[]::new);
    }
    static void hud(Gx g){
        if(check==null||!check.on()||!Mc.screenFree())return;
        if(System.nanoTime()>=next){next=System.nanoTime()+500000000L;refresh();}
        if(rows.length==0)return;
        int n=Math.min(5,rows.length),x=g.w()-137,y=42;
        g.round(x,y,130,22+11*n,0xcf101527);
        g.text("Набор "+(prev+1)+"  •  "+(stored.isEmpty()?"Пусто":"Не хватает"),x+6,y+5,0xffffbd89);
        for(int i=0;i<n;i++){
            String s=i==4&&rows.length>5?"Ещё "+(rows.length-4)+" поз.":rows[i];
            if(s.length()>48)s=s.substring(0,48);
            while(s.length()>0&&g.width(s)>117)s=s.substring(0,s.length()-1);
            g.text(s,x+6,y+18+i*11,0xfff0f9ff);
        }
    }
}
