package dev.mog.client.core;

import dev.mog.client.MogMarkers;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Меню на правый Shift в стиле Pulse: вкладки Visuals / HUD / Utilities, две колонки модулей
 * с переключателями, «···» — назначить клавишу, ПКМ — настройки справа, поиск,
 * нижняя панель: Модули, Метки, Ивенты, Конфигурации. Общий код для обеих версий.
 */
public final class PulseGui {
    // цвета как в Pulse
    static final int PANEL = 0xF2111116, ROW_ON = 0xFF19181F, TXT = 0xFFE9E7F2, TXT_OFF = 0xFF4B4958, DIM = 0xFF6F6C80,
        ACC = 0xFF7C5CFF, TRACK_OFF = 0xFF25242D, KNOB_OFF = 0xFF55536A, POP = 0xFF16151C, LINE = 0x14FFFFFF;

    public enum Page { MODULES, MARKS, EVENTS, CONFIGS, BINDS, COSMETICS, ACCOUNTS, TEAM, MUSIC, MODS, HELP, STUDIO }
    private static Page page = Page.STUDIO;
    private static Module.Cat cat = Module.Cat.VISUALS;
    private static double scroll;
    private static String query = null; // null — поиск выключен
    private static int spScroll;
    private static Module bindFor, settingsFor; private static boolean zoomBind;
    private static Setting dragging; private static int dragX, dragW;
    private static Waypoints.Wp selWp; private static boolean renaming;
    private Runnable close;

    private final long openedAt = System.currentTimeMillis();
    public PulseGui(Runnable close) { this.close = close; }
    public PulseGui(Runnable close, Page start) { this.close = close; page = start; settingsFor = null; scroll = 0; }
    private static int bindCmd = -1, editCmd = -1; private static String newNick = null; private static double scroll2;

    // ---------------- геометрия ----------------
    private int w, h, px, py, pw, ph;
    private void layout(int w, int h) {
        this.w = w; this.h = h;
        pw = Math.min(450, w - 20); ph = Math.min(page == Page.MUSIC ? 320 : 280, h - (page == Page.MUSIC ? 56 : 72));
        px = (w - pw) / 2; py = Math.max(6, (h - ph) / 2 - 14);
        if (settingsFor != null && page == Page.MODULES) {
            int room = w - (pw + 168);
            if (room >= 8) px = room / 2; else { pw = Math.max(300, w - 176); px = 4; }
        }
    }
    private static long lastCrash;
    /** Ошибка в меню не должна ронять игру: пишем в лог и показываем коротко. */
    private static void crashGuard(Throwable t) {
        System.out.println("[MOG] ошибка меню: " + t); t.printStackTrace(System.out);
        long now = System.currentTimeMillis(); if (now - lastCrash > 5000) { lastCrash = now; Mc.notify("Ошибка в меню — записана в лог, игра не вылетит"); }
    }
    private static final int DOCK_N = 12;
    private final StudioGui studio = new StudioGui(() -> this.close.run());
    { MenuView.classic = () -> page = Page.MODULES; }
    private int dockX() { return px + pw / 2 - (12 + DOCK_N * 25) / 2; }
    private int dockY() { return py + ph + 6; }
    private int hintY() { return Math.min(dockY() + 29, h - 10); }
    private static boolean in(double mx, double my, int x, int y, int ww, int hh) { return mx >= x && mx < x + ww && my >= y && my < y + hh; }

    private List<Module> visible() {
        List<Module> out = new ArrayList<>();
        String q = query == null ? "" : query.toLowerCase(Locale.ROOT).trim();
        for (Module m : Modules.ALL) {
            if (q.isEmpty() ? m.cat == cat : (m.name.toLowerCase(Locale.ROOT).contains(q) || m.desc.toLowerCase(Locale.ROOT).contains(q))) out.add(m);
        }
        return out;
    }

    // ---------------- отрисовка ----------------
    public void render(Gx g, int mx, int my) {
        // открытие меню: окно мягко всплывает (масштаб 0.92 → 1, снизу вверх) и проявляется из темноты
        float e = (float) Math.min(1, (System.currentTimeMillis() - openedAt) / 280.0);
        if (e >= 1) { render0(g, mx, my); return; }
        float k = 1 - (1 - e) * (1 - e) * (1 - e);
        g.fill(0, 0, g.w(), g.h(), ((int) (90 * k) << 24));
        g.pushAt(g.w() / 2f, g.h() / 2f + (1 - k) * 14, 0.92f + 0.08f * k);
        try { render0(g, mx, my); } finally { g.pop(); }
        g.fill(0, 0, g.w(), g.h(), ((int) (200 * (1 - k)) << 24) | 0x0B0A12);
    }
    private void render0(Gx g, int mx, int my) {
        layout(g.w(), g.h());
        if (page == Page.STUDIO) { try { studio.render(g, mx, my); } catch (Throwable t) { crashGuard(t); } return; }
        g.fill(0, 0, w, h, 0x66000000);
        g.round(px, py, pw, ph, PANEL);
        header(g, mx, my);
        switch (page) {
            case MODULES -> modules(g, mx, my);
            case MARKS -> marks(g, mx, my);
            case EVENTS -> events(g, mx, my);
            case CONFIGS -> configs(g, mx, my);
            case BINDS -> binds(g, mx, my);
            case COSMETICS -> cosmetics(g, mx, my);
            case ACCOUNTS -> accounts(g, mx, my);
            case TEAM -> team(g, mx, my);
            case MUSIC -> music(g, mx, my);
            case HELP -> help(g, mx, my);
            case MODS -> mods(g, mx, my);
        }
        dock(g, mx, my);
        if ((bindFor != null || zoomBind) && page == Page.MODULES) bindPopup(g);
        if (settingsFor != null && page == Page.MODULES) settingsPanel(g, mx, my);
        if (AiChat.open) aiPanel(g, mx, my);
    }

    // ---------- помощник (свой значок-искра, не чужой логотип) ----------
    private void aiIcon(Gx g, int x, int y, boolean hot) {
        g.round(x, y, 16, 16, hot ? 0xFF8E70FF : 0xFF2A2340);
        int c = 0xFFFFFFFF, cx = x + 8, cy = y + 8;
        long t = System.currentTimeMillis(); int p = (int) ((t / 300) % 2);
        g.fill(cx - 1, cy - 5, cx + 1, cy + 5, c); g.fill(cx - 5, cy - 1, cx + 5, cy + 1, c);
        g.fill(cx - 2, cy - 2, cx + 2, cy + 2, c);
        g.fill(x + 12, y + 3, x + 13 + p, y + 4 + p, 0xFFFDE68A);
        aiRect = new int[] { x, y, 16, 16 };
    }
    private int[] aiRect, aiBox, aiInput;
    private final java.util.List<Object[]> aiBtns = new java.util.ArrayList<>();
    private java.util.List<String> aiWrap(Gx g, String text, int w) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String para : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : para.split(" ")) {
                String tryS = line.length() == 0 ? word : line + " " + word;
                if (g.width(tryS) > w && line.length() > 0) { out.add(line.toString()); line = new StringBuilder(word); } else { line = new StringBuilder(tryS); }
            }
            out.add(line.toString());
        }
        return out;
    }
    private void aiPanel(Gx g, int mx, int my) {
        AiChat.timedOut();
        int W = Math.min(240, pw - 40), x = px + pw - W - 8, y = py + 28, H = ph - 36;
        aiBox = new int[] { x, y, W, H };
        g.round(x - 1, y - 1, W + 2, H + 2, 0x507C5CFF);
        g.round(x, y, W, H, 0xF7121019);
        aiIcon(g, x + 8, y + 7, true);
        g.textB("Помощник", x + 30, y + 11, TXT);
        g.text("×", x + W - 14, y + 10, in(mx, my, x + W - 18, y + 6, 14, 14) ? TXT : DIM);
        // сообщения снизу вверх
        aiBtns.clear();
        int inY = y + H - 24, bottom = inY - 6, top = y + 28, cy = bottom;
        java.util.List<AiChat.Msg> msgs; synchronized (AiChat.log) { msgs = new java.util.ArrayList<>(AiChat.log); }
        if (msgs.isEmpty()) {
            String hint = "Привет! Спроси что угодно: «сделай неон», «убери тряску», «табличку больше», «как поднять фпс». Изменения применятся сразу в игре.";
            int hy = top + 6; for (String l : aiWrap(g, hint, W - 24)) { g.text(l, x + 12, hy, DIM); hy += 11; }
        }
        if (AiChat.waiting) { String d = ".".repeat(1 + (int) ((System.currentTimeMillis() / 300) % 3)); cy -= 16; g.round(x + 8, cy, 30, 14, 0xFF241F33); g.text(d, x + 15, cy + 3, TXT); cy -= 4; }
        for (int i = msgs.size() - 1; i >= 0 && cy > top; i--) {
            AiChat.Msg m = msgs.get(i);
            java.util.List<String> lines = aiWrap(g, m.text, W - 40);
            int bw = 0; for (String l : lines) bw = Math.max(bw, g.width(l)); bw += 14;
            int bh = lines.size() * 11 + 8 + (m.acts.isEmpty() ? 0 : 4 + ((m.acts.size() + 1) / 2) * 16);
            if (!m.acts.isEmpty()) bw = W - 24;
            cy -= bh;
            if (cy < top) break;
            int bx = m.me ? x + W - 8 - bw : x + 8;
            g.round(bx, cy, bw, bh, m.me ? 0xFF7C5CFF : 0xFF221E30);
            int ly = cy + 5; for (String l : lines) { g.text(l, bx + 7, ly, 0xFFF2F0F8); ly += 11; }
            if (!m.acts.isEmpty()) {
                int ax = bx + 6, ay = ly + 2, aw = (bw - 16) / 2;
                for (int k = 0; k < m.acts.size(); k++) {
                    String[] a = m.acts.get(k); int bxx = ax + (k % 2) * (aw + 4), byy = ay + (k / 2) * 16;
                    boolean h = in(mx, my, bxx, byy, aw, 14);
                    g.round(bxx, byy, aw, 14, h ? 0xFF8E70FF : 0xFF3A2F5C);
                    String lab = Plates.fit(g, a[0], aw - 8); g.text(lab, bxx + aw / 2 - g.width(lab) / 2, byy + 3, 0xFFFFFFFF);
                    aiBtns.add(new Object[] { new int[] { bxx, byy, aw, 14 }, a });
                }
            }
            cy -= 6;
        }
        // поле ввода
        aiInput = new int[] { x + 8, inY, W - 16, 18 };
        g.round(x + 8, inY, W - 16, 18, 0xFF1C1B23);
        String shown = AiChat.input.isEmpty() ? "Напиши помощнику…" : AiChat.input;
        String fit = shown; while (g.width(fit) > W - 40 && fit.length() > 1) fit = fit.substring(1);
        g.text(fit + (!AiChat.input.isEmpty() && (System.currentTimeMillis() / 500) % 2 == 0 ? "_" : ""), x + 14, inY + 5, AiChat.input.isEmpty() ? DIM : TXT);
        Icons.draw(g, "check", x + W - 22, inY + 4, AiChat.input.isEmpty() ? DIM : ACC);
    }
    private boolean aiClick(double mx, double my) {
        if (aiRect != null && in(mx, my, aiRect[0], aiRect[1], aiRect[2], aiRect[3]) && !(AiChat.open && aiBox != null && in(mx, my, aiBox[0], aiBox[1], aiBox[2], aiBox[3]))) { AiChat.open = !AiChat.open; return true; }
        if (!AiChat.open || aiBox == null) return false;
        if (!in(mx, my, aiBox[0], aiBox[1], aiBox[2], aiBox[3])) return false;
        if (in(mx, my, aiBox[0] + aiBox[2] - 18, aiBox[1] + 6, 14, 14)) { AiChat.open = false; return true; }
        for (Object[] b : aiBtns) { int[] r = (int[]) b[0]; String[] a = (String[]) b[1]; if (in(mx, my, r[0], r[1], r[2], r[3])) { AiChat.ask(a[1], a[0]); return true; } }
        if (aiInput != null && in(mx, my, aiInput[0] + aiInput[2] - 24, aiInput[1], 24, 18)) { AiChat.ask(AiChat.input, null); AiChat.input = ""; }
        return true;
    }

    private void logo(Gx g, int x, int y) { g.image("textures/gui/logo.png", x - 1, y - 2, 12, 12, 0, 0, 64, 64, 64, 64); }

    private void header(Gx g, int mx, int my) {
        logo(g, px + 12, py + 11);
        int tx = px + 34;
        if (page == Page.MODULES) {
            if (query != null) {
                g.round(tx - 4, py + 8, 170, 15, 0xFF1C1B23);
                Icons.draw(g, "search", tx, py + 11, DIM);
                g.text(query + ((System.currentTimeMillis() / 500) % 2 == 0 ? "_" : ""), tx + 13, py + 12, TXT);
            } else for (Module.Cat c : Module.Cat.values()) {
                g.text(c.title, tx, py + 12, c == cat ? TXT : (in(mx, my, tx - 2, py + 8, g.width(c.title) + 4, 15) ? DIM : TXT_OFF));
                tx += g.width(c.title) + 14;
            }
        } else {
            tx += g.width(switch (page) { case MARKS -> "Метки"; case EVENTS -> "Текущие ивенты"; case CONFIGS -> "Конфигурации"; case BINDS -> "Кейбинд менеджер"; case COSMETICS -> "Косметика"; case ACCOUNTS -> "Аккаунты"; case TEAM -> "Команда и голос"; case MUSIC -> "Музыка"; case MODS -> "Установленные моды"; case HELP -> "Помощь"; default -> ""; }) + 10;
            String t = switch (page) { case MARKS -> "Метки"; case EVENTS -> "Текущие ивенты"; case CONFIGS -> "Конфигурации"; case BINDS -> "Кейбинд менеджер"; case COSMETICS -> "Косметика"; case ACCOUNTS -> "Аккаунты"; case TEAM -> "Команда и голос"; case MUSIC -> "Музыка"; case MODS -> "Установленные моды"; case HELP -> "Помощь"; default -> ""; };
            g.text(t, tx, py + 12, TXT);
            if (page == Page.CONFIGS) {
                String chip = Modules.activeConfig;
                int cw = g.width(chip) + 22, cx = px + pw - 64 - cw;
                g.round(cx, py + 8, cw, 14, 0xFF3A2E14); Icons.draw(g, "gear", cx + 4, py + 10, 0xFFFDE68A); g.text(chip, cx + 16, py + 11, 0xFFFDE68A);
            }
        }
        // иконки справа: поиск, настройки (лаунчер), аватар
        int ix = px + pw - 58;
        // кнопки: «Меч и руки» и «Редактор HUD» (короче, если мало места)
        {
            String hl = "Меч и руки", el = "Редактор HUD";
            int hw = g.width(hl) + 22, ew = g.width(el) + 22, right = ix - 8 - 20;
            if (page == Page.CONFIGS) right = px + pw - 64 - (g.width(Modules.activeConfig) + 22) - 8;
            if (right - hw - ew - 6 < tx) { hl = "Меч"; el = "HUD"; hw = g.width(hl) + 22; ew = g.width(el) + 22; }
            int ex = right - ew, hx = ex - 5 - hw;
            boolean hh = in(mx, my, hx, py + 6, hw, 16), eh = in(mx, my, ex, py + 6, ew, 16);
            g.round(hx, py + 6, hw, 16, hh ? 0xFF3A3450 : 0xFF2A2340); Icons.draw(g, "user", hx + 6, py + 10, 0xFFFFFFFF); g.text(hl, hx + 17, py + 10, 0xFFFFFFFF);
            g.round(ex, py + 6, ew, 16, eh ? 0xFF8E70FF : ACC); Icons.draw(g, "sliders", ex + 6, py + 10, 0xFFFFFFFF); g.text(el, ex + 17, py + 10, 0xFFFFFFFF);
            handRect = new int[] { hx, py + 6, hw, 16 }; editRect = new int[] { ex, py + 6, ew, 16 };
        }
        aiIcon(g, ix - 22, py + 6, in(mx, my, ix - 22, py + 6, 16, 16) || AiChat.open);
        if (page == Page.MODULES) Icons.draw(g, "search", ix, py + 10, query != null || in(mx, my, ix - 2, py + 7, 12, 14) ? TXT : DIM);
        Icons.draw(g, "gear", ix + 16, py + 10, in(mx, my, ix + 14, py + 7, 12, 14) ? TXT : DIM);
        g.round(px + pw - 28, py + 6, 18, 18, 0xFF000000);
        logo(g, px + pw - 26, py + 11);
        g.fill(px + pw - 13, py + 20, px + pw - 10, py + 23, 0xFF4ADE80);
    }

    private int[] editRect, handRect;
    /** Открыть настройки модуля (для теста и подсказок). */
    public static void openSettings(Module m) { settingsFor = m; spScroll = 0; }

    // ---------------- Моды ----------------
    private static String modBind;
    private void mods(Gx g, int mx, int my) {
        ModList.load();
        List<ModList.Info> list = ModList.list();
        int top = contentTop(), bottom = contentBottom(), x = px + 8, rw = pw - 16, pitch = 30;
        int total = list.size() * pitch;
        scroll2 = Math.max(0, Math.min(scroll2, Math.max(0, total - (bottom - top))));
        g.scissor(px, top, px + pw, bottom);
        int y = top - (int) scroll2;
        for (ModList.Info i : list) {
            if (y + 26 >= top && y <= bottom) {
                g.round(x, y, rw, 26, in(mx, my, x, y, rw, 26) ? 0xFF1A1922 : ROW_ON);
                g.text(Plates.fit(g, i.name(), rw - 190), x + 8, y + 4, TXT);
                g.text(Plates.fit(g, i.version() + (i.desc().isBlank() ? "" : "  ·  " + i.desc()), rw - 190), x + 8, y + 15, 0xFF6B6880);
                int bx = x + rw - 92;
                if (i.config()) {
                    boolean h = in(mx, my, bx, y + 5, 84, 16);
                    g.round(bx, y + 5, 84, 16, h ? ACC : 0xFF2A2340);
                    Icons.draw(g, "gear", bx + 6, y + 9, 0xFFFFFFFF); g.text("Настройки", bx + 20, y + 9, 0xFFFFFFFF);
                } else g.text("без настроек", bx + 14, y + 9, 0xFF4B4860);
                Integer k = ModList.BINDS.get(i.id());
                if (i.config()) chip(g, bx - 62, y + 6, i.id().equals(modBind) ? "..." : k != null ? Keys.name(k) : "Клавиша", i.id().equals(modBind), in(mx, my, bx - 62, y + 6, 56, 14));
            }
            y += pitch;
        }
        g.unscissor();
        if (list.isEmpty()) g.center("Модов не нашлось", w / 2, top + 40, DIM);
        String hint = modBind != null ? "Нажми клавишу — она будет открывать настройки мода  ·  Del — убрать  ·  Esc — отмена"
            : "«Настройки» — открыть  ·  «Клавиша» — открывать прямо в игре";
        g.textS(hint, w / 2 - g.width(hint) / 2, hintY(), 0xFFB9B5CC);
    }
    private void modsClick(double mx, double my, int button) {
        List<ModList.Info> list = ModList.list();
        int top = contentTop(), x = px + 8, rw = pw - 16, pitch = 30, y = top - (int) scroll2;
        for (ModList.Info i : list) {
            int bx = x + rw - 92;
            if (my >= top && i.config()) {
                if (in(mx, my, bx, y + 5, 84, 16)) { ModList.open(i.id()); return; }
                if (in(mx, my, bx - 62, y + 6, 56, 14)) { modBind = i.id(); return; }
            }
            y += pitch;
        }
    }

    private int contentTop() { return py + 32; }
    private int contentBottom() { return py + ph - 6; }

    private void toggle(Gx g, int x, int y, boolean on) {
        g.round(x, y, 20, 10, on ? ACC : TRACK_OFF);
        g.round(on ? x + 11 : x + 1, y + 1, 8, 8, on ? 0xFFFFFFFF : KNOB_OFF);
    }

    private void modules(Gx g, int mx, int my) {
        List<Module> list = visible();
        int top = contentTop(), bottom = contentBottom(), colW = (pw - 24) / 2, rowH = 24, pitch = 28;
        int rows = (list.size() + 1) / 2, total = rows * pitch;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, total - (bottom - top))));
        g.scissor(px, top, px + pw, bottom);
        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int x = px + 8 + (i % 2) * (colW + 8), y = top + (i / 2) * pitch - (int) scroll;
            if (y + rowH < top || y > bottom) continue;
            boolean on = m.on(), hover = in(mx, my, x, y, colW, rowH) && my >= top && my < bottom;
            if (on || hover) g.round(x, y, colW, rowH, on ? ROW_ON : 0xFF141319);
            g.text(Plates.fit(g, m.name, colW - 86 - (m.key >= 0 ? g.width(Keys.name(m.key)) + 6 : 0)), x + 10, y + 8, on ? TXT : (hover ? DIM : TXT_OFF));
            boolean hasSet = !m.settings.isEmpty() || m.id.equals("crosshair") || m.id.equals("zoom");
            if (hasSet) { // шестерёнка — открыть настройки (видно сразу)
                boolean gh = in(mx, my, x + colW - 48, y + 4, 16, 16), sel = settingsFor == m;
                if (gh || sel) g.round(x + colW - 48, y + 4, 16, 16, sel ? ACC : 0xFF2A2833);
                Icons.draw(g, "gear", x + colW - 46, y + 7, sel ? 0xFFFFFFFF : gh ? TXT : ACC);
            }
            g.text("···", x + colW - 66, y + 7, m == bindFor ? TXT : DIM);
            if (m.key >= 0) { String k = Keys.name(m.key); g.text(k, x + colW - 72 - g.width(k), y + 8, 0xFF5B5870); }
            if (settingsFor == m) g.fill(x, y + 4, x + 2, y + rowH - 4, ACC);
            if (m.action == null) toggle(g, x + colW - 28, y + 7, on); else g.text("›", x + colW - 18, y + 8, DIM);
        }
        g.unscissor();
        if (list.isEmpty()) g.center("Ничего не нашлось", w / 2, top + 40, DIM);
        if (total > bottom - top) { // полоса прокрутки
            int bh = Math.max(20, (bottom - top) * (bottom - top) / total), by = top + (int) ((bottom - top - bh) * (scroll / (total - (bottom - top))));
            g.fill(px + pw - 3, by, px + pw - 1, by + bh, 0x40FFFFFF);
        }
        // подсказка внизу
        Module hov = hovered(mx, my);
        if (hov != null && settingsFor == null && bindFor == null) {
            boolean hs = !hov.settings.isEmpty() || hov.id.equals("crosshair") || hov.id.equals("zoom");
            String d = hov.desc + (hs ? "  ·  шестерёнка или ПКМ — настройки" : "");
            g.textS(d, w / 2 - g.width(d) / 2, hintY(), 0xFFB9B5CC);
        } else if (hov == null && settingsFor == null && bindFor == null) {
            String d = "Жми фиолетовую шестерёнку у модуля — откроются все его настройки";
            g.textS(d, w / 2 - g.width(d) / 2, hintY(), 0xFFB9B5CC);
        }
    }

    private Module hovered(double mx, double my) {
        if (page != Page.MODULES) return null;
        List<Module> list = visible();
        int top = contentTop(), bottom = contentBottom(), colW = (pw - 24) / 2, pitch = 28;
        if (my < top || my >= bottom) return null;
        for (int i = 0; i < list.size(); i++) {
            int x = px + 8 + (i % 2) * (colW + 8), y = top + (i / 2) * pitch - (int) scroll;
            if (in(mx, my, x, y, colW, 24)) return list.get(i);
        }
        return null;
    }
    private int[] rowPos(Module m) {
        List<Module> list = visible(); int i = list.indexOf(m), colW = (pw - 24) / 2;
        return new int[] { px + 8 + (i % 2) * (colW + 8), contentTop() + (i / 2) * 28 - (int) scroll, colW };
    }

    private void bindPopup(Gx g) {
        int bw = 150, bh = 62, x, y;
        String title;
        if (zoomBind) { x = px + pw - bw - 8; y = py + 40; title = "Клавиша зума"; }
        else { int[] r = rowPos(bindFor); x = Math.min(r[0] + r[2] - bw, px + pw - bw - 4); y = r[1] - bh - 2; if (y < py + 30) y = r[1] + 26; title = bindFor.name; }
        g.round(x, y, bw, bh, POP);
        Icons.draw(g, "close", x + 8, y + 6, DIM); g.text(title, x + 21, y + 7, TXT);
        g.text("Нажми клавишу или кнопку мыши", x + 8, y + 20, DIM);
        int cur = zoomBind ? Modules.zoomKey : bindFor.key;
        String k = cur >= 0 ? Keys.name(cur) : "Клавиша / кнопка";
        g.round(x + 8, y + 34, bw - 16, 16, 0xFF1F1E27);
        g.text(k, x + bw / 2 - g.width(k) / 2, y + 38, cur >= 0 ? TXT : DIM);
        g.text("Del — убрать", x + 8, y + 52, 0xFF4B4958);
    }

    private int spX() { return px + pw + 8 + 160 <= w ? px + pw + 8 : px + pw - 166; }

    private void settingsPanel(Gx g, int mx, int my) {
        Module m = settingsFor;
        int x = spX(), y = py + 30, sw = 160;
        List<String> descLines = wrap(g, m.desc, sw - 16);
        int full = 30 + descLines.size() * 10 + (m.id.equals("crosshair") ? 66 : 0) + m.settings.size() * 30 + (m.id.equals("zoom") ? 30 : 0) + 6;
        int hgt = Math.min(full, h - y - 6);
        spScroll = Math.max(0, Math.min(spScroll, full - hgt));
        g.round(x, y, sw, hgt, POP);
        Icons.draw(g, "gear", x + 8, y + 7, DIM); g.text(m.name + " Настройки", x + 21, y + 8, TXT);
        int yy = y + 22;
        for (String l : descLines) { g.text(l, x + 8, yy, DIM); yy += 10; }
        yy += 4;
        if (m.id.equals("crosshair")) { g.round(x + 8, yy, sw - 16, 58, 0xFF6B8FB5); g.fill(x + 8, yy + 40, x + sw - 8, yy + 58, 0xFF5B7A3A); g.crosshairPreview(x + sw / 2, yy + 29); yy += 66; }
        g.scissor(x, yy - 2, x + sw, y + hgt - 4);
        yy -= spScroll;
        if (full > hgt) { int lt = yy + spScroll, lh = y + hgt - 4 - lt, bh = Math.max(12, lh * hgt / full); int by = lt + (int) ((lh - bh) * (spScroll / (double) Math.max(1, full - hgt))); g.fill(x + sw - 3, by, x + sw - 1, by + bh, 0x50FFFFFF); }
        for (Setting s : m.settings) {
            g.text(s.name, x + 8, yy, 0xFFCFCBE0);
            switch (s.type) {
                case BOOL -> { g.round(x + sw - 20, yy - 1, 11, 11, s.bool ? ACC : TRACK_OFF); if (s.bool) Icons.draw(g, "check", x + sw - 19, yy, 0xFFFFFFFF); }
                case MODE -> { g.round(x + 8, yy + 11, sw - 16, 14, 0xFF1F1E27); g.text(s.modeName(), x + 13, yy + 14, TXT); Icons.draw(g, "down", x + sw - 20, yy + 14, DIM); }
                case NUM -> {
                    String v = s.step >= 1 ? "" + (int) s.num : String.format("%.1f", s.num);
                    g.text(v, x + sw - 8 - g.width(v), yy, ACC);
                    int tx = x + 8, tw = sw - 16, ty = yy + 16;
                    g.round(tx, ty, tw, 4, TRACK_OFF);
                    int fx = tx + (int) (tw * (s.num - s.min) / (s.max - s.min));
                    g.round(tx, ty, Math.max(4, fx - tx), 4, ACC);
                    g.round(fx - 4, ty - 3, 8, 10, 0xFFFFFFFF);
                }
            }
            yy += 30;
        }
        if (m.id.equals("zoom")) {
            g.text("Клавиша зума", x + 8, yy, 0xFFCFCBE0);
            g.round(x + 8, yy + 11, sw - 16, 14, 0xFF1F1E27); g.text(Keys.name(Modules.zoomKey) + " (держать)", x + 13, yy + 14, TXT);
        }
        g.unscissor();
    }

    private static List<String> wrap(Gx g, String s, int width) {
        List<String> out = new ArrayList<>(); StringBuilder line = new StringBuilder();
        for (String word : s.split(" ")) {
            if (g.width(line + " " + word) > width && line.length() > 0) { out.add(line.toString()); line = new StringBuilder(word); }
            else line.append(line.length() > 0 ? " " : "").append(word);
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    private static final String[] DOCK_IC = { "sliders", "pin", "calendar", "gear", "key", "shirt", "user", "users", "music", "box", "list", "brush" };
    private static final String[] DOCK_TIP = { "Модули", "Метки", "Ивенты", "Конфигурации", "Кейбинд менеджер", "Косметика", "Аккаунты", "Команда и голос", "Музыка", "Моды: настройки и клавиши", "Помощь: что как включать", "Студия визуалов и профили" };
    private void dock(Gx g, int mx, int my) {
        int x = dockX(), y = dockY();
        g.round(x, y, 12 + DOCK_N * 25, 24, PANEL);
        Page[] pages = Page.values();
        for (int i = 0; i < DOCK_N; i++) {
            int bx = x + 6 + i * 25;
            boolean act = page == pages[i], hov = in(mx, my, bx, y + 3, 20, 18);
            if (act || hov) g.round(bx, y + 3, 20, 18, act ? ACC : 0xFF1F1E27);
            Icons.draw(g, DOCK_IC[i], bx + 6, y + 8, act ? 0xFFFFFFFF : DIM);
            if (hov && !act) { String t = DOCK_TIP[i]; int tw = g.width(t) + 10; g.round(bx + 10 - tw / 2, y - 16, tw, 13, POP); g.text(t, bx + 15 - tw / 2, y - 13, TXT); }
        }
    }

    // ---------------- Кейбинд менеджер ----------------
    private void chip(Gx g, int x, int y, String k, boolean wait, boolean hov) {
        int cw = Math.max(34, g.width(k) + 12);
        g.round(x, y, cw, 14, wait ? ACC : (hov ? 0xFF2A2933 : 0xFF1F1E27));
        g.text(k, x + cw / 2 - g.width(k) / 2, y + 3, wait ? 0xFFFFFFFF : TXT);
    }
    private void binds(Gx g, int mx, int my) {
        int top = contentTop(), bottom = contentBottom(), x = px + 8, rw = pw - 16;
        List<Module> mods = new ArrayList<>(); for (Module m : Modules.ALL) if (m.key >= 0) mods.add(m);
        int total = 22 + Math.max(1, dev.mog.client.MogBinds.size()) * 22 + 30 + Math.max(1, mods.size() + 1) * 22;
        scroll2 = Math.max(0, Math.min(scroll2, Math.max(0, total - (bottom - top))));
        g.scissor(px, top, px + pw, bottom);
        int y = top - (int) scroll2;
        Icons.draw(g, "key", x + 2, y + 3, ACC); g.text("Бинды команд", x + 15, y + 4, TXT);
        String add = "Добавить бинд"; int aw = g.width(add) + 22;
        g.round(x + rw - aw, y, aw, 15, in(mx, my, x + rw - aw, y, aw, 15) ? 0xFF2E2370 : 0xFF1F1E27);
        Icons.draw(g, "plus", x + rw - aw + 6, y + 3, ACC); g.text(add, x + rw - aw + 18, y + 4, TXT);
        y += 22;
        if (dev.mog.client.MogBinds.size() == 0) { g.text("Пока пусто. Пример: колёсико → /home, F → /spawn", x + 4, y + 4, DIM); y += 22; }
        for (int i = 0; i < dev.mog.client.MogBinds.size(); i++, y += 22) {
            g.round(x, y, rw, 19, ROW_ON);
            int c = dev.mog.client.MogBinds.code(i);
            chip(g, x + 4, y + 3, bindCmd == i ? "..." : (c >= 0 ? Keys.name(c) : "Клавиша"), bindCmd == i, in(mx, my, x + 4, y + 3, 40, 14));
            int fx = x + 50, fw = rw - 76;
            g.round(fx, y + 3, fw, 14, editCmd == i ? 0xFF2A2933 : 0xFF141319);
            String t = dev.mog.client.MogBinds.text(i) + (editCmd == i && (System.currentTimeMillis() / 500) % 2 == 0 ? "_" : "");
            g.text(t, fx + 5, y + 6, editCmd == i ? TXT : 0xFFCFCBE0);
            Icons.draw(g, "trash", x + rw - 16, y + 5, in(mx, my, x + rw - 19, y + 2, 16, 16) ? 0xFFF87171 : DIM);
        }
        y += 8;
        Icons.draw(g, "sliders", x + 2, y + 3, ACC); g.text("Клавиши модулей", x + 15, y + 4, TXT); y += 22;
        Module zm = Modules.get("zoom");
        g.round(x, y, rw, 19, ROW_ON); g.text("Приближение (держать)", x + 8, y + 6, TXT);
        chip(g, x + rw - 56, y + 3, zoomBind ? "..." : Keys.name(Modules.zoomKey), zoomBind, in(mx, my, x + rw - 56, y + 3, 52, 14)); y += 22;
        for (Module m : mods) {
            g.round(x, y, rw, 19, ROW_ON); g.text(m.name, x + 8, y + 6, TXT); g.text(m.cat.title, x + 14 + g.width(m.name), y + 6, 0xFF5B5870);
            chip(g, x + rw - 56, y + 3, bindFor == m ? "..." : Keys.name(m.key), bindFor == m, in(mx, my, x + rw - 56, y + 3, 52, 14)); y += 22;
        }
        if (mods.isEmpty()) g.text("Клавишу модулю можно дать во вкладке «Модули» — «···»", x + 4, y + 2, DIM);
        g.unscissor();
        String hint = bindCmd >= 0 || bindFor != null || zoomBind ? "Нажми клавишу или кнопку мыши  ·  Del — убрать  ·  Esc — отмена"
            : editCmd >= 0 ? "Пиши команду (/home) или сообщение  ·  Enter — сохранить" : "Клик по клавише — сменить  ·  клик по тексту — изменить команду";
        g.textS(hint, w / 2 - g.width(hint) / 2, hintY(), 0xFFB9B5CC);
    }
    private void bindsClick(double mx, double my, int button) {
        int top = contentTop(), x = px + 8, rw = pw - 16;
        if (editCmd >= 0) { dev.mog.client.MogBinds.save(); editCmd = -1; }
        int y = top - (int) scroll2;
        String add = "Добавить бинд"; int aw = Mc.textWidth(add) + 22;
        if (in(mx, my, x + rw - aw, y, aw, 15)) { dev.mog.client.MogBinds.add(); bindCmd = dev.mog.client.MogBinds.size() - 1; return; }
        y += 22;
        if (dev.mog.client.MogBinds.size() == 0) y += 22;
        for (int i = 0; i < dev.mog.client.MogBinds.size(); i++, y += 22) {
            if (in(mx, my, x + 4, y + 3, 40, 14)) { bindCmd = i; return; }
            if (in(mx, my, x + rw - 19, y + 2, 16, 16)) { dev.mog.client.MogBinds.remove(i); return; }
            if (in(mx, my, x + 50, y + 3, rw - 76, 14)) { editCmd = i; return; }
        }
        y += 8 + 22;
        if (in(mx, my, x + rw - 56, y + 3, 52, 14)) { zoomBind = true; return; }
        y += 22;
        for (Module m : Modules.ALL) { if (m.key < 0) continue; if (in(mx, my, x + rw - 56, y + 3, 52, 14)) { bindFor = m; return; } y += 22; }
    }

    // ---------------- Косметика ----------------
    private void tile(Gx g, int x, int y, int tw, int th, boolean sel, boolean hov) {
        if (sel) g.round(x - 1, y - 1, tw + 2, th + 2, ACC);
        g.round(x, y, tw, th, hov ? 0xFF24232C : 0xFF17161D);
    }
    private int cosRow(Gx g, int mx, int my, int y, String title, String[] ids, String[] names, String cur, int kind) {
        int x = px + 8;
        g.text(title, x + 2, y, TXT); y += 12;
        int tw = 54, th = cosTh;
        int cols = cosCols();
        for (int i = 0; i < ids.length; i++) {
            if (i > 0 && i % cols == 0) y += th + 6;
            int tx = x + (i % cols) * (tw + 6);
            boolean sel = ids[i].equals(cur), hov = in(mx, my, tx, y, tw, th);
            tile(g, tx, y, tw, th, sel, hov);
            int ih = th - 16;
            if (ids[i].equals("none")) { Icons.draw(g, "close", tx + tw / 2 - 4, y + ih / 2 - 2, TXT_OFF); }
            else if (kind == 0) g.image("textures/cape/" + ids[i] + ".png", tx + tw / 2 - ih * 10 / 32, y + 3, ih * 20 / 32, ih - 4, 1, 1, 10, 16, 64, 32);
            else g.image("textures/gui/cos/" + ids[i] + ".png", tx + tw / 2 - ih / 2, y + 1, ih, ih, 0, 0, 128, 128, 128, 128);
            String n = names[i]; while (g.width(n) > tw - 4 && n.length() > 3) n = n.substring(0, n.length() - 1);
            g.center(n, tx + tw / 2, y + th - 11, sel ? TXT : DIM);
        }
        return y + th + 8;
    }
    private static int cosTh = 62;
    private int cosCols() { return Math.max(1, (pw - 16 + 6) / 60); }
    private int cosRows(int n) { return (n + cosCols() - 1) / cosCols(); }
    private static String[][] cosIds() { return new String[][] { dev.mog.client.MogCosmetics.CAPES, dev.mog.client.MogCosmetics.HATS, dev.mog.client.MogCosmetics.BACKS, dev.mog.client.MogCosmetics.NECKS, dev.mog.client.MogCosmetics.PETS }; }
    private void cosmetics(Gx g, int mx, int my) {
        int top = contentTop(), bottom = contentBottom();
        cosTh = 58;
        int total = 0; for (String[] r : cosIds()) total += 12 + cosRows(r.length) * (cosTh + 6) + 2;
        scroll2 = Math.max(0, Math.min(scroll2, Math.max(0, total - (bottom - top))));
        g.scissor(px, top, px + pw, bottom);
        int y = top - (int) scroll2;
        y = cosRow(g, mx, my, y, "Плащ", dev.mog.client.MogCosmetics.CAPES, dev.mog.client.MogCosmetics.CAPE_NAMES, dev.mog.client.MogCosmetics.myCape, 0);
        y = cosRow(g, mx, my, y, "На голове", dev.mog.client.MogCosmetics.HATS, dev.mog.client.MogCosmetics.HAT_NAMES, dev.mog.client.MogCosmetics.myHat, 1);
        y = cosRow(g, mx, my, y, "На спине", dev.mog.client.MogCosmetics.BACKS, dev.mog.client.MogCosmetics.BACK_NAMES, dev.mog.client.MogCosmetics.myBack, 1);
        y = cosRow(g, mx, my, y, "На шее", dev.mog.client.MogCosmetics.NECKS, dev.mog.client.MogCosmetics.NECK_NAMES, dev.mog.client.MogCosmetics.myNeck, 1);
        cosRow(g, mx, my, y, "Питомец на плече", dev.mog.client.MogCosmetics.PETS, dev.mog.client.MogCosmetics.PET_NAMES, dev.mog.client.MogCosmetics.myPet, 1);
        g.unscissor();
        String hint = "Бесплатно. Видят все с Hit Launcher на том же сервере  ·  F5 — посмотреть на себя";
        g.textS(hint, w / 2 - g.width(hint) / 2, hintY(), 0xFFB9B5CC);
    }
    private void cosmeticsClick(double mx, double my) {
        int y = contentTop() - (int) scroll2, x = px + 8, cols = cosCols();
        String[][] ids = cosIds();
        for (int r = 0; r < ids.length; r++) {
            y += 12;
            for (int i = 0; i < ids[r].length; i++) {
                if (!in(mx, my, x + (i % cols) * 60, y + (i / cols) * (cosTh + 6), 54, cosTh)) continue;
                String v = ids[r][i];
                switch (r) {
                    case 0 -> dev.mog.client.MogCosmetics.myCape = v;
                    case 1 -> dev.mog.client.MogCosmetics.myHat = v;
                    case 2 -> dev.mog.client.MogCosmetics.myBack = v;
                    case 3 -> dev.mog.client.MogCosmetics.myNeck = v;
                    default -> dev.mog.client.MogCosmetics.myPet = v;
                }
                dev.mog.client.MogCosmetics.save();
                return;
            }
            y += cosRows(ids[r].length) * (cosTh + 6) + 2;
        }
    }

    // ---------------- Аккаунты ----------------
    private void accounts(Gx g, int mx, int my) {
        int top = contentTop(), x = px + 8, rw = pw - 16;
        String cur = Mc.userName();
        List<String> list = Accounts.list();
        String add = "Добавить аккаунт"; int aw = g.width(add) + 22;
        g.text("Ваши аккаунты  " + list.size(), x + 2, top + 4, TXT);
        g.round(x + rw - aw, top, aw, 15, in(mx, my, x + rw - aw, top, aw, 15) ? 0xFF2E2370 : 0xFF1F1E27);
        Icons.draw(g, "plus", x + rw - aw + 6, top + 3, ACC); g.text(add, x + rw - aw + 18, top + 4, TXT);
        int colW = (rw - 8) / 2, y0 = top + 22;
        for (int i = 0; i < list.size(); i++) {
            int cx = x + (i % 2) * (colW + 8), cy = y0 + (i / 2) * 34;
            if (cy > contentBottom() - 30) break;
            String n = list.get(i); boolean act = n.equals(cur), hov = in(mx, my, cx, cy, colW, 30);
            g.round(cx, cy, colW, 30, act ? 0xFF221C3D : (hov ? 0xFF1C1B23 : ROW_ON));
            g.round(cx + 6, cy + 5, 20, 20, 0xFF2E2370); g.center(n.substring(0, 1).toUpperCase(), cx + 16, cy + 11, 0xFFC4B5FD);
            g.text(n, cx + 32, cy + 6, TXT);
            g.text(act ? "Сейчас в игре" : "Оффлайн  ·  клик — войти", cx + 32, cy + 17, act ? 0xFF4ADE80 : DIM);
            if (!act && hov) Icons.draw(g, "trash", cx + colW - 16, cy + 11, in(mx, my, cx + colW - 19, cy + 8, 16, 16) ? 0xFFF87171 : DIM);
        }
        if (newNick != null) {
            int bw = 200, bx = w / 2 - bw / 2, by = py + ph / 2 - 30;
            g.fill(px, py, px + pw, py + ph, 0x99000000);
            g.round(bx, by, bw, 64, POP);
            g.text("Новый оффлайн аккаунт", bx + 10, by + 8, TXT);
            g.round(bx + 10, by + 22, bw - 20, 16, 0xFF1F1E27);
            g.text(newNick + ((System.currentTimeMillis() / 500) % 2 == 0 ? "_" : ""), bx + 15, by + 26, TXT);
            g.text(Accounts.valid(newNick) ? "Enter — добавить и войти" : "3–16 символов: латиница, цифры, _", bx + 10, by + 46, Accounts.valid(newNick) ? 0xFF4ADE80 : DIM);
        }
        String hint = "Ник сменится сразу. Если ты на сервере — перезайди, чтобы войти под новым ником";
        g.textS(hint, w / 2 - g.width(hint) / 2, hintY(), 0xFFB9B5CC);
    }
    private void accountsClick(double mx, double my, int button) {
        if (newNick != null) { newNick = null; return; }
        int top = contentTop(), x = px + 8, rw = pw - 16;
        String add = "Добавить аккаунт"; int aw = Mc.textWidth(add) + 22;
        if (in(mx, my, x + rw - aw, top, aw, 15)) { newNick = ""; return; }
        List<String> list = Accounts.list(); String cur = Mc.userName();
        int colW = (rw - 8) / 2, y0 = top + 22;
        for (int i = 0; i < list.size(); i++) {
            int cx = x + (i % 2) * (colW + 8), cy = y0 + (i / 2) * 34;
            if (!in(mx, my, cx, cy, colW, 30)) continue;
            String n = list.get(i);
            if (n.equals(cur)) return;
            if (button == 1 || in(mx, my, cx + colW - 19, cy + 8, 16, 16)) { Accounts.remove(n); Mc.notify("Аккаунт " + n + " убран"); return; }
            Mc.notify(Accounts.use(n) ? "Теперь ты " + n + (Mc.inGame() ? " — перезайди на сервер" : "") : "Не получилось сменить аккаунт");
            return;
        }
    }

    // ---------------- Команда и голос ----------------
    private static String teamName = null; private static boolean inviting; private static String inviteQ = "";
    private void button(Gx g, int x, int y, int bw, String t, boolean primary, int mx, int my) {
        boolean hov = in(mx, my, x, y, bw, 15);
        g.round(x, y, bw, 15, primary ? (hov ? 0xFF7C4DFF : ACC) : (hov ? 0xFF2A2933 : 0xFF1F1E27));
        g.text(t, x + bw / 2 - g.width(t) / 2, y + 4, primary ? 0xFFFFFFFF : TXT);
    }
    private void team(Gx g, int mx, int my) {
        int top = contentTop(), x = px + 8, rw = pw - 16, colL = 200, rx = x + colL + 10, rww = rw - colL - 10;
        String me = SkinShare.host == null ? "" : SkinShare.host.me();
        Module v = Modules.get("voice");
        // левая колонка: команда
        g.round(x, top, colL, contentBottom() - top, ROW_ON);
        if (!Squad.inSquad()) {
            g.text("Ты пока не в команде", x + 8, top + 8, TXT);
            g.text("Команда = свой чат и голос", x + 8, top + 20, DIM);
            button(g, x + 8, top + 34, colL - 16, "Создать команду", true, mx, my);
            int y = top + 58;
            if (!Squad.invites.isEmpty()) g.text("Приглашения:", x + 8, y, TXT);
            y += 12;
            for (var e : Squad.invites.entrySet()) {
                if (y > contentBottom() - 20) break;
                g.text(e.getKey() + " → «" + e.getValue() + "»", x + 8, y + 3, TXT);
                button(g, x + colL - 84, y, 38, "Да", true, mx, my); button(g, x + colL - 44, y, 38, "Нет", false, mx, my);
                y += 18;
            }
        } else {
            g.text("Команда «" + Squad.name + "»", x + 8, top + 8, TXT);
            g.text(Squad.members.size() + " в команде", x + 8, top + 20, DIM);
            int y = top + 34;
            for (String m : Squad.members) {
                if (y > contentBottom() - 44) break;
                boolean talk = Bridge.speaking.contains(m);
                g.round(x + 6, y, colL - 12, 15, talk ? 0xFF14532D : 0xFF1C1B23);
                g.text((m.equals(Squad.leader) ? "★ " : "") + m + (m.equals(me) ? " (ты)" : ""), x + 11, y + 4, TXT);
                if (talk) g.text("говорит", x + colL - 50, y + 4, 0xFF4ADE80);
                y += 17;
            }
            button(g, x + 8, contentBottom() - 38, colL - 16, "Позвать игрока", true, mx, my);
            button(g, x + 8, contentBottom() - 20, colL - 16, "Выйти из команды", false, mx, my);
        }
        // правая колонка: голос и чат
        int y = top;
        g.text("Голосовой чат", rx, y + 2, TXT);
        boolean von = v != null && v.on();
        toggle(g, rx + rww - 22, y + 1, von);
        y += 14;
        String st = !von ? "Выключен — нажми переключатель" : !Bridge.connected ? "Открой лаунчер Hit Launcher (он передаёт голос)" : !Bridge.voiceReady ? "Лаунчер включает микрофон…" : "Работает";
        g.text(st, rx, y, von && Bridge.connected && Bridge.voiceReady ? 0xFF4ADE80 : DIM);
        y += 12;
        if (v != null) {
            g.text("Кого слышать: " + v.s("mode").modeName(), rx, y, DIM); y += 10;
            g.text(v.s("ptt").bool ? "Говорить: зажми " + v.s("key").modeName() : "Говорить: всегда (микрофон открыт)", rx, y, DIM); y += 10;
            g.text("Настройки: Модули → Утилиты → Голосовой чат (ПКМ)", rx, y, 0xFF5B5870); y += 16;
        }
        g.text("Командный чат", rx, y, TXT); y += 12;
        g.text("Пиши в обычный чат с @ в начале:", rx, y, DIM); y += 10;
        g.text("@идём на ивент — увидит только команда", rx, y, 0xFFC4B5FD); y += 14;
        for (String[] l : Squad.log) {
            if (y > contentBottom() - 10) break;
            String t = l[0] + ": " + l[1]; if (g.width(t) > rww) t = t.substring(0, Math.min(t.length(), 40)) + "…";
            g.text(t, rx, y, TXT); y += 10;
        }
        // окна поверх
        if (teamName != null) {
            int bw = 210, bx = w / 2 - bw / 2, by = py + ph / 2 - 30;
            g.fill(px, py, px + pw, py + ph, 0x99000000);
            g.round(bx, by, bw, 64, POP);
            g.text("Название команды", bx + 10, by + 8, TXT);
            g.round(bx + 10, by + 22, bw - 20, 16, 0xFF1F1E27);
            g.text(teamName + ((System.currentTimeMillis() / 500) % 2 == 0 ? "_" : ""), bx + 15, by + 26, TXT);
            g.text("Enter — создать, Esc — отмена", bx + 10, by + 46, DIM);
        }
        if (inviting) {
            List<String> on = inviteList(me);
            int bw = 240, bh = Math.min(ph - 20, 46 + Math.max(1, on.size()) * 14), bx = w / 2 - bw / 2, by = py + 10;
            g.fill(px, py, px + pw, py + ph, 0x99000000);
            g.round(bx, by, bw, bh, POP);
            g.text("Кого позвать? Напиши ник и нажми Enter", bx + 8, by + 6, TXT);
            g.round(bx + 6, by + 17, bw - 12, 14, 0xFF15141B);
            g.text(inviteQ.isEmpty() && (System.currentTimeMillis() / 500) % 2 == 0 ? "Ник игрока…" : inviteQ + ((System.currentTimeMillis() / 500) % 2 == 0 ? "_" : ""), bx + 11, by + 20, inviteQ.isEmpty() ? DIM : TXT);
            if (on.isEmpty()) g.text(inviteQ.isEmpty() ? "Начни вводить ник" : "Enter — позвать «" + inviteQ + "»", bx + 8, by + 36, DIM);
            for (int i = 0; i < on.size(); i++) {
                int yy = by + 36 + i * 14; if (yy > by + bh - 12) break;
                boolean hov = in(mx, my, bx + 4, yy - 2, bw - 8, 13);
                if (hov) g.round(bx + 4, yy - 2, bw - 8, 13, 0xFF2A2933);
                boolean mog = dev.mog.client.MogMarkers.isMogUser(on.get(i));
                g.text(on.get(i) + (mog ? "  · Hit Launcher" : ""), bx + 10, yy + 1, mog ? 0xFFC4B5FD : TXT);
            }
        }
        String hint = "Команда: свой чат (@текст) и голос  ·  ★ — лидер  ·  ПКМ по игроку (лидер) — убрать";
        g.textS(hint, w / 2 - g.width(hint) / 2, hintY(), 0xFFB9B5CC);
    }
    /** Подходящие ники: все игроки на сервере (не только с лаунчером), по введённому тексту. */
    private static List<String> inviteList(String me) {
        List<String> on = new ArrayList<>(); String q = inviteQ.toLowerCase(java.util.Locale.ROOT);
        if (SkinShare.host != null) for (String n : SkinShare.host.online())
            if (!n.equalsIgnoreCase(me) && !Squad.isMember(n) && n.toLowerCase(java.util.Locale.ROOT).contains(q)) on.add(n);
        on.sort((a, b) -> Boolean.compare(!dev.mog.client.MogMarkers.isMogUser(a), !dev.mog.client.MogMarkers.isMogUser(b)));
        return on.size() > 12 ? on.subList(0, 12) : on;
    }
    private void teamClick(double mx, double my, int button) {
        int top = contentTop(), x = px + 8, rw = pw - 16, colL = 200, rx = x + colL + 10, rww = rw - colL - 10;
        String me = SkinShare.host == null ? "" : SkinShare.host.me();
        if (teamName != null) { teamName = null; return; }
        if (inviting) {
            List<String> on = inviteList(me);
            int bw = 240, bx = w / 2 - bw / 2, by = py + 10;
            if (in(mx, my, bx + 6, by + 17, bw - 12, 14)) return;
            for (int i = 0; i < on.size(); i++) { int yy = by + 36 + i * 14; if (in(mx, my, bx + 4, yy - 2, bw - 8, 13)) { Squad.invite(on.get(i)); break; } }
            inviting = false; inviteQ = ""; return;
        }
        if (in(mx, my, rx + rww - 22, top + 1, 20, 10)) { Module v = Modules.get("voice"); if (v != null) { v.toggle(); Modules.save(); } return; }
        if (!Squad.inSquad()) {
            if (in(mx, my, x + 8, top + 34, colL - 16, 15)) { teamName = ""; return; }
            int y = top + 70;
            for (String k : new ArrayList<>(Squad.invites.keySet())) {
                if (in(mx, my, x + colL - 84, y, 38, 15)) { Squad.accept(k); return; }
                if (in(mx, my, x + colL - 44, y, 38, 15)) { Squad.decline(k); return; }
                y += 18;
            }
        } else {
            if (in(mx, my, x + 8, contentBottom() - 38, colL - 16, 15)) { inviting = true; return; }
            if (in(mx, my, x + 8, contentBottom() - 20, colL - 16, 15)) { Squad.leave(); return; }
            int y = top + 34;
            for (String m : new ArrayList<>(Squad.members)) { if (button == 1 && in(mx, my, x + 6, y, colL - 12, 15) && !m.equals(me)) { Squad.kick(m); return; } y += 17; }
        }
    }

    // ---------------- Музыка (управление лаунчером из игры) ----------------
    private static String musicQuery = null; private static boolean volDrag; private static int chipScroll, chipMax;
    private static final String[][] MCHIPS = { { "phonk", "Фонк" }, { "ru", "Топ России" }, { "world", "Топ мира" }, { "rurap", "Русский рэп" }, { "rap", "Рэп" }, { "pop", "Поп" }, { "edm", "Электро" }, { "drift", "Дрифт-фонк" }, { "gym", "Для катки" }, { "lofi", "Lo-fi" }, { "rock", "Рок" }, { "hits", "Радио" }, { "fav", "Избранное" } };
    private int playerY() { return contentBottom() - 34; }
    private void music(Gx g, int mx, int my) {
        int top = contentTop(), x = px + 8, rw = pw - 16;
        if (!Bridge.connected) {
            int cy = top + (contentBottom() - top) / 2;
            g.center("Лаунчер Hit Launcher не открыт", w / 2, cy - 12, TXT);
            g.center("Музыка играет через лаунчер — открой его (можно свернуть) и перезайди в мир", w / 2, cy + 2, DIM);
            return;
        }
        // поиск
        boolean typing = musicQuery != null;
        g.round(x, top, rw, 16, typing ? 0xFF231F33 : 0xFF1C1B23);
        Icons.draw(g, "search", x + 5, top + 4, typing ? TXT : DIM);
        g.text(typing ? musicQuery + ((System.currentTimeMillis() / 500) % 2 == 0 ? "_" : "") : "Найти трек, артиста или радио… (клик, Enter — искать)", x + 17, top + 4, typing ? TXT : DIM);
        // подборки — одна строка, листается колесом
        int cy = top + 20, cx = x - chipScroll;
        g.scissor(x, cy, x + rw, cy + 13);
        for (String[] c : MCHIPS) {
            int cw = g.width(c[1]) + 12;
            boolean hov = in(mx, my, cx, cy, cw, 13) && mx >= x && mx < x + rw;
            g.round(cx, cy, cw, 13, hov ? 0xFF2E2370 : 0xFF1F1E27); g.text(c[1], cx + 6, cy + 3, TXT);
            cx += cw + 4;
        }
        g.unscissor();
        chipMax = Math.max(0, cx + chipScroll - x - rw);
        int ly = cy + 18, lb = playerY() - 4;
        g.text(Bridge.musicLoading ? "Загружаю…" : Bridge.resultsTitle.isEmpty() ? "Выбери подборку или найди трек" : Bridge.resultsTitle, x + 2, ly - 2, DIM);
        ly += 10;
        List<String[]> res = Bridge.results;
        int rowH = 16, total = res.size() * rowH;
        scroll2 = Math.max(0, Math.min(scroll2, Math.max(0, total - (lb - ly))));
        g.scissor(px, ly, px + pw, lb);
        for (int i = 0; i < res.size(); i++) {
            int ry = ly + i * rowH - (int) scroll2;
            if (ry + rowH < ly || ry > lb) continue;
            boolean cur = i == Bridge.musicIndex, hov = in(mx, my, x, ry, rw, rowH - 1) && my >= ly && my < lb;
            if (cur || hov) g.round(x, ry, rw, rowH - 1, cur ? 0xFF2A2150 : 0xFF17161D);
            String t = res.get(i)[0], a = res.get(i)[1];
            String num = (i + 1) + "";
            g.text(num, x + 4, ry + 4, 0xFF5B5870);
            if (g.width(t) > rw / 2) t = t.substring(0, Math.min(t.length(), 34)) + "…";
            g.text(t, x + 20, ry + 4, cur ? 0xFFC4B5FD : TXT);
            String aa = ("radio".equals(res.get(i)[2]) ? "радио · " : "") + a;
            if (g.width(aa) > rw / 2 - 40) aa = aa.substring(0, Math.min(aa.length(), 26)) + "…";
            g.text(aa, x + rw - 6 - g.width(aa), ry + 4, DIM);
        }
        g.unscissor();
        // плеер
        int py0 = playerY();
        g.round(x, py0, rw, 30, 0xFF17161D);
        String title = Bridge.musicHas ? Bridge.musicTitle : "Ничего не играет";
        if (g.width(title) > rw - 190) title = title.substring(0, Math.min(title.length(), 30)) + "…";
        g.text(title, x + 8, py0 + 6, TXT);
        if (Bridge.musicDur > 0) {
            int bw = rw - 196; double f = Math.min(1, Bridge.musicPos / Bridge.musicDur);
            g.round(x + 8, py0 + 20, bw, 2, 0x30FFFFFF); g.round(x + 8, py0 + 20, Math.max(2, (int) (bw * f)), 2, ACC);
        } else if (Bridge.musicHas) g.text("эфир", x + 8, py0 + 18, DIM);
        String[] k = { "prev", Bridge.musicPlaying ? "pause" : "play", "stop", "next" };
        int bx = x + rw - 178;
        for (int i = 0; i < 4; i++) {
            int bcx = bx + i * 20 + 8; boolean hov = in(mx, my, bcx - 8, py0 + 7, 16, 16);
            g.round(bcx - 8, py0 + 7, 16, 16, i == 1 ? ACC : hov ? 0xFF2A2933 : 0xFF1F1E27);
            MusicIsland.icon(g, k[i], bcx, py0 + 15, 0xFFFFFFFF, 1f);
        }
        // громкость
        int vx = x + rw - 92, vw = 80, vy = py0 + 14;
        Icons.draw(g, "music", vx - 12, vy - 4, DIM);
        g.round(vx, vy, vw, 3, 0x30FFFFFF); g.round(vx, vy, Math.max(3, (int) (vw * Bridge.musicVol)), 3, ACC);
        g.round(vx + (int) (vw * Bridge.musicVol) - 3, vy - 2, 7, 7, 0xFFFFFFFF);
        if (volDrag && dev.mog.client.core.Mc.mouseDown(0)) { double v = Math.max(0, Math.min(1, (mx - vx) / (double) vw)); if (Math.abs(v - Bridge.musicVol) > 0.02) { Bridge.musicVol = v; Bridge.command("vol:" + String.format(java.util.Locale.ROOT, "%.2f", v)); } }
        else volDrag = false;
        String hint = "Клик — играть  ·  квадрат — выключить  ·  колесо над подборками — листать";
        g.textS(hint, w / 2 - g.width(hint) / 2, hintY(), 0xFFB9B5CC);
    }
    private void musicClick(double mx, double my, int button) {
        if (!Bridge.connected) return;
        int top = contentTop(), x = px + 8, rw = pw - 16;
        if (in(mx, my, x, top, rw, 16)) { musicQuery = musicQuery == null ? "" : musicQuery; return; }
        musicQuery = null;
        int cy = top + 20, cx = x - chipScroll;
        for (String[] c : MCHIPS) {
            int cw = Mc.textWidth(c[1]) + 12;
            if (in(mx, my, cx, cy, cw, 13) && mx >= x && mx < x + rw) { Bridge.command("chart:" + c[0]); scroll2 = 0; return; }
            cx += cw + 4;
        }
        int py0 = playerY(), bx = x + rw - 178;
        String[] cmd = { "prev", "toggle", "stop", "next" };
        for (int i = 0; i < 4; i++) { int bcx = bx + i * 20 + 8; if (in(mx, my, bcx - 8, py0 + 7, 16, 16)) { Bridge.command(cmd[i]); return; } }
        int vx = x + rw - 92; if (in(mx, my, vx - 4, py0 + 8, 88, 14)) { volDrag = true; return; }
        int ly = cy + 28, lb = py0 - 4, rowH = 16;
        if (my >= ly && my < lb) { int i = (int) ((my - ly + scroll2) / rowH); if (i >= 0 && i < Bridge.results.size()) Bridge.command("play:" + i); }
    }

    // ---------------- Помощь ----------------
    private static final String[][] HELP = {
        { "Как открыть меню", "Правый Shift — это меню. Внизу вкладки: Модули, Метки, Ивенты, Конфиги, Кнопки, Косметика, Аккаунты, Команда, Помощь." },
        { "Модули", "Сверху категории (Визуалы, HUD, Утилиты…). ЛКМ по модулю — вкл/выкл. Фиолетовая шестерёнка справа (или ПКМ) — все его настройки. Значок клавиши — назначить кнопку. Лупа — поиск по названию." },
        { "Музыка", "В лаунчере вкладка «Музыка»: поиск по названию, топы, фонк, радио. Включи трек и заходи в игру — музыка играет в фоне, музыка Minecraft сама выключится. В игре: Pause — пауза, Page Down — следующий трек." },
        { "Звуки мобов", "Модули → Утилиты → «Звуки игры» → ПКМ: галочка «Звуки мобов». Там же можно вернуть музыку Minecraft." },
        { "Команда", "Вкладка «Команда» (значок людей) → «Создать команду» → «Позвать игрока». Друг увидит приглашение у себя в этой же вкладке и нажмёт «Да». Работает только у игроков с Hit Launcher." },
        { "Командный чат", "Пиши в обычный чат, начиная с @ — например «@идём на ивент». Это увидят только люди из команды, остальные — нет." },
        { "Голосовой чат", "Модули → Утилиты → «Голосовой чат» (или переключатель во вкладке «Команда»). Лаунчер должен быть открыт — он берёт микрофон. Говорить — зажми B (кнопку меняешь в настройках модуля). Слышат только игроки с Hit Launcher: рядом с тобой и вся команда." },
        { "Эмоции", "M — колесо анимаций (танец «Я тебя могну» и другие). Любое движение — отмена." },
        { "Метки", "Колёсико мыши — метка для друзей там, куда смотришь. Метки аирдропов и ивентов ставятся сами из чата и боссбара. Метки построек — Модули → Визуалы → «Метки построек»." },
        { "Скин", "Свой скин рисуется в лаунчере во вкладке «Скин». В игре его видят игроки с Hit Launcher (F5 — посмотреть на себя)." },
        { "Запись", "F8 — начать/остановить запись видео (Xbox Game Bar). Видео — в папке «Видео → Клипы»." },
        { "HUD", "Модули → HUD: что показывать на экране. «Редактор HUD» — расставить плашки мышкой. «Размер HUD» — мельче/крупнее." },
    };
    private void help(Gx g, int mx, int my) {
        int top = contentTop(), bottom = contentBottom(), x = px + 10, rw = pw - 20;
        // разбиваем текст на строки по ширине
        List<String[]> lines = new ArrayList<>();
        for (String[] h : HELP) {
            lines.add(new String[] { h[0], "T" });
            StringBuilder cur = new StringBuilder();
            for (String word : h[1].split(" ")) {
                if (g.width(cur + " " + word) > rw - 6) { lines.add(new String[] { cur.toString(), "B" }); cur = new StringBuilder(); }
                if (cur.length() > 0) cur.append(' '); cur.append(word);
            }
            if (cur.length() > 0) lines.add(new String[] { cur.toString(), "B" });
            lines.add(new String[] { "", "S" });
        }
        int total = 0; for (String[] l : lines) total += l[1].equals("T") ? 12 : l[1].equals("S") ? 5 : 10;
        scroll2 = Math.max(0, Math.min(scroll2, Math.max(0, total - (bottom - top))));
        g.scissor(px, top, px + pw, bottom);
        int y = top - (int) scroll2;
        for (String[] l : lines) {
            if (l[1].equals("T")) { g.round(x, y + 1, 2, 8, ACC); g.text(l[0], x + 6, y + 1, TXT); y += 12; }
            else if (l[1].equals("S")) y += 5;
            else { g.text(l[0], x + 6, y, DIM); y += 10; }
        }
        g.unscissor();
        String hint = "Колёсико — листать  ·  Правый Shift или Esc — закрыть";
        g.textS(hint, w / 2 - g.width(hint) / 2, hintY(), 0xFFB9B5CC);
    }

    // ---------------- Метки ----------------
    private void marks(Gx g, int mx, int my) {
        List<Waypoints.Wp> list = Waypoints.here();
        int top = contentTop(), lx = px + 8, lw = 150;
        g.round(lx, top, lw, 16, 0xFF1C1B23); Icons.draw(g, "search", lx + 5, top + 4, DIM); g.text("Метки этого мира", lx + 17, top + 4, DIM);
        Icons.draw(g, "plus", lx + lw - 14, top + 4, in(mx, my, lx + lw - 16, top, 16, 16) ? TXT : ACC);
        int yy = top + 22;
        for (Waypoints.Wp wp : list) {
            if (yy > contentBottom() - 20) break;
            boolean sel = wp == selWp;
            g.round(lx, yy, lw, 22, sel ? ROW_ON : (in(mx, my, lx, yy, lw, 22) ? 0xFF141319 : 0xFF121117));
            g.fill(lx + 6, yy + 7, lx + 10, yy + 15, wp.color);
            g.text(wp.name, lx + 14, yy + 3, wp.visible ? TXT : TXT_OFF);
            g.text((int) wp.x + " " + (int) wp.y + " " + (int) wp.z, lx + 14, yy + 12, DIM);
            yy += 25;
        }
        for (int i = list.size(); i < 6 && yy < contentBottom() - 20; i++) { g.round(lx, yy, lw, 22, 0xFF141319); yy += 25; }
        int rx = lx + lw + 10, rw = px + pw - 8 - rx, cy = top + (contentBottom() - top) / 2;
        if (selWp == null || !list.contains(selWp)) {
            selWp = null;
            g.center("У вас нету меток ;(", rx + rw / 2, cy - 20, TXT);
            g.center("Нажмите на плюсик, и добавьте новую метку.", rx + rw / 2, cy - 6, DIM);
            String b = "Создать новую метку"; int bw = g.width(b) + 24;
            g.round(rx + rw / 2 - bw / 2, cy + 8, bw, 16, in(mx, my, rx + rw / 2 - bw / 2, cy + 8, bw, 16) ? 0xFF24232C : 0xFF1C1B23);
            Icons.draw(g, "plus", rx + rw / 2 - bw / 2 + 6, cy + 12, DIM); g.text(b, rx + rw / 2 - bw / 2 + 18, cy + 12, DIM);
        } else {
            Waypoints.Wp wp = selWp;
            g.text((renaming ? wp.name + ((System.currentTimeMillis() / 500) % 2 == 0 ? "_" : "") : wp.name), rx, top + 4, TXT);
            g.text("X " + (int) wp.x + "   Y " + (int) wp.y + "   Z " + (int) wp.z, rx, top + 18, DIM);
            double[] me = Mc.myPos();
            g.text("До метки: " + (int) Math.sqrt(Math.pow(wp.x - me[0], 2) + Math.pow(wp.z - me[2], 2)) + " м", rx, top + 30, DIM);
            String[] btn = { wp.visible ? "Скрыть" : "Показать", "Цвет: " + colorName(wp.color), "Переименовать", "Сюда (моя позиция)", "Удалить" };
            for (int i = 0; i < btn.length; i++) {
                int by = top + 48 + i * 22;
                g.round(rx, by, 130, 18, in(mx, my, rx, by, 130, 18) ? 0xFF24232C : 0xFF1C1B23);
                g.text(btn[i], rx + 8, by + 5, i == 4 ? 0xFFF87171 : TXT);
            }
            if (renaming) g.text("Печатай название, Enter — готово", rx, top + 48 + 5 * 22 + 4, DIM);
        }
    }
    private static String colorName(int c) { for (int i = 0; i < Waypoints.COLORS.length; i++) if (Waypoints.COLORS[i] == c) return Waypoints.COLOR_NAMES[i]; return "свой"; }

    // ---------------- Ивенты ----------------
    private void events(Gx g, int mx, int my) {
        List<String[]> ev = MogMarkers.events();
        int top = contentTop();
        if (ev.isEmpty()) {
            int cy = top + (contentBottom() - top) / 2;
            g.center("Ивентов пока нет", w / 2, cy - 12, TXT);
            g.center("Когда сервер напишет в чат ивент с координатами, он появится здесь и на экране", w / 2, cy + 2, DIM);
            return;
        }
        int colW = (pw - 24) / 2;
        for (int i = 0; i < ev.size() && i < 16; i++) {
            String[] e = ev.get(i);
            int x = px + 8 + (i % 2) * (colW + 8), y = top + (i / 2) * 32;
            if (y > contentBottom() - 28) break;
            g.round(x, y, colW, 28, ROW_ON);
            String n = e[0]; if (g.width(n) > colW - 70) n = n.substring(0, Math.min(n.length(), 18)) + "…";
            g.text(n, x + 8, y + 5, TXT); g.text(e[2], x + 10 + g.width(n), y + 5, 0xFF5B5870);
            g.text(e[1], x + 8, y + 16, DIM);
            g.round(x + colW - 54, y + 8, 46, 12, 0xFF2E2370); g.text(e[3] + " м", x + colW - 50, y + 10, 0xFFC4B5FD);
        }
    }

    // ---------------- Конфигурации ----------------
    private void configs(Gx g, int mx, int my) {
        int top = contentTop();
        g.round(px + 8, top, pw - 60, 16, 0xFF1C1B23); Icons.draw(g, "search", px + 13, top + 4, DIM); g.text("Конфиги этого компьютера", px + 25, top + 4, DIM);
        Icons.draw(g, "plus", px + pw - 46, top + 4, in(mx, my, px + pw - 48, top, 14, 16) ? TXT : ACC);
        boolean ih = in(mx, my, px + pw - 140, top, 86, 16);
        g.round(px + pw - 140, top, 86, 16, ih ? 0xFF2A2933 : 0xFF1C1B23); g.text("Вставить код", px + pw - 132, top + 4, ih ? TXT : ACC);
        Icons.draw(g, "disk", px + pw - 28, top + 4, in(mx, my, px + pw - 30, top, 16, 16) ? TXT : DIM);
        List<String[]> cfg = Modules.configs();
        Icons.draw(g, "box", px + 10, top + 23, TXT); g.text("Ваши конфиги  " + cfg.size(), px + 23, top + 24, TXT);
        int colW = (pw - 24) / 2;
        for (int i = 0; i < cfg.size(); i++) {
            int x = px + 8 + (i % 2) * (colW + 8), y = top + 38 + (i / 2) * 40;
            if (y > contentBottom() - 34) break;
            boolean act = cfg.get(i)[0].equals(Modules.activeConfig);
            g.round(x, y, colW, 34, in(mx, my, x, y, colW, 34) ? 0xFF1C1B23 : ROW_ON);
            g.round(x + 6, y + 4, 44, 10, 0xFF2A2933); g.text("Ваш конфиг", x + 8, y + 5, 0xFFB9B5CC);
            g.text(cfg.get(i)[0], x + 8, y + 16, TXT);
            g.text("Изменён " + cfg.get(i)[1], x + 8, y + 26, 0xFF5B5870);
            g.round(x + colW - 18, y + 12, 11, 11, act ? ACC : TRACK_OFF); if (act) Icons.draw(g, "check", x + colW - 17, y + 13, 0xFFFFFFFF);
        }
        String hint = "ЛКМ — включить  ·  колёсико — код для друга  ·  + — новый  ·  диск — сохранить  ·  ПКМ дважды — удалить";
        g.textS(hint, w / 2 - g.width(hint) / 2, hintY(), 0xFFB9B5CC);
    }

    // ---------------- ввод ----------------
    public boolean click(double mx, double my, int button) {
        if (page == Page.STUDIO) { try { return studio.click(mx, my, button); } catch (Throwable t) { crashGuard(t); return true; } }
        if (aiClick(mx, my)) return true;
        if (bindFor != null || zoomBind || bindCmd >= 0) {
            if (button >= 2) { setBind(1000 + button); return true; }
            bindFor = null; zoomBind = false; bindCmd = -1; return true;
        }
        // нижняя панель
        int dx = dockX(), dy = dockY();
        for (int i = 0; i < DOCK_N; i++) if (in(mx, my, dx + 6 + i * 25, dy + 3, 20, 18)) { page = Page.values()[i]; settingsFor = null; scroll = 0; scroll2 = 0; editCmd = -1; bindCmd = -1; newNick = null; teamName = null; inviting = false; return true; }
        // шапка
        int ix = px + pw - 58;
        if (in(mx, my, ix + 14, py + 7, 12, 14)) { Mc.notify("Больше настроек — в лаунчере Hit Launcher"); return true; }
        if (editRect != null && in(mx, my, editRect[0], editRect[1], editRect[2], editRect[3])) { try { Modules.get("hud_editor").action.run(); } catch (Throwable ignored) {} return true; }
        if (handRect != null && in(mx, my, handRect[0], handRect[1], handRect[2], handRect[3])) { try { HudEditor.handTab = 0; Modules.get("custom_hand").set(true); Modules.get("hud_editor").action.run(); Mc.notify("Наведи на меч: ЛКМ — двигать, колесо — размер, СКМ — сброс"); } catch (Throwable ignored) {} return true; }
        if (page == Page.MODULES && in(mx, my, ix - 2, py + 7, 12, 14)) { query = query == null ? "" : null; scroll = 0; return true; }
        if (page == Page.MODULES && query == null) {
            int tx = px + 34;
            for (Module.Cat c : Module.Cat.values()) {
                int tw = Mc.textWidth(c.title);
                if (in(mx, my, tx - 2, py + 6, tw + 4, 16)) { cat = c; scroll = 0; settingsFor = null; return true; }
                tx += tw + 14;
            }
        }
        if (settingsFor != null && page == Page.MODULES && settingsClick(mx, my, button)) return true;
        switch (page) {
            case MODULES -> {
                Module m = hovered(mx, my);
                if (m == null) { settingsFor = null; return true; }
                int[] r = rowPos(m);
                if (button == 1) { settingsFor = settingsFor == m ? null : m; spScroll = 0; return true; }
                boolean hs = !m.settings.isEmpty() || m.id.equals("crosshair") || m.id.equals("zoom");
                if (hs && in(mx, my, r[0] + r[2] - 50, r[1], 20, 24)) { settingsFor = settingsFor == m ? null : m; spScroll = 0; return true; }
                if (in(mx, my, r[0] + r[2] - 70, r[1], 18, 24)) { bindFor = m; return true; }
                if (m.action != null) { m.action.run(); return true; }
                m.toggle(); Modules.save();
            }
            case MARKS -> marksClick(mx, my);
            case CONFIGS -> configsClick(mx, my, button);
            case BINDS -> bindsClick(mx, my, button);
            case COSMETICS -> cosmeticsClick(mx, my);
            case ACCOUNTS -> accountsClick(mx, my, button);
            case TEAM -> teamClick(mx, my, button);
            case MUSIC -> musicClick(mx, my, button);
            case MODS -> modsClick(mx, my, button);
            default -> {}
        }
        return true;
    }

    private boolean settingsClick(double mx, double my, int button) {
        Module m = settingsFor;
        int x = spX(), y = py + 30, sw = 160;
        if (mx < x || mx > x + sw) return false;
        int yy = y + 22 + wrapCount(m.desc, sw - 16) * 10 + 4 + (m.id.equals("crosshair") ? 66 : 0);
        if (my < yy - 2 || my > h - 10) return true;
        yy -= spScroll;
        for (Setting s : m.settings) {
            if (my >= yy - 2 && my < yy + 28) {
                switch (s.type) {
                    case BOOL -> s.bool = !s.bool;
                    case MODE -> s.mode = (s.mode + (button == 1 ? s.modes.length - 1 : 1)) % s.modes.length;
                    case NUM -> { dragging = s; dragX = x + 8; dragW = sw - 16; drag(mx); }
                }
                s.changed(); Modules.save(); return true;
            }
            yy += 30;
        }
        if (m.id.equals("zoom") && my >= yy - 2 && my < yy + 28) { zoomBind = true; return true; }
        return true;
    }
    private static int wrapCount(String s, int width) { // столько же строк, сколько при отрисовке (оценка по ширине символа)
        int lines = 1, cur = 0;
        for (String word : s.split(" ")) { int ww = Mc.textWidth(word + " "); if (cur + ww > width && cur > 0) { lines++; cur = ww; } else cur += ww; }
        return lines;
    }

    private void drag(double mx) {
        Setting s = dragging; if (s == null) return;
        double k = Math.max(0, Math.min(1, (mx - dragX) / dragW));
        double v = s.min + k * (s.max - s.min);
        v = Math.round(v / s.step) * s.step;
        if (v != s.num) { s.num = v; s.changed(); }
    }
    public void dragged(double mx, double my) { if (page == Page.STUDIO) { try { studio.dragged(mx, my); } catch (Throwable t) { crashGuard(t); } return; } drag(mx); }
    public void released() { if (page == Page.STUDIO) studio.released(); if (dragging != null) { dragging = null; Modules.save(); } }

    private void marksClick(double mx, double my) {
        List<Waypoints.Wp> list = Waypoints.here();
        int top = contentTop(), lx = px + 8, lw = 150;
        if (in(mx, my, lx + lw - 16, top, 16, 16)) { selWp = Waypoints.create(); return; }
        int yy = top + 22;
        for (Waypoints.Wp wp : list) { if (in(mx, my, lx, yy, lw, 22)) { selWp = wp; renaming = false; return; } yy += 25; }
        int rx = lx + lw + 10, rw = px + pw - 8 - rx, cy = top + (contentBottom() - top) / 2;
        if (selWp == null) {
            int bw = Mc.textWidth("Создать новую метку") + 24;
            if (in(mx, my, rx + rw / 2 - bw / 2, cy + 8, bw, 16)) selWp = Waypoints.create();
            return;
        }
        for (int i = 0; i < 5; i++) {
            if (!in(mx, my, rx, top + 48 + i * 22, 130, 18)) continue;
            switch (i) {
                case 0 -> selWp.visible = !selWp.visible;
                case 1 -> { int ci = 0; for (int j = 0; j < Waypoints.COLORS.length; j++) if (Waypoints.COLORS[j] == selWp.color) ci = j; selWp.color = Waypoints.COLORS[(ci + 1) % Waypoints.COLORS.length]; }
                case 2 -> { renaming = true; selWp.name = ""; }
                case 3 -> { double[] p = Mc.myPos(); selWp.x = Math.floor(p[0]) + .5; selWp.y = Math.floor(p[1]); selWp.z = Math.floor(p[2]) + .5; }
                case 4 -> { Waypoints.remove(selWp); selWp = null; renaming = false; return; }
            }
            Waypoints.save(); return;
        }
    }

    private static String delAsk; private static long delAskAt;
    private void configsClick(double mx, double my, int button) {
        int top = contentTop();
        if (in(mx, my, px + pw - 48, top, 14, 16)) { String n = "config_" + (Modules.configs().size() + 1); Modules.saveConfig(n); Modules.activeConfig = n; Modules.save(); Mc.notify("Сохранён конфиг " + n); return; }
        if (in(mx, my, px + pw - 30, top, 16, 16)) { Modules.saveConfig(Modules.activeConfig); Mc.notify("Конфиг " + Modules.activeConfig + " сохранён"); return; }
        if (in(mx, my, px + pw - 140, top, 86, 16)) { String n = Modules.importCode(Mc.clip()); Mc.notify(n == null ? "В буфере нет кода конфига (он начинается с HIT-)" : "Добавлен конфиг «" + n + "»"); return; }
        List<String[]> cfg = Modules.configs(); int colW = (pw - 24) / 2;
        for (int i = 0; i < cfg.size(); i++) {
            int x = px + 8 + (i % 2) * (colW + 8), y = top + 38 + (i / 2) * 40;
            if (!in(mx, my, x, y, colW, 34)) continue;
            String n = cfg.get(i)[0];
            if (button == 2) { if (n.equals(Modules.activeConfig)) Modules.saveConfig(n); String c = Modules.shareCode(n); if (c != null) { Mc.setClip(c); Mc.notify("Код конфига «" + n + "» скопирован — отправь другу"); } return; }
            if (button == 1) { if (n.equals(Modules.activeConfig)) Mc.notify("Нельзя удалить включённый конфиг"); else if (n.equals(delAsk) && System.currentTimeMillis() - delAskAt < 4000) { Modules.deleteConfig(n); delAsk = null; Mc.notify("Конфиг " + n + " удалён"); } else { delAsk = n; delAskAt = System.currentTimeMillis(); Mc.notify("Удалить «" + n + "»? Нажми ПКМ ещё раз"); } }
            else { Modules.backupIfDirty(); Modules.loadConfig(n); Mc.notify("Включён конфиг " + n); }
            return;
        }
    }

    public void scrolled(double mx, double my, double amount) {
        if (page == Page.STUDIO) { try { studio.scrolled(mx, my, amount); } catch (Throwable t) { crashGuard(t); } return; }
        if (settingsFor != null && page == Page.MODULES && mx >= spX() && mx <= spX() + 160) { spScroll -= (int) (amount * 18); return; }
        if (page == Page.MUSIC && my >= contentTop() + 18 && my < contentTop() + 35) { chipScroll = (int) Math.max(0, Math.min(chipMax, chipScroll - amount * 30)); return; }
        if (page == Page.MODULES) scroll -= amount * 18; else scroll2 -= amount * 18;
    }

    private void setBind(int key) {
        if (bindCmd >= 0) { dev.mog.client.MogBinds.setCode(bindCmd, key); if (key >= 0 && dev.mog.client.MogBinds.text(bindCmd).equals("/")) editCmd = bindCmd; bindCmd = -1; return; }
        if (zoomBind) Modules.zoomKey = key; else bindFor.key = key;
        bindFor = null; zoomBind = false; Modules.save();
    }

    /** Возвращает true, если клавишу обработали. */
    public boolean key(int key) {
        if (page == Page.STUDIO) { if (key == 344) { close.run(); return true; } try { return studio.key(key); } catch (Throwable t) { crashGuard(t); return true; } }
        if (AiChat.open) {
            if (key == 256) { AiChat.open = false; return true; }
            if (key == 259) { if (!AiChat.input.isEmpty()) AiChat.input = AiChat.input.substring(0, AiChat.input.length() - 1); return true; }
            if (key == 257 || key == 335) { AiChat.ask(AiChat.input, null); AiChat.input = ""; return true; }
            if (key == 344) { close.run(); return true; }
            return true;
        }
        if (musicQuery != null) {
            if (key == 256) musicQuery = null;
            else if (key == 259 && !musicQuery.isEmpty()) musicQuery = musicQuery.substring(0, musicQuery.length() - 1);
            else if ((key == 257 || key == 335) && musicQuery.trim().length() > 1) { Bridge.command("search:" + musicQuery.trim()); musicQuery = null; scroll2 = 0; }
            return true;
        }
        if (teamName != null) {
            if (key == 256) teamName = null;
            else if (key == 259 && !teamName.isEmpty()) teamName = teamName.substring(0, teamName.length() - 1);
            else if (key == 257 || key == 335) { Squad.create(teamName); teamName = null; }
            return true;
        }
        if (inviting) {
            if (key == 256) { inviting = false; inviteQ = ""; }
            else if (key == 259 && !inviteQ.isEmpty()) inviteQ = inviteQ.substring(0, inviteQ.length() - 1);
            else if ((key == 257 || key == 335) && inviteQ.trim().length() >= 3) { Squad.invite(inviteQ.trim()); inviting = false; inviteQ = ""; }
            return true;
        }
        if (newNick != null) {
            if (key == 256) newNick = null;
            else if (key == 259 && !newNick.isEmpty()) newNick = newNick.substring(0, newNick.length() - 1);
            else if ((key == 257 || key == 335) && Accounts.valid(newNick)) { String n = newNick; newNick = null; Accounts.add(n); Mc.notify(Accounts.use(n) ? "Теперь ты " + n : "Аккаунт добавлен"); }
            return true;
        }
        if (editCmd >= 0) {
            String t = dev.mog.client.MogBinds.text(editCmd);
            if (key == 257 || key == 335 || key == 256) { dev.mog.client.MogBinds.save(); editCmd = -1; }
            else if (key == 259 && !t.isEmpty()) dev.mog.client.MogBinds.setText(editCmd, t.substring(0, t.length() - 1));
            return true;
        }
        if (modBind != null) {
            if (key == 256) modBind = null;
            else { ModList.bind(modBind, key == 261 || key == 259 ? -1 : key); modBind = null; }
            return true;
        }
        if (bindFor != null || zoomBind || bindCmd >= 0) {
            if (key == 256) { if (bindCmd >= 0 && dev.mog.client.MogBinds.code(bindCmd) < 0) dev.mog.client.MogBinds.remove(bindCmd); bindFor = null; zoomBind = false; bindCmd = -1; }
            else if (key == 261 || key == 259) setBind(-1);
            else setBind(key);
            return true;
        }
        if (renaming && selWp != null) {
            if (key == 257 || key == 335 || key == 256) { renaming = false; if (selWp.name.isBlank()) selWp.name = "Метка"; Waypoints.save(); }
            else if (key == 259 && !selWp.name.isEmpty()) selWp.name = selWp.name.substring(0, selWp.name.length() - 1);
            return true;
        }
        if (query != null) {
            if (key == 256) { query = null; return true; }
            if (key == 259) { if (!query.isEmpty()) query = query.substring(0, query.length() - 1); return true; }
        }
        if (key == 256) { if (settingsFor != null) { settingsFor = null; return true; } close.run(); return true; }
        if (key == 344) { close.run(); return true; }
        return false;
    }
    public boolean chr(String s) {
        if (page == Page.STUDIO) { try { return studio.chr(s); } catch (Throwable t) { crashGuard(t); return true; } }
        if (AiChat.open) { if (AiChat.input.length() < 200) AiChat.input += s; return true; }
        if (musicQuery != null) { if (musicQuery.length() < 60) musicQuery += s; return true; }
        if (teamName != null) { if (teamName.length() < 20) teamName += s; return true; }
        if (inviting) { if (inviteQ.length() < 16 && s.matches("[A-Za-z0-9_]+")) inviteQ += s; return true; }
        if (newNick != null) { if (newNick.length() < 16) newNick += s; return true; }
        if (editCmd >= 0) { String t = dev.mog.client.MogBinds.text(editCmd); if (t.length() < 100) dev.mog.client.MogBinds.setText(editCmd, t + s); return true; }
        if (renaming && selWp != null) { if (selWp.name.length() < 24) selWp.name += s; return true; }
        if (query != null && page == Page.MODULES) { if (query.length() < 20) { query += s; scroll = 0; } return true; }
        return false;
    }
    public void closed() { studio.closed(); modBind = null; if (editCmd >= 0) dev.mog.client.MogBinds.save(); bindFor = null; zoomBind = false; bindCmd = -1; editCmd = -1; newNick = null; teamName = null; inviting = false; musicQuery = null; volDrag = false; renaming = false; dragging = null; Modules.save(); }
}
