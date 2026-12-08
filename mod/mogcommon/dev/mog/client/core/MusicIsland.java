package dev.mog.client.core;

/**
 * «Островок» музыки рядом с водяным знаком сверху: эквалайзер, название, кнопки ⏮ ⏯ ⏭ (значками, не буквами).
 * Пауза — островок остаётся. Стоп в меню правого Shift — островок пропадает.
 * Нажимать можно, когда открыт чат (T) или меню; плюс клавиши Pause и Page Down.
 */
public final class MusicIsland {
    private MusicIsland() {}
    private static final int BG = 0xE0111116, TXT = 0xFFF3F0FA, DIM = 0xFFC9C2DC, ACC = 0xFF8B5CF6;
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
        int lead = Cover.get() != null ? h - 2 : 16;
        int w = 6 + lead + tw + 8 + 3 * 13 + 4;
        g.round(x, y, w, h, BG);
        // обложка или эквалайзер
        long now = System.currentTimeMillis();
        java.nio.file.Path cov = Cover.get();
        if (cov != null && g.fileImage(cov, x + 3, y + 3, h - 6, h - 6, 0xFFFFFFFF)) {} else
        for (int i = 0; i < 3; i++) {
            int bh = Bridge.musicPlaying ? 3 + (int) (Math.abs(Math.sin(now / (180.0 + i * 70) + i)) * (h - 9)) : 3;
            g.round(x + 6 + i * 4, y + h - 4 - bh, 2, bh, ACC);
        }
        int tx = x + 6 + lead;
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

    private static final int[][] cbtn = new int[5][4];
    public static boolean compact; private static long cardAt; private static String lastTitle = "";
    private static boolean cardShown;

    /** Карточка «Сейчас играет» (компактно, в одном цвете). */
    public static int[] cardSize() {
        if (!(Bridge.connected && Bridge.musicHas && Modules.on("launcher_music"))) return null;
        int[] f = FigmaUi.size(plateName());
        return f != null ? f : new int[] { 150, 40 };
    }
    private static final String[] FIG_BTN = { "btn:prev", "btn:play", "btn:next", "btn:collapse", "btn:open" };
    private static String mmss(double sec) { int s = (int) Math.max(0, sec); return s / 60 + ":" + String.format("%02d", s % 60); }
    private static String plateName() { return (compact && FigmaUi.plate("hud/music_mini") != null) || FigmaUi.plate("hud/music") == null ? "hud/music_mini" : "hud/music"; }
    private static boolean figmaCard(Gx g, int x, int y, float scale) {
        String pn = plateName();
        if (FigmaUi.plate(pn) == null) return false;
        if (!Bridge.musicTitle.equals(lastTitle)) { lastTitle = Bridge.musicTitle; cardAt = System.currentTimeMillis(); }
        java.util.Map<String, Object> v = new java.util.HashMap<>();
        v.put("title", Bridge.musicTitle.isEmpty() ? "Музыка" : Bridge.musicTitle);
        String a = Bridge.musicArtist.isEmpty() ? Bridge.musicSource : Bridge.musicArtist;
        v.put("artist", a.isEmpty() ? "Hit Launcher" : a);
        v.put("source", Bridge.musicSource);
        v.put("playing", Bridge.musicPlaying);
        if (Bridge.musicDur > 0) { v.put("progress", (float) Math.min(1, Bridge.musicPos / Bridge.musicDur)); v.put("elapsed", mmss(Bridge.musicPos)); v.put("remain", "-" + mmss(Bridge.musicDur - Bridge.musicPos)); }
        else { v.put("elapsed", ""); v.put("remain", ""); }
        java.nio.file.Path cov = Cover.get(); if (cov != null) v.put("cover", cov);
        // появление: мягко вырастает и проявляется (при новом треке тоже)
        float e = (float) Math.min(1, (System.currentTimeMillis() - cardAt) / 320.0); e = 1 - (1 - e) * (1 - e) * (1 - e);
        int[] sz = FigmaUi.size(pn);
        g.pushAt(x + sz[0] / 2f, y + sz[1] / 2f, 0.94f + 0.06f * e);
        boolean ok = FigmaUi.draw(g, pn, x, y, 0.25f + 0.75f * e, v);
        g.pop();
        if (!ok) return false;
        for (int i = 0; i < 5; i++) {
            cbtn[i][2] = 0;
            float[] r = FigmaUi.HITS.get(pn + "/" + FIG_BTN[i]);
            if (r == null) continue;
            float pad = 2;
            cbtn[i][0] = Math.round((r[0] - pad) * scale); cbtn[i][1] = Math.round((r[1] - pad) * scale); cbtn[i][2] = Math.round((r[2] + pad * 2) * scale); cbtn[i][3] = Math.round((r[3] + pad * 2) * scale);
        }
        return true;
    }
    public static void card(Gx g, int x, int y, float scale) {
        cardShown = cardSize() != null;
        if (!cardShown) return;
        if (figmaCard(g, x, y, scale)) return;
        int w = 150, h = 40;
        Plates.card(g, x, y, w, h);
        long now = System.currentTimeMillis();
        int cs = 30, cx0 = x + 5, cy0 = y + 5;
        java.nio.file.Path cov = Cover.get();
        if (cov != null && g.fileImage(cov, cx0, cy0, cs, cs, 0xFFFFFFFF)) {} else {
        g.round(cx0, cy0, cs, cs, 0xFF2A2140);
        for (int i = 0; i < 5; i++) {
            int bh = Bridge.musicPlaying ? 3 + (int) (Math.abs(Math.sin(now / (170.0 + i * 55) + i * 1.7)) * 16) : 3;
            g.fill(cx0 + 6 + i * 4, cy0 + cs - 6 - bh, cx0 + 8 + i * 4, cy0 + cs - 6, Plates.ACC2);
        }
        }
        int tx = cx0 + cs + 6, tw = x + w - 6 - tx;
        String t = Bridge.musicTitle.isEmpty() ? "Музыка" : Bridge.musicTitle;
        String vis = t;
        if (g.widthB(t) > tw) { String loop = t + "      "; int off = (int) ((now / 220) % loop.length()); vis = loop.substring(off) + loop; }
        g.scissor(tx, y, tx + tw, y + h);
        g.textB(vis, tx, y + 5, Plates.TXT);
        g.unscissor();
        String a = Bridge.musicArtist.isEmpty() ? Bridge.musicSource : Bridge.musicArtist;
        g.text(Plates.fit(g, a.isEmpty() ? "Hit Launcher" : a, tw - 42), tx, y + 15, Plates.DIM);
        String[] kinds = { "prev", Bridge.musicPlaying ? "pause" : "play", "next" };
        int by = y + 19;
        for (int i = 0; i < 3; i++) {
            int cx = x + w - 34 + i * 12;
            icon(g, kinds[i], cx, by, i == 1 ? Plates.ACC2 : Plates.TXT, scale);
            cbtn[i][0] = Math.round((cx - 5) * scale); cbtn[i][1] = Math.round((by - 5) * scale); cbtn[i][2] = Math.round(10 * scale); cbtn[i][3] = Math.round(10 * scale);
        }
        if (Bridge.musicDur > 0) {
            double f = Math.min(1, Bridge.musicPos / Bridge.musicDur);
            int px = tx, pw = x + w - 6 - px, py = y + h - 8;
            g.fill(px, py, px + pw, py + 2, 0x18FFFFFF);
            g.fill(px, py, px + (int) (pw * f), py + 2, Plates.ACC);
            String cur = Plates.mmss(Bridge.musicPos) + " / " + Plates.mmss(Bridge.musicDur);
            g.push(0.6f); g.text(cur, Math.round(px / 0.6f), Math.round((py - 6) / 0.6f), Plates.DIM); g.pop();
        }
    }

    /** Клик по островку или карточке (координаты интерфейса). true — обработали. */
    public static boolean click(double mx, double my) {
        String[] cmd = { "prev", "toggle", "next" };
        if (shown) for (int i = 0; i < 3; i++) if (mx >= btn[i][0] && mx < btn[i][0] + btn[i][2] && my >= btn[i][1] && my < btn[i][1] + btn[i][3]) { Bridge.command(cmd[i]); return true; }
        if (cardShown) for (int i = 0; i < 5; i++) if (cbtn[i][2] > 0 && mx >= cbtn[i][0] && mx < cbtn[i][0] + cbtn[i][2] && my >= cbtn[i][1] && my < cbtn[i][1] + cbtn[i][3]) {
            if (i == 3) { compact = !compact; cardAt = System.currentTimeMillis(); return true; }
            if (i == 4) { Bridge.command("show"); return true; }
            Bridge.command(cmd[i]); return true;
        }
        return false;
    }
}
