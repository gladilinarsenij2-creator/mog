package dev.mog.client.core;

/** «Красивое небо»: перекрашиваем небо, туман, облака и закат в выбранный цвет, сохраняя день/ночь. Только у тебя. */
public final class Sky {
    private Sky() {}
    // небо, туман, облака, закат — для каждой темы
    private static final int[][] THEMES = {
        { 0x8A5CFF, 0xC7A6FF, 0xF2E8FF, 0xFF5FB8 }, // фиолетовое
        { 0xFF7AC8, 0xFFC2E4, 0xFFF0F8, 0xFF8A5C }, // розовое
        { 0xFF8A4C, 0xFFC08A, 0xFFE9D6, 0xFF4F6E }, // закат
        { 0x3B2A8F, 0x6C55C9, 0xC9BEFF, 0xB05CFF }, // ночное
        { 0x37C8FF, 0xA6E9FF, 0xFFFFFF, 0xFF9A5C }, // бирюзовое
    };
    private static final double[] REF = { 0.64, 0.83, 1.0, 1.0 };

    /** «Время суток»: подменяем время дня. -1 — не трогаем. */
    public static long time(long orig) {
        try {
            if (!Modules.on("time_changer")) return orig;
            double h = Modules.get("time_changer").s("hour").num;
            long t = (long) ((((h - 6) % 24) + 24) % 24 * 1000);
            return orig - Math.floorMod(orig, 24000L) + t;
        } catch (Throwable e) { return orig; }
    }

    private static double lum(int c) { return (0.2126 * ((c >> 16) & 255) + 0.7152 * ((c >> 8) & 255) + 0.0722 * (c & 255)) / 255.0; }

    /** kind: 1 небо, 2 туман, 3 облака, 4 закат. Возвращает новое значение или null (не трогаем). */
    public static Object tint(int kind, Object v) {
        if (kind == 0 || !(v instanceof Integer c)) return null;
        Module m = Modules.get("sky");
        if (m == null || !m.on()) return null;
        int[] th = THEMES[Math.max(0, Math.min(THEMES.length - 1, m.s("color").mode))];
        int t = th[kind - 1];
        double f = kind == 4 ? 1 : Math.min(1.12, lum(c) / REF[kind - 1]);
        int r = (int) Math.min(255, ((t >> 16) & 255) * f), g = (int) Math.min(255, ((t >> 8) & 255) * f), b = (int) Math.min(255, (t & 255) * f);
        return (c & 0xFF000000) | r << 16 | g << 8 | b;
    }
}
