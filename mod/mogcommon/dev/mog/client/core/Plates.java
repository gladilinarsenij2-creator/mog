package dev.mog.client.core;

/**
 * Общий стиль плашек HUD: тёмное «стекло», мягкое фиолетовое свечение по краю,
 * значок в капсуле, заголовок, счётчик справа и акцентная черта под шапкой.
 */
public final class Plates {
    private Plates() {}
    public static final int BG = 0xEE15131C, TXT = 0xFFF4F2FA, DIM = 0xFF9E99B3, ACC = 0xFF8B5CF6, ACC2 = 0xFFC4B1FF;
    public static final int HEAD = 23, ROW = 14;

    /** Фон плашки со свечением. */
    public static void card(Gx g, int x, int y, int w, int h) {
        g.round(x - 2, y - 2, w + 4, h + 4, 0x148B5CF6);
        g.round(x - 1, y - 1, w + 2, h + 2, 0x388B5CF6);
        g.round(x, y, w, h, BG);
        g.grad(x + 3, y + 1, x + w - 3, y + Math.min(10, h / 2), 0x16FFFFFF, 0x00FFFFFF); // блик сверху
    }

    /** Плашка с шапкой: значок, заголовок, счётчик (null — без него). Высота = HEAD + rows*ROW + 3. */
    public static void header(Gx g, int x, int y, int w, int rows, String icon, String title, String badge) {
        card(g, x, y, w, HEAD + rows * ROW + 3);
        g.round(x + 5, y + 5, 13, 13, 0x448B5CF6);
        g.icon(icon, x + 7, y + 7, ACC2);
        g.text(title, x + 22, y + 8, TXT);
        if (badge != null) {
            int bw = g.width(badge) + 8;
            g.round(x + w - 6 - bw, y + 6, bw, 11, 0x24FFFFFF);
            g.text(badge, x + w - 6 - bw + 4, y + 8, ACC2);
        }
        g.fill(x + 6, y + HEAD - 2, x + w - 6, y + HEAD - 1, 0x12FFFFFF);
        g.fill(x + 6, y + HEAD - 2, x + 26, y + HEAD - 1, ACC);
    }

    /** Капсула с текстом справа, возвращает её ширину. */
    public static int pill(Gx g, String s, int rightX, int y, int bg, int col) {
        int bw = g.width(s) + 8;
        g.round(rightX - bw, y, bw, 11, bg);
        g.text(s, rightX - bw + 4, y + 2, col);
        return bw;
    }

    /** Тонкая полоска прогресса. */
    public static void bar(Gx g, int x, int y, int w, double f, int col) {
        g.fill(x, y, x + w, y + 1, 0x1CFFFFFF);
        int fw = (int) Math.round(w * Math.max(0, Math.min(1, f)));
        if (fw > 0) g.fill(x, y, x + fw, y + 1, col);
    }

    /** Маленький флакончик зелья цвета col (9×10). */
    public static void bottle(Gx g, int x, int y, int col) {
        g.fill(x + 3, y, x + 6, y + 1, 0xFFB8A27A);      // пробка
        g.fill(x + 3, y + 1, x + 6, y + 3, 0x90E5E7EB);  // горлышко
        g.round(x, y + 3, 9, 7, col | 0xFF000000);
        g.fill(x + 2, y + 4, x + 3, y + 6, 0xA0FFFFFF);  // блик
    }

    /** Время m:ss. */
    public static String mmss(double s) { int t = (int) Math.max(0, s); return t / 60 + ":" + (t % 60 < 10 ? "0" : "") + t % 60; }

    /** Цвет a→b по t (0..1). */
    public static int mix(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t), gg = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t), bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | r << 16 | gg << 8 | bl;
    }
}
