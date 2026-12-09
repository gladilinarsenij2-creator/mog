package dev.mog.client.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;

/**
 * «Студия визуалов»: все модули сразу (поиск + категории) слева, живой предпросмотр в центре
 * (окно в настоящую игру или схема HUD), настройки выбранного модуля справа с точными числами.
 * Вторая вкладка — профили: 12 встроенных и свои (применить, сохранить, создать, переименовать,
 * дублировать, импорт/экспорт кода, удаление с подтверждением).
 */
public final class StudioGui {
    private final Runnable back;
    public StudioGui(Runnable back) { this.back = back; }

    // ---------- состояние (живёт между открытиями меню) ----------
    private static boolean profilesTab, menuTab = true;
    static Module sel;
    private static int catF = -1; // -1 — все категории
    static String query = "";
    static int focus; // 0 — нет, 1 — поиск, 2 — переименование, 3 — имя нового профиля
    private static String input = "";
    private static boolean schema; // центр: false — игра, true — схема HUD
    private static double lScroll, rScroll;
    private static int profSel = 0; // >=0 — встроенный, <0 — свой: -(индекс+1)
    private static String confirmKey; private static long confirmAt;
    private static Slider drag;
    private static boolean dirtyCache; private static long dirtyAt;

    record Slider(int x, int w, double min, double max, double step, DoubleConsumer set) {
        void at(double mx) { double t = Math.max(0, Math.min(1, (mx - x) / Math.max(1.0, w))); double v = min + t * (max - min); v = Math.round(v / step) * step; set.accept(Math.max(min, Math.min(max, v))); }
    }
    record Hit(int x, int y, int w, int h, IntConsumer click, Slider slider) {}
    final List<Hit> hits = new ArrayList<>();
    void hit(int x, int y, int w, int h, IntConsumer c) { hits.add(new Hit(x, y, w, h, c, null)); }

    // ---------- цвета ----------
    static final int BG = 0xF00E0D13, CARD = 0xFF16151D, CARD2 = 0xFF1C1B24, TXT = PulseGui.TXT, DIM = 0xFF8A879C, MUTED = 0xFF5D5A70,
        LINE = 0x18FFFFFF, ON = 0xFF4ADE80, OFF = 0xFF3A3946, RED = 0xFFF05252;
    static int acc() { return Plates.ACC; }
    static int alpha(int c, int a) { return (a << 24) | (c & 0xFFFFFF); }
    static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    // ---------- геометрия ----------
    int W, H, lx, lw, cx, cw, rx, rw, top, bot;
    /** Студия рассчитана минимум на 640×360 «точек»; на мелком окне/крупном масштабе интерфейса всё уменьшаем целиком. */
    private static float sc = 1f;
    private void layout(Gx g) {
        sc = Math.min(1f, Math.min(g.w() / 640f, g.h() / 360f));
        W = (int) (g.w() / sc); H = (int) (g.h() / sc);
        lw = Math.max(120, Math.min(158, W / 4)); rw = Math.max(150, Math.min(190, W * 3 / 10));
        lx = 8; rx = W - 8 - rw; cx = lx + lw + 8; cw = Math.max(60, rx - 8 - cx);
        top = 38; bot = H - 20;
    }

    // ---------- данные ----------
    private static List<Module> modules() {
        List<Module> out = new ArrayList<>();
        String q = query.toLowerCase(Locale.ROOT).trim();
        for (Module m : Modules.ALL) {
            if (catF >= 0 && m.cat.ordinal() != catF) continue;
            if (!q.isEmpty() && !(m.name.toLowerCase(Locale.ROOT).contains(q) || m.desc.toLowerCase(Locale.ROOT).contains(q) || m.id.contains(q))) continue;
            out.add(m);
        }
        return out;
    }
    private static Module moduleForEl(String elId) {
        for (Module m : Modules.ALL) { HudLayout.El e = HudLayout.forModule(m.id); if (e != null && e.id.equals(elId)) return m; }
        return null;
    }
    static String fmt(double v, double step) {
        if (step >= 1) return "" + (int) Math.round(v);
        if (step >= 0.1 - 1e-9) return String.format(Locale.ROOT, "%.1f", v);
        return String.format(Locale.ROOT, "%.2f", v);
    }
    private static boolean dirty() { long now = System.currentTimeMillis(); if (now - dirtyAt > 1000) { dirtyAt = now; try { dirtyCache = Modules.dirty(); } catch (Throwable e) { dirtyCache = false; } } return dirtyCache; }
    private static boolean confirmed(String key) {
        long now = System.currentTimeMillis();
        if (key.equals(confirmKey) && now - confirmAt < 4000) { confirmKey = null; return true; }
        confirmKey = key; confirmAt = now; return false;
    }
    private static boolean asking(String key) { return key.equals(confirmKey) && System.currentTimeMillis() - confirmAt < 4000; }

    // ================= отрисовка =================
    public void render(Gx g, int mx0, int my0) {
        layout(g); hits.clear();
        int mx = (int) (mx0 / sc), my = (int) (my0 / sc);
        boolean scaled = sc < 0.999f;
        if (scaled) g.pushAt(0, 0, sc);
        try { draw(g, mx, my); } finally { if (scaled) g.pop(); }
    }
    private void draw(Gx g, int mx, int my) {
        if (sel == null && !Modules.ALL.isEmpty()) sel = Modules.ALL.get(0);
        if (menuTab && !profilesTab) { // меню как в макете Figma: одно окно, без отдельной шапки и подсказок
            MenuView.draw(this, g, mx, my);
            if (MenuView.drop != null) MenuView.dropDraw(this, g, mx, my);
            if (AiChat.open) { int W = 250; AiChat.panel(g, mx, my, MenuView.winRight - W - 6, top + 30, W, bot - top - 36, TXT, DIM, acc()); }
            return;
        }
        header(g, mx, my);
        if (profilesTab) { profilesLeft(g, mx, my); profileCenter(g, mx, my); profileRight(g, mx, my); }
        else if (menuTab) { MenuView.draw(this, g, mx, my); }
        else { left(g, mx, my); center(g, mx, my); right(g, mx, my); }
        if (MenuView.drop != null) MenuView.dropDraw(this, g, mx, my);
        footer(g);
    }

    void panel(Gx g, int x, int y, int w, int h) { g.round(x, y, w, h, BG); }
    void outline(Gx g, int x, int y, int w, int h, int c) { g.fill(x, y, x + w, y + 1, c); g.fill(x, y + h - 1, x + w, y + h, c); g.fill(x, y, x + 1, y + h, c); g.fill(x + w - 1, y, x + w, y + h, c); }
    private void button(Gx g, int x, int y, int w, String t, int mx, int my, boolean primary, IntConsumer c) {
        boolean h = in(mx, my, x, y, w, 16);
        g.round(x, y, w, 16, primary ? (h ? alpha(acc(), 0xFF) : alpha(acc(), 0xD0)) : (h ? 0xFF2A2934 : CARD2));
        g.center(t, x + w / 2, y + 4, primary ? 0xFFFFFFFF : TXT);
        hit(x, y, w, 16, c);
    }

    private void header(Gx g, int mx, int my) {
        panel(g, 8, 8, W - 16, 24);
        g.image("textures/gui/logo.png", 15, 12, 14, 14, 0, 0, 64, 64, 64, 64);
        g.textB("Студия визуалов", 34, 16, TXT);
        int x = 34 + g.widthB("Студия визуалов") + 8;
        String crumb = "/  " + (profilesTab ? "Профили" : menuTab ? MenuView.catTitle() : sel != null ? sel.name : "");
        g.text(Plates.fit(g, crumb, Math.max(40, W / 2 - x - 60)), x, 16, MUTED);
        // вкладки
        String[] tabs = { "Меню", "Студия", "Профили" };
        int tx = W / 2 - 80;
        for (int i = 0; i < 3; i++) {
            int tw = g.width(tabs[i]) + 16; int cur = profilesTab ? 2 : menuTab ? 0 : 1; boolean act = cur == i, h = in(mx, my, tx, 12, tw, 16);
            g.round(tx, 12, tw, 16, act ? acc() : h ? 0xFF24232D : CARD);
            g.center(tabs[i], tx + tw / 2, 16, act ? 0xFFFFFFFF : DIM);
            final int t = i; hit(tx, 12, tw, 16, b -> setTab(t));
            tx += tw + 4;
        }
        // текущий профиль и «несохранено»
        String act = Modules.activeConfig + (dirty() ? "  •  изменён" : "");
        int aw = g.width(act) + 14, ax = W - 8 - 22 - aw - 6;
        g.round(ax, 12, aw, 16, CARD); g.text(act, ax + 7, 16, dirty() ? 0xFFFDE68A : DIM);
        hit(ax, 12, aw, 16, b -> setTab(2));
        boolean ch = in(mx, my, W - 30, 12, 16, 16);
        g.round(W - 30, 12, 16, 16, ch ? 0xFF2A2934 : CARD); Icons.draw(g, "close", W - 26, 16, ch ? TXT : DIM);
        hit(W - 30, 12, 16, 16, b -> back.run());
    }

    static void setTab(int t) { profilesTab = t == 2; menuTab = t == 0; focus = 0; lScroll = 0; rScroll = 0; MenuView.drop = null; }
    static void openStudio(Module m) { sel = m; setTab(1); }
    private void footer(Gx g) {
        String t = MenuView.binding != null ? "Нажми клавишу для «" + MenuView.binding.name + "»  ·  Del — убрать  ·  Esc — отмена"
            : focus > 0 ? "Enter — готово  ·  Esc — отмена"
            : menuTab && !profilesTab ? "Печатай — поиск по модулям и настройкам  ·  нажми на название — свернуть, ПКМ — в студию  ·  звёздочка — в избранное  ·  Tab — дальше  ·  Esc — закрыть"
            : profilesTab ? "Встроенный профиль применяется поверх твоих настроек и ничего не перезаписывает  ·  Tab — модули  ·  Esc — назад"
            : "↑↓ — модуль  ·  точка справа — вкл/выкл  ·  колёсико — прокрутка  ·  Tab — профили  ·  Esc — назад";
        g.textS(Plates.fit(g, t, W - 20), W / 2 - Math.min(g.width(t), W - 20) / 2, H - 14, 0xFFB9B5CC);
    }

    // ---------- слева: поиск, категории, все модули ----------
    private void left(Gx g, int mx, int my) {
        panel(g, lx, top, lw, bot - top);
        int y = top + 6;
        boolean sf = focus == 1;
        g.round(lx + 6, y, lw - 12, 16, sf ? 0xFF22212B : CARD);
        if (sf) outline(g, lx + 6, y, lw - 12, 16, alpha(acc(), 0x90));
        Icons.draw(g, "search", lx + 11, y + 4, sf ? TXT : DIM);
        String qt = query.isEmpty() && !sf ? "Поиск по " + Modules.ALL.size() + " модулям" : query + (sf && (System.currentTimeMillis() / 500) % 2 == 0 ? "_" : "");
        g.text(Plates.fit(g, qt, lw - 34), lx + 23, y + 4, query.isEmpty() && !sf ? MUTED : TXT);
        hit(lx + 6, y, lw - 12, 16, b -> { focus = 1; if (b == 1) query = ""; });
        y += 21;
        // категории
        String[] cats = { "Все", Module.Cat.VISUALS.title, Module.Cat.HUD.title, Module.Cat.UTILITIES.title };
        int xx = lx + 6;
        for (int i = 0; i < 4; i++) {
            int cwid = g.width(cats[i]) + 10;
            if (xx + cwid > lx + lw - 6) { xx = lx + 6; y += 15; }
            boolean act = catF == i - 1, h = in(mx, my, xx, y, cwid, 13);
            g.round(xx, y, cwid, 13, act ? alpha(acc(), 0x40) : h ? 0xFF22212B : CARD);
            g.text(cats[i], xx + 5, y + 3, act ? TXT : DIM);
            final int c = i - 1; hit(xx, y, cwid, 13, b -> { catF = c; lScroll = 0; });
            xx += cwid + 4;
        }
        y += 18;
        int listTop = y, listBot = bot - 4;
        List<Module> list = modules();
        int rowH = 15, total = 0;
        Module.Cat lastCat = null;
        for (Module m : list) { if (catF < 0 && m.cat != lastCat) { total += 13; lastCat = m.cat; } total += rowH; }
        lScroll = Math.max(0, Math.min(lScroll, Math.max(0, total - (listBot - listTop))));
        g.scissor(lx, listTop, lx + lw, listBot);
        int yy = listTop - (int) lScroll; lastCat = null;
        for (Module m : list) {
            if (catF < 0 && m.cat != lastCat) {
                lastCat = m.cat;
                if (yy > listTop - 13 && yy < listBot) { g.text(m.cat.title.toUpperCase(Locale.ROOT), lx + 10, yy + 3, MUTED); g.fill(lx + 10 + g.width(m.cat.title.toUpperCase(Locale.ROOT)) + 4, yy + 7, lx + lw - 8, yy + 8, LINE); }
                yy += 13;
            }
            if (yy + rowH > listTop && yy < listBot) {
                boolean act = m == sel, h = in(mx, my, lx + 4, yy, lw - 8, rowH - 1) && my >= listTop && my < listBot;
                if (act || h) g.round(lx + 4, yy, lw - 8, rowH - 1, act ? CARD2 : 0xFF141319);
                if (act) g.fill(lx + 4, yy + 3, lx + 6, yy + rowH - 4, acc());
                boolean on = m.on();
                boolean hud = HudLayout.forModule(m.id) != null;
                int nameW = lw - 34 - (hud ? 20 : 0);
                g.text(Plates.fit(g, m.name, nameW), lx + 11, yy + 4, act ? TXT : on ? 0xFFCFCBE0 : DIM);
                if (hud) { int hx = lx + lw - 42; g.round(hx, yy + 3, 18, 9, 0xFF24232D); g.text("HUD", hx + 2, yy + 4, MUTED); }
                int dx = lx + lw - 18;
                if (m.action != null) g.text(">", dx + 1, yy + 3, DIM);
                else { boolean dh = in(mx, my, dx - 4, yy, 14, rowH - 1); g.round(dx, yy + 4, 6, 6, on ? ON : dh ? 0xFF6B6880 : OFF); }
                final Module mm = m; final int ry = yy;
                if (ry >= listTop - 2 && ry + rowH <= listBot + 2) hit(lx + 4, ry, lw - 8, rowH - 1, b -> {
                    if (mm.action == null && in(lastMx, lastMy, lx + lw - 22, ry, 18, rowH)) { mm.toggle(); Modules.save(); }
                    else { if (sel != mm) rScroll = 0; sel = mm; if (b == 1 && mm.action == null) { mm.toggle(); Modules.save(); } }
                });
            }
            yy += rowH;
        }
        g.unscissor();
        if (list.isEmpty()) g.center("Ничего не нашлось", lx + lw / 2, listTop + 20, DIM);
        scrollbar(g, lx + lw - 3, listTop, listBot, total, lScroll);
    }
    private static double lastMx, lastMy;

    void scrollbar(Gx g, int x, int t, int b, int total, double sc) {
        int vis = b - t; if (total <= vis) return;
        int bh = Math.max(14, vis * vis / total), by = t + (int) ((vis - bh) * (sc / (total - vis)));
        g.fill(x, by, x + 2, by + bh, 0x50FFFFFF);
    }

    // ---------- центр: живой предпросмотр ----------
    private void center(Gx g, int mx, int my) {
        int ch = bot - top;
        // рамка «окна» в игру: фон не заливаем — видно настоящую игру с эффектами
        outline(g, cx, top, cw, ch, 0x30FFFFFF);
        g.grad(cx + 1, top + 1, cx + cw - 1, top + 3, alpha(acc(), 0xB0), alpha(acc(), 0x00));
        // переключатель «Игра / Схема HUD»
        String[] seg = { "Игра", "Схема HUD" };
        int sw0 = g.width(seg[0]) + 16, sw1 = g.width(seg[1]) + 16, sx = cx + cw - 8 - sw0 - sw1 - 2;
        g.round(sx - 2, top + 6, sw0 + sw1 + 6, 18, 0xE0101015);
        for (int i = 0; i < 2; i++) {
            int bx = i == 0 ? sx : sx + sw0 + 2, bw = i == 0 ? sw0 : sw1; boolean act = schema == (i == 1);
            g.round(bx, top + 8, bw, 14, act ? acc() : in(mx, my, bx, top + 8, bw, 14) ? 0xFF2A2934 : 0x00000000);
            g.center(seg[i], bx + bw / 2, top + 11, act ? 0xFFFFFFFF : DIM);
            final boolean s = i == 1; hit(bx, top + 8, bw, 14, b -> schema = s);
        }
        if (schema) schemaView(g, mx, my, cx + 8, top + 30, cw - 16, ch - 92, null);
        else {
            String t1 = "Живой предпросмотр", t2 = sel == null ? "" : sel.on() ? "«" + sel.name + "» включён — изменения видно сразу" : "«" + sel.name + "» выключен";
            int bw = Math.min(cw - 16, Math.max(g.width(t1), g.width(t2)) + 14);
            g.round(cx + 8, top + 30, bw, 28, 0xD0101015);
            g.text(t1, cx + 15, top + 34, TXT);
            g.text(Plates.fit(g, t2, bw - 14), cx + 15, top + 45, sel != null && sel.on() ? ON : DIM);
        }
        // низ центра: описание выбранного модуля
        if (sel != null) {
            List<String> lines = wrap(g, sel.desc, cw - 28);
            int lh = Math.min(3, lines.size()) * 10 + 8, by = bot - lh - 6;
            g.round(cx + 8, by, cw - 16, lh, 0xD0101015);
            for (int i = 0; i < Math.min(3, lines.size()); i++) g.text(lines.get(i), cx + 14, by + 5 + i * 10, 0xFFCFCBE0);
        }
        // подсветка плашки выбранного модуля прямо в игре (поверх всего)
        if (!schema && sel != null) {
            HudLayout.El e = HudLayout.forModule(sel.id);
            int sw = HudLayout.screenW(), sh = HudLayout.screenH();
            if (e != null && sw > 0 && System.currentTimeMillis() - e.seen < 1500) {
                int x = e.x * W / sw, y = e.y * H / sh, w = Math.max(4, e.w * W / sw), h = Math.max(4, e.h * H / sh);
                long t = System.currentTimeMillis(); int a = 0x90 + (int) (0x50 * Math.sin(t / 250.0));
                outline(g, x - 2, y - 2, w + 4, h + 4, alpha(acc(), a));
                String tag = e.title + "  ·  " + String.format(Locale.ROOT, "%.2f×", e.s);
                int tw = g.width(tag) + 8, ty = y - 14 < top ? y + h + 4 : y - 14;
                g.round(Math.min(x, W - tw - 2), ty, tw, 11, acc()); g.text(tag, Math.min(x, W - tw - 2) + 4, ty + 2, 0xFFFFFFFF);
            }
        }
    }

    /** Схема экрана: где стоят плашки HUD. prof != null — раскладка профиля (по якорям), иначе — настоящие места. */
    private void schemaView(Gx g, int mx, int my, int x0, int y0, int aw, int ah, Properties prof) {
        int sw = Math.max(1, HudLayout.screenW()), sh = Math.max(1, HudLayout.screenH());
        if (HudLayout.screenW() <= 0) { sw = 16; sh = 9; }
        double k = Math.min(aw / (double) sw, ah / (double) sh);
        int w = (int) (sw * k), h = (int) (sh * k), x = x0 + (aw - w) / 2, y = y0 + (ah - h) / 2;
        g.round(x, y, w, h, 0xE6101015); outline(g, x, y, w, h, 0x30FFFFFF);
        g.fill(x + w / 2, y + 2, x + w / 2 + 1, y + h - 2, 0x0CFFFFFF); g.fill(x + 2, y + h / 2, x + w - 2, y + h / 2 + 1, 0x0CFFFFFF);
        if (prof == null) {
            long now = System.currentTimeMillis();
            HudLayout.El selEl = sel == null ? null : HudLayout.forModule(sel.id);
            for (HudLayout.El e : HudLayout.ALL.values()) {
                if (e.w <= 0 || now - e.seen > 3000) continue;
                int bx = x + (int) (e.x * k), by = y + (int) (e.y * k), bw = Math.max(3, (int) (e.w * k)), bh = Math.max(3, (int) (e.h * k));
                boolean s = e == selEl, hv = in(mx, my, bx, by, bw, bh);
                g.fill(bx, by, bx + bw, by + bh, s ? alpha(acc(), 0x90) : hv ? 0x50FFFFFF : 0x30FFFFFF);
                outline(g, bx, by, bw, bh, s ? acc() : 0x40FFFFFF);
                if (bw > g.width(e.title) + 4 && bh >= 10) g.text(e.title, bx + 2, by + 2, s ? 0xFFFFFFFF : 0xFFCFCBE0);
                final HudLayout.El ee = e; hit(bx, by, bw, bh, b -> { Module m = moduleForEl(ee.id); if (m != null) { sel = m; rScroll = 0; } });
            }
            if (selEl != null && selEl.w > 0) {
                String info = selEl.title + ":  x " + selEl.x + "  y " + selEl.y + "  ·  " + selEl.w + "×" + selEl.h + "  ·  " + String.format(Locale.ROOT, "%.2f×", selEl.s) + "  ·  " + (selEl.custom ? "своё место" : "якорь " + selEl.a);
                g.text(Plates.fit(g, info, aw), x0, y + h + 4, DIM);
            } else g.text("Видны плашки, которые сейчас на экране. Нажми на плашку — откроются её настройки", x0, y + h + 4, MUTED);
        } else {
            // раскладка профиля: стопки у якорей с его отступом и интервалом
            double margin = num(prof, "hud_style.margin", 6), gap = num(prof, "hud_style.gap", 4), hs = num(prof, "hud_size.scale", 1);
            int[] cur = new int[9];
            for (HudLayout.El e : HudLayout.ALL.values()) {
                Module m = moduleForEl(e.id);
                if (m == null || !Boolean.parseBoolean(Profiles.value(prof, m.id + ".on"))) continue;
                String v = prof.getProperty("hud." + e.id, HudLayout.encode(e));
                String[] s = v.split(",");
                HudLayout.A a; float es;
                try { a = HudLayout.A.valueOf(s[0]); es = Float.parseFloat(s[3]); } catch (Exception ex) { a = e.defA; es = 1f; }
                double ew = (e.w > 0 ? e.w / Math.max(0.01, e.s) : 70) * es * hs / Math.max(0.3, Modules.hudScale()), eh = (e.h > 0 ? e.h / Math.max(0.01, e.s) : 22) * es * hs / Math.max(0.3, Modules.hudScale());
                double ex, ey; int ai = a.ordinal();
                switch (a) {
                    case TL -> { ex = margin; ey = margin + cur[ai]; cur[ai] += (int) (eh + gap); }
                    case TR -> { ex = sw - margin - ew; ey = margin + cur[ai]; cur[ai] += (int) (eh + gap); }
                    case ML -> { ex = margin; ey = sh / 2.0 - 10 + cur[ai]; cur[ai] += (int) (eh + gap); }
                    case MR -> { ex = sw - margin - ew; ey = sh / 2.0 - 10 + cur[ai]; cur[ai] += (int) (eh + gap); }
                    case BL -> { ex = margin; ey = sh - margin - eh - cur[ai]; cur[ai] += (int) (eh + gap); }
                    case BR -> { ex = sw - margin - ew; ey = sh - margin - eh - cur[ai]; cur[ai] += (int) (eh + gap); }
                    case TC -> { ex = sw / 2.0 - ew / 2; ey = margin; }
                    case BC -> { ex = sw / 2.0 - ew / 2 + Integer.parseInt(s.length > 1 ? s[1] : "0"); ey = sh - eh - 30; }
                    default -> { ex = sw / 2.0 + Integer.parseInt(s.length > 1 ? s[1] : "0"); ey = sh / 2.0 + Integer.parseInt(s.length > 2 ? s[2] : "0"); }
                }
                int bx = x + (int) (ex * k), by = y + (int) (ey * k), bw = Math.max(3, (int) (ew * k)), bh = Math.max(3, (int) (eh * k));
                int accent = accentOf(prof);
                g.fill(bx, by, bx + bw, by + bh, alpha(accent, 0x55)); outline(g, bx, by, bw, bh, alpha(accent, 0xC0));
                if (bw > g.width(e.title) + 4 && bh >= 10) g.text(e.title, bx + 2, by + 2, 0xFFFFFFFF);
            }
        }
    }
    private static double num(Properties p, String k, double d) { try { return Double.parseDouble(Profiles.value(p, k)); } catch (Exception e) { return d; } }
    static final int[] ACCENTS = { 0xFF8B5CF6, 0xFFEC4899, 0xFF22D3EE, 0xFFEF4444, 0xFF22C55E, 0xFFF97316, 0xFFE5E7EB };
    private static int accentOf(Properties p) { try { return ACCENTS[Integer.parseInt(Profiles.value(p, "client_color.color"))]; } catch (Exception e) { return ACCENTS[0]; } }

    // ---------- справа: настройки выбранного модуля ----------
    private void right(Gx g, int mx, int my) {
        panel(g, rx, top, rw, bot - top);
        if (sel == null) return;
        Module m = sel;
        int x = rx + 8, w = rw - 16;
        g.textB(Plates.fitB(g, m.name, w - 10), x, top + 8, TXT);
        g.text(m.cat.title, x, top + 19, MUTED);
        int y0 = top + 32;
        g.scissor(rx, y0, rx + rw, bot - 2);
        int y = y0 - (int) rScroll;
        // включение
        if (m.action == null) {
            boolean on = m.on(), h = in(mx, my, x, y, w, 20);
            g.round(x, y, w, 20, h ? 0xFF22212B : CARD);
            g.text("Включён в игре", x + 7, y + 6, TXT);
            int tx = x + w - 28; g.round(tx, y + 5, 22, 10, on ? acc() : 0xFF2A2934); g.round(on ? tx + 13 : tx + 1, y + 6, 8, 8, on ? 0xFFFFFFFF : 0xFF5D5A70);
            if (visibleY(y)) hit(x, y, w, 20, b -> { m.toggle(); Modules.save(); });
        } else {
            boolean h = in(mx, my, x, y, w, 20);
            g.round(x, y, w, 20, h ? alpha(acc(), 0xFF) : alpha(acc(), 0xC0)); g.center("Открыть", x + w / 2, y + 6, 0xFFFFFFFF);
            hit(x, y, w, 20, b -> m.action.run());
        }
        y += 26;
        if (!m.settings.isEmpty()) { y = section(g, "НАСТРОЙКИ", x, y, w); for (Setting s : m.settings) y = setting(g, s, x, y, w, mx, my); }
        HudLayout.El e = HudLayout.forModule(m.id);
        if (e != null) y = hudElement(g, e, x, y, w, mx, my);
        if (e != null || m.cat == Module.Cat.HUD) y = hudGlobal(g, x, y, w, mx, my);
        g.unscissor();
        int total = y + (int) rScroll - y0 + 6;
        rScroll = Math.max(0, Math.min(rScroll, Math.max(0, total - (bot - 2 - y0))));
        scrollbar(g, rx + rw - 3, y0, bot - 2, total, rScroll);
    }
    private int section(Gx g, String t, int x, int y, int w) { g.text(t, x, y + 2, MUTED); g.fill(x + g.width(t) + 5, y + 6, x + w, y + 7, LINE); return y + 14; }

    int visTop = -1;
    boolean visibleY(int y) { return y > (visTop >= 0 ? visTop : top + 20) && y < bot; }
    int setting(Gx g, Setting s, int x, int y, int w, int mx, int my) {
        switch (s.type) {
            case BOOL -> {
                boolean h = in(mx, my, x, y, w, 15);
                g.text(Plates.fit(g, s.name, w - 18), x, y + 4, h ? TXT : 0xFFCFCBE0);
                g.round(x + w - 11, y + 2, 11, 11, s.bool ? acc() : 0xFF2A2934); if (s.bool) Icons.draw(g, "check", x + w - 10, y + 3, 0xFFFFFFFF);
                if (visibleY(y)) hit(x, y, w, 15, b -> { s.bool = !s.bool; s.changed(); Modules.save(); });
                return y + 17;
            }
            case MODE -> {
                g.text(Plates.fit(g, s.name, w), x, y + 1, 0xFFCFCBE0);
                y += 12; int xx = x;
                for (int i = 0; i < s.modes.length; i++) {
                    String t = s.modes[i]; int cwid = Math.min(w, g.width(t) + 12);
                    if (xx + cwid > x + w) { xx = x; y += 16; }
                    boolean act = s.mode == i, h = in(mx, my, xx, y, cwid, 14);
                    g.round(xx, y, cwid, 14, act ? acc() : h ? 0xFF2A2934 : CARD);
                    g.text(Plates.fit(g, t, cwid - 8), xx + 6, y + 3, act ? 0xFFFFFFFF : DIM);
                    final int v = i; if (visibleY(y)) hit(xx, y, cwid, 14, b -> { s.mode = v; s.changed(); Modules.save(); });
                    xx += cwid + 3;
                }
                return y + 20;
            }
            default -> {
                return slider(g, s.name, s.num, s.min, s.max, s.step, x, y, w, mx, my, v -> { s.num = v; s.changed(); }, fmt(s.num, s.step));
            }
        }
    }
    int slider(Gx g, String name, double v, double min, double max, double step, int x, int y, int w, int mx, int my, DoubleConsumer set, String shown) {
        g.text(Plates.fit(g, name, w - g.width(shown) - 6), x, y + 1, 0xFFCFCBE0);
        g.text(shown, x + w - g.width(shown), y + 1, acc());
        int ty = y + 14;
        g.round(x, ty, w, 4, 0xFF2A2934);
        int fx = x + (int) (w * Math.max(0, Math.min(1, (v - min) / (max - min))));
        g.round(x, ty, Math.max(4, fx - x), 4, acc());
        boolean h = in(mx, my, x - 2, ty - 5, w + 4, 14) || (drag != null && drag.x() == x && drag.w() == w && drag.min() == min && drag.max() == max);
        g.round(fx - 3, ty - 3, 7, 10, h ? 0xFFFFFFFF : 0xFFE6E4F0);
        Slider sl = new Slider(x, w, min, max, step, set);
        if (visibleY(y)) hits.add(new Hit(x - 3, ty - 6, w + 6, 16, null, sl));
        return y + 26;
    }

    private static final HudLayout.A[][] GRID = { { HudLayout.A.TL, HudLayout.A.TC, HudLayout.A.TR }, { HudLayout.A.ML, HudLayout.A.C, HudLayout.A.MR }, { HudLayout.A.BL, HudLayout.A.BC, HudLayout.A.BR } };
    private int hudElement(Gx g, HudLayout.El e, int x, int y, int w, int mx, int my) {
        y = section(g, "ПЛАШКА НА ЭКРАНЕ", x, y, w);
        // положение: якорь 3×3
        g.text("Положение", x, y + 1, 0xFFCFCBE0);
        String where = e.custom ? "своё место" : switch (e.a) { case TL -> "слева сверху"; case TC -> "сверху"; case TR -> "справа сверху"; case ML -> "слева"; case C -> "центр"; case MR -> "справа"; case BL -> "слева снизу"; case BC -> "снизу"; default -> "справа снизу"; };
        g.text(where, x + w - g.width(where), y + 1, acc());
        y += 12;
        int cwid = 18, chh = 11, gx0 = x;
        for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) {
            HudLayout.A a = GRID[r][c]; int bx = gx0 + c * (cwid + 2), by = y + r * (chh + 2);
            boolean act = e.a == a, h = in(mx, my, bx, by, cwid, chh);
            g.round(bx, by, cwid, chh, act ? acc() : h ? 0xFF2A2934 : CARD);
            if (visibleY(by)) hit(bx, by, cwid, chh, b -> { e.a = a; e.custom = false; e.dx = a == e.defA ? e.defDx : 0; e.dy = a == e.defA ? e.defDy : (a == HudLayout.A.BC ? 40 : 0); HudLayout.save(); });
        }
        // сдвиг X / Y
        int nx = gx0 + 3 * (cwid + 2) + 8, nw = x + w - nx;
        nudge(g, "X", e, true, nx, y, nw, mx, my);
        nudge(g, "Y", e, false, nx, y + 17, nw, mx, my);
        y += 3 * (chh + 2) + 6;
        y = slider(g, "Размер плашки", e.s, 0.4, 2.5, 0.05, x, y, w, mx, my, v -> { e.s = (float) v; HudLayout.save(); }, String.format(Locale.ROOT, "%.2f×", e.s));
        boolean rh = in(mx, my, x, y, w, 14);
        g.round(x, y, w, 14, rh ? 0xFF2A2934 : CARD); g.center("Сбросить место и размер", x + w / 2, y + 3, DIM);
        if (visibleY(y)) hit(x, y, w, 14, b -> { HudLayout.reset(e); HudLayout.save(); });
        return y + 22;
    }
    private int nudge(Gx g, String axis, HudLayout.El e, boolean isX, int x, int y, int w, int mx, int my) {
        int val = isX ? e.dx : e.dy;
        String v = axis + " " + (e.custom ? (val > 0 ? "+" : "") + val : "авто");
        g.text(v, x + 14, y + 3, e.custom ? TXT : DIM);
        for (int i = 0; i < 2; i++) {
            int bx = i == 0 ? x : x + w - 12; boolean h = in(mx, my, bx, y, 12, 13);
            g.round(bx, y, 12, 13, h ? 0xFF2A2934 : CARD); g.text(i == 0 ? "‹" : "›", bx + 4, y + 2, TXT);
            final int d = i == 0 ? -2 : 2;
            if (visibleY(y)) hit(bx, y, 12, 13, b -> {
                if (!e.custom) { if (e.w <= 0) return; HudLayout.place(e, e.x, e.y); }
                int step = b == 1 ? d * 5 : d;
                if (isX) e.dx += step; else e.dy += step;
                HudLayout.save();
            });
        }
        return y + 17;
    }
    private int hudGlobal(Gx g, int x, int y, int w, int mx, int my) {
        y = section(g, "ОБЩИЙ ВИД HUD", x, y, w);
        Module hs = Modules.get("hud_size"), st = Modules.get("hud_style"), cc = Modules.get("client_color");
        y = slider(g, "Масштаб всего HUD", hs.on() ? hs.s("scale").num : 1.0, 0.5, 1.0, 0.05, x, y, w, mx, my, v -> { hs.set(true); hs.s("scale").num = v; Modules.save(); }, String.format(Locale.ROOT, "%.2f×", hs.on() ? hs.s("scale").num : 1.0));
        y = slider(g, "Непрозрачность фона", st.s("alpha").num, 0, 100, 2, x, y, w, mx, my, v -> { st.set(true); st.s("alpha").num = v; Modules.save(); }, (int) st.s("alpha").num + " %");
        y = slider(g, "Отступ от края", st.s("margin").num, 0, 24, 1, x, y, w, mx, my, v -> { st.s("margin").num = v; Modules.save(); }, (int) st.s("margin").num + " px");
        y = slider(g, "Интервал между плашками", st.s("gap").num, 0, 16, 1, x, y, w, mx, my, v -> { st.s("gap").num = v; Modules.save(); }, (int) st.s("gap").num + " px");
        y = setting(g, st.s("border"), x, y, w, mx, my);
        g.text("Цветовой акцент", x, y + 1, 0xFFCFCBE0);
        String cn = cc.s("color").modeName(); g.text(cn, x + w - g.width(cn), y + 1, acc());
        y += 13;
        int n = ACCENTS.length, sz = Math.min(16, (w - (n - 1) * 4) / n);
        for (int i = 0; i < n; i++) {
            int bx = x + i * (sz + 4); boolean act = cc.on() && cc.s("color").mode == i, h = in(mx, my, bx, y, sz, sz);
            if (act || h) g.round(bx - 1, y - 1, sz + 2, sz + 2, act ? 0xFFFFFFFF : 0x80FFFFFF);
            g.round(bx, y, sz, sz, ACCENTS[i]);
            final int v = i; if (visibleY(y)) hit(bx, y, sz, sz, b -> { cc.set(true); cc.s("color").mode = v; Modules.save(); });
        }
        return y + sz + 8;
    }

    // ================= профили =================
    private void profilesLeft(Gx g, int mx, int my) {
        panel(g, lx, top, lw, bot - top);
        int y = top + 6;
        button(g, lx + 6, y, lw - 12, "+ Создать из текущих", mx, my, true, b -> { focus = 3; input = Modules.uniqueName("Мой профиль"); });
        y += 19;
        button(g, lx + 6, y, lw - 12, "Импорт кода из буфера", mx, my, false, b -> {
            String n = Modules.importCode(Mc.clip());
            if (n == null) Mc.notify("В буфере нет кода профиля (он начинается с HIT-)");
            else { Mc.notify("Добавлен профиль «" + n + "»"); selectUser(n); }
        });
        y += 22;
        int listTop = y, listBot = bot - 4;
        List<String[]> mine = Modules.configs();
        int total = 13 + Profiles.ALL.length * 15 + 6 + 13 + mine.size() * 15;
        lScroll = Math.max(0, Math.min(lScroll, Math.max(0, total - (listBot - listTop))));
        g.scissor(lx, listTop, lx + lw, listBot);
        int yy = listTop - (int) lScroll;
        g.text("ВСТРОЕННЫЕ  " + Profiles.ALL.length, lx + 10, yy + 3, MUTED); yy += 13;
        for (int i = 0; i < Profiles.ALL.length; i++) {
            boolean act = profSel == i, h = in(mx, my, lx + 4, yy, lw - 8, 14) && my >= listTop && my < listBot;
            if (act || h) g.round(lx + 4, yy, lw - 8, 14, act ? CARD2 : 0xFF141319);
            if (act) g.fill(lx + 4, yy + 3, lx + 6, yy + 11, acc());
            g.round(lx + 10, yy + 4, 6, 6, ACCENTS[accentIndex(Profiles.ALL[i].keys())]);
            g.text(Plates.fit(g, Profiles.ALL[i].name(), lw - 30), lx + 21, yy + 3, act ? TXT : 0xFFCFCBE0);
            final int v = i; final int ry = yy; if (ry >= listTop - 2 && ry + 14 <= listBot + 2) hit(lx + 4, ry, lw - 8, 14, b -> { profSel = v; confirmKey = null; focus = 0; });
            yy += 15;
        }
        yy += 6;
        g.text("МОИ ПРОФИЛИ  " + mine.size(), lx + 10, yy + 3, MUTED); yy += 13;
        for (int i = 0; i < mine.size(); i++) {
            String n = mine.get(i)[0];
            boolean act = profSel == -(i + 1), h = in(mx, my, lx + 4, yy, lw - 8, 14) && my >= listTop && my < listBot, cur = n.equals(Modules.activeConfig);
            if (act || h) g.round(lx + 4, yy, lw - 8, 14, act ? CARD2 : 0xFF141319);
            if (act) g.fill(lx + 4, yy + 3, lx + 6, yy + 11, acc());
            g.text(Plates.fit(g, n, lw - 52), lx + 11, yy + 3, act ? TXT : 0xFFCFCBE0);
            g.text(mine.get(i)[1], lx + lw - 12 - g.width(mine.get(i)[1]) - (cur ? 12 : 0), yy + 3, MUTED);
            if (cur) Icons.draw(g, "check", lx + lw - 18, yy + 3, ON);
            final int v = i; final int ry = yy; if (ry >= listTop - 2 && ry + 14 <= listBot + 2) hit(lx + 4, ry, lw - 8, 14, b -> { profSel = -(v + 1); confirmKey = null; focus = 0; });
            yy += 15;
        }
        g.unscissor();
        scrollbar(g, lx + lw - 3, listTop, listBot, total, lScroll);
    }
    private static int accentIndex(Properties p) { try { return Math.max(0, Math.min(ACCENTS.length - 1, Integer.parseInt(p.getProperty("client_color.color", "0")))); } catch (Exception e) { return 0; } }
    private static void selectUser(String n) { List<String[]> c = Modules.configs(); for (int i = 0; i < c.size(); i++) if (c.get(i)[0].equals(n)) profSel = -(i + 1); }
    private static String userName() { List<String[]> c = Modules.configs(); int i = -profSel - 1; return i >= 0 && i < c.size() ? c.get(i)[0] : null; }
    private static Properties profProps() {
        if (profSel >= 0) return Profiles.ALL[Math.min(profSel, Profiles.ALL.length - 1)].keys();
        String n = userName(); return n == null ? new Properties() : Modules.readConfig(n);
    }

    private void profileCenter(Gx g, int mx, int my) {
        int ch = bot - top;
        g.round(cx, top, cw, ch, 0xE00E0D13);
        Properties p = profProps();
        boolean builtin = profSel >= 0;
        String name = builtin ? Profiles.ALL[profSel].name() : userName();
        if (name == null) { g.center("Выбери профиль слева", cx + cw / 2, top + ch / 2, DIM); return; }
        int ac = accentOf(p);
        g.grad(cx, top, cx + cw, top + 3, alpha(ac, 0xE0), alpha(ac, 0x00));
        int x = cx + 12, y = top + 12;
        g.round(x, y, builtin ? 62 : 52, 11, alpha(ac, 0x40)); g.text(builtin ? "Встроенный" : "Ваш профиль", x + 4, y + 2, 0xFFFFFFFF);
        if (!builtin && name.equals(Modules.activeConfig)) { int bx = x + 58; g.round(bx, y, 50, 11, alpha(ON, 0x40)); g.text("Включён", bx + 6, y + 2, ON); }
        y += 16;
        if (focus == 2 && !builtin) {
            g.round(x - 2, y - 2, cw - 20, 16, 0xFF22212B); outline(g, x - 2, y - 2, cw - 20, 16, alpha(acc(), 0x90));
            g.text(input + ((System.currentTimeMillis() / 500) % 2 == 0 ? "_" : ""), x + 2, y + 2, TXT);
        } else g.textBig(Plates.fit(g, name, (int) ((cw - 24) / 1.6f)), x, y, TXT, 1.6f);
        y += 18;
        String tag = builtin ? Profiles.ALL[profSel].tagline() : "Сохранённый профиль: модули, их настройки и раскладка HUD";
        for (String l : wrap(g, tag, cw - 24)) { g.text(l, x, y, DIM); y += 10; }
        y += 6;
        // цифры профиля
        Map<String, String> sum = Profiles.summary(p);
        int colW = (cw - 24) / 2, i = 0;
        for (Map.Entry<String, String> en : sum.entrySet()) {
            int bx = x + (i % 2) * colW, by = y + (i / 2) * 22;
            g.round(bx, by, colW - 6, 19, CARD);
            g.text(Plates.fit(g, en.getKey(), colW - 16), bx + 6, by + 2, MUTED);
            g.text(Plates.fit(g, en.getValue(), colW - 16), bx + 6, by + 10, i == 4 ? ac : TXT);
            i++;
        }
        y += ((sum.size() + 1) / 2) * 22 + 4;
        // схема раскладки HUD этого профиля
        if (bot - y - 10 > 40) { g.text("Раскладка HUD (схема)", x, y, MUTED); y += 11; schemaView(g, mx, my, x, y, cw - 24, bot - y - 8, p); }
        // поле нового профиля
        if (focus == 3) {
            int bw = Math.min(cw - 40, 220), bx = cx + (cw - bw) / 2, by = top + ch / 2 - 30;
            g.round(bx, by, bw, 60, 0xFF16151D); outline(g, bx, by, bw, 60, alpha(acc(), 0x90));
            g.text("Имя нового профиля (из текущих настроек)", bx + 8, by + 8, DIM);
            g.round(bx + 8, by + 22, bw - 16, 16, 0xFF22212B);
            g.text(input + ((System.currentTimeMillis() / 500) % 2 == 0 ? "_" : ""), bx + 12, by + 26, TXT);
            g.text("Enter — создать  ·  Esc — отмена", bx + 8, by + 44, MUTED);
        }
    }

    private void profileRight(Gx g, int mx, int my) {
        panel(g, rx, top, rw, bot - top);
        int x = rx + 8, w = rw - 16, y = top + 8;
        g.textB("Действия", x, y, TXT); y += 16;
        if (profSel >= 0) {
            int i = profSel;
            button(g, x, y, w, "Применить", mx, my, true, b -> Profiles.apply(i)); y += 20;
            button(g, x, y, w, "Сохранить как мой профиль", mx, my, false, b -> {
                Profiles.apply(i); String n = Modules.uniqueName(Profiles.ALL[i].name());
                Modules.saveConfig(n); Modules.activeConfig = n; Modules.save(); selectUser(n); Mc.notify("Создан профиль «" + n + "»");
            }); y += 26;
            for (String l : wrap(g, "«Применить» меняет только то, что задано в профиле: цвет, вид и раскладку HUD, эффекты. Твои сохранённые профили не перезаписываются.", w)) { g.text(l, x, y, MUTED); y += 10; }
            return;
        }
        String n = userName(); if (n == null) return;
        boolean cur = n.equals(Modules.activeConfig);
        button(g, x, y, w, cur ? "Включён" : "Применить", mx, my, !cur, b -> {
            if (cur) return;
            Modules.backupIfDirty(); Modules.loadConfig(n); Mc.notify("Включён профиль «" + n + "»" + ("Автосохранение".equals(n) ? "" : ""));
        }); y += 20;
        String ow = "save:" + n;
        button(g, x, y, w, asking(ow) ? "Точно перезаписать?" : "Сохранить текущие сюда", mx, my, false, b -> {
            if (confirmed(ow)) { Modules.saveConfig(n); dirtyAt = 0; Mc.notify("Профиль «" + n + "» перезаписан текущими настройками"); }
        }); y += 20;
        button(g, x, y, w, "Переименовать", mx, my, false, b -> { focus = 2; input = n; }); y += 20;
        button(g, x, y, w, "Дублировать", mx, my, false, b -> { String c = Modules.duplicateConfig(n); if (c != null) { selectUser(c); Mc.notify("Копия: «" + c + "»"); } }); y += 20;
        button(g, x, y, w, "Экспорт кода в буфер", mx, my, false, b -> {
            String code = Modules.shareCode(n);
            if (code != null) { Mc.setClip(code); Mc.notify("Код профиля «" + n + "» скопирован (HIT-…), его можно вставить у друга"); }
        }); y += 20;
        String dk = "del:" + n;
        boolean ask = asking(dk), dh = in(mx, my, x, y, w, 16);
        g.round(x, y, w, 16, ask ? RED : dh ? 0xFF3A1E24 : CARD2);
        g.center(ask ? "Нажми ещё раз — удалить навсегда" : "Удалить", x + w / 2, y + 4, ask ? 0xFFFFFFFF : 0xFFF87171);
        hit(x, y, w, 16, b -> {
            if (cur) { Mc.notify("Нельзя удалить включённый профиль — сначала включи другой"); return; }
            if (confirmed(dk)) { Modules.deleteConfig(n); profSel = 0; Mc.notify("Профиль «" + n + "» удалён"); }
        });
        y += 24;
        if (cur && dirty()) for (String l : wrap(g, "Текущие настройки отличаются от сохранённых. «Сохранить текущие сюда» — записать их в этот профиль.", w)) { g.text(l, x, y, 0xFFFDE68A); y += 10; }
    }

    static List<String> wrap(Gx g, String s, int width) {
        List<String> out = new ArrayList<>(); StringBuilder line = new StringBuilder();
        for (String word : s.split(" ")) {
            if (g.width(line + " " + word) > width && line.length() > 0) { out.add(line.toString()); line = new StringBuilder(word); }
            else line.append(line.length() > 0 ? " " : "").append(word);
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    // ================= ввод =================
    public boolean click(double mx0, double my0, int button) {
        double mx = mx0 / sc, my = my0 / sc;
        lastMx = mx; lastMy = my;
        if (menuTab && !profilesTab && AiChat.click(mx, my)) return true;
        if (focus == 3) { // модальное окно нового профиля: клик мимо — отмена
            focus = 0; return true;
        }
        if (MenuView.binding != null) { if (button >= 2) { MenuView.binding.key = 1000 + button; Modules.save(); } MenuView.binding = null; return true; }
        if (MenuView.drop != null && !MenuView.dropClick(mx, my)) { MenuView.drop = null; return true; }
        if (MenuView.drop != null) return true;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (!in(mx, my, h.x(), h.y(), h.w(), h.h())) continue;
            if (focus == 1 && !(h.y() == top + 6 && h.x() == lx + 6)) focus = 0;
            if (h.slider() != null) { drag = h.slider(); drag.at(mx); }
            else h.click().accept(button);
            return true;
        }
        if (focus == 1 || focus == 2) focus = 0;
        return true;
    }
    public void dragged(double mx, double my) { if (drag != null) drag.at(mx / sc); }
    public void released() { if (drag != null) { drag = null; Modules.save(); HudLayout.save(); } }
    public void scrolled(double mx0, double my, double amount) {
        double mx = mx0 / sc;
        if (menuTab && !profilesTab) { if (MenuView.drop != null) return; if (mx > lx + lw) MenuView.scroll -= amount * 22; return; }
        if (mx < lx + lw) lScroll -= amount * 18;
        else if (mx >= rx) rScroll -= amount * 18;
    }
    public boolean key(int key) {
        if (AiChat.open && menuTab && !profilesTab && key != 344) return AiChat.key(key);
        if (MenuView.binding != null) { if (key != 256) { MenuView.binding.key = key == 261 || key == 259 ? -1 : key; Modules.save(); } MenuView.binding = null; return true; }
        if (MenuView.drop != null && key == 256) { MenuView.drop = null; return true; }
        if (focus > 0) {
            if (key == 256) { focus = 0; return true; }
            if (key == 259) { if (focus == 1) { if (!query.isEmpty()) query = query.substring(0, query.length() - 1); } else if (!input.isEmpty()) input = input.substring(0, input.length() - 1); return true; }
            if (key == 257 || key == 335) {
                if (focus == 2) { String old = userName(); if (old != null && !input.trim().equals(old)) { if (Modules.renameConfig(old, input.trim())) { selectUser(input.trim()); Mc.notify("Переименовано в «" + input.trim() + "»"); } else Mc.notify("Имя занято или пустое — профиль не тронут"); } }
                if (focus == 3) { String n = Modules.uniqueName(input.trim()); Modules.saveConfig(n); Modules.activeConfig = n; Modules.save(); selectUser(n); dirtyAt = 0; Mc.notify("Создан профиль «" + n + "»"); }
                focus = 0; return true;
            }
            return true;
        }
        if (key == 256) { back.run(); return true; }
        if (key == 258) { setTab(profilesTab ? 0 : menuTab ? 1 : 2); return true; }
        if (!profilesTab && !menuTab && (key == 264 || key == 265)) {
            List<Module> list = modules(); if (list.isEmpty()) return true;
            int i = Math.max(0, list.indexOf(sel)); i = Math.max(0, Math.min(list.size() - 1, i + (key == 264 ? 1 : -1)));
            sel = list.get(i); rScroll = 0; return true;
        }
        if (profilesTab && (key == 264 || key == 265)) {
            int n = Profiles.ALL.length, u = Modules.configs().size();
            int flat = profSel >= 0 ? profSel : n + (-profSel - 1);
            flat = Math.max(0, Math.min(n + u - 1, flat + (key == 264 ? 1 : -1)));
            profSel = flat < n ? flat : -(flat - n + 1); confirmKey = null; return true;
        }
        return false;
    }
    public boolean chr(String s) {
        if (AiChat.open && menuTab && !profilesTab) return AiChat.chr(s);
        if (focus == 1) { if (query.length() < 24) { query += s; lScroll = 0; MenuView.scroll = 0; } return true; }
        if (focus == 2 || focus == 3) { if (input.length() < 28) input += s; return true; }
        if (!profilesTab && !s.isBlank()) { focus = 1; query = s; lScroll = 0; MenuView.scroll = 0; return true; } // начал печатать — сразу поиск
        return false;
    }
    /** Для автотеста (CI): шаги показа студии. */
    public static String test(int step) {
        switch (step) {
            case 0 -> { profilesTab = false; schema = false; sel = Modules.get("potions"); catF = -1; query = ""; }
            case 1 -> schema = true;
            case 2 -> { profilesTab = true; profSel = 7; }
            case 3 -> { Profiles.apply(7); profilesTab = false; schema = true; sel = Modules.get("potions"); }
            case 4 -> { profilesTab = true; profSel = 8; }
            case 5 -> {
                StringBuilder r = new StringBuilder();
                String n = Modules.uniqueName("Тест профиль"); Modules.saveConfig(n); r.append("создан=").append(Modules.configExists(n));
                boolean ren = Modules.renameConfig(n, "Тест 2"); r.append(" переименован=").append(ren && Modules.configExists("Тест 2") && !Modules.configExists(n));
                String d = Modules.duplicateConfig("Тест 2"); r.append(" копия=").append(d != null && Modules.configExists(d));
                String code = Modules.shareCode("Тест 2"); String imp = Modules.importCode(code); r.append(" импорт=").append(imp != null && Modules.configExists(imp));
                boolean taken = !Modules.renameConfig(d, "Тест 2"); r.append(" занятое имя не перезаписано=").append(taken);
                r.append(" hud в профиле=").append(Modules.readConfig("Тест 2").getProperty("hud.potions") != null);
                for (String x : new String[] { "Тест 2", d, imp }) if (x != null) Modules.deleteConfig(x);
                r.append(" удалены=").append(!Modules.configExists("Тест 2"));
                selectUser(Modules.activeConfig); profilesTab = true;
                return r.toString();
            }
            case 6 -> { setTab(0); MenuView.cat = -1; query = ""; MenuView.scroll = 0; }
            case 7 -> { query = "размер"; MenuView.scroll = 0; }
            default -> {}
        }
        return "";
    }
    public void closed() { focus = 0; drag = null; Modules.save(); HudLayout.save(); }
}
