package dev.mog.client.core;

/**
 * Стиль плашек HUD по макету из ChatGPT/Codex (Downloads/hit-hud/hud_sheet.png):
 * тёмное стекло, тонкая фиолетовая обводка, шапка со значком-линией, строки с плитками,
 * толстые скруглённые полоски и капсулы со временем.
 */
public final class Plates {
    private Plates() {}
    public static final int BG = 0xF2141220, TILE = 0xFF1C1929, TXT = 0xFFF5F3FB, DIM = 0xFFA8A3BC, ACC = 0xFF8B5CF6, ACC2 = 0xFFB794FF,
        LINE = 0x1CFFFFFF, BORDER = 0x7A8B5CF6, RED = 0xFFF43F5E;
    public static final int HEAD = 21, ROW = 24;

    /** Фон: свечение, обводка, стекло, блик. */
    public static void card(Gx g, int x, int y, int w, int h) {
        g.round(x - 2, y - 2, w + 4, h + 4, 0x128B5CF6);
        g.round(x, y, w, h, BORDER);
        g.round(x + 1, y + 1, w - 2, h - 2, BG);
        g.grad(x + 4, y + 1, x + w - 4, y + Math.min(12, h / 2), 0x12FFFFFF, 0x00FFFFFF);
    }

    /** Шапка: значок-линия, жирный заголовок, фиолетовый счётчик, линия. */
    public static void head(Gx g, int x, int y, int w, String icon, String title, String badge) {
        g.iconS(icon, x + 7, y + 5, 11, ACC2);
        g.textB(title, x + 22, y + 7, TXT);
        if (badge != null) {
            int bw = Math.max(13, g.widthB(badge) + 8);
            g.round(x + w - 7 - bw, y + 4, bw, 13, 0xFFB794FF);
            g.round(x + w - 6 - bw, y + 5, bw - 2, 11, 0xFF4C2A9E);
            g.textB(badge, x + w - 7 - bw / 2 - g.widthB(badge) / 2, y + 7, 0xFFFFFFFF);
        }
        g.fill(x + 1, y + HEAD, x + w - 1, y + HEAD + 1, LINE);
    }

    /** Тёмная плитка со светлой обводкой (под значок или предмет). */
    public static void tile(Gx g, int x, int y, int s, boolean on) {
        g.round(x, y, s, s, on ? 0xFFB794FF : 0x2EFFFFFF);
        g.round(x + 1, y + 1, s - 2, s - 2, on ? 0xFF4C2A9E : TILE);
    }

    /** Капсула с текстом, правый край rightX. red — красная с подсветкой. */
    public static int capsule(Gx g, String s, int rightX, int y, int style) {
        int bw = g.width(s) + 10, h = 13;
        int border = style == 1 ? RED : style == 2 ? 0xFFB794FF : 0x30FFFFFF, fill = style == 1 ? 0xFF3A1222 : style == 2 ? 0xFF2E1F5C : 0xFF221F2E;
        if (style == 1) g.round(rightX - bw - 2, y - 2, bw + 4, h + 4, 0x40F43F5E);
        g.round(rightX - bw, y, bw, h, border);
        g.round(rightX - bw + 1, y + 1, bw - 2, h - 2, fill);
        g.text(s, rightX - bw + 5, y + 3, style == 1 ? 0xFFFF8FA3 : style == 2 ? ACC2 : TXT);
        return bw;
    }

    /** Толстая скруглённая полоска. */
    public static void bar(Gx g, int x, int y, int w, int h, double f, int col) {
        g.round(x, y, w, h, 0x26FFFFFF);
        int fw = (int) Math.round(w * Math.max(0, Math.min(1, f)));
        if (fw >= h) { g.round(x, y, fw, h, col); g.fill(x + 2, y + 1, x + fw - 2, y + 1 + Math.max(1, h / 3), 0x50000000 | lighten(col)); }
    }
    private static int lighten(int c) { return mix(c, 0xFFFFFFFF, 0.35) & 0x00FFFFFF; }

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
