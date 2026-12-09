package dev.mog.client.core;

/** Анимация открытия любых окон игры (инвентарь, сундуки, пауза, настройки…). */
public final class ScreenAnim {
    private ScreenAnim() {}
    private static Object cur; private static long t0;

    /** {масштаб, сдвиг по Y} или null, если анимировать не нужно. */
    public static float[] frame(Object screen, float h) {
        try {
            if (!Modules.on("open_anim")) { cur = screen; return null; }
            long now = System.currentTimeMillis();
            if (screen != cur) { cur = screen; t0 = now; }
            Module m = Modules.get("open_anim");
            float dur = (float) m.s("time").num;
            float t = Math.min(1f, (now - t0) / dur);
            if (t >= 1f) return null;
            int st = m.s("style").mode;
            if (st == 1) { float e = 1 - (float) Math.pow(1 - t, 3); return new float[] { 1f, (1 - e) * h * 0.08f }; }
            if (st == 2) { float e = 1 - (float) Math.pow(1 - t, 3); return new float[] { 1.08f - 0.08f * e, 0f }; }
            float c1 = 1.70158f, c3 = c1 + 1, u = t - 1;
            float e = 1 + c3 * u * u * u + c1 * u * u; // easeOutBack
            return new float[] { 0.86f + 0.14f * e, (1 - Math.min(1f, e)) * 10f };
        } catch (Throwable e) { return null; }
    }
}
