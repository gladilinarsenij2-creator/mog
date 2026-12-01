package dev.mog.client.core;

/** Главное меню как в Pulse: логотип, три широкие кнопки, ряд круглых иконок, аккаунт и версия по углам. */
public final class TitleGui {
    public enum Act { SINGLE, MULTI, VISUALS, OPTIONS, LANGUAGE, MODS, FRIENDS, QUIT, ACCOUNT, COSMETICS }
    private static final int BTN = 0xB0262531, BTN_H = 0xD0302F3C, ACC = 0xC07C5CFF, ACC_H = 0xE08B6BFF, TXT = 0xFFE9E7F2, DIM = 0xFFB2AFC2;
    private int w, h;
    private final String version;
    public TitleGui(String version) { this.version = version; }

    private int bx() { return w / 2 - 110; }
    private int by() { return h / 2 - 20; }
    private static boolean in(double mx, double my, int x, int y, int ww, int hh) { return mx >= x && mx < x + ww && my >= y && my < y + hh; }

    private static final float K = 1 / 1.5f; // меню в 1.5 раза меньше
    public void render(Gx g, int mx0, int my0) {
        int W = g.w(), H = g.h();
        g.fill(0, 0, W, H, 0xA6100F16);
        g.grad(0, 0, W, H / 3, 0x60000000, 0x00000000);
        g.grad(0, H * 2 / 3, W, H, 0x00000000, 0x80000000);
        // эффекты: медленно плывущие светящиеся точки
        double t = System.currentTimeMillis() / 1000.0;
        for (int i = 0; i < 46; i++) {
            double sx = (Math.sin(i * 12.9898) * 43758.5453) % 1, sy = (Math.sin(i * 78.233) * 12345.678) % 1;
            sx = Math.abs(sx); sy = Math.abs(sy);
            double sp = 0.006 + (i % 7) * 0.002;
            double x = (sx * W + Math.sin(t * 0.3 + i) * 12) % W, y = ((sy - t * sp) % 1 + 1) % 1 * H;
            int a = (int) (40 + 60 * (0.5 + 0.5 * Math.sin(t * 1.3 + i * 1.7)));
            int col = (i % 3 == 0 ? 0x8B5CF6 : 0xFFFFFF) | (a << 24);
            int r = i % 5 == 0 ? 2 : 1;
            g.fill((int) x, (int) y, (int) x + r, (int) y + r, col);
        }
        g.push(K);
        draw(g, (int) (mx0 / K), (int) (my0 / K));
        g.pop();
    }
    private void draw(Gx g, int mx, int my) {
        w = Math.round(g.w() / K); h = Math.round(g.h() / K);
        // логотип
        String name = Brand.NAME; float k = 2.2f;
        int tw = (int) (g.width(name) * k), lx = w / 2 - (tw + 22) / 2, ly = by() - 50;
        Brand.flame(g, lx, ly - 1, 18, 0x8B5CF6, 1f);
        g.textBig(name, lx + 22, ly + 2, 0xFFFFFFFF, k);
        // кнопки
        String[] lab = { "Одиночная игра", "Сетевая игра", "Визуалы" };
        String[] ico = { "user", "users", "sliders" };
        for (int i = 0; i < 3; i++) {
            int x = bx(), y = by() + i * 26; boolean hov = in(mx, my, x, y, 220, 22), acc = i == 2;
            g.round(x, y, 220, 22, acc ? (hov ? ACC_H : ACC) : (hov ? BTN_H : BTN));
            int lw = g.width(lab[i]) + 13, sx = w / 2 - lw / 2;
            Icons.draw(g, ico[i], sx, y + 7, acc ? 0xFFFFFFFF : DIM);
            g.text(lab[i], sx + 13, y + 7, acc || hov ? 0xFFFFFFFF : TXT);
        }
        // ряд иконок
        String[] ic = { "gear", "lang", "list", "key", "exit" };
        String[] tip = { "Настройки", "Язык", "Конфиги", "Бинды", "Выход" };
        int s = 22, gap = 6, row = by() + 3 * 26 + 12, x0 = w / 2 - (5 * s + 4 * gap) / 2;
        for (int i = 0; i < 5; i++) {
            int x = x0 + i * (s + gap); boolean hov = in(mx, my, x, row, s, s);
            g.round(x, row, s, s, hov ? BTN_H : BTN);
            Icons.draw(g, ic[i], x + 7, row + 7, hov ? 0xFFFFFFFF : DIM);
            if (hov) { int t = g.width(tip[i]) + 10; g.round(x + s / 2 - t / 2, row + s + 4, t, 13, 0xF0201F27); g.text(tip[i], x + s / 2 - t / 2 + 5, row + s + 7, TXT); }
        }
        // аккаунт (слева сверху)
        String nick = Mc.userName(); int aw = g.width(nick) + 26; boolean ah = in(mx, my, 6, 6, aw, 18);
        g.round(6, 6, aw, 18, ah ? BTN_H : BTN); Icons.draw(g, "user", 12, 11, 0xFFA78BFA); g.text(nick, 24, 11, TXT);
        // косметика (справа сверху)
        String cs = "Косметика"; int cw = g.width(cs) + 26; boolean ch = in(mx, my, w - cw - 6, 6, cw, 18);
        g.round(w - cw - 6, 6, cw, 18, ch ? ACC_H : ACC); Icons.draw(g, "shirt", w - cw, 11, 0xFFFFFFFF); g.text(cs, w - cw + 12, 11, 0xFFFFFFFF);
        g.text(Brand.NAME + " " + version, 8, h - 14, 0x80FFFFFF);
    }

    public Act click(double mx0, double my0) {
        double mx = mx0 / K, my = my0 / K;
        for (int i = 0; i < 3; i++) if (in(mx, my, bx(), by() + i * 26, 220, 22)) return new Act[] { Act.SINGLE, Act.MULTI, Act.VISUALS }[i];
        int s = 22, gap = 6, row = by() + 3 * 26 + 12, x0 = w / 2 - (5 * s + 4 * gap) / 2;
        Act[] r = { Act.OPTIONS, Act.LANGUAGE, Act.MODS, Act.FRIENDS, Act.QUIT };
        for (int i = 0; i < 5; i++) if (in(mx, my, x0 + i * (s + gap), row, s, s)) return r[i];
        if (in(mx, my, 6, 6, Mc.textWidth(Mc.userName()) + 26, 18)) return Act.ACCOUNT;
        int cw = Mc.textWidth("Косметика") + 26; if (in(mx, my, w - cw - 6, 6, cw, 18)) return Act.COSMETICS;
        return null;
    }
}
