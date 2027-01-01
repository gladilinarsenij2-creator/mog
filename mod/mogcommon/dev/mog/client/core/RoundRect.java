package dev.mog.client.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Скруглённые прямоугольники в настоящих пикселях со сглаживанием краёв (как в Pulse). */
public final class RoundRect {
    private RoundRect() {}
    public static int radius = 4; // в единицах GUI
    private static final Map<Long, int[][]> cache = new HashMap<>();

    /** Полосы {x0, y0, x1, y1, альфа 0..255} для прямоугольника w×h пикселей с радиусом r пикселей. */
    public static int[][] spans(int w, int h, int r) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        long key = ((long) w << 40) | ((long) h << 20) | r;
        int[][] got = cache.get(key);
        if (got != null) return got;
        List<int[]> out = new ArrayList<>();
        out.add(new int[] { 0, r, w, h - r, 255 });
        for (int row = 0; row < r; row++) {
            double cy = r - row - 0.5; // центр пикселя относительно центра скругления
            // сплошная часть строки
            int solid = -1;
            for (int col = 0; col < r; col++) {
                double cx = r - col - 0.5;
                double a = cover(cx, cy, r);
                if (a >= 0.999) { solid = col; break; }
                if (a > 0.02) {
                    int al = (int) Math.round(a * 255);
                    out.add(new int[] { col, row, col + 1, row + 1, al }); out.add(new int[] { w - col - 1, row, w - col, row + 1, al });
                    out.add(new int[] { col, h - row - 1, col + 1, h - row, al }); out.add(new int[] { w - col - 1, h - row - 1, w - col, h - row, al });
                }
            }
            int s0 = solid < 0 ? r : solid;
            out.add(new int[] { s0, row, w - s0, row + 1, 255 });
            out.add(new int[] { s0, h - row - 1, w - s0, h - row, 255 });
        }
        int[][] res = out.toArray(new int[0][]);
        if (cache.size() > 4000) cache.clear();
        cache.put(key, res);
        return res;
    }

    // доля пикселя внутри окружности радиуса r (подвыборка 4×4)
    private static double cover(double cx, double cy, int r) {
        int in = 0;
        for (int i = 0; i < 4; i++) for (int j = 0; j < 4; j++) {
            double x = cx - 0.5 + (i + 0.5) / 4, y = cy - 0.5 + (j + 0.5) / 4;
            if (x <= 0 || y <= 0 || Math.sqrt(x * x + y * y) <= r) in++;
        }
        return in / 16.0;
    }

    public static int withAlpha(int argb, int a) { int base = argb >>> 24; return ((base * a / 255) << 24) | (argb & 0xFFFFFF); }
}
