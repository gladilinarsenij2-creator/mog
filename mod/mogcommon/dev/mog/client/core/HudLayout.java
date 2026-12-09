package dev.mog.client.core;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Раскладка HUD: каждый элемент стоит в своём углу/стопке и не налезает на соседей.
 * Позицию можно перетащить в «Редакторе HUD» (магнит к краям, центру и другим элементам).
 */
public final class HudLayout {
    /** Где нарисован водяной знак (для островка музыки). */
    public static float wmX = -1, wmY, wmW, wmH;
    private HudLayout() {}

    /** Якоря: TL, TC, TR, ML, MR, BL, BC, BR, C. Стопки растут от края к центру. */
    public enum A { TL, TC, TR, ML, MR, BL, BC, BR, C }

    public static final class El {
        public final String id, title; public final A defA; public final int defDx, defDy;
        public A a; public int dx, dy; public boolean custom; public float s = 1f; // свой размер элемента
        public int x, y, w, h; public long seen; // последний кадр
        El(String id, String title, A a, int dx, int dy) { this.id = id; this.title = title; defA = a; defDx = dx; defDy = dy; this.a = a; this.dx = dx; this.dy = dy; }
    }

    public static final Map<String, El> ALL = new LinkedHashMap<>();
    private static El el(String id, String title, A a, int dx, int dy) { El e = new El(id, title, a, dx, dy); ALL.put(id, e); return e; }

    /** Отступ от края экрана и интервал между плашками в стопке (настраиваются в «Вид плашек»). */
    public static int M = 6, GAP = 4;
    public static int minimapReserve = 112;
    public static boolean editing; // открыт редактор HUD     // слева сверху мини-карта — туда не ставим

    static {
        el("watermark", "Водяной знак", A.TC, 0, M);
        el("potions", "Эффекты", A.ML, 0, -40);
        el("music_card", "Музыка", A.TL, 0, 0);
        el("pickup_log", "Подобранные предметы", A.C, 14, 14);
        el("teammates", "Тиммейты", A.TR, 0, 0);
        el("target_hud", "Карточка цели", A.C, -51, 62);
        el("keystrokes", "Клавиши и CPS", A.BL, 0, 0);
        el("players_near", "Игроки рядом", A.ML, 0, 0);
        el("hotkeys", "Горячие клавиши", A.ML, 0, 0);
        el("inventory", "Инвентарь", A.BR, 0, 0);
        el("armor", "Броня", A.BC, 12, 40);
        el("totem_bar", "Тотемы", A.BC, 98, 22);
        el("saturation_hud", "Насыщение", A.BC, 98, 34);
        el("cooldowns_hud", "Перезарядка", A.C, 120, -112);
        el("coords_hud", "Координаты", A.BL, 0, -60);
        el("module_list", "Список модулей", A.TR, 0, 0);
        el("session_stats", "Статистика сессии", A.ML, 0, 60);
        el("totem_tracker", "Снос тотемов", A.MR, 0, 0);
        el("scoreboard", "Скорборд сервера", A.MR, 0, 0);
        el("debuff_notify", "Дебафф", A.TC, 0, 34);
        el("pvp_status", "Статус PvP", A.BC, 0, 64);
        load();
    }

    // стопки: курсор по каждому углу, сбрасывается каждый кадр
    private static final int[] cur = new int[A.values().length];
    private static int sw, sh;
    /** Общий размер HUD (0.5–1). */
    public static float K = 0.75f;
    public static void begin(int w, int h) {
        sw = w; sh = h; java.util.Arrays.fill(cur, 0); pushed = 0;
        try { Module st = Modules.get("hud_style"); M = (int) Math.round(st.s("margin").num); GAP = (int) Math.round(st.s("gap").num); } catch (Throwable ignored) {}
    }
    public static int screenW() { return sw; }
    public static int screenH() { return sh; }
    /** Плашка HUD, которую рисует модуль (или null). */
    public static El forModule(String moduleId) {
        String id = switch (moduleId) { case "inventory_hud" -> "inventory"; case "armor_hud" -> "armor"; case "launcher_music" -> "music_card"; default -> moduleId; };
        return ALL.get(id);
    }
    /** Строка для профиля: якорь, сдвиг, размер и «своё место». */
    public static String encode(El e) { return e.a + "," + e.dx + "," + e.dy + "," + e.s + (e.custom ? "" : ",-"); }
    public static void decode(El e, String v) {
        try {
            String[] s = v.split(",");
            e.a = A.valueOf(s[0]); e.dx = Integer.parseInt(s[1]); e.dy = Integer.parseInt(s[2]); e.custom = !"-".equals(s.length > 4 ? s[4] : "");
            if (s.length > 3) e.s = Math.max(0.4f, Math.min(2.5f, Float.parseFloat(s[3])));
        } catch (Exception ignored) {}
    }

    /** Где рисовать элемент размером w×h (в координатах GUI). Возвращает {x, y}. */
    /** Чем рисуем (для своего размера элемента). */
    public static Gx gx; private static int pushed;
    /** Снять увеличение предыдущего элемента. Вызывается после каждого элемента. */
    public static void flush() { while (pushed > 0 && gx != null) { gx.pop(); pushed--; } }

    private static int bossN; private static long bossAt;
    /** Боссбары сервера (например «Режим PvP») сверху по центру: плашки сверху опускаем под них, чтобы не закрывать. */
    private static int bossOffset() {
        long now = System.currentTimeMillis();
        if (now - bossAt > 500) { bossAt = now; try { bossN = Modules.on("render_tweaks") && Modules.get("render_tweaks").s("bossbar").bool ? 0 : Mc.bossBars().size(); } catch (Throwable e) { bossN = 0; } }
        return bossN == 0 ? 0 : Math.round((12 + bossN * 19) / K);
    }
    public static int[] pos(String id, int w0, int h0) {
        flush();
        El e = ALL.get(id);
        if (e == null) return new int[] { M, M };
        float sc = e.s;
        int w = Math.round(w0 * sc), h = Math.round(h0 * sc);
        int x, y;
        if (e.custom) { int[] o = origin(e.a, w, h); x = o[0] + e.dx; y = o[1] + e.dy; }
        else {
            int k = e.a.ordinal();
            switch (e.a) {
                case TL -> { x = M; y = Math.max(M, minimapReserve) + cur[k]; cur[k] += h + GAP; }
                case TR -> { x = sw - M - w; y = M + cur[k]; cur[k] += h + GAP; }
                case ML -> { x = M; y = sh / 2 - 10 + cur[k]; cur[k] += h + GAP; }
                case MR -> { x = sw - M - w; y = sh / 2 - 10 + cur[k]; cur[k] += h + GAP; }
                case BL -> { x = M; y = sh - M - h - cur[k]; cur[k] += h + GAP; }
                case BR -> { x = sw - M - w; y = sh - M - h - cur[k]; cur[k] += h + GAP; }
                case TC -> { x = sw / 2 - w / 2 + e.dx; y = e.dy + bossOffset(); }
                case BC -> { int dx = Math.round(e.dx / K), dy = Math.round(e.dy / K); // отступ от хотбара — в настоящих единицах, не зависит от «Размера HUD»
                    x = sw / 2 + dx + (dx < 0 ? -w : 0); y = sh - dy - h - 2; }
                default -> { x = sw / 2 + e.dx; y = sh / 2 + e.dy; }
            }
        }
        x = Math.max(0, Math.min(sw - w, x)); y = Math.max(0, Math.min(sh - h, y));
        e.x = x; e.y = y; e.w = w; e.h = h; e.seen = System.currentTimeMillis();
        if (Math.abs(sc - 1f) > 0.01f && gx != null) { gx.pushAt(x, y, sc); pushed++; }
        return new int[] { x, y };
    }

    /**
     * Скорборд сервера: ванильная таблица справа (ширина w, строк n) в координатах GUI.
     * Возвращает {куда X, куда Y, размер, откуда X, откуда Y} — для сдвига и масштаба при отрисовке.
     */
    public static float[] sidebar(int gw, int gh, int w, int n) {
        El e = ALL.get("scoreboard"); if (e == null) return null;
        float k = Math.max(0.3f, K);
        int j = n * 9, bottom = gh / 2 + j / 3, x0 = gw - w - 5, y0 = bottom - j - 10, bw = gw - 1 - x0, bh = bottom - y0;
        float s = e.s, nx, ny;
        if (!e.custom) { nx = gw - 1 - bw * s; ny = y0 + bh / 2f - bh * s / 2f; }
        else {
            int hw = Math.round(bw * s / k), hh = Math.round(bh * s / k);
            int saveW = sw, saveH = sh; if (sw <= 0) { sw = Math.round(gw / k); sh = Math.round(gh / k); }
            int[] o = origin(e.a, hw, hh); sw = saveW; sh = saveH;
            nx = (o[0] + e.dx) * k; ny = (o[1] + e.dy) * k;
        }
        nx = Math.max(0, Math.min(gw - bw * s, nx)); ny = Math.max(0, Math.min(gh - bh * s, ny));
        e.x = Math.round(nx / k); e.y = Math.round(ny / k); e.w = Math.round(bw * s / k); e.h = Math.round(bh * s / k); e.seen = System.currentTimeMillis();
        return new float[] { nx, ny, s, x0, y0 };
    }

    /** Размер «призрака» плашки, которая сейчас не рисуется (выключена или пустая) — для редактора HUD. */
    private static final Map<String, int[]> GHOST = Map.ofEntries(
        Map.entry("watermark", new int[] { 110, 16 }), Map.entry("potions", new int[] { 92, 46 }), Map.entry("music_card", new int[] { 120, 30 }),
        Map.entry("pickup_log", new int[] { 90, 30 }), Map.entry("teammates", new int[] { 92, 40 }), Map.entry("target_hud", new int[] { 112, 38 }),
        Map.entry("keystrokes", new int[] { 62, 46 }), Map.entry("players_near", new int[] { 92, 40 }), Map.entry("hotkeys", new int[] { 92, 40 }),
        Map.entry("inventory", new int[] { 166, 58 }), Map.entry("armor", new int[] { 80, 20 }), Map.entry("totem_bar", new int[] { 30, 14 }),
        Map.entry("saturation_hud", new int[] { 44, 12 }), Map.entry("cooldowns_hud", new int[] { 82, 30 }), Map.entry("coords_hud", new int[] { 104, 30 }),
        Map.entry("module_list", new int[] { 72, 80 }), Map.entry("session_stats", new int[] { 92, 40 }), Map.entry("totem_tracker", new int[] { 92, 30 }),
        Map.entry("scoreboard", new int[] { 110, 120 }), Map.entry("debuff_notify", new int[] { 150, 30 }), Map.entry("pvp_status", new int[] { 190, 26 }));
    /** Где стоял бы «призрак» (без отрисовки): ставит e.x/e.y/e.w/e.h. Стопки продолжаются после настоящих плашек. */
    public static void ghost(El e) {
        int[] d = GHOST.getOrDefault(e.id, new int[] { 80, 22 });
        int w = Math.round(d[0] * e.s), h = Math.round(d[1] * e.s), x, y;
        if (e.custom) { int[] o = origin(e.a, w, h); x = o[0] + e.dx; y = o[1] + e.dy; }
        else {
            int k = e.a.ordinal();
            switch (e.a) {
                case TL -> { x = M; y = Math.max(M, minimapReserve) + cur[k]; cur[k] += h + GAP; }
                case TR -> { x = sw - M - w; y = M + cur[k]; cur[k] += h + GAP; }
                case ML -> { x = M; y = sh / 2 - 10 + cur[k]; cur[k] += h + GAP; }
                case MR -> { x = sw - M - w; y = sh / 2 - 10 + cur[k]; cur[k] += h + GAP; }
                case BL -> { x = M; y = sh - M - h - cur[k]; cur[k] += h + GAP; }
                case BR -> { x = sw - M - w; y = sh - M - h - cur[k]; cur[k] += h + GAP; }
                case TC -> { x = sw / 2 - w / 2 + e.dx; y = e.dy + bossOffset(); }
                case BC -> { int dx = Math.round(e.dx / K), dy = Math.round(e.dy / K); x = sw / 2 + dx + (dx < 0 ? -w : 0); y = sh - dy - h - 2; }
                default -> { x = sw / 2 + e.dx; y = sh / 2 + e.dy; }
            }
        }
        e.x = Math.max(0, Math.min(sw - w, x)); e.y = Math.max(0, Math.min(sh - h, y)); e.w = w; e.h = h;
    }

    private static int[] origin(A a, int w, int h) {
        return switch (a) {
            case TL -> new int[] { 0, 0 }; case TC -> new int[] { sw / 2 - w / 2, 0 }; case TR -> new int[] { sw - w, 0 };
            case ML -> new int[] { 0, sh / 2 - h / 2 }; case MR -> new int[] { sw - w, sh / 2 - h / 2 };
            case BL -> new int[] { 0, sh - h }; case BC -> new int[] { sw / 2 - w / 2, sh - h }; case BR -> new int[] { sw - w, sh - h };
            default -> new int[] { sw / 2 - w / 2, sh / 2 - h / 2 };
        };
    }

    /** Поставить элемент в точку (x, y): выбираем ближайший якорь, чтобы при смене размера окна он остался на месте. */
    public static void place(El e, int x, int y) {
        int cx = x + e.w / 2, cy = y + e.h / 2;
        int col = cx < sw / 3 ? 0 : cx > sw * 2 / 3 ? 2 : 1, row = cy < sh / 3 ? 0 : cy > sh * 2 / 3 ? 2 : 1;
        A[][] grid = { { A.TL, A.TC, A.TR }, { A.ML, A.C, A.MR }, { A.BL, A.BC, A.BR } };
        e.a = grid[row][col];
        int[] o = origin(e.a, e.w, e.h);
        e.dx = x - o[0]; e.dy = y - o[1]; e.custom = true;
        e.x = x; e.y = y;
    }
    public static void reset(El e) { e.a = e.defA; e.dx = e.defDx; e.dy = e.defDy; e.custom = false; e.s = 1f; }
    /** Сброс без записи (перед загрузкой профиля, где раскладка могла быть не указана). */
    public static void resetAllQuiet() { for (El e : ALL.values()) reset(e); }
    public static void resetAll() { for (El e : ALL.values()) reset(e); save(); }

    // ---------------- сохранение ----------------
    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("moglauncher-hud.properties"); }
    public static void load() {
        try (var r = Files.newBufferedReader(file())) {
            Properties p = new Properties(); p.load(r);
            for (El e : ALL.values()) {
                String v = p.getProperty(e.id); if (v == null) continue;
                decode(e, v);
            }
        } catch (Exception ignored) {}
    }
    public static void save() {
        Properties p = new Properties();
        for (El e : ALL.values()) if (e.custom || Math.abs(e.s - 1f) > 0.01f || e.a != e.defA) p.setProperty(e.id, encode(e));
        try (var w = Files.newBufferedWriter(file())) { p.store(w, "MogLauncher HUD"); } catch (Exception ignored) {}
    }
}
