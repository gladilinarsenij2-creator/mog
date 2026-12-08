package dev.mog.client.core;

/**
 * Стиль плашек HUD по макету из ChatGPT/Codex (Downloads/hit-hud/hud_sheet.png):
 * тёмное стекло, тонкая фиолетовая обводка, шапка со значком-линией, строки с плитками,
 * толстые скруглённые полоски и капсулы со временем.
 */
public final class Plates {
    private Plates() {}
    // как в Pulse: компактно, тёмное стекло без обводок, всё в одном фиолетовом цвете
    public static final int BG = 0xEC0D0C12, TXT = 0xFFF2F0F7, DIM = 0xFF9893A8, LINE = 0x12FFFFFF;
    public static int ACC = 0xFF8B5CF6, ACC2 = 0xFFB79CFF, RED = 0xFFB79CFF; // меняется «Цветом клиента»
    public static final int HEAD = 18, ROW = 13;

    /** Фон плашки: прозрачность и рамка из модуля «Вид плашек». */
    public static int bg() { try { if (Modules.on("hud_style")) { int a = (int) Math.round(Modules.get("hud_style").s("alpha").num * 2.55); return (Math.max(0, Math.min(255, a)) << 24) | (BG & 0xFFFFFF); } } catch (Throwable ignored) {} return BG; }
    public static boolean border() { try { return !Modules.on("hud_style") || Modules.get("hud_style").s("border").bool; } catch (Throwable e) { return true; } }
    /** Вид плашек: 0 — тёмные, 1 — стекло, 2 — светлое стекло. */
    public static int look() { try { return Modules.on("hud_style") ? Modules.get("hud_style").s("look").mode : 0; } catch (Throwable e) { return 0; } }
    public static void card(Gx g, int x, int y, int w, int h) {
        int lk = look();
        if (lk == 0) { if (border()) g.round(x, y, w, h, 0x2CFFFFFF); int b = bg(); if ((b >>> 24) > 0) g.round(x + 1, y + 1, w - 2, h - 2, b); return; }
        // стекло: полупрозрачная заливка, светлая тонкая рамка и мягкий блик сверху
        int a = (bg() >>> 24);
        if (border()) g.round(x, y, w, h, lk == 2 ? 0x46FFFFFF : 0x34FFFFFF);
        int fill = lk == 2 ? ((Math.max(20, a / 4) << 24) | 0xFFFFFF) : ((Math.max(30, a / 2) << 24) | 0x0B0A12);
        g.round(x + 1, y + 1, w - 2, h - 2, fill);
        g.grad(x + 3, y + 1, x + w - 3, y + Math.min(h - 1, 9), lk == 2 ? 0x22FFFFFF : 0x16FFFFFF, 0x00FFFFFF);
    }

    /** Шапка: фиолетовый значок и жирный заголовок. */
    public static void head(Gx g, int x, int y, int w, String icon, String title, String badge) {
        g.iconS(icon, x + 7, y + 6, 10, ACC);
        g.textB(title, x + 21, y + 7, TXT);
        if (badge != null) g.text(badge, x + w - 8 - g.width(badge), y + 7, DIM);
    }

    /** Время справа (без капсулы). blink — мигает. */
    public static int capsule(Gx g, String s, int rightX, int y, int style) {
        int w = g.width(s);
        g.text(s, rightX - w, y, style == 1 ? ACC2 : style == 2 ? ACC2 : TXT);
        return w;
    }

    /** Тонкая полоска в фиолетовом. */
    public static void bar(Gx g, int x, int y, int w, int h, double f, int col) {
        g.fill(x, y, x + w, y + h, 0x18FFFFFF);
        int fw = (int) Math.round(w * Math.max(0, Math.min(1, f)));
        if (fw > 0) g.fill(x, y, x + fw, y + h, ACC);
    }

    public static void tile(Gx g, int x, int y, int s, boolean on) { if (on) g.round(x, y, s, s, ACC); }

    /** Маленький флакончик (если нет значка эффекта). */
    public static void bottle(Gx g, int x, int y, int col) {
        g.fill(x + 3, y, x + 6, y + 1, 0xFFB8A27A);
        g.fill(x + 3, y + 1, x + 6, y + 3, 0x90E5E7EB);
        g.round(x, y + 3, 9, 7, col | 0xFF000000);
        g.fill(x + 2, y + 4, x + 3, y + 6, 0xA0FFFFFF);
    }

    public static String mmss(double s) { int t = (int) Math.max(0, s); return t / 60 + ":" + (t % 60 < 10 ? "0" : "") + t % 60; }

    public static int mix(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t), gg = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t), bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | r << 16 | gg << 8 | bl;
    }

    /** Обрезать строку под ширину с многоточием. */
    public static String fit(Gx g, String s, int w) { while (g.width(s) > w && s.length() > 3) s = s.substring(0, s.length() - 2) + "…"; return s; }
    public static String fitB(Gx g, String s, int w) { while (g.widthB(s) > w && s.length() > 3) s = s.substring(0, s.length() - 2) + "…"; return s; }
}
