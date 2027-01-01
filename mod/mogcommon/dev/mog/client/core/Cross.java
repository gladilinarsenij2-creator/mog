package dev.mog.client.core;

import java.io.Reader;
import java.io.Writer;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Прицел как в CS2: длина, толщина, зазор (может быть отрицательным), обводка с толщиной,
 * точка, T-стиль, цвет RGB и прозрачность. Понимает коды прицела CS2 (CSGO-xxxxx-…).
 * Рисуется в настоящих пикселях экрана, строго симметрично.
 */
public final class Cross {
    private Cross() {}

    public static final String[] STYLES = { "Классический", "Точка", "Круг", "Квадрат" };
    public static boolean enabled = true, outline = true, dot = false, tStyle = false;
    public static int style = 0, red = 0, green = 255, blue = 0, alpha = 255;
    public static double length = 2.5, thickness = 0.5, gap = -1.5, outlineThk = 1;

    public static int argb() { return (alpha & 255) << 24 | (red & 255) << 16 | (green & 255) << 8 | (blue & 255); }

    // ---------------- геометрия ----------------
    /** Прямоугольники {x0, y0, x1, y1, цвет} в пикселях экрана. cx, cy — центр, screenH — высота окна. */
    public static List<int[]> rects(int cx, int cy, int screenH) {
        List<int[]> out = new ArrayList<>();
        double k = screenH / 480.0; // как в CS: размеры в «единицах» 480p
        int T = Math.max(1, (int) Math.round(thickness * k));
        int L = (int) Math.round(length * k);
        int G = 4 + (int) Math.round(gap * k);
        int O = outline ? Math.max(1, (int) Math.round(outlineThk)) : 0;
        int p = T % 2, col = argb(), oc = (Math.min(alpha, 220) << 24);
        int x0 = cx - T / 2, x1 = x0 + T, y0 = cy - T / 2, y1 = y0 + T; // полоса толщиной T вокруг центра
        List<int[]> shapes = new ArrayList<>();
        if (style == 0) {
            if (L > 0) {
                shapes.add(new int[] { cx - G - L, y0, cx - G, y1 });                 // лево
                shapes.add(new int[] { cx + p + G, y0, cx + p + G + L, y1 });         // право
                if (!tStyle) shapes.add(new int[] { x0, cy - G - L, x1, cy - G });    // верх
                shapes.add(new int[] { x0, cy + p + G, x1, cy + p + G + L });         // низ
            }
            if (dot) shapes.add(new int[] { x0, y0, x1, y1 });
        } else if (style == 1) {
            int d = Math.max(T, (int) Math.round(Math.max(1, length) * k));
            int a = cx - d / 2, c = cy - d / 2;
            shapes.add(new int[] { a, c, a + d, c + d });
        } else if (style == 3) {
            int R = G + L, ax = cx - R, ay = cy - R, bx = cx + R + p, by = cy + R + p;
            shapes.add(new int[] { ax, ay, bx, ay + T }); shapes.add(new int[] { ax, by - T, bx, by });
            shapes.add(new int[] { ax, ay + T, ax + T, by - T }); shapes.add(new int[] { bx - T, ay + T, bx, by - T });
            if (dot) shapes.add(new int[] { x0, y0, x1, y1 });
        }
        if (style == 2) { ring(out, cx, cy, G + L, T, O, col, oc, p); if (dot) { if (O > 0) out.add(new int[] { x0 - O, y0 - O, x1 + O, y1 + O, oc }); out.add(new int[] { x0, y0, x1, y1, col }); } return out; }
        if (O > 0) for (int[] s : shapes) out.add(new int[] { s[0] - O, s[1] - O, s[2] + O, s[3] + O, oc });
        for (int[] s : shapes) out.add(new int[] { s[0], s[1], s[2], s[3], col });
        return out;
    }

    private static void ring(List<int[]> out, int cx, int cy, int r, int t, int o, int col, int oc, int p) {
        if (o > 0) ringRows(out, cx, cy, r + o, t + 2 * o, oc, p);
        ringRows(out, cx, cy, r, t, col, p);
    }
    private static void ringRows(List<int[]> out, int cx, int cy, int r, int t, int c, int p) {
        double ro = r + p / 2.0, ri = Math.max(0, r - t + p / 2.0), sh = 0.5 - p / 2.0;
        for (int y = -r - 1; y <= r + 1; y++) {
            double py = y + sh; int start = Integer.MIN_VALUE;
            for (int x = -r - 1; x <= r + 2; x++) {
                double px = x + sh, d = Math.sqrt(px * px + py * py);
                boolean in = x <= r + 1 && d <= ro && d >= ri;
                if (in && start == Integer.MIN_VALUE) start = x;
                if (!in && start != Integer.MIN_VALUE) { out.add(new int[] { cx + start, cy + y, cx + x, cy + y + 1, c }); start = Integer.MIN_VALUE; }
            }
        }
    }

    // ---------------- коды CS2 ----------------
    private static final String DICT = "ABCDEFGHJKLMNOPQRSTUVWXYZabcdefhijkmnopqrstuvwxyz23456789";

    private static int[] bytes(String code) {
        String s = code.trim().replaceFirst("^CSGO", "").replace("-", "");
        if (s.length() != 25) return null;
        BigInteger n = BigInteger.ZERO, base = BigInteger.valueOf(57);
        for (int i = s.length() - 1; i >= 0; i--) { int v = DICT.indexOf(s.charAt(i)); if (v < 0) return null; n = n.multiply(base).add(BigInteger.valueOf(v)); }
        byte[] raw = n.toByteArray(); int[] b = new int[18];
        for (int i = 0; i < 18; i++) { int j = raw.length - 18 + i; b[i] = j >= 0 ? raw[j] & 255 : 0; }
        return b;
    }

    /** Применить код прицела CS2. true — получилось. */
    public static boolean importCode(String code) {
        int[] b = bytes(code);
        if (b == null) return false;
        if (!ok(b)) { int[] rv = new int[18]; for (int i = 0; i < 18; i++) rv[i] = b[17 - i]; b = rv; if (!ok(b)) return false; }
        gap = ((byte) b[2]) / 10.0;
        outlineThk = b[3] / 2.0;
        red = b[4]; green = b[5]; blue = b[6];
        int ci = b[10] & 7;
        outline = (b[10] & 8) != 0;
        thickness = b[12] / 10.0;
        int fl = b[13] >> 4;
        dot = (fl & 1) != 0; tStyle = (fl & 8) != 0;
        alpha = (fl & 4) != 0 ? b[7] : 255;
        length = (((b[15] & 0x1F) << 8) + b[14]) / 10.0;
        int[][] pal = { { 250, 50, 50 }, { 50, 250, 50 }, { 250, 250, 50 }, { 50, 50, 250 }, { 50, 250, 250 } };
        if (ci < 5) { red = pal[ci][0]; green = pal[ci][1]; blue = pal[ci][2]; }
        style = 0; enabled = true;
        save();
        return true;
    }
    private static boolean ok(int[] b) { int sum = 0; for (int i = 1; i < 18; i++) sum += b[i]; return (sum & 255) == b[0]; }

    // ---------------- сохранение ----------------
    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("moglauncher-crosshair.properties"); }
    public static void load() {
        try (Reader rd = Files.newBufferedReader(file())) {
            Properties p = new Properties(); p.load(rd);
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
            style = (int) num(p, "cs_style", 0);
            length = num(p, "cs_length", 2.5); thickness = num(p, "cs_thickness", 0.5); gap = num(p, "cs_gap", -1.5);
            outline = Boolean.parseBoolean(p.getProperty("outline", "true")); outlineThk = num(p, "cs_outline", 1);
            dot = Boolean.parseBoolean(p.getProperty("cs_dot", "false")); tStyle = Boolean.parseBoolean(p.getProperty("cs_t", "false"));
            String c = p.getProperty("color", "FF00FF00").replace("#", "");
            long v = Long.parseLong(c, 16); if (c.length() <= 6) v |= 0xFF000000L;
            alpha = (int) num(p, "cs_alpha", (v >>> 24) & 255); red = (int) (v >> 16 & 255); green = (int) (v >> 8 & 255); blue = (int) (v & 255);
        } catch (Exception ignored) {}
    }
    public static void save() {
        Properties p = new Properties();
        p.setProperty("enabled", "" + enabled); p.setProperty("cs_style", "" + style);
        p.setProperty("cs_length", "" + length); p.setProperty("cs_thickness", "" + thickness); p.setProperty("cs_gap", "" + gap);
        p.setProperty("outline", "" + outline); p.setProperty("cs_outline", "" + outlineThk);
        p.setProperty("cs_dot", "" + dot); p.setProperty("cs_t", "" + tStyle); p.setProperty("cs_alpha", "" + alpha);
        p.setProperty("color", String.format("FF%02X%02X%02X", red, green, blue));
        try (Writer w = Files.newBufferedWriter(file())) { p.store(w, "MogLauncher crosshair (CS2)"); } catch (Exception ignored) {}
    }
    private static double num(Properties p, String k, double d) { try { return Double.parseDouble(p.getProperty(k, "" + d).trim()); } catch (Exception e) { return d; } }
}
