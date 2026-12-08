package dev.mog.client.core;

/** Главное меню как в Pulse: логотип, три широкие кнопки, ряд круглых иконок, аккаунт и версия по углам. */
public final class TitleGui {
    public enum Act { SINGLE, MULTI, VISUALS, OPTIONS, LANGUAGE, MODS, FRIENDS, QUIT, ACCOUNT, COSMETICS }
    private static final int BTN = 0xB0262531, BTN_H = 0xD0302F3C, ACC = 0xC07C5CFF, ACC_H = 0xE08B6BFF, TXT = 0xFFE9E7F2, DIM = 0xFFB2AFC2;
    private int w, h;
    private final String version;
    public TitleGui(String version) { this.version = version; }
    // анимация открытия: при первом запуске игры — полная (логотип, кнопки по очереди), потом — короткая
    private static boolean firstDone;
    private final long openedAt = System.currentTimeMillis();
    private final float slow = firstDone ? 0.45f : 1f;
    { firstDone = true; }
    /** Прогресс появления элемента: задержка и длительность в мс (с учётом короткой анимации), с плавным замедлением. */
    private float p(float delay, float dur) {
        float t = (System.currentTimeMillis() - openedAt - delay * slow) / (dur * slow);
        t = Math.max(0, Math.min(1, t));
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }
    private static int a(int c, float k) { return (Math.round(((c >>> 24) & 255) * k) << 24) | (c & 0xFFFFFF); }

    private int bx() { return w / 2 - 110; }
    private int by() { return h / 2 - 20; }
    private static boolean in(double mx, double my, int x, int y, int ww, int hh) { return mx >= x && mx < x + ww && my >= y && my < y + hh; }

    private static final float K = 1 / 1.5f; // меню в 1.5 раза меньше
    public void render(Gx g, int mx0, int my0) {
        int W = g.w(), H = g.h();
        Backdrop.draw(g, 1f);
        g.push(K);
        draw(g, (int) (mx0 / K), (int) (my0 / K));
        g.pop();
    }
    private void draw(Gx g, int mx, int my) {
        w = Math.round(g.w() / K); h = Math.round(g.h() / K);
        // затемнение-вход: экран проявляется из чёрного
        float fade = p(0, 700);
        // логотип: всплывает и проявляется, огонёк чуть раньше
        float lp = p(150, 650);
        float logoW = 215;
        int ly = by() - 44 + Math.round((1 - lp) * 14);
        Brand.flame(g, w / 2f - logoW / 2f - 28, ly - 2 + (1 - p(80, 600)) * 8, 25, 0x8B5CF6, p(80, 600));
        Backdrop.wordmark(g, w / 2f + 2, ly + 1, logoW, lp, Math.max(1, Mc.guiScale()) * K);
        // кнопки: выезжают снизу по очереди
        String[] lab = { "Одиночная игра", "Сетевая игра", "Визуалы" };
        String[] ico = { "user", "users", "sliders" };
        for (int i = 0; i < 3; i++) {
            float bp = p(380 + i * 90, 520);
            if (bp <= 0) continue;
            int x = bx(), y = by() + i * 26 + Math.round((1 - bp) * 16); boolean hov = bp >= 1 && in(mx, my, x, y, 220, 22), acc = i == 2;
            g.pushAt(x + 110, y + 11, 0.96f + 0.04f * bp);
            g.round(x, y, 220, 22, a(acc ? (hov ? ACC_H : ACC) : (hov ? BTN_H : BTN), bp));
            int lw = g.width(lab[i]) + 13, sx = w / 2 - lw / 2;
            Icons.draw(g, ico[i], sx, y + 7, a(acc ? 0xFFFFFFFF : DIM, bp));
            g.text(lab[i], sx + 13, y + 7, a(acc || hov ? 0xFFFFFFFF : TXT, bp));
            g.pop();
        }
        // ряд иконок: «выпрыгивают» по одной
        String[] ic = { "gear", "lang", "list", "key", "exit" };
        String[] tip = { "Настройки", "Язык", "Конфиги", "Бинды", "Выход" };
        int s = 22, gap = 6, row = by() + 3 * 26 + 12, x0 = w / 2 - (5 * s + 4 * gap) / 2;
        for (int i = 0; i < 5; i++) {
            float ip = p(700 + i * 60, 420);
            if (ip <= 0) continue;
            int x = x0 + i * (s + gap); boolean hov = ip >= 1 && in(mx, my, x, row, s, s);
            float pop = ip < 1 ? 0.6f + 0.4f * ip + (float) Math.sin(ip * Math.PI) * 0.08f : 1f;
            g.pushAt(x + s / 2f, row + s / 2f, pop);
            g.round(x, row, s, s, a(hov ? BTN_H : BTN, ip));
            Icons.draw(g, ic[i], x + 7, row + 7, a(hov ? 0xFFFFFFFF : DIM, ip));
            g.pop();
            if (hov) { int t = g.width(tip[i]) + 10; g.round(x + s / 2 - t / 2, row + s + 4, t, 13, 0xF0201F27); g.text(tip[i], x + s / 2 - t / 2 + 5, row + s + 7, TXT); }
        }
        // аккаунт и косметика — выезжают из-за краёв
        float cp = p(550, 600);
        String nick = Mc.userName(); int aw = g.width(nick) + 26; boolean ah = cp >= 1 && in(mx, my, 6, 6, aw, 18);
        int axo = Math.round(-(1 - cp) * (aw + 10));
        g.round(6 + axo, 6, aw, 18, a(ah ? BTN_H : BTN, cp)); Icons.draw(g, "user", 12 + axo, 11, a(0xFFA78BFA, cp)); g.text(nick, 24 + axo, 11, a(TXT, cp));
        String cs = "Косметика"; int cw = g.width(cs) + 26; boolean ch = cp >= 1 && in(mx, my, w - cw - 6, 6, cw, 18);
        int cxo = Math.round((1 - cp) * (cw + 10));
        g.round(w - cw - 6 + cxo, 6, cw, 18, a(ch ? ACC_H : ACC, cp)); Icons.draw(g, "shirt", w - cw + cxo, 11, a(0xFFFFFFFF, cp)); g.text(cs, w - cw + 12 + cxo, 11, a(0xFFFFFFFF, cp));
        g.text(Brand.NAME + " " + version, 8, h - 14, a(0x80FFFFFF, p(900, 500)));
        if (fade < 1) g.fill(0, 0, w, h, a(0xFF07060C, 1 - fade));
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
