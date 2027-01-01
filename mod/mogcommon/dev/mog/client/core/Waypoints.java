package dev.mog.client.core;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

/** Свои метки (раздел «Метки» в меню): сохраняются отдельно для каждого сервера и мира. */
public final class Waypoints {
    private Waypoints() {}

    public static final class Wp { public String name, server; public double x, y, z; public int color; public boolean visible = true; }
    public static final int[] COLORS = { 0xFFA855F7, 0xFF22D3EE, 0xFF4ADE80, 0xFFFACC15, 0xFFF43F5E, 0xFFFFFFFF };
    public static final String[] COLOR_NAMES = { "Фиолетовый", "Голубой", "Зелёный", "Жёлтый", "Красный", "Белый" };
    public static final List<Wp> all = new ArrayList<>();
    private static boolean loaded;

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("moglauncher-waypoints.txt"); }

    public static void load() {
        all.clear(); loaded = true;
        try {
            for (String l : Files.readAllLines(file())) {
                String[] p = l.split("\t");
                if (p.length < 8) continue;
                Wp w = new Wp(); w.server = p[0]; w.name = p[1]; w.x = Double.parseDouble(p[2]); w.y = Double.parseDouble(p[3]); w.z = Double.parseDouble(p[4]);
                w.color = (int) Long.parseLong(p[5], 16); w.visible = Boolean.parseBoolean(p[6]);
                all.add(w);
            }
        } catch (Exception ignored) {}
    }
    public static void save() {
        List<String> lines = new ArrayList<>();
        for (Wp w : all) lines.add(String.join("\t", w.server, w.name.replace("\t", " "), "" + w.x, "" + w.y, "" + w.z, String.format("%08X", w.color), "" + w.visible, "1"));
        try { Files.write(file(), lines); } catch (Exception ignored) {}
    }
    /** Метки текущего сервера/мира. */
    public static List<Wp> here() {
        if (!loaded) load();
        String s = Mc.serverId();
        List<Wp> out = new ArrayList<>();
        for (Wp w : all) if (w.server.equals(s)) out.add(w);
        return out;
    }
    public static Wp create() {
        if (!loaded) load();
        double[] p = Mc.myPos();
        Wp w = new Wp(); w.server = Mc.serverId(); w.name = "Метка " + (here().size() + 1);
        w.x = Math.floor(p[0]) + .5; w.y = Math.floor(p[1]); w.z = Math.floor(p[2]) + .5; w.color = COLORS[here().size() % COLORS.length];
        all.add(w); save(); return w;
    }
    public static void remove(Wp w) { all.remove(w); save(); }

    /** Рисуем видимые метки поверх экрана. */
    public static void render(Gx g) {
        if (!Mc.inGame()) return;
        double[] me = Mc.myPos();
        for (Wp w : here()) {
            if (!w.visible) continue;
            double[] s = Mc.project(w.x, w.y + 1, w.z);
            if (s == null) continue;
            int x = (int) s[0], y = (int) s[1];
            for (int i = 0; i <= 4; i++) { g.fill(x - i, y - 5 + i, x + i, y - 4 + i, w.color); g.fill(x - i, y + 5 - i, x + i, y + 6 - i, w.color); }
            int d = (int) Math.sqrt(Math.pow(w.x - me[0], 2) + Math.pow(w.y - me[1], 2) + Math.pow(w.z - me[2], 2));
            String a = w.name, b = d + " м";
            int aw = g.width(a);
            g.round(x - aw / 2 - 4, y - 19, aw + 8, 12, 0xB0101016);
            g.text(a, x - aw / 2, y - 17, 0xFFE9E7F2);
            g.textS(b, x - g.width(b) / 2, y + 8, 0xFFFFFFFF);
        }
    }
}
