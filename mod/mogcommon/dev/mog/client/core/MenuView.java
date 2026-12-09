package dev.mog.client.core;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Главное меню на правый Shift: слева категории со значками и счётчиками, справа — карточки модулей
 * колонками (как «плитка»): шапка с клавишей, звёздочкой и переключателем, описание и все настройки сразу
 * (ползунки с точными числами, выпадающие списки, переключатели, цвета кружками).
 */
final class MenuView {
    private MenuView() {}
    static int cat = -1; // -1 все, -2 избранное, иначе Module.Cat
    static double scroll;
    static Module binding;
    static Setting drop; private static int dropX, dropY, dropW;
    private static final Set<String> collapsed = new HashSet<>();
    private static Set<String> fav;

    // ---------- избранное (сохраняется в файл) ----------
    private static Path favFile() { return FabricLoader.getInstance().getConfigDir().resolve("moglauncher-favorites.txt"); }
    private static Set<String> fav() {
        if (fav == null) { fav = new HashSet<>(); try { for (String l : Files.readAllLines(favFile())) if (!l.isBlank()) fav.add(l.trim()); } catch (Exception ignored) {} }
        return fav;
    }
    private static void toggleFav(Module m) { if (!fav().remove(m.id)) fav().add(m.id); try { Files.write(favFile(), fav()); } catch (Exception ignored) {} }

    static String catTitle() { return cat == -1 ? "Все модули" : cat == -2 ? "Избранное" : Module.Cat.values()[cat].title; }
    private static final String[] CAT_ICON = { "brush", "sliders", "gear" };

    private static boolean matches(Module m, String q) {
        if (q.isEmpty()) return true;
        if (m.name.toLowerCase(Locale.ROOT).contains(q) || m.desc.toLowerCase(Locale.ROOT).contains(q)) return true;
        for (Setting s : m.settings) if (s.name.toLowerCase(Locale.ROOT).contains(q)) return true; // ищем и по настройкам
        return false;
    }
    private static List<Module> list() {
        String q = StudioGui.query.toLowerCase(Locale.ROOT).trim();
        List<Module> out = new ArrayList<>();
        for (Module m : Modules.ALL) {
            if (cat == -2 && !fav().contains(m.id)) continue;
            if (cat >= 0 && m.cat.ordinal() != cat) continue;
            if (matches(m, q)) out.add(m);
        }
        return out;
    }

    // ---------- отрисовка ----------
    static void draw(StudioGui s, Gx g, int mx, int my) {
        // одно окно: тёмная подложка со скруглением, внутри — боковая панель и основная часть (как в макете)
        int wx = 8, wy = 8, ww = s.W - 16, wh = s.H - 16, pad = 5;
        g.round(wx - 1, wy - 1, ww + 2, wh + 2, glassOn() ? 0x2AFFFFFF : 0x16FFFFFF);
        g.round(wx, wy, ww, wh, win(0xF00A090E));
        if (glassOn()) g.grad(wx + 6, wy + 1, wx + ww - 6, wy + 40, 0x14FFFFFF, 0x00FFFFFF); // блик сверху, как у стекла
        s.lx = wx + pad; s.top = wy + pad; s.bot = wy + wh - pad;
        s.lw = Math.max(130, Math.min(170, ww / 5));
        winRight = wx + ww - pad;
        sidebar(s, g, mx, my);
        main(s, g, mx, my);
    }
    static int winRight;
    // ---------- стекло: полупрозрачные панели поверх размытой игры ----------
    static boolean glassOn() { try { return Modules.on("menu_glass"); } catch (Throwable e) { return false; } }
    private static float glassK() { try { return (float) (Modules.get("menu_glass").s("opacity").num / 100.0); } catch (Throwable e) { return 1f; } }
    private static int mulA(int c, float k) { int a = Math.max(0, Math.min(255, Math.round((c >>> 24) * k))); return (a << 24) | (c & 0xFFFFFF); }
    static int win(int c) { return glassOn() ? mulA(c, glassK() * 0.8f) : c; }
    static int pan(int c) { return glassOn() ? mulA(c, glassK() * 0.75f) : c; }
    static int ctl(int c) { return glassOn() ? mulA(c, Math.min(1f, glassK() * 0.9f + 0.15f)) : c; }

    private static void sidebar(StudioGui s, Gx g, int mx, int my) {
        int x = s.lx, w = s.lw, top = s.top, bot = s.bot;
        g.round(x, top, w, bot - top, pan(0xFF0F0E14));
        int y = top + 9;
        // логотип-огонёк и название
        g.image("textures/gui/logo.png", x + 9, y - 1, 13, 13, 0, 0, 64, 64, 64, 64);
        g.textB("Hit Launcher", x + 27, y + 2, StudioGui.TXT);
        y += 22;
        g.text("Категории клиента", x + 10, y, StudioGui.MUTED); y += 12;
        int[] ids = { -1, -2, 0, 1, 2 };
        for (int id : ids) {
            String t = id == -1 ? "Все" : id == -2 ? "Избранное" : Module.Cat.values()[id].title;
            String ic = id == -1 ? "grid" : id == -2 ? "star" : CAT_ICON[id];
            int total = 0, on = 0;
            for (Module m : Modules.ALL) { boolean ok = id == -1 || (id == -2 ? fav().contains(m.id) : m.cat.ordinal() == id); if (!ok) continue; total++; if (m.action == null && m.on()) on++; }
            boolean act = cat == id, h = StudioGui.in(mx, my, x + 5, y, w - 10, 16);
            if (act || h) g.round(x + 5, y, w - 10, 16, act ? ctl(StudioGui.CARD2) : ctl(0xFF141319));
            Icons.draw(g, ic, x + 11, y + 4, act ? StudioGui.acc() : StudioGui.DIM);
            g.text(t, x + 25, y + 4, act ? StudioGui.TXT : 0xFFCFCBE0);
            String c = "" + (id == -2 ? total : on); int cw = g.width(c) + 8;
            if (total > 0) { g.round(x + w - 12 - cw, y + 3, cw, 10, act ? 0xFFFFFFFF : ctl(0xFF2A2934)); g.text(c, x + w - 8 - cw, y + 4, act ? 0xFF111116 : StudioGui.DIM); }
            final int v = id; s.hit(x + 5, y, w - 10, 16, b -> { cat = v; scroll = 0; });
            y += 18;
        }
        y += 6;
        g.text("Настройки", x + 10, y, StudioGui.MUTED); y += 12;
        Object[][] links = {
            { "disk", "Профили", (Runnable) () -> StudioGui.setTab(2) },
            { "box", "Редактор HUD", (Runnable) () -> run("hud_editor") },
            { "user", "Меч и руки", (Runnable) () -> { HudEditor.handTab = 0; try { Modules.get("custom_hand").set(true); } catch (Throwable ignored) {} run("hud_editor"); } },
            { "image", "Картинка инвентаря", (Runnable) InvSkin::pick },
            { "sliders", "Студия и предпросмотр", (Runnable) () -> StudioGui.setTab(1) },
            { "list", "Классическое меню", (Runnable) () -> { if (classic != null) classic.run(); } },
        };
        for (Object[] l : links) {
            if (y + 16 > bot - 34) break;
            boolean h = StudioGui.in(mx, my, x + 5, y, w - 10, 16);
            if (h) g.round(x + 5, y, w - 10, 16, ctl(0xFF141319));
            Icons.draw(g, (String) l[0], x + 11, y + 4, h ? StudioGui.TXT : StudioGui.DIM);
            g.text((String) l[1], x + 25, y + 4, h ? StudioGui.TXT : 0xFFCFCBE0);
            final Runnable r = (Runnable) l[2]; s.hit(x + 5, y, w - 10, 16, b -> r.run());
            y += 18;
        }
        // карточка игрока снизу
        int cy = bot - 30;
        g.round(x + 5, cy, w - 10, 25, ctl(StudioGui.CARD));
        String me = SkinShare.host != null ? SkinShare.host.me() : "";
        g.round(x + 10, cy + 5, 15, 15, StudioGui.acc()); g.center(me.isEmpty() ? "H" : me.substring(0, 1).toUpperCase(Locale.ROOT), x + 18, cy + 9, 0xFFFFFFFF);
        g.text(Plates.fit(g, me.isEmpty() ? "Hit Launcher" : me, w - 42), x + 30, cy + 4, StudioGui.TXT);
        g.text(Plates.fit(g, "Профиль: " + Modules.activeConfig, w - 42), x + 30, cy + 14, StudioGui.MUTED);
    }
    static Runnable classic;
    private static void run(String moduleId) { try { Module m = Modules.get(moduleId); if (m.action != null) m.action.run(); } catch (Throwable ignored) {} }

    private static void main(StudioGui s, Gx g, int mx, int my) {
        int x0 = s.lx + s.lw + 5, x1 = winRight, top = s.top, bot = s.bot;
        // верхняя строка: заголовок + поиск
        g.round(x0, top, x1 - x0, 24, pan(0xFF0F0E14));
        Icons.draw(g, cat == -2 ? "star" : cat >= 0 ? CAT_ICON[cat] : "grid", x0 + 9, top + 8, StudioGui.acc());
        g.textB(catTitle(), x0 + 22, top + 8, StudioGui.TXT);
        int sw = Math.min(220, (x1 - x0) / 2) - 22, sx = x1 - 8 - sw; boolean sf = StudioGui.focus == 1;
        AiChat.icon(g, sx - 21, top + 4, AiChat.open || (mx >= sx - 21 && mx < sx - 5 && my >= top + 4 && my < top + 20));
        g.round(sx, top + 4, sw, 16, sf ? ctl(0xFF22212B) : ctl(StudioGui.CARD));
        if (sf) s.outline(g, sx, top + 4, sw, 16, StudioGui.alpha(StudioGui.acc(), 0x90));
        Icons.draw(g, "search", sx + 5, top + 8, sf ? StudioGui.TXT : StudioGui.DIM);
        String q = StudioGui.query;
        g.text(Plates.fit(g, q.isEmpty() && !sf ? "Поиск — модули и настройки" : q + (sf && (System.currentTimeMillis() / 500) % 2 == 0 ? "_" : ""), sw - 22), sx + 17, top + 8, q.isEmpty() && !sf ? StudioGui.MUTED : StudioGui.TXT);
        s.hit(sx, top + 4, sw, 16, b -> { StudioGui.focus = 1; if (b == 1) StudioGui.query = ""; });
        // кнопки-значки: избранное, свернуть/развернуть всё, редактор HUD
        Object[][] btn = {
            { "star", (Runnable) () -> { cat = cat == -2 ? -1 : -2; scroll = 0; } },
            { collapsed.isEmpty() ? "collapse" : "expand", (Runnable) () -> { if (collapsed.isEmpty()) for (Module m : Modules.ALL) collapsed.add(m.id); else collapsed.clear(); } },
            { "layout", (Runnable) () -> run("hud_editor") },
        };
        int bx = sx - 6 - 22 - btn.length * 20;
        for (Object[] b0 : btn) {
            boolean h = StudioGui.in(mx, my, bx, top + 4, 16, 16), act = b0[0].equals("star") && cat == -2;
            g.round(bx, top + 4, 16, 16, act ? StudioGui.acc() : h ? ctl(0xFF2A2934) : ctl(StudioGui.CARD));
            Icons.draw(g, (String) b0[0], bx + 4, top + 8, act || h ? 0xFFFFFFFF : StudioGui.DIM);
            final Runnable r = (Runnable) b0[1]; s.hit(bx, top + 4, 16, 16, b -> r.run());
            bx += 20;
        }
        // карточки колонками
        int mt = top + 29, avail = x1 - x0, cols = Math.max(1, Math.min(3, (avail + 5) / 175)), colW = (avail - (cols - 1) * 5) / cols;
        List<Module> list = list();
        int[] colY = new int[cols];
        List<int[]> place = new ArrayList<>(); // модуль i -> {col, y, h}
        for (Module m : list) {
            int h = cardHeight(g, m, colW);
            int c = 0; for (int i = 1; i < cols; i++) if (colY[i] < colY[c]) c = i;
            place.add(new int[] { c, colY[c], h }); colY[c] += h + 5;
        }
        int total = 0; for (int v : colY) total = Math.max(total, v);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, total - (bot - mt))));
        s.visTop = mt;
        g.scissor(x0, mt, x1, bot);
        for (int i = 0; i < list.size(); i++) {
            int[] p = place.get(i); int cx = x0 + p[0] * (colW + 5), cy = mt + p[1] - (int) scroll;
            if (cy + p[2] < mt || cy > bot) continue;
            card(s, g, list.get(i), cx, cy, colW, p[2], mx, my);
        }
        g.unscissor();
        s.visTop = -1;
        if (list.isEmpty()) g.center(cat == -2 ? "Нажми звёздочку на карточке — модуль появится здесь" : "Ничего не нашлось", (x0 + x1) / 2, mt + 40, StudioGui.DIM);
        s.scrollbar(g, x1 - 3, mt, bot, total, scroll);
    }

    // высота карточки — ровно столько, сколько потом нарисуем
    private static int cardHeight(Gx g, Module m, int w) {
        int h = 8 + 14;
        List<String> d = StudioGui.wrap(g, m.desc, w - 16);
        h += Math.min(2, d.size()) * 10 + 4;
        if (collapsed.contains(m.id) || m.action != null) return h + 4 + (m.action != null ? 20 : 0);
        for (Setting st : m.settings) h += st.type == Setting.Type.BOOL ? 17 : st.type == Setting.Type.NUM ? 29 : 32;
        HudLayout.El e = HudLayout.forModule(m.id);
        if (e != null) h += 29;
        return h + 4;
    }

    private static final String[] COLOR_NAMES = { "Фиолет", "Розов", "Голуб", "Красн", "Зелён", "Оранж", "Бел", "Жёлт", "Радуг", "Перелива" };
    private static final int[] COLOR_VALUES = { 0xFF8B5CF6, 0xFFEC4899, 0xFF22D3EE, 0xFFEF4444, 0xFF22C55E, 0xFFF97316, 0xFFE5E7EB, 0xFFFACC15, 0, 0 };
    private static int colorOf(String name) { for (int i = 0; i < COLOR_NAMES.length; i++) if (name.startsWith(COLOR_NAMES[i])) return i; return -1; }
    /** Выбор цвета показываем кружками, если все варианты — цвета. */
    private static boolean isColor(Setting st) {
        if (st.type != Setting.Type.MODE) return false;
        for (String m : st.modes) if (colorOf(m) < 0) return false;
        return true;
    }

    private static void card(StudioGui s, Gx g, Module m, int x, int y, int w, int h, int mx, int my) {
        boolean on = m.action == null && m.on();
        g.round(x - 1, y - 1, w + 2, h + 2, glassOn() ? 0x1EFFFFFF : 0x10FFFFFF);
        g.round(x, y, w, h, pan(0xFF0F0E14));
        // шапка: значок категории, название, клавиша, звёздочка, переключатель
        Icons.draw(g, CAT_ICON[m.cat.ordinal()], x + 8, y + 9, on ? StudioGui.acc() : StudioGui.DIM);
        int right = x + w - 8;
        if (m.action == null) {
            int tx = right - 20; g.round(tx, y + 8, 20, 10, on ? StudioGui.acc() : ctl(0xFF2A2934)); g.round(on ? tx + 11 : tx + 1, y + 9, 8, 8, on ? 0xFFFFFFFF : 0xFF5D5A70);
            if (s.visibleY(y + 8)) s.hit(tx - 2, y + 5, 24, 16, b -> { m.toggle(); Modules.save(); });
            right = tx - 4;
        }
        boolean fv = fav().contains(m.id), fh = StudioGui.in(mx, my, right - 11, y + 6, 11, 13);
        Icons.draw(g, "star", right - 10, y + 8, fv ? 0xFFFACC15 : fh ? StudioGui.TXT : 0xFF4B4958);
        if (s.visibleY(y + 8)) s.hit(right - 12, y + 5, 13, 15, b -> toggleFav(m));
        right -= 15;
        String k = binding == m ? "..." : m.key >= 0 ? Keys.name(m.key) : "None";
        int kw = g.width(k) + 10, kx = right - kw; boolean kh = StudioGui.in(mx, my, kx, y + 6, kw, 13);
        g.round(kx, y + 6, kw, 13, binding == m ? StudioGui.acc() : kh ? ctl(0xFF2A2934) : ctl(0xFF1C1B24));
        g.text(k, kx + 5, y + 9, binding == m ? 0xFFFFFFFF : StudioGui.MUTED);
        if (s.visibleY(y + 8)) s.hit(kx, y + 6, kw, 13, b -> binding = m);
        boolean th = StudioGui.in(mx, my, x + 20, y + 4, kx - x - 24, 16);
        g.textB(Plates.fitB(g, m.name, kx - x - 28), x + 21, y + 9, on || m.action != null ? StudioGui.TXT : (th ? 0xFFCFCBE0 : 0xFFA9A6BA));
        if (s.visibleY(y + 8)) s.hit(x + 4, y + 4, kx - x - 8, 16, b -> { if (b == 1) StudioGui.openStudio(m); else if (!collapsed.remove(m.id)) collapsed.add(m.id); });
        int yy = y + 22;
        List<String> d = StudioGui.wrap(g, m.desc, w - 16);
        for (int i = 0; i < Math.min(2, d.size()); i++) { String l = d.get(i); if (i == 1 && d.size() > 2) l = Plates.fit(g, l + "…", w - 16); g.text(l, x + 8, yy, StudioGui.MUTED); yy += 10; }
        yy += 4;
        if (m.action != null) {
            boolean bh = StudioGui.in(mx, my, x + 8, yy, w - 16, 16);
            g.round(x + 8, yy, w - 16, 16, bh ? StudioGui.acc() : StudioGui.alpha(StudioGui.acc(), 0xC0)); g.center("Открыть", x + w / 2, yy + 4, 0xFFFFFFFF);
            if (s.visibleY(yy)) s.hit(x + 8, yy, w - 16, 16, b -> m.action.run());
            return;
        }
        if (collapsed.contains(m.id)) return;
        int iw = w - 16, ix = x + 8;
        for (Setting st : m.settings) {
            switch (st.type) {
                case MODE -> yy = isColor(st) ? colors(s, g, st, ix, yy, iw, mx, my) : mode(s, g, st, ix, yy, iw, mx, my);
                case BOOL -> yy = bool(s, g, st, ix, yy, iw, mx, my);
                default -> yy = num(s, g, numIcon(st.name), st.name, st.num, st.min, st.max, st.step, ix, yy, iw, mx, my, v -> { st.num = v; st.changed(); }, StudioGui.fmt(st.num, st.step) + unit(st.name));
            }
        }
        HudLayout.El e = HudLayout.forModule(m.id);
        if (e != null) {
            yy = num(s, g, "scale", "Размер плашки", e.s, 0.4, 2.5, 0.05, ix, yy, iw, mx, my, v -> { e.s = (float) v; HudLayout.save(); }, Math.round(e.s * 100) + "%");
        }
    }

    // ---------- строки настроек в стиле System: значок, название, значение в «таблетке» ----------
    private static String numIcon(String n) {
        String l = n.toLowerCase(Locale.ROOT);
        if (l.contains("размер") || l.contains("масштаб")) return "scale";
        if (l.contains("%") || l.contains("прозрач") || l.contains("сила") || l.contains("плотн")) return "gauge";
        if (l.contains("сек") || l.contains("длительн") || l.contains("время") || l.contains("час")) return "clock";
        if (l.contains("влево") || l.contains("вверх") || l.contains("дальше") || l.contains("отступ") || l.contains("сдвиг")) return "move";
        return "sliders";
    }
    private static String unit(String n) { return ""; }
    private static String title(Gx g, String name, int w) { int i = name.indexOf(" (сек)"); return Plates.fit(g, name, w); }
    private static void chip(Gx g, String v, int right, int y) { int w = g.width(v) + 8; g.round(right - w, y - 2, w, 11, ctl(0xFF26252E)); g.text(v, right - w + 4, y, StudioGui.TXT); }
    static int num(StudioGui s, Gx g, String icon, String name, double v, double min, double max, double step, int x, int y, int w, int mx, int my, java.util.function.DoubleConsumer set, String shown) {
        Icons.draw(g, icon, x, y, 0xFFB9B5CC);
        int cw = g.width(shown) + 8;
        g.text(title(g, name, w - cw - 18), x + 13, y + 1, StudioGui.TXT);
        chip(g, shown, x + w, y + 1);
        int ty = y + 17;
        g.round(x, ty, w, 3, ctl(0xFF2E2D38));
        double t = Math.max(0, Math.min(1, (v - min) / (max - min)));
        int fx = x + (int) Math.round((w - 1) * t);
        g.round(x, ty, Math.max(3, fx - x), 3, 0xFFE9E7F2);
        boolean h = StudioGui.in(mx, my, x - 2, ty - 6, w + 4, 15);
        g.round(fx - 4, ty - 3, 9, 9, 0xFFE9E7F2); g.round(fx - 3, ty - 2, 7, 7, h ? StudioGui.acc() : 0xFF16151D);
        if (s.visibleY(y)) s.hits.add(new StudioGui.Hit(x - 3, ty - 6, w + 6, 15, null, new StudioGui.Slider(x, w, min, max, step, nv -> { set.accept(nv); })));
        return y + 29;
    }
    private static int bool(StudioGui s, Gx g, Setting st, int x, int y, int w, int mx, int my) {
        boolean h = StudioGui.in(mx, my, x, y - 2, w, 15);
        String l = st.name.toLowerCase(Locale.ROOT);
        Icons.draw(g, l.contains("скры") || l.contains("показ") || l.contains("убрать") ? "eye" : "toggle", x, y + 1, 0xFFB9B5CC);
        g.text(Plates.fit(g, st.name, w - 32), x + 13, y + 2, h ? StudioGui.TXT : 0xFFE2E0EC);
        int bx = x + w - 11;
        if (st.bool) { g.round(bx, y, 11, 11, 0xFFE9E7F2); Icons.draw(g, "check", bx + 1, y + 1, 0xFF111116); }
        else { g.round(bx, y, 11, 11, 0xFF3A3946); g.round(bx + 1, y + 1, 9, 9, 0xFF16151D); }
        if (s.visibleY(y)) s.hit(x, y - 2, w, 15, b -> { st.bool = !st.bool; st.changed(); Modules.save(); });
        return y + 17;
    }

    /** Режим: до 3 коротких вариантов — сегменты, иначе выпадающий список. */
    private static int mode(StudioGui s, Gx g, Setting st, int x, int y, int w, int mx, int my) {
        String cnt = (st.mode + 1) + "/" + st.modes.length;
        Icons.draw(g, "layers", x, y, 0xFFB9B5CC);
        g.text(Plates.fit(g, st.name, w - g.width(cnt) - 24), x + 13, y + 1, StudioGui.TXT);
        chip(g, cnt, x + w, y + 1);
        y += 13;
        int segW = st.modes.length <= 3 ? (w - (st.modes.length - 1) * 2) / st.modes.length : 0;
        boolean fits = segW > 0; if (fits) for (String o : st.modes) if (g.width(o) + 8 > segW) fits = false;
        if (fits) {
            g.round(x, y, w, 15, ctl(0xFF141319));
            for (int i = 0; i < st.modes.length; i++) {
                int bx = x + i * (segW + 2); boolean act = st.mode == i, h = StudioGui.in(mx, my, bx, y, segW, 15);
                if (act || h) g.round(bx, y, segW, 15, act ? ctl(0xFF2E2C3A) : ctl(0xFF1F1E27));
                g.center(st.modes[i], bx + segW / 2, y + 4, act ? StudioGui.TXT : StudioGui.DIM);
                final int v = i; if (s.visibleY(y)) s.hit(bx, y, segW, 15, b -> { st.mode = v; st.changed(); Modules.save(); });
            }
        } else {
            boolean h = StudioGui.in(mx, my, x, y, w, 15) || drop == st;
            g.round(x, y, w, 15, h ? ctl(0xFF22212B) : ctl(0xFF1C1B24));
            g.text(Plates.fit(g, st.modeName(), w - 22), x + 6, y + 4, StudioGui.TXT);
            Icons.draw(g, "expand", x + w - 13, y + 3, StudioGui.DIM);
            final int fy = y; if (s.visibleY(y)) s.hit(x, y, w, 15, b -> {
                if (b == 1) { st.mode = (st.mode + st.modes.length - 1) % st.modes.length; st.changed(); Modules.save(); return; }
                drop = drop == st ? null : st; dropX = x; dropY = fy + 16; dropW = w;
            });
        }
        return y + 19;
    }
    private static int colors(StudioGui s, Gx g, Setting st, int x, int y, int w, int mx, int my) {
        String cur = st.modeName(); int y0 = y;
        Icons.draw(g, "palette", x, y, 0xFFB9B5CC);
        g.text(Plates.fit(g, st.name, w - g.width(cur) - 26), x + 13, y + 1, StudioGui.TXT);
        chip(g, cur, x + w, y + 1);
        y += 14;
        int n = st.modes.length, sz = Math.min(13, (w - (n - 1) * 5) / Math.max(1, n));
        for (int i = 0; i < n; i++) {
            int bx = x + i * (sz + 5), ci = colorOf(st.modes[i]); boolean act = st.mode == i, h = StudioGui.in(mx, my, bx, y, sz, sz);
            if (act || h) g.round(bx - 1, y - 1, sz + 2, sz + 2, act ? 0xFFFFFFFF : 0x80FFFFFF);
            if (ci >= 0 && COLOR_VALUES[ci] != 0) g.round(bx, y, sz, sz, COLOR_VALUES[ci]);
            else { int seg = Math.max(1, sz / 3); g.round(bx, y, sz, sz, 0xFF8B5CF6); g.fill(bx + seg, y + 1, bx + 2 * seg, y + sz - 1, 0xFF22D3EE); g.fill(bx + 2 * seg, y + 1, bx + sz - 1, y + sz - 1, 0xFFFACC15); }
            final int v = i; if (s.visibleY(y)) s.hit(bx, y, sz, sz, b -> { st.mode = v; st.changed(); Modules.save(); });
        }
        return y0 + 32;
    }

    // ---------- выпадающий список поверх всего ----------
    static void dropDraw(StudioGui s, Gx g, int mx, int my) {
        Setting st = drop; int n = st.modes.length, h = n * 14 + 4, y = dropY;
        if (y + h > s.bot) y = Math.max(s.top, dropY - 16 - h - 1);
        dropRect = new int[] { dropX, y, dropW, h };
        g.round(dropX - 1, y - 1, dropW + 2, h + 2, StudioGui.alpha(StudioGui.acc(), 0x90));
        g.round(dropX, y, dropW, h, 0xFF16151D);
        for (int i = 0; i < n; i++) {
            int iy = y + 2 + i * 14; boolean act = st.mode == i, hv = StudioGui.in(mx, my, dropX, iy, dropW, 14);
            if (act || hv) g.round(dropX + 2, iy, dropW - 4, 14, act ? StudioGui.alpha(StudioGui.acc(), 0x60) : 0xFF24232D);
            g.text(Plates.fit(g, st.modes[i], dropW - 12), dropX + 6, iy + 3, act ? StudioGui.TXT : 0xFFCFCBE0);
        }
    }
    private static int[] dropRect;
    /** true — клик внутри списка (выбрали вариант). */
    static boolean dropClick(double mx, double my) {
        if (dropRect == null || drop == null) return false;
        if (!StudioGui.in(mx, my, dropRect[0], dropRect[1], dropRect[2], dropRect[3])) return false;
        int i = (int) ((my - dropRect[1] - 2) / 14);
        if (i >= 0 && i < drop.modes.length) { drop.mode = i; drop.changed(); Modules.save(); }
        drop = null; return true;
    }
}
