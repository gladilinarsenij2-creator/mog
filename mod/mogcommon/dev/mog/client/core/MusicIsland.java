package dev.mog.client.core;

/**
 * «Островок» музыки рядом с водяным знаком сверху: эквалайзер, название, кнопки ⏮ ⏯ ⏭ (значками, не буквами).
 * Пауза — островок остаётся. Стоп в меню правого Shift — островок пропадает.
 * Нажимать можно, когда открыт чат (T) или меню; плюс клавиши Pause и Page Down.
 */
public final class MusicIsland {
    private MusicIsland() {}
    private static final int BG = 0xE0111116, TXT = 0xFFF3F0FA, DIM = 0xFFA79FBF, ACC = 0xFF8B5CF6;
    private static final int[][] btn = new int[3][4]; // экранные прямоугольники кнопок (в координатах интерфейса)
    private static boolean shown;

    /** Рисует островок с левым верхним углом x,y (в текущих координатах gx), возвращает ширину. k — масштаб HUD. */
    public static int draw(Gx g, int x, int y, int h, float k) {
        shown = Bridge.connected && Bridge.musicHas && Modules.on("launcher_music");
        cardShown = false;
        if (!shown) return 0;
        String t = Bridge.musicTitle.isEmpty() ? "Музыка" : Bridge.musicTitle;
        int maxT = 110;
        String vis = t;
        if (g.width(t) > maxT) { // бегущая строка
            String loop = t + "     ";
            int off = (int) ((System.currentTimeMillis() / 250) % loop.length());
            vis = (loop.substring(off) + loop);
            while (vis.length() > 1 && g.width(vis) > maxT) vis = vis.substring(0, vis.length() - 1);
        }
        int tw = Math.min(maxT, g.width(vis));
        int w = 6 + 12 + 4 + tw + 8 + 3 * 13 + 4;
        g.round(x, y, w, h, BG);
        // эквалайзер
        long now = System.currentTimeMillis();
        for (int i = 0; i < 3; i++) {
            int bh = Bridge.musicPlaying ? 3 + (int) (Math.abs(Math.sin(now / (180.0 + i * 70) + i)) * (h - 9)) : 3;
            g.round(x + 6 + i * 4, y + h - 4 - bh, 2, bh, ACC);
        }
        int tx = x + 22;
        g.scissor(tx, y, tx + tw, y + h);
        boolean two = h >= 20 && !Bridge.musicArtist.isEmpty();
        g.text(vis, tx, two ? y + 2 : y + (h - 8) / 2, TXT);
        if (two) { String a = Bridge.musicArtist + (Bridge.musicSource.isEmpty() ? "" : " · " + Bridge.musicSource); g.text(a, tx, y + 11, DIM); }
        g.unscissor();
        if (Bridge.musicDur > 0) { // полоска прогресса по низу
            double f = Math.max(0, Math.min(1, Bridge.musicPos / Bridge.musicDur));
            g.fill(x + 6, y + h - 2, x + w - 6, y + h - 1, 0x30FFFFFF);
            g.fill(x + 6, y + h - 2, x + 6 + (int) ((w - 12) * f), y + h - 1, ACC);
        }
        int bx = tx + tw + 8, cy = y + h / 2;
        String[] kinds = { "prev", Bridge.musicPlaying ? "pause" : "play", "next" };
        for (int i = 0; i < 3; i++) {
            int cx = bx + i * 13 + 5;
            if (i == 1) g.round(cx - 6, cy - 6, 12, 12, ACC);
            icon(g, kinds[i], cx, cy, i == 1 ? 0xFFFFFFFF : TXT, k);
            btn[i][0] = Math.round((cx - 6) * k); btn[i][1] = Math.round((cy - 6) * k); btn[i][2] = Math.round(12 * k); btn[i][3] = Math.round(12 * k);
        }
        return w;
    }

    /** Значки рисуем по экранным пикселям — гладко на любом масштабе. */
    public static void icon(Gx g, String kind, int cx, int cy, int col, float k) {
        int gs = Math.max(1, Mc.guiScale());
        float p = gs * k;               // экранных пикселей в одной единице
        g.push(1f / p);
        int X = Math.round(cx * p), Y = Math.round(cy * p), r = Math.max(3, Math.round(3.2f * p));
        switch (kind) {
            case "play" -> tri(g, X - r / 2, Y, r, true, col);
            case "pause" -> { int bw = Math.max(1, r / 3); g.fill(X - r / 2 - 1, Y - r, X - r / 2 - 1 + bw, Y + r, col); g.fill(X + r / 2 + 1 - bw, Y - r, X + r / 2 + 1, Y + r, col); }
            case "next" -> { tri(g, X - r, Y, r, true, col); g.fill(X + 1, Y - r, X + 1 + Math.max(1, r / 3), Y + r, col); }
            case "prev" -> { tri(g, X + r, Y, r, false, col); g.fill(X - 1 - Math.max(1, r / 3), Y - r, X - 1, Y + r, col); }
            case "stop" -> g.fill(X - r + 1, Y - r + 1, X + r - 1, Y + r - 1, col);
            default -> {}
        }
        g.pop();
    }
    /** Треугольник вправо (или влево) высотой 2r, с основанием в x0. */
    private static void tri(Gx g, int x0, int cy, int r, boolean right, int col) {
        for (int i = -r; i <= r; i++) {
            int len = Math.round((r - Math.abs(i)) * 1.6f);
            if (len <= 0) continue;
            if (right) g.fill(x0, cy + i, x0 + len, cy + i + 1, col); else g.fill(x0 - len, cy + i, x0, cy + i + 1, col);
        }
    }

    private static final int[][] cbtn = new int[3][4];
    private static boolean cardShown;

    /** Карточка «Сейчас играет» по макету: шапка, обложка, трек, кнопки, время и полоска. */
    public static int[] cardSize() { return Bridge.connected && Bridge.musicHas && Modules.on("launcher_music") ? new int[] { 236, 92 } : null; }
    public static void card(Gx g, int x, int y, float scale) {
        cardShown = cardSize() != null;
        if (!cardShown) return;
        int w = 236, h = 92;
        Plates.card(g, x, y, w, h);
        Plates.head(g, x, y, w, "note", "Сейчас играет", null);
        long now = System.currentTimeMillis();
        // обложка: закатный градиент и эквалайзер
        int cx0 = x + 7, cy0 = y + 27, cs = 38;
        g.round(cx0, cy0, cs, cs, 0xFFB794FF);
        g.grad(cx0 + 1, cy0 + 1, cx0 + cs - 1, cy0 + cs - 1, 0xFF6D4AE0, 0xFFF472B6);
        for (int i = 0; i < 6; i++) {
            int bh = Bridge.musicPlaying ? 4 + (int) (Math.abs(Math.sin(now / (170.0 + i * 55) + i * 1.7)) * 20) : 4;
            g.fill(cx0 + 6 + i * 5, cy0 + cs - 6 - bh, cx0 + 9 + i * 5, cy0 + cs - 6, 0xE0FFFFFF);
        }
        int tx = cx0 + cs + 8, tw = x + w - 7 - tx;
        String t = Bridge.musicTitle.isEmpty() ? "Музыка" : Bridge.musicTitle;
        String vis = t;
        if (g.widthB(t) > tw) { String loop = t + "      "; int off = (int) ((now / 220) % loop.length()); vis = loop.substring(off) + loop; }
        g.scissor(tx, y, tx + tw, y + h);
        g.textB(vis, tx, cy0 + 2, Plates.TXT);
        g.unscissor();
        String a = Bridge.musicArtist + (Bridge.musicSource.isEmpty() ? "" : (Bridge.musicArtist.isEmpty() ? "" : " • ") + Bridge.musicSource);
        g.text(Plates.fit(g, a.isEmpty() ? "Hit Launcher" : a, tw), tx, cy0 + 13, Plates.DIM);
        // кнопки
        String[] kinds = { "prev", Bridge.musicPlaying ? "pause" : "play", "next" };
        int bwid = 22, bh = 15, gap = 8, total = 3 * bwid + 2 * gap, bx0 = tx + (tw - total) / 2, by = cy0 + 24;
        for (int i = 0; i < 3; i++) {
            int bx = bx0 + i * (bwid + gap);
            g.round(bx, by, bwid, bh, i == 1 ? 0xFFB794FF : 0x2EFFFFFF);
            g.round(bx + 1, by + 1, bwid - 2, bh - 2, i == 1 ? 0xFF4C2A9E : 0xFF1C1929);
            icon(g, kinds[i], bx + bwid / 2, by + bh / 2, 0xFFFFFFFF, scale);
            cbtn[i][0] = Math.round(bx * scale); cbtn[i][1] = Math.round(by * scale); cbtn[i][2] = Math.round(bwid * scale); cbtn[i][3] = Math.round(bh * scale);
        }
        // время и полоска
        int ly = y + h - 13;
        if (Bridge.musicDur > 0) {
            String cur = Plates.mmss(Bridge.musicPos), tot = Plates.mmss(Bridge.musicDur);
            g.text(cur, x + 8, ly, Plates.TXT);
            g.text(tot, x + w - 8 - g.width(tot), ly, Plates.TXT);
            int px = x + 14 + g.width(cur), pw = x + w - 14 - g.width(tot) - px;
            double f = Math.min(1, Bridge.musicPos / Bridge.musicDur);
            g.round(px, ly + 3, pw, 3, 0x26FFFFFF);
            g.round(px, ly + 3, Math.max(3, (int) (pw * f)), 3, 0xFFA472FF);
            int kx = px + (int) (pw * f);
            g.round(kx - 4, ly, 9, 9, 0x60A472FF); g.round(kx - 3, ly + 1, 7, 7, 0xFFFFFFFF);
        } else g.text("эфир", x + 8, ly, Plates.DIM);
    }

    /** Клик по островку или карточке (координаты интерфейса). true — обработали. */
    public static boolean click(double mx, double my) {
        String[] cmd = { "prev", "toggle", "next" };
        if (shown) for (int i = 0; i < 3; i++) if (mx >= btn[i][0] && mx < btn[i][0] + btn[i][2] && my >= btn[i][1] && my < btn[i][1] + btn[i][3]) { Bridge.command(cmd[i]); return true; }
        if (cardShown) for (int i = 0; i < 3; i++) if (mx >= cbtn[i][0] && mx < cbtn[i][0] + cbtn[i][2] && my >= cbtn[i][1] && my < cbtn[i][1] + cbtn[i][3]) { Bridge.command(cmd[i]); return true; }
        return false;
    }
}
