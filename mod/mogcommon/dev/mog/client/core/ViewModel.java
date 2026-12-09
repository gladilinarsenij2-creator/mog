package dev.mog.client.core;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/**
 * View Model: положение предмета в руке отдельно для мечей, топоров, щитов, тотемов и остального,
 * плюс 3 пресета. «Все предметы» — это обычные ползунки модуля «Рука и меч»; для остальных групп
 * свои значения хранятся в config/moglauncher-viewmodel.properties и перекрывают общие.
 * Окно настройки — в чате (T): кнопка «Углы и предметы» в полоске руки.
 */
public final class ViewModel {
    private ViewModel() {}
    public static final String[] CATS = { "Все", "Мечи", "Топоры", "Щиты", "Тотемы", "Другое" };
    public static final String[] KEYS = { "x", "y", "z", "rx", "ry", "rz", "scale" };
    public static final String[] NAMES = { "Влево-вправо", "Вверх-вниз", "Ближе-дальше", "Наклон вперёд", "Поворот боком", "Наклон вбок", "Размер" };
    private static final double[][] RANGE = { { -1.5, 1.5, 0 }, { -1.5, 1.5, 0 }, { -1.5, 0, 0 }, { -180, 180, 0 }, { -180, 180, 0 }, { -180, 180, 0 }, { 0.3, 2.0, 1 } };
    private static final Properties P = new Properties();
    private static boolean loaded;

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("moglauncher-viewmodel.properties"); }
    private static void load() {
        if (loaded) return; loaded = true;
        try (var in = Files.newInputStream(file())) { P.load(in); } catch (Throwable ignored) {}
    }
    public static void save() { try (var out = Files.newOutputStream(file())) { P.store(out, "Hit Launcher view model"); } catch (Throwable ignored) {} }

    /** Группа предмета: 1 мечи, 2 топоры, 3 щиты, 4 тотемы, 5 остальное. */
    public static int cat(Object st) {
        try {
            if (st == null || Mc.empty(st)) return 5;
            String k = Mc.itemKey(st);
            if (k.endsWith("_sword")) return 1;
            if (k.endsWith("_axe") && !k.endsWith("pickaxe")) return 2;
            if (k.equals("shield")) return 3;
            if (k.contains("totem")) return 4;
        } catch (Throwable ignored) {}
        return 5;
    }
    private static String key(int c, String pf, String k) { return c + "." + pf + k; }
    public static double min(int i) { return RANGE[i][0]; }
    public static double max(int i) { return RANGE[i][1]; }

    /** Есть ли у группы свои значения для этой руки (pf: "" — основная, "o" — вторая). */
    public static boolean has(int c, String pf) {
        load(); if (c <= 0) return false;
        for (String k : KEYS) if (P.containsKey(key(c, pf, k))) return true;
        return false;
    }
    /** Значение для отрисовки: своё у группы предмета, иначе общее из модуля. */
    public static double get(Object st, String pf, String k) {
        load();
        int c = cat(st);
        String v = P.getProperty(key(c, pf, k));
        if (v != null) try { return Double.parseDouble(v); } catch (Throwable ignored) {}
        return Modules.get("custom_hand").s(pf + k).num;
    }
    /** Значение в окне настройки для выбранной группы. */
    public static double value(int c, String pf, String k) {
        load();
        if (c > 0) { String v = P.getProperty(key(c, pf, k)); if (v != null) try { return Double.parseDouble(v); } catch (Throwable ignored) {} }
        return Modules.get("custom_hand").s(pf + k).num;
    }
    public static void set(int c, String pf, int i, double v) {
        load();
        String k = KEYS[i];
        v = Math.max(RANGE[i][0], Math.min(RANGE[i][1], v));
        v = k.equals("scale") ? Math.round(v * 100) / 100.0 : k.startsWith("r") ? Math.round(v) : Math.round(v * 100) / 100.0;
        if (c <= 0) {
            Module m = Modules.get("custom_hand"); m.s(pf + k).num = v;
            if (k.startsWith("r")) { var pose = m.s("pose"); if (pose.mode != 0) pose.mode = 0; }
        } else {
            // первая правка группы — сначала копируем в неё общие значения, чтобы остальные оси не прыгнули
            if (!has(c, pf)) for (String kk : KEYS) P.setProperty(key(c, pf, kk), "" + Modules.get("custom_hand").s(pf + kk).num);
            P.setProperty(key(c, pf, k), "" + v);
        }
    }
    public static void reset(int c, String pf) {
        load();
        if (c <= 0) { Module m = Modules.get("custom_hand"); for (int i = 0; i < KEYS.length; i++) m.s(pf + KEYS[i]).num = RANGE[i][2]; m.s("pose").mode = 0; Modules.save(); }
        else { for (String k : KEYS) P.remove(key(c, pf, k)); save(); }
    }

    // ---------- пресеты ----------
    public static boolean hasPreset(int n) { load(); return P.containsKey("preset" + n + ".saved"); }
    public static void savePreset(int n) {
        load();
        String pre = "preset" + n + ".";
        P.keySet().removeIf(o -> o.toString().startsWith(pre));
        Module m = Modules.get("custom_hand");
        for (String pf : new String[] { "", "o" }) for (String k : KEYS) P.setProperty(pre + "0." + pf + k, "" + m.s(pf + k).num);
        for (Object o : new java.util.ArrayList<>(P.keySet())) { String s = o.toString(); if (!s.startsWith("preset") && Character.isDigit(s.charAt(0))) P.setProperty(pre + s, P.getProperty(s)); }
        P.setProperty(pre + "saved", "1");
        save();
    }
    public static boolean loadPreset(int n) {
        load();
        String pre = "preset" + n + ".";
        if (!P.containsKey(pre + "saved")) return false;
        P.keySet().removeIf(o -> { String s = o.toString(); return !s.startsWith("preset") && Character.isDigit(s.charAt(0)); });
        Module m = Modules.get("custom_hand");
        for (Object o : new java.util.ArrayList<>(P.keySet())) {
            String s = o.toString(); if (!s.startsWith(pre) || s.equals(pre + "saved")) continue;
            String rest = s.substring(pre.length());
            if (rest.startsWith("0.")) { try { m.s(rest.substring(2)).num = Double.parseDouble(P.getProperty(s)); } catch (Throwable ignored) {} }
            else P.setProperty(rest, P.getProperty(s));
        }
        m.s("pose").mode = 0;
        if (!m.on()) m.set(true);
        Modules.save(); save();
        return true;
    }

    // ---------- окно «Углы и предметы» (в чате) ----------
    public static boolean open;
    public static int cat;
    private static int dragSlider = -1;
    private static int[] box;
    private static final java.util.List<int[]> hits = new java.util.ArrayList<>(); // {x,y,w,h,kind,arg}
    private static final int W = 178;

    public static void render(Gx g, int mx, int my, int hand) {
        if (!open) { box = null; return; }
        String pf = hand == 0 ? "" : "o";
        hits.clear();
        int rows = KEYS.length, h = 26 + 34 + rows * 22 + 62;
        int x = g.w() - W - 10, y = Math.max(8, g.h() / 2 - h / 2 - 20);
        box = new int[] { x, y, W, h };
        g.round(x - 1, y - 1, W + 2, h + 2, 0x307C5CFF);
        g.round(x, y, W, h, 0xF2111017);
        g.textB("View Model", x + 10, y + 8, 0xFFF2F0F8);
        String hs = hand == 0 ? "основная рука" : "вторая рука"; g.text(hs, x + W - 10 - g.width(hs), y + 9, 0xFF9893A8);
        hits.add(new int[] { x + W - 10 - g.width(hs), y + 6, g.width(hs), 12, 4, 0 });
        // группы предметов
        int cy = y + 24;
        for (int i = 0; i < CATS.length; i++) {
            int cw = (W - 20 - 8) / 3, cx = x + 10 + (i % 3) * (cw + 4), yy = cy + (i / 3) * 16;
            boolean sel = i == cat, hov = mx >= cx && mx < cx + cw && my >= yy && my < yy + 13;
            boolean own = i > 0 && has(i, pf);
            g.round(cx, yy, cw, 13, sel ? 0xFF7C5CFF : hov ? 0x40FFFFFF : 0x22FFFFFF);
            String t = CATS[i] + (own ? " •" : "");
            g.text(t, cx + cw / 2 - g.width(t) / 2, yy + 3, sel ? 0xFFFFFFFF : 0xFFD9D6E4);
            hits.add(new int[] { cx, yy, cw, 13, 0, i });
        }
        // ползунки
        int sy = cy + 36;
        for (int i = 0; i < rows; i++) {
            double v = value(cat, pf, KEYS[i]), lo = RANGE[i][0], hi = RANGE[i][1];
            String val = KEYS[i].startsWith("r") ? (int) Math.round(v) + "°" : KEYS[i].equals("scale") ? String.format(java.util.Locale.ROOT, "%.2fx", v) : String.format(java.util.Locale.ROOT, "%.2f", v);
            g.text(NAMES[i], x + 10, sy, 0xFFD9D6E4);
            g.text(val, x + W - 10 - g.width(val), sy, 0xFFB79CFF);
            int tx = x + 10, tw = W - 20, ty = sy + 11;
            double f = Math.max(0, Math.min(1, (v - lo) / (hi - lo)));
            g.round(tx, ty, tw, 4, 0x26FFFFFF);
            g.round(tx, ty, Math.max(4, (int) (tw * f)), 4, i == dragSlider ? 0xFFA78BFA : 0xFF7C5CFF);
            int kx = tx + (int) (tw * f) - 3; g.round(kx, ty - 2, 7, 8, 0xFFFFFFFF);
            hits.add(new int[] { tx - 3, ty - 4, tw + 6, 12, 1, i });
            sy += 22;
        }
        // сброс и пресеты
        int by = sy + 2;
        String rs = "Сброс"; int rw = g.width(rs) + 14;
        boolean rh = mx >= x + 10 && mx < x + 10 + rw && my >= by && my < by + 14;
        g.round(x + 10, by, rw, 14, rh ? 0x60FF5C7C : 0x30FF5C7C); g.text(rs, x + 17, by + 3, 0xFFFFD6DE);
        hits.add(new int[] { x + 10, by, rw, 14, 2, 0 });
        String hint = cat == 0 ? "Для всех предметов" : "Своё для: " + CATS[cat].toLowerCase();
        g.text(Plates.fit(g, hint, W - 30 - rw), x + 10 + rw + 8, by + 3, 0xFF7E7891);
        by += 18;
        int px = x + 10;
        for (int n = 1; n <= 3; n++) {
            String t = "Пресет " + n; int pw = (W - 20 - 8) / 3;
            boolean ph = mx >= px && mx < px + pw && my >= by && my < by + 14, have = hasPreset(n);
            g.round(px, by, pw, 14, ph ? 0x50FFFFFF : have ? 0x357C5CFF : 0x1EFFFFFF);
            String tt = Plates.fit(g, t, pw - 4); g.text(tt, px + pw / 2 - g.width(tt) / 2, by + 3, have ? 0xFFF2F0F8 : 0xFF9893A8);
            hits.add(new int[] { px, by, pw, 14, 3, n });
            px += pw + 4;
        }
        g.text(Plates.fit(g, "ЛКМ — загрузить, ПКМ — сохранить", W - 20), x + 10, by + 20, 0xFF7E7891);
    }

    /** true — клик съеден окном. */
    public static boolean click(double mx, double my, int button, int hand) {
        if (!open || box == null) return false;
        if (mx < box[0] || mx >= box[0] + box[2] || my < box[1] || my >= box[1] + box[3]) return false;
        String pf = hand == 0 ? "" : "o";
        for (int[] r : hits) {
            if (mx < r[0] || mx >= r[0] + r[2] || my < r[1] || my >= r[1] + r[3]) continue;
            Module m = Modules.get("custom_hand"); if (!m.on()) m.set(true);
            switch (r[4]) {
                case 0 -> cat = r[5];
                case 1 -> { if (button == 2) { set(cat, pf, r[5], RANGE[r[5]][2]); done(); } else { dragSlider = r[5]; drag(mx, hand); } }
                case 2 -> { reset(cat, pf); Mc.notify((cat == 0 ? "Общее положение" : CATS[cat]) + ": сброшено"); }
                case 3 -> {
                    if (button == 1) { savePreset(r[5]); Mc.notify("Пресет " + r[5] + " сохранён"); }
                    else if (loadPreset(r[5])) Mc.notify("Пресет " + r[5] + " загружен"); else Mc.notify("Пресет " + r[5] + " пустой — ПКМ, чтобы сохранить");
                }
                default -> {}
            }
            return true;
        }
        return true;
    }
    public static boolean dragging() { return dragSlider >= 0; }
    public static void drag(double mx, int hand) {
        if (dragSlider < 0 || box == null) return;
        int tx = box[0] + 10, tw = W - 20;
        double f = Math.max(0, Math.min(1, (mx - tx) / tw));
        int i = dragSlider;
        set(cat, hand == 0 ? "" : "o", i, RANGE[i][0] + f * (RANGE[i][1] - RANGE[i][0]));
    }
    public static void release() { if (dragSlider >= 0) { dragSlider = -1; done(); } }
    private static void done() { Modules.save(); save(); }
    public static boolean over(double mx, double my) { return open && box != null && mx >= box[0] && mx < box[0] + box[2] && my >= box[1] && my < box[1] + box[3]; }
}
