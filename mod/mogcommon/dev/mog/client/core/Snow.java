package dev.mog.client.core;

/**
 * Красивый снег: гладкие снежинки поверх экрана (не пиксельные частицы Minecraft).
 * Летят с покачиванием, крупные — ближе и быстрее; при повороте камеры смещаются, будто они в мире.
 */
public final class Snow {
    private Snow() {}
    private static final int MAX = 220;
    private static final float[] x = new float[MAX], y = new float[MAX], s = new float[MAX], v = new float[MAX], ph = new float[MAX];
    private static int count; private static long last; private static float lastYaw, lastPitch; private static boolean init;

    /** Сколько снежинок нужно сейчас (0 — снега нет) и ветер. */
    private static float[] want() {
        try {
            if (Modules.on("weather")) {
                int m = Modules.get("weather").s("mode").mode;
                if (m == 3) return new float[] { 70, 0.15f };
                if (m == 4) return new float[] { 200, 1.6f };
                if (m == 5) return new float[] { 110, 0.3f };
            }
            if (Modules.on("world_particles") && Modules.get("world_particles").s("type").mode == 1)
                return new float[] { (float) (12 * Modules.get("world_particles").s("amount").num), 0.1f };
        } catch (Throwable ignored) {}
        return new float[] { 0, 0 };
    }
    public static boolean active() { return want()[0] > 0; }

    public static void render(Gx g) {
        float[] wnt = want(); int n = Math.min(MAX, (int) wnt[0]);
        if (n <= 0 || !Mc.inGame()) { count = 0; init = false; return; }
        int w = g.w(), h = g.h();
        long now = System.currentTimeMillis(); float dt = last == 0 ? 0.016f : Math.min(0.1f, (now - last) / 1000f); last = now;
        float yaw = Mc.myYaw(), pitch = Mc.myPitch();
        if (!init) { lastYaw = yaw; lastPitch = pitch; init = true; }
        float dyaw = yaw - lastYaw, dpitch = pitch - lastPitch; lastYaw = yaw; lastPitch = pitch;
        if (dyaw > 180) dyaw -= 360; if (dyaw < -180) dyaw += 360;
        while (count < n) { spawn(count, w, h, true); count++; }
        if (count > n) count = n;
        float px = w / 70f; // пикселей на градус поворота
        for (int i = 0; i < count; i++) {
            float depth = s[i] / 9f; // крупные ближе — сильнее смещаются
            x[i] += (-dyaw * px * depth) + (wnt[1] * 40 * depth + (float) Math.sin(now / 900.0 + ph[i]) * 10 * depth) * dt;
            y[i] += v[i] * dt + dpitch * px * depth;
            if (y[i] > h + 10 || x[i] < -20 || x[i] > w + 20 || y[i] < -30) spawn(i, w, h, false);
            int a = (int) (110 + 120 * depth); int c = (Math.min(255, a) << 24) | 0xF4F8FF;
            int sz = Math.round(s[i]);
            if (sz >= 6) g.iconS("snowflake", Math.round(x[i] - sz / 2f), Math.round(y[i] - sz / 2f), sz, c);
            else g.round(Math.round(x[i]), Math.round(y[i]), Math.max(2, sz / 2), Math.max(2, sz / 2), (Math.min(255, a - 30) << 24) | 0xFFFFFF);
        }
    }
    private static void spawn(int i, int w, int h, boolean anywhere) {
        s[i] = 3 + (float) Math.pow(Math.random(), 2) * 8;
        x[i] = (float) (Math.random() * (w + 40) - 20);
        y[i] = anywhere ? (float) (Math.random() * h) : -10 - (float) Math.random() * 20;
        v[i] = 18 + s[i] * 6 + (float) Math.random() * 10;
        ph[i] = (float) (Math.random() * Math.PI * 2);
    }
}
