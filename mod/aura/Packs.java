package dev.mog.client.core;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.net.*;
import java.security.*;
final class Packs {
 static final int[] MASK={0,1,2,4,3,7};
 static int requested,started;
 static long since;
 static CompletableFuture<List<String>> transfer;
 static CompletableFuture<?> reload;
 static final List<String> owned=new ArrayList<>();
 static List<String> prepare(int mask,Path dir){
  try(var stream=Packs.class.getResourceAsStream("/hit-packs.txt")){
   String[] files=new String(stream.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).split("\n");
   List<String> selected=new ArrayList<>();
   owned.clear();
   for(int i=0;i<files.length;i++){
    String[] row=files[i].split(" ");
    String id="file/"+row[3]; owned.add(id);
    if((mask&(1<<i))==0)continue;
    Files.createDirectories(dir);
    Path file=dir.resolve(row[3]);
    int size=Integer.parseInt(row[2]);
    byte[] data;
    if(Files.exists(file)){
     if(Files.size(file)!=size)throw new SecurityException(row[3]);
     data=Files.readAllBytes(file);
    }else{
     var con=(HttpURLConnection)URI.create(row[0]).toURL().openConnection();
     con.setInstanceFollowRedirects(false);con.setConnectTimeout(12000);con.setReadTimeout(30000);
     con.setRequestProperty("User-Agent","HitLauncher/2.80 resource-packs");
     try(var in=con.getInputStream()){data=in.readNBytes(size+1);}finally{con.disconnect();}
    }
    if(data.length!=size||!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest(data)).equals(row[1]))throw new SecurityException(row[3]);
    if(!Files.exists(file)){
     Path tmp=Files.createTempFile(dir,"hit-", ".part");
     try{Files.write(tmp,data);Files.move(tmp,file);}finally{Files.deleteIfExists(tmp);}
    }
    selected.add(id);
   }
   return selected;
  }catch(Exception e){throw new CompletionException(e);}
 }
 static void tick(){
  if(!Mc.inGame())return;
  int mode=Modules.on("hit_packs")?Modules.get("hit_packs").s("preset").mode:0;
  long now=System.nanoTime();
  if(mode!=requested){requested=mode;since=now;}
  try{
   if(reload!=null){
    if(!reload.isDone())return;
    var ready=reload;reload=null;ready.join();Mc.notify("Ресурс-паки обновлены");
   }
   if(transfer!=null){
    if(!transfer.isDone())return;
    var ready=transfer;transfer=null;
    if(requested==started)reload=GameApi.apply(ready.join(),owned);
    return;
   }
   if(requested!=started&&now-since>900000000L){
    started=requested;int mask=MASK[started];var dir=GameApi.dir();
    if(mask>0)Mc.notify("Проверка ресурс-паков…");
    transfer=CompletableFuture.supplyAsync(()->prepare(mask,dir));
   }
  }catch(Exception e){e.printStackTrace();Mc.notify("Ошибка ресурс-пака. Проверьте сеть и переключите набор");}
 }
}
