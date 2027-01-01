package dev.mog.client;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/** Настройки визуалов MogLauncher (config/moglauncher.properties). */
public final class MogSettings {
    public static boolean blockOutline = true;
    public static boolean targetBox = false;
    public static boolean watermark = true;
    public static boolean armor = true;
    public static boolean inventory = true;
    public static boolean fullbright = true;
    public static boolean teammates = true;
    public static boolean eventMarks = true, pingMarks = true, tabBadge = true;
    /** Друзья из лаунчера (config/moglauncher-friends.txt) — считаются тиммейтами. */
    public static java.util.Set<String> friends = new java.util.HashSet<>();

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("moglauncher.properties"); }

    public static void load() {
        try (Reader r = Files.newBufferedReader(file())) {
            Properties p = new Properties(); p.load(r);
            blockOutline = b(p, "blockOutline", true); targetBox = b(p, "targetBox2", false);
            watermark = b(p, "watermark", true); armor = b(p, "armor", true); inventory = b(p, "inventory", true); fullbright = b(p, "fullbright", true);
            teammates = b(p, "teammates", true);
            eventMarks = b(p, "eventMarks", true); pingMarks = b(p, "pingMarks", true); tabBadge = b(p, "tabBadge", true);
        } catch (Exception ignored) {}
        try {
            for (String l : Files.readAllLines(FabricLoader.getInstance().getConfigDir().resolve("moglauncher-friends.txt")))
                if (!l.isBlank()) friends.add(l.trim().toLowerCase());
        } catch (Exception ignored) {}
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("blockOutline", "" + blockOutline); p.setProperty("targetBox2", "" + targetBox);
        p.setProperty("watermark", "" + watermark); p.setProperty("armor", "" + armor); p.setProperty("inventory", "" + inventory); p.setProperty("fullbright", "" + fullbright); p.setProperty("teammates", "" + teammates);
        p.setProperty("eventMarks", "" + eventMarks); p.setProperty("pingMarks", "" + pingMarks); p.setProperty("tabBadge", "" + tabBadge);
        try (Writer w = Files.newBufferedWriter(file())) { p.store(w, "MogLauncher"); } catch (Exception ignored) {}
    }

    private static boolean b(Properties p, String k, boolean d) { String v = p.getProperty(k); return v == null ? d : Boolean.parseBoolean(v); }
    private MogSettings() {}
}
