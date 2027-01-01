package dev.mog.client.core;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

/** Аккаунты (оффлайн-ники) — как в Pulse: можно сменить прямо в игре. Список общий с лаунчером. */
public final class Accounts {
    private Accounts() {}
    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("moglauncher-accounts.txt"); }

    public static List<String> list() {
        List<String> out = new ArrayList<>();
        try { for (String l : Files.readAllLines(file())) { l = l.trim(); if (valid(l) && !out.contains(l)) out.add(l); } } catch (Exception ignored) {}
        String cur = Mc.userName();
        if (!out.contains(cur)) out.add(0, cur);
        return out;
    }
    private static void write(List<String> l) { try { Files.writeString(file(), String.join("\n", l) + "\n"); } catch (Exception ignored) {} }

    public static boolean valid(String n) { return n != null && n.matches("[A-Za-z0-9_]{3,16}"); }
    public static boolean add(String n) { if (!valid(n)) return false; List<String> l = list(); if (!l.contains(n)) l.add(n); write(l); return true; }
    public static void remove(String n) { List<String> l = list(); if (!n.equals(Mc.userName())) { l.remove(n); write(l); } }
    public static boolean use(String n) {
        if (!Mc.setUser(n)) return false;
        try { Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("moglauncher-account-current.txt"), n); } catch (Exception ignored) {}
        return true;
    }
}
