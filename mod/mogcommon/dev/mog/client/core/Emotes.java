package dev.mog.client.core;

/**
 * Анимации (эмоции) на клавишу M. Позы задаются в радианах, как у Minecraft:
 * x < 0 — рука вперёд/вверх; z > 0 — правая рука в сторону, у левой наоборот.
 * Поза = {правая рука x, z, левая рука x, z, правая нога x, левая нога x, присед (блоки), голова x}.
 */
public final class Emotes {
    private Emotes() {}

    public static final class Emote {
        public final String id, name; public final float len; public final boolean loop; final float[][] keys; // keys: {время, поза...}
        Emote(String id, String name, float len, boolean loop, float[][] keys) { this.id = id; this.name = name; this.len = len; this.loop = loop; this.keys = keys; }
    }

    static final float[] IDLE   = { 0, 0.05f, 0, -0.05f, 0, 0, 0, 0 };
    static final float[] GUNS   = { -0.55f, 0.95f, -0.55f, -0.95f, 0, 0, 0, -0.1f };
    static final float[] HEART  = { -1.55f, -0.5f, -1.55f, 0.5f, 0, 0, 0, 0.1f };
    static final float[] FISTS  = { -1.35f, -0.8f, -1.35f, 0.8f, 0, 0, 0, 0 };
    static final float[] MOG_A  = { -2.45f, -1.0f, -0.35f, -0.15f, -0.4f, 0.1f, 0.06f, 0.15f };
    static final float[] MOG_B  = { -0.35f, 0.15f, -2.45f, 1.0f, 0.1f, -0.4f, 0.06f, 0.15f };
    static final float[] FLEX   = { -1.25f, -0.95f, 0.05f, -0.12f, 0, 0, 0, -0.15f };
    static final float[] WAVE_1 = { -2.9f, 0.35f, 0, -0.05f, 0, 0, 0, 0 };
    static final float[] WAVE_2 = { -2.9f, -0.25f, 0, -0.05f, 0, 0, 0, 0 };
    static final float[] DAB    = { -1.1f, -1.35f, -2.2f, -0.8f, 0, 0, 0.04f, 0.6f };
    static final float[] CLAP_O = { -1.4f, 0.35f, -1.4f, -0.35f, 0, 0, 0, 0 };
    static final float[] CLAP_I = { -1.4f, -0.3f, -1.4f, 0.3f, 0, 0, 0, 0 };

    private static float[] k(float t, float[] p) { float[] r = new float[p.length + 1]; r[0] = t; System.arraycopy(p, 0, r, 1, p.length); return r; }

    /** Танец «Я тебя могну» — как в видео: опущены → пистолетики → сердечко → кулаки → смена рук с шагом. */
    static float[][] mogDance() {
        java.util.List<float[]> l = new java.util.ArrayList<>();
        l.add(k(0f, IDLE)); l.add(k(0.7f, IDLE)); l.add(k(1.2f, GUNS)); l.add(k(2.0f, GUNS));
        l.add(k(2.5f, HEART)); l.add(k(3.4f, HEART)); l.add(k(3.8f, FISTS)); l.add(k(4.1f, FISTS));
        float t = 4.4f; boolean a = true;
        while (t < 10.2f) { l.add(k(t, a ? MOG_A : MOG_B)); l.add(k(t + 0.22f, a ? MOG_A : MOG_B)); t += 0.5f; a = !a; }
        l.add(k(10.6f, IDLE));
        return l.toArray(new float[0][]);
    }

    public static final Emote[] ALL = {
        new Emote("mog", "Я тебя могну", 10.6f, false, mogDance()),
        new Emote("flex", "Могнуть (кулак к груди)", 3.0f, false, new float[][] { k(0, IDLE), k(0.35f, FLEX), k(2.6f, FLEX), k(3.0f, IDLE) }),
        new Emote("heart", "Сердечко", 3.0f, false, new float[][] { k(0, IDLE), k(0.4f, HEART), k(2.6f, HEART), k(3.0f, IDLE) }),
        new Emote("guns", "Пистолетики", 2.4f, false, new float[][] { k(0, IDLE), k(0.3f, GUNS), k(0.6f, FISTS), k(0.9f, GUNS), k(1.2f, FISTS), k(1.5f, GUNS), k(2.0f, GUNS), k(2.4f, IDLE) }),
        new Emote("wave", "Привет", 2.6f, false, new float[][] { k(0, IDLE), k(0.3f, WAVE_1), k(0.6f, WAVE_2), k(0.9f, WAVE_1), k(1.2f, WAVE_2), k(1.5f, WAVE_1), k(1.8f, WAVE_2), k(2.2f, WAVE_1), k(2.6f, IDLE) }),
        new Emote("dab", "Дэб", 2.0f, false, new float[][] { k(0, IDLE), k(0.25f, DAB), k(1.6f, DAB), k(2.0f, IDLE) }),
        new Emote("clap", "Хлопать", 3.0f, true, new float[][] { k(0, CLAP_O), k(0.18f, CLAP_I), k(0.36f, CLAP_O) }),
    };

    private static Emote cur; private static long startAt; private static double[] startPos; private static Object prevCam; private static Object sound;

    public static boolean active() { return cur != null; }
    public static Emote current() { return cur; }

    public static void play(Emote e) {
        stop();
        if (!Mc.inGame()) return;
        cur = e; startAt = System.currentTimeMillis(); startPos = Mc.myPos();
        try { prevCam = Mc.cameraFront(); } catch (Throwable ignored) {}
        if (Modules.get("emotes").s("music").bool) try { sound = Mc.playUi("moglauncher:emote." + e.id); } catch (Throwable ignored) {}
    }

    public static void stop() {
        if (cur == null) return;
        cur = null;
        try { if (sound != null) Mc.stopSound(sound); } catch (Throwable ignored) {}
        sound = null;
        try { if (prevCam != null) Mc.restoreCamera(prevCam); } catch (Throwable ignored) {}
        prevCam = null;
    }

    /** Каждый тик: стоп при движении или по окончании. */
    public static void tick() {
        if (cur == null) return;
        if (!Mc.inGame()) { cur = null; return; }
        double[] p = Mc.myPos();
        double dx = p[0] - startPos[0], dz = p[2] - startPos[2];
        float t = (System.currentTimeMillis() - startAt) / 1000f;
        if (dx * dx + dz * dz > 0.25 || (!cur.loop && t > cur.len) || (cur.loop && t > 12)) stop();
    }

    static float ease(float x) { return x < 0.5f ? 2 * x * x : 1 - (float) Math.pow(-2 * x + 2, 2) / 2; }

    /** Текущая поза или null. */
    public static float[] pose() {
        if (cur == null) return null;
        float t = (System.currentTimeMillis() - startAt) / 1000f;
        float[][] ks = cur.keys;
        if (cur.loop) t = t % ks[ks.length - 1][0];
        if (t <= ks[0][0]) return slice(ks[0]);
        for (int i = 0; i < ks.length - 1; i++) {
            float[] a = ks[i], b = ks[i + 1];
            if (t <= b[0]) {
                float f = ease((t - a[0]) / Math.max(0.001f, b[0] - a[0]));
                float[] r = new float[a.length - 1];
                for (int j = 1; j < a.length; j++) r[j - 1] = a[j] + (b[j] - a[j]) * f;
                return r;
            }
        }
        return slice(ks[ks.length - 1]);
    }
    private static float[] slice(float[] k) { float[] r = new float[k.length - 1]; System.arraycopy(k, 1, r, 0, r.length); return r; }

    // ---------- меню выбора (колесо) ----------
    private static int hover = -1;
    public static void renderWheel(Gx g, int mx, int my) {
        int w = g.w(), h = g.h(), cx = w / 2, cy = h / 2;
        g.fill(0, 0, w, h, 0x70000000);
        int n = ALL.length, R = 78;
        hover = -1;
        double dist = Math.hypot(mx - cx, my - cy);
        if (dist > 22) {
            double ang = Math.atan2(my - cy, mx - cx) + Math.PI / 2; if (ang < 0) ang += Math.PI * 2;
            hover = (int) Math.round(ang / (Math.PI * 2 / n)) % n;
        }
        g.round(cx - 40, cy - 12, 80, 24, 0xE0111116);
        String title = hover >= 0 ? ALL[hover].name : "Анимации";
        g.center(title.length() > 14 ? "Выбери" : title, cx, cy - 4, 0xFFE9E7F2);
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n - Math.PI / 2;
            int x = (int) (cx + Math.cos(a) * R), y = (int) (cy + Math.sin(a) * R);
            String s = ALL[i].name; int tw = g.width(s) + 14;
            boolean hv = i == hover;
            g.round(x - tw / 2, y - 9, tw, 18, hv ? 0xF07C5CFF : 0xE0111116);
            g.center(s, x, y - 4, hv ? 0xFFFFFFFF : 0xFFB9B5CC);
        }
        String hint = "Наведи и нажми · движение — отмена · музыка: " + (Modules.get("emotes").s("music").bool ? "вкл" : "выкл");
        g.center(hint, cx, h - 24, 0xFF9A91AD);
    }
    /** true — закрыть меню. */
    public static boolean clickWheel() { if (hover >= 0) { play(ALL[hover]); return true; } return false; }
    public static boolean releaseWheel() { if (hover >= 0) { play(ALL[hover]); return true; } return false; }
}
