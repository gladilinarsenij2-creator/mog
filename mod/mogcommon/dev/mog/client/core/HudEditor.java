package dev.mog.client.core;

/** Редактор HUD: перетаскивай плашки мышкой, они липнут к краям, центру и друг к другу. ПКМ — настройки плашки, СКМ — вернуть на место. */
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
        ghosts.clear();
        java.util.List<int[]> busy = new java.util.ArrayList<>();
        for (HudLayout.El e : HudLayout.ALL.values()) if (now - e.seen <= 1500 && e.w > 0) busy.add(new int[] { e.x, e.y, e.w, e.h });
        for (HudLayout.El e : HudLayout.ALL.values()) {
            boolean ghost = now - e.seen > 1500 && e != drag; // плашка сейчас не рисуется (выключена или пустая) — показываем «призрак», чтобы и её можно было поставить
            if (ghost) {
                if (!showAll) continue;
                HudLayout.ghost(e); ghosts.add(e);
                // «призрак» не должен лежать на других плашках: сдвигаем вдоль стопки, пока не найдём свободное место
                boolean up = e.a == HudLayout.A.BL || e.a == HudLayout.A.BR || e.a == HudLayout.A.BC;
                for (int tries = 0; tries < 24; tries++) {
                    int[] hit = null;
                    for (int[] r : busy) if (e.x < r[0] + r[2] && e.x + e.w > r[0] && e.y < r[1] + r[3] && e.y + e.h > r[1]) { hit = r; break; }
                    if (hit == null) break;
                    e.y = up ? hit[1] - e.h - HudLayout.GAP : hit[1] + hit[3] + HudLayout.GAP;
                    if (e.y < 0 || e.y + e.h > h) { e.y = Math.max(0, Math.min(h - e.h, e.y)); e.x = e.x > w / 2 ? hit[0] - e.w - HudLayout.GAP : hit[0] + hit[2] + HudLayout.GAP; }
                }
                busy.add(new int[] { e.x, e.y, e.w, e.h });
                Module mm = module(e.id); boolean off = mm != null && !mm.on();
                g.round(e.x, e.y, e.w, e.h, 0x60101015);
                int tc = off ? 0xFF8B86A0 : 0xFFCFCBE0;
                if (e.w > g.width(e.title) + 4) g.text(e.title, e.x + 3, e.y + 3, tc);
                if (e.h >= 22 && e.w > 40) g.text(off ? "выкл · ПКМ" : "нет данных", e.x + 3, e.y + 13, 0xFF6F6C80);
            }
            boolean hov = e == drag || (mx >= e.x && mx < e.x + e.w && my >= e.y && my < e.y + e.h);
            int c = e == drag ? 0xFF7C5CFF : hov ? 0xFFB9A8FF : ghost ? 0x507C5CFF : 0x907C5CFF;
            g.fill(e.x - 1, e.y - 1, e.x + e.w + 1, e.y, c); g.fill(e.x - 1, e.y + e.h, e.x + e.w + 1, e.y + e.h + 1, c);
            g.fill(e.x - 1, e.y, e.x, e.y + e.h, c); g.fill(e.x + e.w, e.y, e.x + e.w + 1, e.y + e.h, c);
            if (hov) { String ttl = e.title + "  " + Math.round(e.s * 100) + "%"; int tw = g.width(ttl) + 8; int ty = e.y > 14 ? e.y - 13 : e.y + e.h + 2; g.round(e.x, ty, tw, 11, 0xF0111116); g.text(ttl, e.x + 4, ty + 2, 0xFFE9E7F2); }
        }
        handBar(g, mx, my, h - 40);
        String t = "Плашки: тащи мышкой  ·  колёсико — размер  ·  ПКМ — настройки  ·  СКМ — на место  ·  A — " + (showAll ? "скрыть выключенные" : "показать все") + "  ·  R — сбросить всё  ·  Esc — готово";
        int tw = g.width(t) + 16;
        g.round(w / 2 - tw / 2, h - 58, tw, 14, 0xD0111116); g.text(t, w / 2 - tw / 2 + 8, h - 55, 0xFF8B86A0);
    }

    /** ПКМ по плашке — её настройки. */
    public static java.util.function.Consumer<Module> openModule;
    private static void openPlateSettings(String id) {
        String mid = switch (id) { case "armor" -> "armor_hud"; case "inventory" -> "inventory_hud"; case "music_card" -> "launcher_music"; default -> id; };
        try { Module m = Modules.get(mid); if (m != null && openModule != null) openModule.accept(m); } catch (Throwable ignored) {}
    }

    // ---------------- Рука и меч: двигать прямо на экране ----------------
    public static int handTab; // 0 — основная рука, 1 — вторая
    public static Runnable openHandSettings;
    private boolean handDrag; private double hx, hy;
    private int[] tabRect, skinRect, vmRect;
    public static Runnable openSkins;
    /** Полоска снизу: «Основная рука | ЛКМ Двигать | Колесо Размер | ПКМ Настройки | СКМ Сброс». */
    private static void pill(Gx g, int x, int y, int w, int h, int c) {
        int r = RoundRect.radius; RoundRect.radius = 64; try { g.round(x, y, w, h, c); } finally { RoundRect.radius = r; }
    }
    private void handBar(Gx g, int mx, int my, int y) {
        String tab = handTab == 0 ? "Основная рука" : "Вторая рука";
        String[][] hints = { { "ЛКМ", "Двигать" }, { "Колесо", "Размер" }, { "ПКМ", "Настройки" }, { "СКМ", "Сброс" } };
        int H = 22, ph = 16, pad = 3;
        int tw = 8 + 10 + 4 + g.width(tab) + 9, total = pad + tw + 8;
        for (String[] hh : hints) total += (g.width(hh[0]) + 12) + 5 + g.width(hh[1]) + 10;
        String vm = "Углы и предметы"; int vmw = g.width(vm) + 14;
        total += vmw + 6;
        total += pad - 4;
        int x = g.w() / 2 - total / 2, by = y - 4;
        // капсула
        pill(g, x - 1, by - 1, total + 2, H + 2, 0x30FFFFFF);
        pill(g, x, by, total, H, 0xF0121018);
        int px = x + pad, py = by + (H - ph) / 2;
        boolean th = mx >= px && mx < px + tw && my >= py && my < py + ph;
        pill(g, px, py, tw, ph, th ? 0xFF8E70FF : 0xFF7C5CFF);
        Icons.draw(g, "check", px + 7, py + 4, 0xFFFFFFFF);
        g.text(tab, px + 8 + 10 + 4, py + 4, 0xFFFFFFFF);
        tabRect = new int[] { px, py, tw, ph };
        skinRect = null;
        int cx = px + tw + 8;
        for (String[] hh : hints) {
            int kw = g.width(hh[0]) + 12;
            pill(g, cx, py, kw, ph, 0x55FFFFFF); pill(g, cx + 1, py + 1, kw - 2, ph - 2, 0xFF24222C);
            g.text(hh[0], cx + 6, py + 4, 0xFFF2F0F8);
            g.text(hh[1], cx + kw + 5, py + 4, 0xFFD9D6E4);
            cx += kw + 5 + g.width(hh[1]) + 10;
        }
        boolean vh = mx >= cx && mx < cx + vmw && my >= py && my < py + ph;
        pill(g, cx, py, vmw, ph, ViewModel.open ? 0xFF7C5CFF : vh ? 0x70FFFFFF : 0x40FFFFFF);
        g.text(vm, cx + 7, py + 4, 0xFFFFFFFF);
        vmRect = new int[] { cx, py, vmw, ph };
        // рамка вокруг области руки
        int w = g.w(), h = g.h();
        boolean over = handAt(mx, my, w, h) >= 0;
        if (over || handDrag) {
            int side = handDrag ? handTab : handAt(mx, my, w, h);
            int ax = side == 0 ? (int) (w * 0.58) : (int) (w * 0.02), aw = (int) (w * 0.40);
            int ay = (int) (h * 0.42), ah = (int) (h * 0.50);
            int c = 0x707C5CFF;
            g.fill(ax, ay, ax + aw, ay + 1, c); g.fill(ax, ay + ah, ax + aw, ay + ah + 1, c); g.fill(ax, ay, ax + 1, ay + ah, c); g.fill(ax + aw, ay, ax + aw + 1, ay + ah, c);
            String l = side == 0 ? "Основная рука" : "Вторая рука"; g.round(ax + 4, ay + 4, g.width(l) + 8, 11, 0xF0111116); g.text(l, ax + 8, ay + 6, 0xFFE9E7F2);
        }
    }
    /** Какая рука под мышкой: 0 — правая (основная), 1 — левая, -1 — нет. */
    private static int handAt(double mx, double my, int w, int h) {
        if (my < h * 0.42 || my > h * 0.92) return -1;
        if (mx > w * 0.58) return 0;
        if (mx < w * 0.42) return 1;
        return -1;
    }
    private static Module hm() { return Modules.get("custom_hand"); }
    private static String k(String base) { return handTab == 0 ? base : "o" + base; }
    private boolean handClick(double mx, double my, int button, int w, int h) {
        if (skinRect != null && mx >= skinRect[0] && mx < skinRect[0] + skinRect[2] && my >= skinRect[1] && my < skinRect[1] + skinRect[3]) { if (openSkins != null) openSkins.run(); return true; }
        if (vmRect != null && mx >= vmRect[0] && mx < vmRect[0] + vmRect[2] && my >= vmRect[1] && my < vmRect[1] + vmRect[3]) { ViewModel.open = !ViewModel.open; Module m0 = hm(); if (ViewModel.open && !m0.on()) m0.set(true); return true; }
        if (tabRect != null && mx >= tabRect[0] && mx < tabRect[0] + tabRect[2] && my >= tabRect[1] && my < tabRect[1] + tabRect[3]) { handTab = 1 - handTab; return true; }
        int side = handAt(mx, my, w, h); if (side < 0) return false;
        handTab = side;
        Module m = hm(); if (!m.on()) m.set(true);
        if (button == 0) { handDrag = true; hx = mx; hy = my; return true; }
        if (button == 1) { if (openHandSettings != null) openHandSettings.run(); return true; }
        if (button == 2) { for (String b : new String[] { "x", "y", "z" }) m.s(k(b)).num = 0; m.s(k("scale")).num = 1; Modules.save(); Mc.notify((handTab == 0 ? "Основная" : "Вторая") + " рука на месте"); return true; }
        return false;
    }
    private void handDragged(double mx, double my, int w, int h) {
        Module m = hm();
        double dx = (mx - hx) / w * 2.2, dy = (my - hy) / h * 1.6; hx = mx; hy = my;
        var sx = m.s(k("x")); var sy = m.s(k("y"));
        double side = handTab == 0 ? 1 : -1;
        sx.num = Math.max(sx.min, Math.min(sx.max, sx.num + dx * side));
        sy.num = Math.max(sy.min, Math.min(sy.max, sy.num - dy));
    }
    private boolean handScroll(double mx, double my, double v, int w, int h) {
        int side = handAt(mx, my, w, h); if (side < 0) return false;
        handTab = side; Module m = hm(); if (!m.on()) m.set(true);
        var sc = m.s(k("scale")); sc.num = Math.max(sc.min, Math.min(sc.max, Math.round((sc.num + (v > 0 ? 0.05 : -0.05)) * 100) / 100.0));
        Modules.save(); return true;
    }

    // ---------------- В чате: то же самое, поверх чата ----------------
    private static final HudEditor CHAT = new HudEditor();
    private static boolean chatWasDown; private static long handArmed;
    /** Рисуется поверх открытого чата (если включено «Редактор в чате»). */
    public static void chatRender(Gx gx, int mx0, int my0) {
        if (!Modules.on("chat_editor")) return;
        float K = HudLayout.K; gx.k = K; gx.push(K);
        try {
            int mx = (int) (mx0 / K), my = (int) (my0 / K), w = gx.w(), h = gx.h();
            long now = System.currentTimeMillis();
            for (HudLayout.El e : HudLayout.ALL.values()) {
                if (now - e.seen > 1500 && e != CHAT.drag) continue;
                boolean hov = e == CHAT.drag || (mx >= e.x && mx < e.x + e.w && my >= e.y && my < e.y + e.h);
                if (!hov) continue;
                int c = 0xFF7C5CFF;
                gx.fill(e.x - 1, e.y - 1, e.x + e.w + 1, e.y, c); gx.fill(e.x - 1, e.y + e.h, e.x + e.w + 1, e.y + e.h + 1, c);
                gx.fill(e.x - 1, e.y, e.x, e.y + e.h, c); gx.fill(e.x + e.w, e.y, e.x + e.w + 1, e.y + e.h, c);
            }
            CHAT.handBar(gx, mx, my, h - 46);
            ViewModel.render(gx, mx, my, handTab);
            // перетаскивание: следим за кнопкой мыши сами
            boolean down = Mc.mouseDown(0);
            if (down && ViewModel.dragging()) ViewModel.drag(mx, handTab);
            else if (!down && ViewModel.dragging()) ViewModel.release();
            if (down && (CHAT.handDrag || CHAT.drag != null)) {
                if (CHAT.handDrag) CHAT.handDragged(mx, my, w, h); else CHAT.dragged(mx0, my0, (int) (w * K), (int) (h * K));
            } else if (!down && chatWasDown) { if (CHAT.handDrag) { CHAT.handDrag = false; Modules.save(); } CHAT.released(); }
            chatWasDown = down;
        } finally { gx.pop(); }
    }
    /** Клик в чате: true — съели (плашка или рука). Строку ввода снизу не трогаем. */
    public static boolean chatClick(double mx0, double my0, int button, int sw0, int sh0) {
        if (!Modules.on("chat_editor")) return false;
        double mx = mx0 / HudLayout.K, my = my0 / HudLayout.K; int w = (int) (sw0 / HudLayout.K), h = (int) (sh0 / HudLayout.K);
        if (my0 > sh0 - 16) return false;
        if (ViewModel.click(mx, my, button, handTab)) { chatWasDown = true; return true; }
        if (CHAT.at(mx, my) != null) { CHAT.click(mx0, my0, button); chatWasDown = true; return true; }
        // слева снизу — сообщения чата: туда кликают по ссылкам, вторую руку там не ловим
        if (handAt(mx, my, w, h) == 1 && mx0 < 340) return false;
        if (CHAT.handClick(mx, my, button, w, h)) { chatWasDown = true; handArmed = System.currentTimeMillis(); return true; }
        return false;
    }
    public static boolean chatScroll(double mx0, double my0, double v, int sw0, int sh0) {
        if (!Modules.on("chat_editor")) return false;
        double mx = mx0 / HudLayout.K, my = my0 / HudLayout.K; int w = (int) (sw0 / HudLayout.K), h = (int) (sh0 / HudLayout.K);
        if (ViewModel.over(mx, my)) return true;
        if (CHAT.at(mx, my) != null) return CHAT.scrolled(mx0, my0, v);
        if (handAt(mx, my, w, h) == 1 && mx0 < 340) return false; // колесо над чатом — листает чат
        if (System.currentTimeMillis() - handArmed > 8000) return false; // размер руки — только после клика по руке
        handArmed = System.currentTimeMillis();
        return CHAT.handScroll(mx, my, v, w, h);
    }

    /** Показывать все плашки, даже выключенные (как «призраки»). */
    public static boolean showAll = true;
    private final java.util.List<HudLayout.El> ghosts = new java.util.ArrayList<>();
    private static Module module(String id) {
        String mid = switch (id) { case "armor" -> "armor_hud"; case "inventory" -> "inventory_hud"; case "music_card" -> "launcher_music"; default -> id; };
        try { return Modules.get(mid); } catch (Throwable e) { return null; }
    }
    private HudLayout.El at(double mx, double my) {
        long now = System.currentTimeMillis(); HudLayout.El best = null;
        for (HudLayout.El e : HudLayout.ALL.values())
            if ((now - e.seen < 1500 || ghosts.contains(e)) && mx >= e.x && mx < e.x + e.w && my >= e.y && my < e.y + e.h) best = e;
        return best;
    }

    public boolean click(double mx0, double my0, int button) {
        double mx = mx0 / HudLayout.K, my = my0 / HudLayout.K;
        HudLayout.El e = at(mx, my);
        if (e == null) { handClick(mx, my, button, (int) (Mc.guiW() / HudLayout.K), (int) (Mc.guiH() / HudLayout.K)); return true; }
        if (button == 2) { HudLayout.reset(e); HudLayout.save(); return true; }
        if (button == 1) { openPlateSettings(e.id); return true; }
        drag = e; offX = (int) mx - e.x; offY = (int) my - e.y;
        return true;
    }

    public void dragged(double mx0, double my0, int sw0, int sh0) {
        double mx = mx0 / HudLayout.K, my = my0 / HudLayout.K; int sw = (int) (sw0 / HudLayout.K), sh = (int) (sh0 / HudLayout.K);
        if (handDrag) { handDragged(mx, my, sw, sh); return; }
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
        if (e == null && v != 0) { handScroll(mx0 / HudLayout.K, my0 / HudLayout.K, v, (int) (Mc.guiW() / HudLayout.K), (int) (Mc.guiH() / HudLayout.K)); return true; }
        if (e == null || v == 0) return true;
        e.s = Math.max(0.4f, Math.min(2.5f, Math.round((e.s + (v > 0 ? 0.05f : -0.05f)) * 100) / 100f));
        HudLayout.save();
        return true;
    }

    public void released() { if (handDrag) { handDrag = false; Modules.save(); } if (drag != null) { drag = null; HudLayout.save(); } }

    public boolean key(int key) {
        if (key == 65) { showAll = !showAll; return true; }
        if (key == 82) { HudLayout.resetAll(); Mc.notify("HUD вернулся на места по умолчанию"); return true; }
        return false;
    }
}
