package dev.mog.client.core;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static dev.mog.client.core.GlassPrefs.*;

/**
 * Launcher ↔ game. The worker receives immutable messages and performs only I/O.
 * State validation, UI events and the commit all run on the client thread.
 */
public final class GlassLive {
    static final Path DIR=GlassPrefs.FILE.getParent().resolve("live");
    static final long REQUEST_TTL=90_000, APPLY_TTL=4_000;
    static final int LIMIT=96*1024;
    static final ExecutorService worker=Executors.newSingleThreadExecutor(task->{
        var thread=new Thread(task,"Hit · live");thread.setDaemon(true);return thread;
    });
    record Ask(String id,long time,String question,Map<String,Integer> initial){}
    record Result(boolean ok,String message){}
    record Plan(Map<String,Integer> old,Map<String,Integer> next){}
    record Packet(String id,long time,String[] fields){}
    record Inbox(String session,Packet apply,Packet reply,boolean asked,boolean failed){}
    static final Set<String> used=new LinkedHashSet<>();
    static String pinned="";
    static boolean connected,asked;
    static long pollAt,publishedAt;
    static int published=-1;
    static Ask pending;
    static CompletableFuture<Inbox> read;
    static String encode(String s){return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(UTF_8));}
    static String decode(String s,int max)throws Exception{
        String value=UTF_8.newDecoder().decode(ByteBuffer.wrap(Base64.getUrlDecoder().decode(s))).toString();
        if(value.length()>max)throw new IOException();
        return value.replace("\r","").replace('\t',' ').replaceAll("[\\p{Cc}&&[^\\n]]|\\p{Cf}","").strip();
    }
    static String id(){return UUID.randomUUID().toString();}
    static boolean valid(String s){
        try{return s.length()==36&&s.equalsIgnoreCase(UUID.fromString(s).toString());}
        catch(IllegalArgumentException e){return false;}
    }
    static String values(Map<String,Integer> m){
        var s=new StringJoiner(",");m.forEach((k,v)->s.add(k+"="+v));return s.toString();
    }
    static Map<String,Integer> parse(String row){
        var m=new LinkedHashMap<String,Integer>();
        if(row.length()>768||row.isEmpty())throw new IllegalArgumentException();
        for(String pair:row.split(",",-1)){
            int p=pair.indexOf('=');
            if(p<1)throw new IllegalArgumentException();
            String key=pair.substring(0,p),v=pair.substring(p+1);
            int[] range=limits.get(key);
            if(range==null||!v.matches("[0-9]{1,3}"))throw new IllegalArgumentException();
            int n=Integer.parseInt(v);
            if(n<range[1]||n>range[2]||m.put(key,n)!=null)throw new IllegalArgumentException();
        }
        return Collections.unmodifiableMap(m);
    }
    static Plan plan(Map<String,Integer> initial,Map<String,Integer> next){
        if(!initial.keySet().containsAll(next.keySet()))throw new IllegalArgumentException();
        var old=new LinkedHashMap<String,Integer>();
        next.keySet().forEach(k->old.put(k,initial.get(k)));
        return new Plan(Collections.unmodifiableMap(old),next);
    }
    static Result apply(Plan plan){
        if(plan==null||plan.next.isEmpty()||!plan.old.keySet().equals(plan.next.keySet()))
            return new Result(false,"Некорректный набор настроек.");
        if(GlassMenu.dragging!=null)return new Result(false,"Заверши настройку ползунка и повтори запрос.");
        if(broken)return new Result(false,"Проверь файл профиля. Изменения не внесены.");
        for(var e:plan.next.entrySet()){
            int[] range=limits.get(e.getKey());
            if(range==null||e.getValue()<range[1]||e.getValue()>range[2])return new Result(false,"Значение вне допустимого диапазона.");
            if(!Objects.equals(data.get(e.getKey()),plan.old.get(e.getKey())))
                return new Result(false,"Настройки уже изменились. Повтори запрос.");
        }
        boolean wasDirty=dirty;
        plan.next.forEach(GlassPrefs::set);
        if(!GlassPrefs.save()){
            plan.old.forEach(GlassPrefs::set);dirty=wasDirty;
            return new Result(false,"Ошибка записи. Прежние значения восстановлены.");
        }
        GlassMenu.repaint=true;
        pollAt=publishedAt=0;
        return new Result(true,"Настройки применены и сохранены в игре.");
    }
    static String getFile(String name,int max)throws IOException{
        Path file=DIR.resolve(name+".txt");
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>max)return "";
        try(var in=Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS)){
            byte[] buf=in.readNBytes(max+1);
            return buf.length>max?"":UTF_8.newDecoder().decode(ByteBuffer.wrap(buf)).toString();
        }
    }
    static String session()throws IOException{
        if(!Files.isDirectory(DIR,LinkOption.NOFOLLOW_LINKS)||Files.isSymbolicLink(DIR.getParent()))return "";
        String sid=getFile("session",128).strip();
        return valid(sid)?sid:"";
    }
    static Packet packet(String name,String sid,int count)throws IOException{
        String s=getFile(name,name.equals("apply")?2048:LIMIT).replace("\r\n","\n");
        if(s.isEmpty())return null;
        String[] parts=s.split("\n",-1);
        if(parts.length!=count&&!(parts.length==count+1&&parts[count].isEmpty())||!sid.equals(parts[0])||!valid(parts[1]))return null;
        try{return new Packet(parts[1],Long.parseLong(parts[2]),parts);}
        catch(NumberFormatException e){return null;}
    }
    static void put(String name,String sid,String request,long now,String body)throws IOException{
        Path target=DIR.resolve(name+".txt"),tmp=Files.createTempFile(DIR,".hit-",".tmp");
        try{
            Files.writeString(tmp,sid+"\n"+request+"\n"+now+"\n"+body,UTF_8);
            Files.move(tmp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(tmp);}
    }
    static Inbox poll(String pinned,Ask ask,boolean sent,String snapshot){
        try{
            String sid=session();
            if(sid.isEmpty()||!pinned.isEmpty()&&!pinned.equals(sid))return new Inbox("",null,null,false,false);
            if(ask!=null&&!sent)put("ask",sid,ask.id,ask.time,encode(ask.question)+"\n"+values(ask.initial));
            Packet change=packet("apply",sid,5);
            Packet reply=ask==null?null:packet("reply",sid,6);
            if(snapshot!=null)put("snapshot",sid,id(),System.currentTimeMillis(),snapshot);
            return new Inbox(sid,change,reply,ask!=null,false);
        }catch(Exception e){return new Inbox("",null,null,false,true);}
    }
    static void ack(String sid,String request,Result result){
        worker.execute(()->{
            try{if(sid.equals(session()))put("ack",sid,request,System.currentTimeMillis(),(result.ok?"ok":"error")+"\n"+encode(result.message));}
            catch(IOException ignored){}
        });
    }
    static void receive(String session,Packet p,long now){
        if(p==null||!used.add(p.id))return;
        if(used.size()>256)used.remove(used.iterator().next());
        Result result;
        if(p.time<now-APPLY_TTL||p.time>now+500)result=new Result(false,"Время подтверждения истекло.");
        else try{
            var old=parse(p.fields[3]);var next=parse(p.fields[4]);
            if(!old.keySet().equals(next.keySet()))throw new IllegalArgumentException();
            result=apply(plan(old,next));
        }catch(IllegalArgumentException e){result=new Result(false,"Параметры запроса недопустимы.");}
        ack(session,p.id,result);
    }
    static void ask(String question){
        if(pending!=null)return;
        pending=new Ask(id(),System.currentTimeMillis(),question,Collections.unmodifiableMap(new LinkedHashMap<>(data)));
        asked=false;pollAt=0;
    }
    static void cancel(){pending=null;asked=false;}
    static Ask reading;
    static void dispatch(Inbox box,long now){
        boolean online=!box.session.isEmpty();
        if(online)pinned=box.session;
        if(online!=connected){connected=online;if(GlassChat.open)GlassMenu.repaint=true;}
        if(!online)published=-1;
        receive(box.session,box.apply,now);
        Ask a=pending;
        if(a==null||a!=reading)return;
        if(!online){
            cancel();GlassChat.offline(a.question,box.failed);return;
        }
        asked=box.asked;
        Packet p=box.reply;
        if(p==null||!a.id.equals(p.id)||p.time<a.time-500||p.time>now+1000||now-a.time>REQUEST_TTL)return;
        cancel();
        try{
            String answer=decode(p.fields[3],12_000),description=decode(p.fields[5],4096);
            if(answer.isBlank())throw new IllegalArgumentException();
            Plan plan=p.fields[4].isEmpty()?null:plan(a.initial,parse(p.fields[4]));
            GlassChat.reply(answer,description,plan);
        }catch(Exception e){GlassChat.reply("Не удалось проверить ответ. Повтори запрос.","",null);}
    }
    // Called at the start of StudioTick and while the menu is rendering, including paused games.
    public static void tick(){
        long now=System.currentTimeMillis();
        GlassFriends.tick(now);
        if(pending!=null&&now-pending.time>REQUEST_TTL){
            cancel();GlassChat.reply("Лаунчер не ответил вовремя. Повтори запрос.","",null);
        }
        if(read!=null){
            if(!read.isDone())return;
            var inbox=read.getNow(null);read=null;
            dispatch(inbox,now);
        }
        if(now<pollAt&&now>=pollAt-300)return;
        pollAt=now+275;
        boolean publish=published!=revision||now-publishedAt>=1950;
        String snapshot=publish?values(data):null;
        if(publish){published=revision;publishedAt=now;}
        final String sid=pinned;final Ask ask=reading=pending;final boolean sent=asked;
        read=CompletableFuture.supplyAsync(()->poll(sid,ask,sent,snapshot),worker);
    }
}
