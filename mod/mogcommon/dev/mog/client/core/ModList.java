package dev.mog.client.core;

import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.util.*;

/** «Моды»: список установленных модов, открыть их настройки и дать клавишу на открытие. */
public final class ModList {
    private ModList() {}
    public record Info(String id, String name, String version, String desc, boolean config) {}
    private static List<Info> cache; private static Map<String, Object> entry;
    public static final Map<String, Integer> BINDS = new LinkedHashMap<>();
    private static final Set<String> HIDE = Set.of("java", "minecraft", "fabricloader", "mixinextras");
    private static boolean loaded; private static final Map<String, Boolean> was = new HashMap<>();

    public static List<Info> list() {
        if (cache != null) return cache;
        entry = new HashMap<>();
        try { for (var c : FabricLoader.getInstance().getEntrypointContainers("modmenu", Object.class)) entry.put(c.getProvider().getMetadata().getId(), c); } catch (Throwable ignored) {}
        List<Info> out = new ArrayList<>();
        for (var mc : FabricLoader.getInstance().getAllMods()) {
            var md = mc.getMetadata(); String id = md.getId();
            if (HIDE.contains(id) || id.startsWith("fabric-") && !id.equals("fabric-api") || md.getType().equals("builtin")) continue;
            if (mc.getContainingMod().isPresent()) continue; // вложенные библиотеки не показываем
            out.add(new Info(id, md.getName(), md.getVersion().getFriendlyString(), md.getDescription(), entry.containsKey(id)));
        }
        out.sort(Comparator.comparing((Info i) -> !i.config()).thenComparing(i -> i.name().toLowerCase()));
        return cache = out;
    }

    /** Открыть настройки мода (через его экран настроек, как в Mod Menu). */
    public static boolean open(String id) {
        try {
            list();
            Object c = entry.get(id); if (c == null) { Mc.notify("У мода нет экрана настроек"); return false; }
            Object api = c.getClass().getMethod("getEntrypoint").invoke(c);
            var gm = api.getClass().getMethod("getModConfigScreenFactory"); gm.setAccessible(true);
            Object f = gm.invoke(api);
            Object parent = Mc.currentScreen();
            java.lang.reflect.Method cr = null;
            for (var m : f.getClass().getMethods()) if (m.getName().equals("create") && m.getParameterCount() == 1) { cr = m; break; }
            if (cr == null) return false;
            cr.setAccessible(true);
            Object scr = cr.invoke(f, parent);
            if (scr == null) { Mc.notify("У мода нет экрана настроек"); return false; }
            Mc.showScreen(scr); return true;
        } catch (Throwable e) { Mc.notify("Не открылись настройки мода"); return false; }
    }

    private static java.nio.file.Path file() { return FabricLoader.getInstance().getConfigDir().resolve("moglauncher-modbinds.txt"); }
    public static void load() {
        if (loaded) return; loaded = true;
        try { for (String l : Files.readAllLines(file())) { int i = l.lastIndexOf('='); if (i > 0) BINDS.put(l.substring(0, i), Integer.parseInt(l.substring(i + 1).trim())); } } catch (Exception ignored) {}
    }
    public static void save() {
        StringBuilder b = new StringBuilder(); BINDS.forEach((k, v) -> b.append(k).append('=').append(v).append('\n'));
        try { Files.writeString(file(), b.toString()); } catch (Exception ignored) {}
    }
    public static void bind(String id, int key) { load(); if (key < 0) BINDS.remove(id); else BINDS.put(id, key); save(); }
    /** Клавиша на открытие настроек мода (в игре, без открытого меню). */
    public static void tick() {
        load(); if (BINDS.isEmpty()) return;
        for (var e : BINDS.entrySet()) {
            boolean d = Mc.inGame() && Mc.screenFree() && Mc.keyDown(e.getValue());
            if (d && !was.getOrDefault(e.getKey(), false)) open(e.getKey());
            was.put(e.getKey(), d);
        }
    }
}
