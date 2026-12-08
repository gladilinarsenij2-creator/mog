package dev.mog.client.core;

/** Меню паузы в стиле Pulse: заголовок «Меню» и плоские тёмные кнопки. */
public final class PauseGui {
    public static final String[] LABELS = { "Вернуться к игре", "Достижения", "Статистика", "Настройки", "Кейбинд менеджер", "Меню Hit Launcher", "Сохранить и выйти" };
    private final Runnable[] actions;
    public PauseGui(Runnable[] actions) { this.actions = actions; }

    private int w, h, x0, y0; private static final int BW = 240, BH = 20, GAP = 6;
    private int[][] rects() { // x, y, w — для каждой кнопки
        int half = (BW - GAP) / 2;
        return new int[][] {
            { x0, y0, BW }, { x0, y0 + 26, half }, { x0 + half + GAP, y0 + 26, half },
            { x0, y0 + 52, half }, { x0 + half + GAP, y0 + 52, half }, { x0, y0 + 78, BW }, { x0, y0 + 104, BW } };
    }
    public static String warn; public static long warnUntil;
    public void render(Gx g, int mx, int my) {
        w = g.w(); h = g.h(); x0 = w / 2 - BW / 2; y0 = h / 2 - 50;
        g.fill(0, 0, w, h, 0x70000000);
        g.center("Меню", w / 2, y0 - 22, 0xFFFFFFFF);
        if (warn != null && System.currentTimeMillis() < warnUntil) {
            int tw = g.width(warn) + 16; g.round(w / 2 - tw / 2, y0 - 42, tw, 14, 0xF0F43F5E); g.center(warn, w / 2, y0 - 39, 0xFFFFFFFF);
        }
        int[][] r = rects();
        for (int i = 0; i < r.length; i++) {
            boolean hov = mx >= r[i][0] && mx < r[i][0] + r[i][2] && my >= r[i][1] && my < r[i][1] + BH;
            g.round(r[i][0], r[i][1], r[i][2], BH, hov ? 0xF0201F28 : 0xE015141A);
            int c = i == 6 ? (hov ? 0xFFFCA5A5 : 0xFFB0ADBF) : (hov ? 0xFFFFFFFF : 0xFFB0ADBF);
            g.center(LABELS[i], r[i][0] + r[i][2] / 2, r[i][1] + 6, c);
        }
        g.center(Brand.NAME, w / 2, y0 + 136, 0xFF4B4958);
    }
    public boolean click(double mx, double my) {
        int[][] r = rects();
        for (int i = 0; i < r.length; i++)
            if (mx >= r[i][0] && mx < r[i][0] + r[i][2] && my >= r[i][1] && my < r[i][1] + BH) { if (actions[i] != null) actions[i].run(); return true; }
        return false;
    }
}
