package dev.mog.client.core;

/** Редактор HUD: перетаскивай плашки мышкой, они липнут к краям, центру и друг к другу. ПКМ — вернуть на место. */
public final class HudEditor {
    private HudLayout.El drag; private int offX, offY;
    private static final int SNAP = 5;

    public void render(Gx g, int mx0, int my0) {
        float K = HudLayout.K; g.k = K; g.push(K);
        int mx = (int) (mx0 / K), my = (int) (my0 / K);
        try { draw(g, mx, my); } finally { g.pop(); }
    }
    private void draw(Gx g, int mx, int my) {
        int w = g.w(), h = g.h();
        g.fill(0, 0, w, h, 0x40000000);
        // направляющие по центру
        g.fill(w / 2, 0, w / 2 + 1, h, 0x187C5CFF); g.fill(0, h / 2, w, h / 2 + 1, 0x187C5CFF);
        long now = System.currentTimeMillis();
        for (HudLayout.El e : HudLayout.ALL.values()) {
            if (now - e.seen > 1500 && e != drag) continue; // элемент сейчас не рисуется (выключен или пустой)
            boolean hov = e == drag || (mx >= e.x && mx < e.x + e.w && my >= e.y && my < e.y + e.h);
            int c = e == drag ? 0xFF7C5CFF : hov ? 0xFFB9A8FF : 0x907C5CFF;
            g.fill(e.x - 1, e.y - 1, e.x + e.w + 1, e.y, c); g.fill(e.x - 1, e.y + e.h, e.x + e.w + 1, e.y + e.h + 1, c);
            g.fill(e.x - 1, e.y, e.x, e.y + e.h, c); g.fill(e.x + e.w, e.y, e.x + e.w + 1, e.y + e.h, c);
            if (hov) { String ttl = e.title + "  " + Math.round(e.s * 100) + "%"; int tw = g.width(ttl) + 8; int ty = e.y > 14 ? e.y - 13 : e.y + e.h + 2; g.round(e.x, ty, tw, 11, 0xF0111116); g.text(ttl, e.x + 4, ty + 2, 0xFFE9E7F2); }
        }
        String t = "Редактор HUD  ·  тащи мышкой  ·  колёсико — размер  ·  ПКМ — на место  ·  R — сбросить всё  ·  Esc — готово";
        int tw = g.width(t) + 16;
        g.round(w / 2 - tw / 2, h - 40, tw, 16, 0xF0111116); g.text(t, w / 2 - tw / 2 + 8, h - 36, 0xFFB9B5CC);
    }

    private HudLayout.El at(double mx, double my) {
        long now = System.currentTimeMillis(); HudLayout.El best = null;
        for (HudLayout.El e : HudLayout.ALL.values())
            if (now - e.seen < 1500 && mx >= e.x && mx < e.x + e.w && my >= e.y && my < e.y + e.h) best = e;
        return best;
    }

    public boolean click(double mx0, double my0, int button) {
        double mx = mx0 / HudLayout.K, my = my0 / HudLayout.K;
        HudLayout.El e = at(mx, my);
        if (e == null) return true;
        if (button == 1) { HudLayout.reset(e); HudLayout.save(); return true; }
        drag = e; offX = (int) mx - e.x; offY = (int) my - e.y;
        return true;
    }

    public void dragged(double mx0, double my0, int sw0, int sh0) {
        double mx = mx0 / HudLayout.K, my = my0 / HudLayout.K; int sw = (int) (sw0 / HudLayout.K), sh = (int) (sh0 / HudLayout.K);
        if (drag == null) return;
        int x = (int) mx - offX, y = (int) my - offY, w = drag.w, h = drag.h;
        // магнит: края экрана, центр, края соседей
        int[] xs = { HudLayout.M, sw - HudLayout.M - w, sw / 2 - w / 2 }, ys = { HudLayout.M, sh - HudLayout.M - h, sh / 2 - h / 2 };
        for (int v : xs) if (Math.abs(x - v) < SNAP) x = v;
        for (int v : ys) if (Math.abs(y - v) < SNAP) y = v;
        long now = System.currentTimeMillis();
        for (HudLayout.El o : HudLayout.ALL.values()) {
            if (o == drag || now - o.seen > 1500) continue;
            if (Math.abs(x - o.x) < SNAP) x = o.x;
            if (Math.abs(x + w - (o.x + o.w)) < SNAP) x = o.x + o.w - w;
            if (Math.abs(y - (o.y + o.h + HudLayout.GAP)) < SNAP) y = o.y + o.h + HudLayout.GAP;
            if (Math.abs(y + h + HudLayout.GAP - o.y) < SNAP) y = o.y - h - HudLayout.GAP;
            if (Math.abs(y - o.y) < SNAP) y = o.y;
        }
        x = Math.max(0, Math.min(sw - w, x)); y = Math.max(0, Math.min(sh - h, y));
        HudLayout.place(drag, x, y);
    }

    /** Колёсико над плашкой — больше/меньше. */
    public boolean scrolled(double mx0, double my0, double v) {
        HudLayout.El e = at(mx0 / HudLayout.K, my0 / HudLayout.K);
        if (e == null || v == 0) return true;
        e.s = Math.max(0.4f, Math.min(2.5f, Math.round((e.s + (v > 0 ? 0.05f : -0.05f)) * 100) / 100f));
        HudLayout.save();
        return true;
    }

    public void released() { if (drag != null) { drag = null; HudLayout.save(); } }

    public boolean key(int key) {
        if (key == 82) { HudLayout.resetAll(); Mc.notify("HUD вернулся на места по умолчанию"); return true; }
        return false;
    }
}
