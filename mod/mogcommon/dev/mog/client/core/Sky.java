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
        { 0x0B0D2A, 0x1C2050, 0x9AA4FF, 0x6C55C9 }, // космос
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

    /** «Растяг экрана»: нужное соотношение сторон или 0 — не трогаем. */
    public static float aspect() {
        try {
            if (!Modules.on("aspect")) return 0;
            Module m = Modules.get("aspect");
            return new float[] { 4f / 3, 5f / 4, 16f / 10, (float) m.s("custom").num }[m.s("ratio").mode];
        } catch (Throwable e) { return 0; }
    }
    /** Поворот руки при ударе: {ось 0..2, градусы}. */
    public static float[] swing(float p) {
        try {
            if (!Modules.on("custom_hand") || p <= 0) return null;
            double s = Math.sin(p * Math.PI);
            return switch (Modules.get("custom_hand").s("anim").mode) {
                case 1 -> new float[] { 2, (float) (-50 * s) };
                case 2 -> new float[] { 1, -360 * p };
                case 3 -> new float[] { 0, (float) (-70 * s) };
                case 4 -> new float[] { 2, (float) (-20 * s) };
                case 5 -> new float[] { 0, (float) (25 * s) };
                default -> null;
            };
        } catch (Throwable e) { return null; }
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
