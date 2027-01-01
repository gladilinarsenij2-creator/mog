package dev.mog.client.core;

import java.io.IOException;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.jar.JarFile;
import java.util.jar.Attributes;

/** SPI для доверенных локальных расширений. Доступ к JVM полный. */
public final class StudioPlugins {
    private static final Map<Path,Loaded> active=new HashMap<>();
    private static String lastFailure="";
    private static long next;
    private static final int LIMIT=8*1024*1024;
    private record Loaded(String stamp,Path snapshot,URLClassLoader loader,List<StudioExtension> services) {
        void unload(){
            for(var plugin:services)try{plugin.close();}catch(Exception|LinkageError e){fail(e);}
            try{loader.close();Files.deleteIfExists(snapshot);}catch(IOException e){fail(e);}
        }
    }
    private static void fail(Throwable e){
        if(!e.toString().equals(lastFailure)){
            lastFailure=e.toString();
            System.err.println("[Hit Studio] SPI: "+lastFailure);
        }
    }
    static void changed(String name){
        for(var entry:active.values())for(var plugin:entry.services())
            try{plugin.onProfile(name);}catch(RuntimeException|LinkageError e){fail(e);}
    }
    static void poll(Path config){
        long now=System.nanoTime();
        if(now<next)return;
        next=now+3_000_000_000L;
        sync(config.resolve("hit-extensions"));
    }
    static void sync(Path dir){
        Map<Path,String> wanted=new HashMap<>();
        Path file=dir.resolve("allowed.sha256");
        try{
            if(!Files.isSymbolicLink(dir)&&Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)&&Files.size(file)<=16384){
                for(String line:Files.readAllLines(file)){
                    String[] parts=line.trim().split("\\s+",2);
                    if(parts.length!=2||!parts[0].matches("(?i)[a-f0-9]{64}")||!parts[1].matches("[\\w.-]+\\.jar"))continue;
                    Path jar=dir.resolve(parts[1]);
                    if(wanted.size()<16&&Files.isRegularFile(jar,LinkOption.NOFOLLOW_LINKS)&&Files.size(jar)<=LIMIT)
                        wanted.put(jar,parts[0].toLowerCase(Locale.ROOT)+"/"+Files.getLastModifiedTime(jar)+"/"+Files.size(jar));
                }
            }
        }catch(IOException e){wanted.clear();fail(e);}
        active.entrySet().removeIf(entry->{
            if(entry.getValue().stamp().equals(wanted.get(entry.getKey())))return false;
            entry.getValue().unload();return true;
        });
        wanted.forEach((jar,stamp)->{
            if(active.containsKey(jar))return;
            try{active.put(jar,load(jar,stamp));}catch(Exception|LinkageError|ServiceConfigurationError e){fail(e);}
        });
    }
    private static Loaded load(Path file,String stamp)throws Exception{
        byte[] bytes;
        try(var in=Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS)){bytes=in.readNBytes(LIMIT+1);}
        String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        if(bytes.length>LIMIT||!stamp.startsWith(hash+"/"))throw new SecurityException("SHA-256: "+file.getFileName());
        Path snapshot=Files.createTempFile("hit-extension-",".jar");
        snapshot.toFile().deleteOnExit();
        Loaded result=null;
        boolean ok=false;
        try{
            Files.write(snapshot,bytes);
            try(var jar=new JarFile(snapshot.toFile())){
                var manifest=jar.getManifest();
                if(manifest!=null&&manifest.getMainAttributes().containsKey(Attributes.Name.CLASS_PATH))
                    throw new SecurityException("Class-Path: "+file.getFileName());
            }
            var loader=new URLClassLoader(new URL[]{snapshot.toUri().toURL()},StudioExtension.class.getClassLoader());
            result=new Loaded(stamp,snapshot,loader,new ArrayList<>());
            for(var provider:ServiceLoader.load(StudioExtension.class,loader).stream().toList()){
                if(provider.type().getClassLoader()!=loader)continue;
                var plugin=provider.get();result.services.add(plugin);plugin.start();
            }
            if(result.services.isEmpty())throw new IOException("Нет поставщика StudioExtension: "+file.getFileName());
            ok=true;
            return result;
        }finally{
            if(!ok){if(result!=null)result.unload();else Files.deleteIfExists(snapshot);}
        }
    }
}
