package dev.mog.client.core;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * 3D-эффекты в мире (как в Pulse): круг вокруг цели с меткой над головой,
 * плавные круги прыжка на земле. Здесь только геометрия — квады в координатах
 * относительно камеры; версии игры просто выводят их.
 * Квад = float[12] (4 вершины x,y,z) + int[4] цвета ARGB.
 */
public final class WorldFx {
    private WorldFx() {}
    public static final class Quad { public final float[] p = new float[12]; public final int[] c = new int[4]; }

    private static final List<double[]> jumps = new ArrayList<>(); // x,y,z,startMs,hue
    private static int jumpCount;
    static long lastHitAt;

    /** Вызывается при прыжке: каждый прыжок — свой цвет. */
    public static void onJump(double x, double y, double z) {
        jumpCount++;
        try {
            int st = Modules.get("jump_circles").s("style").mode;
            if (st == 2 || st == 4) for (int i = 0; i < 24; i++) { double a = i * Math.PI * 2 / 24; Mc.particle(st == 2 ? "snow" : "end_rod", x + Math.cos(a) * .4, y + .1, z + Math.sin(a) * .4, Math.cos(a) * .12, .02, Math.sin(a) * .12); }
            if (st == 3) for (int i = 0; i < 16; i++) { double a = i * Math.PI * 2 / 16; Mc.particle("cherry", x + Math.cos(a) * .6, y + .3, z + Math.sin(a) * .6, 0, 0, 0); }
        } catch (Throwable ignored) {}
        jumps.add(new double[] { x, y, z, System.currentTimeMillis(), (jumpCount * 0.137) % 1.0 });
        if (jumps.size() > 12) jumps.remove(0);
    }
    public static void onHit() { lastHitAt = System.currentTimeMillis(); }
    private static final List<double[]> bubbles = new ArrayList<>(); // x,y,z,start
    /** Удар в точке x,y,z — вспышка Hit Bubbles. */
    public static void onHitAt(double x, double y, double z) { bubbles.add(new double[] { x, y, z, System.currentTimeMillis(), Math.random() }); if (bubbles.size() > 10) bubbles.remove(0); }
    /** Кольцо в плоскости с осью axis (0 — X, 1 — Y, 2 — Z). */
    private static void ringAxis(List<Quad> out, double x, double y, double z, double r0, double r1, int c0, int c1, int seg, int axis, double rot) {
        for (int i = 0; i < seg; i++) {
            double a0 = rot + i * Math.PI * 2 / seg, a1 = rot + (i + 1) * Math.PI * 2 / seg;
            double[] i0 = pt(x, y, z, r0, a0, axis), i1 = pt(x, y, z, r0, a1, axis), o0 = pt(x, y, z, r1, a0, axis), o1 = pt(x, y, z, r1, a1, axis);
            quad(out, i0, i1, o1, o0, c0, c0, c1, c1);
            quad(out, o0, o1, i1, i0, c1, c1, c0, c0);
        }
    }
    private static double[] pt(double x, double y, double z, double r, double a, int axis) {
        double u = Math.cos(a) * r, v = Math.sin(a) * r;
        return axis == 0 ? new double[] { x, y + u, z + v } : axis == 1 ? new double[] { x + u, y, z + v } : new double[] { x + u, y + v, z };
    }
    /** Отрезок-«палочка» толщиной th (две перекрещенные ленты — видно с любой стороны). */
    private static void seg(List<Quad> out, double[] a, double[] b, double th, int col) {
        double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
        double[][] ns = Math.abs(dy) > 0.5 * Math.sqrt(dx * dx + dy * dy + dz * dz) ? new double[][] { { th, 0, 0 }, { 0, 0, th } } : new double[][] { { 0, th, 0 }, Math.abs(dx) > Math.abs(dz) ? new double[] { 0, 0, th } : new double[] { th, 0, 0 } };
        for (double[] n : ns) {
            double[] p0 = { a[0] - n[0], a[1] - n[1], a[2] - n[2] }, p1 = { b[0] - n[0], b[1] - n[1], b[2] - n[2] }, p2 = { b[0] + n[0], b[1] + n[1], b[2] + n[2] }, p3 = { a[0] + n[0], a[1] + n[1], a[2] + n[2] };
            quad(out, p0, p1, p2, p3, col, col, col, col);
            quad(out, p3, p2, p1, p0, col, col, col, col);
        }
    }
    private static void hitboxes(List<Quad> out, double cx, double cy, double cz, double t) {
        Module m = Modules.get("hitboxes");
        boolean corners = m.s("style").mode == 0; int cm = m.s("color").mode;
        for (Mc.Near n : Mc.nearPlayers(48)) {
            Object e = n.player(); if (!Mc.alive(e)) continue;
            double[] p = Mc.lerpPos(e); double w = Mc.entityWidth(e) / 2, h = Mc.entityHeight(e);
            int rgb = cm == 0 ? 0xA78BFA : cm == 1 ? 0xFFFFFF : cm == 2 ? 0x22D3EE : cm == 3 ? 0xF472B6 : hue(t * 0.15 + n.dist() * 0.02);
            int col = argb(e == Features.lastTargetObj() ? 255 : 200, rgb);
            double x0 = p[0] - w - cx, x1 = p[0] + w - cx, y0 = p[1] - cy, y1 = p[1] + h - cy, z0 = p[2] - w - cz, z1 = p[2] + w - cz;
            double th = 0.012, L = corners ? Math.min(0.22, w * 0.7) : 0;
            double[] xs = { x0, x1 }, ys = { y0, y1 }, zs = { z0, z1 };
            for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) for (int k = 0; k < 2; k++) {
                double x = xs[i], y = ys[j], z = zs[k];
                double sx = i == 0 ? 1 : -1, sy = j == 0 ? 1 : -1, sz = k == 0 ? 1 : -1;
                if (corners) {
                    seg(out, new double[] { x, y, z }, new double[] { x + sx * L, y, z }, th, col);
                    seg(out, new double[] { x, y, z }, new double[] { x, y + sy * L * 1.4, z }, th, col);
                    seg(out, new double[] { x, y, z }, new double[] { x, y, z + sz * L }, th, col);
                }
            }
            if (m.s("ray").bool) {
                double[] lv = Mc.lookVec(e); double L2 = m.s("ray_len").num;
                double ex = p[0] - cx, ey = p[1] + lv[3] - cy, ez = p[2] - cz;
                seg(out, new double[] { ex, ey, ez }, new double[] { ex + lv[0] * L2, ey + lv[1] * L2, ez + lv[2] * L2 }, th, col);
            }
            if (m.s("fill").bool) {
                int fc = argb((int) (255 * m.s("fill_alpha").num), rgb);
                double[][] c8 = { { x0, y0, z0 }, { x1, y0, z0 }, { x1, y1, z0 }, { x0, y1, z0 }, { x0, y0, z1 }, { x1, y0, z1 }, { x1, y1, z1 }, { x0, y1, z1 } };
                int[][] faces = { { 0, 1, 2, 3 }, { 5, 4, 7, 6 }, { 4, 0, 3, 7 }, { 1, 5, 6, 2 }, { 3, 2, 6, 7 }, { 4, 5, 1, 0 } };
                for (int[] f : faces) quad(out, c8[f[0]], c8[f[1]], c8[f[2]], c8[f[3]], fc, fc, fc, fc);
            }
            if (!corners) {
                for (int j = 0; j < 2; j++) { double y = ys[j];
                    seg(out, new double[] { x0, y, z0 }, new double[] { x1, y, z0 }, th, col); seg(out, new double[] { x0, y, z1 }, new double[] { x1, y, z1 }, th, col);
                    seg(out, new double[] { x0, y, z0 }, new double[] { x0, y, z1 }, th, col); seg(out, new double[] { x1, y, z0 }, new double[] { x1, y, z1 }, th, col); }
                for (double x : xs) for (double z : zs) seg(out, new double[] { x, y0, z }, new double[] { x, y1, z }, th, col);
            }
        }
    }

    private static void hitBubbles(List<Quad> out, double cx, double cy, double cz, long now) {
        int mode = Modules.get("hit_bubbles").s("color").mode;
        for (Iterator<double[]> it = bubbles.iterator(); it.hasNext(); ) {
            double[] b = it.next();
            double age = (now - b[3]) / 550.0;
            if (age >= 1) { it.remove(); continue; }
            double e = 1 - Math.pow(1 - age, 3), r = 0.12 + e * 0.55;
            int a = (int) (235 * (1 - age));
            int col = mode == 0 ? 0xB794FF : mode == 1 ? 0xFFFFFF : mode == 2 ? 0xFF3B4E : hue(b[4] + age * 0.4);
            double x = b[0] - cx, y = b[1] - cy, z = b[2] - cz, rot = b[4] * Math.PI;
            for (int ax = 0; ax < 3; ax++) ringAxis(out, x, y, z, r - 0.05, r, argb(0, col), argb(a, col), 28, ax, rot);
            ringAxis(out, x, y, z, 0, r * 0.35 * (1 - age), argb((int) (a * 0.8), 0xFFFFFF), argb(0, col), 16, 1, 0);
        }
    }

    // ---------- цвета ----------
    /** Цвет обводки блока по настройке. */
    public static int outlineColor(int alpha) {
        double t = System.currentTimeMillis() / 1000.0;
        Module m = Modules.get("block_overlay");
        int mode = m == null ? 0 : m.s("color").mode;
        int c = mode == 1 ? 0xFFFFFF : mode == 2 ? hue(t * 0.2) : mode == 3 ? 0x22D3EE : mode == 4 ? 0xFF3B4E : accent(t * Math.PI);
        return argb(alpha, c);
    }
    public static int outlineFill() { Module m = Modules.get("block_overlay"); return m == null ? 0x38 : (int) (m.s("fill").num * 255 / 100); }
    static int accent(double t) {
        float k = (float) (0.5 + 0.5 * Math.sin(t));
        int r = (int) (139 + 97 * k), g = (int) (63 + 9 * k), b = (int) (240 - 87 * k);
        return (r << 16) | (g << 8) | b;
    }
    static int mix(int a, int b, double k) {
        k = Math.max(0, Math.min(1, k));
        int r = (int) (((a >> 16) & 255) * (1 - k) + ((b >> 16) & 255) * k);
        int g = (int) (((a >> 8) & 255) * (1 - k) + ((b >> 8) & 255) * k);
        int bl = (int) ((a & 255) * (1 - k) + (b & 255) * k);
        return (r << 16) | (g << 8) | bl;
    }
    static int argb(int a, int rgb) { return (Math.max(0, Math.min(255, a)) << 24) | (rgb & 0xFFFFFF); }
    static int hue(double h) { return java.awt.Color.HSBtoRGB((float) h, 0.65f, 1f) & 0xFFFFFF; }

    // ---------- примитивы ----------
    private static void quad(List<Quad> out, double[] a, double[] b, double[] c, double[] d, int ca, int cb, int cc, int cd) {
        Quad q = new Quad();
        double[][] v = { a, b, c, d };
        for (int i = 0; i < 4; i++) { q.p[i * 3] = (float) v[i][0]; q.p[i * 3 + 1] = (float) v[i][1]; q.p[i * 3 + 2] = (float) v[i][2]; }
        q.c[0] = ca; q.c[1] = cb; q.c[2] = cc; q.c[3] = cd;
        out.add(q);
    }
    /** Вертикальная лента-цилиндр: от y0 (цвет c0) до y1 (цвет c1). Видно с обеих сторон. */
    private static void band(List<Quad> out, double x, double z, double r, double y0, double y1, int c0, int c1, int seg) {
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            double[] p0 = { x + Math.cos(a0) * r, y0, z + Math.sin(a0) * r }, p1 = { x + Math.cos(a1) * r, y0, z + Math.sin(a1) * r };
            double[] p2 = { p1[0], y1, p1[2] }, p3 = { p0[0], y1, p0[2] };
            quad(out, p0, p1, p2, p3, c0, c0, c1, c1);
            quad(out, p3, p2, p1, p0, c1, c1, c0, c0);
        }
    }
    /** Плоское кольцо (лежит на земле): от r0 (цвет c0) до r1 (цвет c1). */
    private static void ring(List<Quad> out, double x, double y, double z, double r0, double r1, int c0, int c1, int seg) {
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            double[] i0 = { x + Math.cos(a0) * r0, y, z + Math.sin(a0) * r0 }, i1 = { x + Math.cos(a1) * r0, y, z + Math.sin(a1) * r0 };
            double[] o0 = { x + Math.cos(a0) * r1, y, z + Math.sin(a0) * r1 }, o1 = { x + Math.cos(a1) * r1, y, z + Math.sin(a1) * r1 };
            quad(out, i0, i1, o1, o0, c0, c0, c1, c1);
            quad(out, o0, o1, i1, i0, c1, c1, c0, c0);
        }
    }
    /** Ромб-метка (октаэдр). */
    private static void diamond(List<Quad> out, double x, double y, double z, double s, double rot, int top, int side) {
        double[] up = { x, y + s * 1.5, z }, dn = { x, y - s * 1.5, z };
        double[][] e = new double[4][];
        for (int i = 0; i < 4; i++) { double a = rot + i * Math.PI / 2; e[i] = new double[] { x + Math.cos(a) * s, y, z + Math.sin(a) * s }; }
        for (int i = 0; i < 4; i++) {
            double[] a = e[i], b = e[(i + 1) % 4];
            quad(out, up, a, b, b, top, side, side, side);
            quad(out, up, b, a, a, top, side, side, side);
            quad(out, dn, a, b, b, side, side, side, side);
            quad(out, dn, b, a, a, side, side, side, side);
        }
    }

    // ---------- сборка кадра ----------
    /** Все квады кадра; cx,cy,cz — позиция камеры. */
    public static List<Quad> build(double cx, double cy, double cz) {
        try { Features.killCheck(); } catch (Throwable ignored) {}
        List<Quad> out = new ArrayList<>();
        if (!Mc.inGame()) return out;
        long now = System.currentTimeMillis();
        double t = now / 1000.0;
        try { if (Modules.on("target_ring")) targetRing(out, cx, cy, cz, now, t); } catch (Throwable ignored) {}
        try { if (Modules.on("jump_circles")) jumpRings(out, cx, cy, cz, now); } catch (Throwable ignored) {}
        try { killFx(out, cx, cy, cz, now); } catch (Throwable ignored) {}

        try { if (Modules.on("hit_bubbles")) hitBubbles(out, cx, cy, cz, now); } catch (Throwable ignored) {}
        try { if (Modules.on("hitboxes")) hitboxes(out, cx, cy, cz, t); } catch (Throwable ignored) {}
        try { if (Modules.on("china_hat") && Mc.camMode() != 0) chinaHat(out, cx, cy, cz, t); } catch (Throwable ignored) {}
        return out;
    }

    /** Квады «Буханки» — рисуются отдельно, после воды и льда, иначе полупрозрачные блоки их закрашивают. */
    public static List<Quad> buildLate(double cx, double cy, double cz) {
        List<Quad> out = new ArrayList<>();
        if (!Mc.inGame()) return out;
        try { landing(out, cx, cy, cz, System.currentTimeMillis() / 1000.0); } catch (Throwable ignored) {}
        try { if (Modules.on("trails") && Modules.get("trails").s("type").mode >= 4) ribbon(out, cx, cy, cz, System.currentTimeMillis()); } catch (Throwable e) { if (!trailErr) { trailErr = true; System.out.println("[MOG] trails: " + e); e.printStackTrace(System.out); } }
        if (Bukhanka.count() > 0) try { Bukhanka.build((p, c) -> { Quad q = new Quad(); System.arraycopy(p, 0, q.p, 0, 12); System.arraycopy(c, 0, q.c, 0, 4); out.add(q); }, cx, cy, cz, System.currentTimeMillis()); } catch (Throwable ignored) {}
        return out;
    }
    /** «Урон от падения»: круг там, куда приземлишься. Красный — если падение смертельное. */
    private static void landing(List<Quad> out, double cx, double cy, double cz, double t) {
        Module m = Modules.get("fall_damage"); if (!m.on() || !m.s("circle").bool) return;
        if (Mc.onGround()) return;
        double[] p = Mc.myPos(); double gy = Mc.groundY(p[0], p[1], p[2]); if (Double.isNaN(gy)) return;
        double fall = Mc.fallDistance() + (p[1] - gy); if (fall < 3.5) return;
        double dmg = Math.ceil(fall - 3); boolean lethal = dmg >= Mc.hp() + Mc.absorb();
        int col = lethal ? 0xFF3B4E : dmg >= 6 ? 0xFACC15 : 0x4ADE80;
        double x = p[0] - cx, y = gy - cy + 0.06, z = p[2] - cz, pulse = 0.08 * Math.sin(t * 8);
        double k = 1 + Math.min(1.5, (p[1] - gy) * 0.04); // сверху круг чуть больше, чтобы было видно
        ring(out, x, y, z, (0.62 + pulse) * k, (0.8 + pulse) * k, argb(255, col), argb(255, col), 48);
        ring(out, x, y + 0.005, z, (0.8 + pulse) * k, (0.86 + pulse) * k, argb(200, 0x101018), argb(200, 0x101018), 48);
        ring(out, x, y, z, 0, 0.55 * k, argb(70, col), argb(150, col), 48);
    }
    private static final List<double[]> trail = new ArrayList<>();
    private static boolean trailErr;
    public static String trailDbg = "";
    private static final int[] TRAIL_COLORS = { 0x8B5CF6, 0xEC4899, 0x22D3EE, 0xEF4444, 0x22C55E, 0xF97316, 0xFFFFFF, 0xFACC15 };
    /** Цвет следа в точке k (0 — хвост, 1 — у игрока): свой цвет, цвет клиента и перелив во второй цвет. */
    private static int trailColor(Module m, double k, double t) {
        boolean cc = m.s("client_color").bool;
        int c1 = cc ? (Plates.ACC & 0xFFFFFF) : TRAIL_COLORS[m.s("color1").mode];
        if (!m.s("second").bool) return c1;
        int c2 = cc ? (Plates.ACC2 & 0xFFFFFF) : TRAIL_COLORS[m.s("color2").mode];
        return mix(c1, c2, 0.5 + 0.5 * Math.sin(t * m.s("speed").num * 2.5 + k * 6));
    }
    /** «След»: лента, кристаллы, аврора, плазма — по точкам пути за игроком. */
    private static void ribbon(List<Quad> out, double cx, double cy, double cz, long now) {
        Object me = Mc.player(); if (me == null) return;
        Module m = Modules.get("trails"); int type = m.s("type").mode;
        double[] p = Mc.lerpPos(me); double h = Mc.entityHeight(me);
        double[] last = trail.isEmpty() ? null : trail.get(trail.size() - 1);
        if (last == null || Math.abs(last[0] - p[0]) + Math.abs(last[1] - p[1]) + Math.abs(last[2] - p[2]) > 0.08) trail.add(new double[] { p[0], p[1], p[2], now });
        int max = (int) m.s("length").num;
        while (trail.size() > max) trail.remove(0);
        trail.removeIf(q -> now - q[3] > 1500);
        trailDbg = "pts=" + trail.size() + " cam=" + Mc.camMode() + " q0=" + out.size();
        if ((Mc.camMode() == 0 && !m.s("first_person").bool) || trail.size() < 2) return;
        int n = trail.size(); double t = now / 1000.0, wd = m.s("width").num;
        if (type == 5) { // кристаллы: маленькие октаэдры у ног, крутятся и тают
            for (int i = 0; i < n; i += 2) {
                double[] a = trail.get(i); double k = (double) i / n, life = 1 - (now - a[3]) / 1500.0;
                if (life <= 0) continue;
                double r = wd * 0.6 * (0.4 + 0.6 * life), x = a[0] - cx + Math.sin(i * 1.7) * 0.25, y = a[1] - cy + 0.15 + Math.sin(i * 2.3) * 0.08 + (1 - life) * 0.25, z = a[2] - cz + Math.cos(i * 1.3) * 0.25;
                int c = trailColor(m, k, t + i), al = (int) (220 * life), ce = argb(al, c), cs = argb((int) (al * 0.55), mix(c, 0xFFFFFF, 0.35));
                double rot = t * 2 + i;
                double[][] eq = new double[4][];
                for (int j = 0; j < 4; j++) { double an = rot + j * Math.PI / 2; eq[j] = new double[] { x + Math.cos(an) * r, y, z + Math.sin(an) * r }; }
                double[] top = { x, y + r * 1.8, z }, bot = { x, y - r * 1.8, z };
                for (int j = 0; j < 4; j++) {
                    double[] e0 = eq[j], e1 = eq[(j + 1) % 4];
                    quad(out, top, e0, e1, e1, cs, ce, ce, ce); quad(out, top, e1, e0, e0, cs, ce, ce, ce);
                    quad(out, bot, e1, e0, e0, ce, cs, cs, cs); quad(out, bot, e0, e1, e1, ce, cs, cs, cs);
                }
            }
            return;
        }
        for (int i = 1; i < n; i++) {
            double[] a = trail.get(i - 1), b = trail.get(i);
            double ka = (double) (i - 1) / n, kb = (double) i / n;
            int ca = trailColor(m, ka, t), cb = trailColor(m, kb, t);
            double y0, y1;
            if (type == 6) { // аврора: высокая волнистая лента
                double wa = Math.sin(t * 3 + i * 0.5) * 0.12, wb = Math.sin(t * 3 + (i + 1) * 0.5) * 0.12;
                y0 = h * 0.15; y1 = h * 0.15 + wd * 3;
                double[] a0 = { a[0] - cx, a[1] - cy + y0 + wa, a[2] - cz }, a1 = { a[0] - cx, a[1] - cy + y1 + wa, a[2] - cz };
                double[] b0 = { b[0] - cx, b[1] - cy + y0 + wb, b[2] - cz }, b1 = { b[0] - cx, b[1] - cy + y1 + wb, b[2] - cz };
                int a0c = argb((int) (210 * ka), ca), b0c = argb((int) (210 * kb), cb), a1c = argb(0, ca), b1c = argb(0, cb);
                quad(out, a0, b0, b1, a1, a0c, b0c, b1c, a1c); quad(out, a1, b1, b0, a0, a1c, b1c, b0c, a0c);
                continue;
            }
            if (type == 7) { // плазма: яркая середина и мягкое свечение по краям
                double mid = h * 0.55;
                for (int layer = 0; layer < 2; layer++) {
                    double hw = layer == 0 ? wd * 0.9 : wd * 0.3; int alA = (int) ((layer == 0 ? 90 : 230) * ka), alB = (int) ((layer == 0 ? 90 : 230) * kb);
                    int cA = layer == 0 ? ca : mix(ca, 0xFFFFFF, 0.5), cB = layer == 0 ? cb : mix(cb, 0xFFFFFF, 0.5);
                    double[] a0 = { a[0] - cx, a[1] - cy + mid - hw, a[2] - cz }, a1 = { a[0] - cx, a[1] - cy + mid + hw, a[2] - cz };
                    double[] b0 = { b[0] - cx, b[1] - cy + mid - hw, b[2] - cz }, b1 = { b[0] - cx, b[1] - cy + mid + hw, b[2] - cz };
                    quad(out, a0, b0, b1, a1, argb(alA, cA), argb(alB, cB), argb(alB, cB), argb(alA, cA)); quad(out, a1, b1, b0, a0, argb(alA, cA), argb(alB, cB), argb(alB, cB), argb(alA, cA));
                }
                continue;
            }
            // лента
            y0 = h * 0.7 - wd; y1 = h * 0.7 + wd;
            int c0 = argb((int) (200 * ka), ca), c1 = argb((int) (200 * kb), cb);
            double[] a0 = { a[0] - cx, a[1] - cy + y0, a[2] - cz }, a1 = { a[0] - cx, a[1] - cy + y1, a[2] - cz };
            double[] b0 = { b[0] - cx, b[1] - cy + y0, b[2] - cz }, b1 = { b[0] - cx, b[1] - cy + y1, b[2] - cz };
            quad(out, a0, b0, b1, a1, c0, c1, c1, c0);
            quad(out, a1, b1, b0, a0, c0, c1, c1, c0);
        }
    }

    /** «China Hat» / «Нимб» над головой (видно в F5). */
    private static void chinaHat(List<Quad> out, double cx, double cy, double cz, double t) {
        Module m = Modules.get("china_hat"); Object me = Mc.player(); if (me == null) return;
        double[] p = Mc.lerpPos(me); double h = Mc.entityHeight(me);
        double x = p[0] - cx, y = p[1] - cy + h, z = p[2] - cz;
        double r = m.s("size").num; int a = (int) (m.s("alpha").num * 2.55) << 24;
        int c0 = a | (Plates.ACC & 0xFFFFFF), c1 = a | (Plates.ACC2 & 0xFFFFFF);
        if (m.s("style").mode == 1) { ringAxis(out, x, y + 0.35 + Math.sin(t * 2) * 0.03, z, r * 0.55, r * 0.7, c0, c1, 40, 1, 0); return; }
        int n = 36; double[] top = { x, y + 0.08 + r * 0.45, z };
        for (int i = 0; i < n; i++) {
            double a0 = t * 0.6 + i * Math.PI * 2 / n, a1 = t * 0.6 + (i + 1) * Math.PI * 2 / n;
            double[] e0 = { x + Math.cos(a0) * r, y + 0.08, z + Math.sin(a0) * r }, e1 = { x + Math.cos(a1) * r, y + 0.08, z + Math.sin(a1) * r };
            int ce = i % 2 == 0 ? c0 : c1;
            quad(out, top, e0, e1, e1, c0, ce, ce, ce);
            quad(out, top, e1, e0, e0, c0, ce, ce, ce);
        }
    }

    /** Цель: на кого смотришь, иначе последний, кого ударил (3 сек, до 8 блоков). */
    public static Object target() {
        Object e = Mc.lookedAt();
        if (e != null && Mc.alive(e) && (!Modules.get("target_ring").s("players").bool || Mc.isPlayer(e))) return e;
        Object l = Features.lastTargetObj();
        if (l != null && Mc.alive(l) && System.currentTimeMillis() - lastHitAt < 3000 && Mc.distTo(l) < 8) return l;
        return null;
    }

    /** Круг на цели, как в Pulse: всегда смотрит на тебя, стоит по центру тела, размером с хитбокс. */
    private static void targetRing(List<Quad> out, double cx, double cy, double cz, long now, double t) {
        Object e = target();
        if (e == null) return;
        Module m = Modules.get("target_ring");
        double[] p = Mc.lerpPos(e);
        double h = Mc.entityHeight(e), w = Mc.entityWidth(e);
        double x = p[0] - cx, y = p[1] - cy + h / 2, z = p[2] - cz;
        // плоскость круга — поперёк взгляда
        double dl = Math.sqrt(x * x + y * y + z * z); if (dl < 0.01) return;
        double[] d = { x / dl, y / dl, z / dl };
        double[] u = norm(cross(d, new double[] { 0, 1, 0 })); if (u == null) u = new double[] { 1, 0, 0 };
        double[] v = norm(cross(u, d));
        double R = Math.max(h, w) * 0.62 + 0.05; // охватывает всё тело
        int mode = m.s("color").mode;
        int col = mode == 1 ? hue(t * 0.25) : mode == 2 ? 0x6FB6FF : mode == 3 ? accent(t * 3) : 0xFFFFFF;
        double hit = 1 - (now - lastHitAt) / 450.0;
        double pop = 1;
        if (hit > 0) { col = mix(col, 0xFF3B4E, hit); pop = 0.88 + 0.12 * (1 - hit); }
        R *= pop * 0.8;
        double th = 0.09 + 0.03 * m.s("width").num;
        int style = m.s("style").mode;
        double spd = m.s("speed").num;
        if (style == 3) { // призраки: три светящихся шлейфа кружат вокруг тела
            double rr = w * 0.9 + 0.25;
            for (int k = 0; k < 3; k++) {
                double[] prev = null;
                for (int j = 0; j < 18; j++) {
                    double a = t * 2.4 * Math.max(0.3, spd) + k * Math.PI * 2 / 3 - j * 0.13;
                    double yy = p[1] - cy + h * (0.5 + 0.38 * Math.sin(a * 0.7 + k));
                    double[] q = { x + Math.cos(a) * rr, yy, z + Math.sin(a) * rr };
                    if (prev != null) { int al = (int) (230 * (1 - j / 18.0)); seg(out, prev, q, 0.05 * (1 - j / 22.0) + 0.01, argb(al, col)); }
                    prev = q;
                }
            }
        } else if (style == 1) { // круг
            arc(out, x, y, z, u, v, R * 0.92 - th, R * 0.92, 0, Math.PI * 2, argb(235, col), argb(235, col), 48);
            arc(out, x, y, z, u, v, R * 0.92, R * 0.92 + th * 2.5, 0, Math.PI * 2, argb(70, col), argb(0, col), 48);
        } else if (style == 2) { // квадрат: крутится, с мягкой заливкой внутри и свечением по краям
            double rot = t * 0.6 * spd + Math.PI / 4;
            double[][] cs = new double[4][];
            for (int i = 0; i < 4; i++) { double ca = rot + i * Math.PI / 2; cs[i] = p2(x, y, z, u, v, Math.cos(ca) * R, Math.sin(ca) * R); }
            int fa = (int) (26 + 14 * Math.sin(t * 3));
            quad(out, cs[0], cs[1], cs[2], cs[3], argb(fa, col), argb(fa, col), argb(fa, col), argb(fa, col));
            quad(out, cs[3], cs[2], cs[1], cs[0], argb(fa, col), argb(fa, col), argb(fa, col), argb(fa, col));
            for (int i = 0; i < 4; i++) {
                double ca = rot + i * Math.PI / 2, na = ca + Math.PI / 2;
                double[] C = { Math.cos(ca) * R, Math.sin(ca) * R }, N = { Math.cos(na) * R, Math.sin(na) * R };
                seg(out, x, y, z, u, v, C, N, th * 3.4, argb(60, col), argb(0, col));
                seg(out, x, y, z, u, v, C, N, th, argb(235, col), argb(235, col));
            }
        }
        if (style != 0) { if (m.s("marker").bool) diamond(out, x, p[1] - cy + h + 0.45 + Math.sin(t * 3) * 0.06, z, 0.11, t * 2.2, argb(255, 0xFFFFFF), argb(235, col)); return; }
        // как в Pulse: 4 «уголка» по вершинам повёрнутого квадрата, медленно крутятся, мягкое свечение
        double rot = t * 0.6 + Math.PI / 4, arm = R * 0.36;
        for (int i = 0; i < 4; i++) {
            double ca = rot + i * Math.PI / 2;
            double[] C = { Math.cos(ca) * R, Math.sin(ca) * R };
            for (int s2 = -1; s2 <= 1; s2 += 2) {
                double na = ca + s2 * Math.PI / 2; // к соседней вершине
                double[] N = { Math.cos(na) * R, Math.sin(na) * R };
                double dx = N[0] - C[0], dy = N[1] - C[1], ln = Math.hypot(dx, dy);
                double[] E2 = { C[0] + dx / ln * arm, C[1] + dy / ln * arm };
                seg(out, x, y, z, u, v, C, E2, th * 3.4, argb(70, col), argb(0, col));
                seg(out, x, y, z, u, v, C, E2, th, argb(235, col), argb(235, col));
            }
        }
        if (m.s("marker").bool) {
            double bob = Math.sin(t * 3) * 0.06;
            diamond(out, x, p[1] - cy + h + 0.45 + bob, z, 0.11, t * 2.2, argb(255, 0xFFFFFF), argb(235, col));
        }
    }
    static double[] cross(double[] a, double[] b) { return new double[] { a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0] }; }
    static double[] norm(double[] a) { double l = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]); return l < 1e-6 ? null : new double[] { a[0] / l, a[1] / l, a[2] / l }; }
    /** Дуга кольца в плоскости (u, v) с центром (x, y, z). */
    private static void arc(List<Quad> out, double x, double y, double z, double[] u, double[] v, double r0, double r1, double a0, double a1, int c0, int c1, int seg) {
        for (int i = 0; i < seg; i++) {
            double t0 = a0 + (a1 - a0) * i / seg, t1 = a0 + (a1 - a0) * (i + 1) / seg;
            double[] i0 = pt(x, y, z, u, v, r0, t0), i1 = pt(x, y, z, u, v, r0, t1), o0 = pt(x, y, z, u, v, r1, t0), o1 = pt(x, y, z, u, v, r1, t1);
            quad(out, i0, i1, o1, o0, c0, c0, c1, c1);
            quad(out, o0, o1, i1, i0, c1, c1, c0, c0);
        }
    }
    /** Отрезок a→b шириной w в плоскости (u,v); края c1 (для свечения — прозрачные). */
    private static void seg(List<Quad> out, double x, double y, double z, double[] u, double[] v, double[] a, double[] b, double w, int c0, int c1) {
        double dx = b[0] - a[0], dy = b[1] - a[1], l = Math.hypot(dx, dy); if (l < 1e-6) return;
        double nx = -dy / l * w / 2, ny = dx / l * w / 2, ex = dx / l * w / 2, ey = dy / l * w / 2;
        double ax = a[0] - ex, ay = a[1] - ey, bx = b[0] + ex, by = b[1] + ey; // скруглённые «концы» продлеваем
        double[] A0 = p2(x, y, z, u, v, ax, ay), B0 = p2(x, y, z, u, v, bx, by);
        double[] A1 = p2(x, y, z, u, v, ax + nx, ay + ny), B1 = p2(x, y, z, u, v, bx + nx, by + ny);
        double[] A2 = p2(x, y, z, u, v, ax - nx, ay - ny), B2 = p2(x, y, z, u, v, bx - nx, by - ny);
        quad(out, A0, B0, B1, A1, c0, c0, c1, c1); quad(out, A1, B1, B0, A0, c1, c1, c0, c0);
        quad(out, A0, B0, B2, A2, c0, c0, c1, c1); quad(out, A2, B2, B0, A0, c1, c1, c0, c0);
    }
    private static double[] p2(double x, double y, double z, double[] u, double[] v, double c, double s) {
        return new double[] { x + u[0] * c + v[0] * s, y + u[1] * c + v[1] * s, z + u[2] * c + v[2] * s };
    }
    private static double[] pt(double x, double y, double z, double[] u, double[] v, double r, double a) {
        double c = Math.cos(a) * r, s = Math.sin(a) * r;
        return new double[] { x + u[0] * c + v[0] * s, y + u[1] * c + v[1] * s, z + u[2] * c + v[2] * s };
    }

    // ---------- эффект убийства: самолёт сбрасывает бомбу ----------
    private static final List<double[]> kills = new ArrayList<>(); // x,y,z,start,yaw,boomDone
    public static int killCount() { return kills.size(); }
    public static void onKill(double x, double y, double z) { onKill(x, y, z, 0); }
    public static void onKill(double x, double y, double z, long delayMs) { onKill(x, y, z, delayMs, Math.random() * Math.PI * 2); }
    /** yaw — откуда заходит дрон (направление «назад» от точки удара). */
    public static void onKill(double x, double y, double z, long delayMs, double yaw) {
        kills.add(new double[] { x, y, z, System.currentTimeMillis() + delayMs, yaw, 0 });
        if (kills.size() > 4) kills.remove(0);
    }
    /** Коробка, повёрнутая на yaw, центр (x,y,z), размеры по осям (вдоль полёта, вверх, вбок). */
    private static void obox(List<Quad> out, double x, double y, double z, double yaw, double l, double hgt, double wd, int top, int side) {
        double cs = Math.cos(yaw), sn = Math.sin(yaw);
        double[][] c = new double[8][];
        int k = 0;
        for (int ix = -1; ix <= 1; ix += 2) for (int iy = -1; iy <= 1; iy += 2) for (int iz = -1; iz <= 1; iz += 2) {
            double lx = ix * l / 2, ly = iy * hgt / 2, lz = iz * wd / 2;
            c[k++] = new double[] { x + lx * cs - lz * sn, y + ly, z + lx * sn + lz * cs };
        }
        int[][] f = { {0,1,3,2}, {4,6,7,5}, {0,4,5,1}, {2,3,7,6}, {0,2,6,4}, {1,5,7,3} };
        for (int[] q : f) {
            boolean up = q == f[3];
            int col = up ? top : side;
            quad(out, c[q[0]], c[q[1]], c[q[2]], c[q[3]], col, col, col, col);
            quad(out, c[q[3]], c[q[2]], c[q[1]], c[q[0]], col, col, col, col);
        }
    }
    /** Модель из Blender (.mogm): поворот yaw вокруг Y, крен roll вокруг оси полёта; часть 1 (пропеллер) крутится на spin. */
    private static void model(List<Quad> out, String id, double x, double y, double z, double yaw, double sc, double spin, double roll) {
        double cs = Math.cos(yaw), sn = Math.sin(yaw), cr = Math.cos(roll), sr = Math.sin(roll), cp = Math.cos(spin), sp = Math.sin(spin);
        Models.each(id, (part, p, c) -> {
            Quad q = new Quad();
            for (int i = 0; i < 4; i++) {
                double lx = p[i * 3], ly = p[i * 3 + 1], lz = p[i * 3 + 2];
                if (part == 1) { double oy = ly - 0.02, oz = lz; ly = 0.02 + oy * cp - oz * sp; lz = oy * sp + oz * cp; }
                double ry = ly * cr - lz * sr, rz = ly * sr + lz * cr; // крен
                lx *= sc; ry *= sc; rz *= sc;
                q.p[i * 3] = (float) (x + lx * cs - rz * sn); q.p[i * 3 + 1] = (float) (y + ry); q.p[i * 3 + 2] = (float) (z + lx * sn + rz * cs);
                q.c[i] = c[i];
            }
            out.add(q);
        });
    }
    // ---------- эффект убийства: дрон-камикадзе пикирует на цель и взрывается; обломки лежат 15 секунд ----------
    public static final double DIVE = 1.1, KEEP = 15.0;
    private static void killFx(List<Quad> out, double cx, double cy, double cz, long now) {
        for (java.util.Iterator<double[]> it = kills.iterator(); it.hasNext(); ) {
            double[] k = it.next();
            double t = (now - k[3]) / 1000.0;
            if (t < 0) continue;
            if (t > DIVE + KEEP) { it.remove(); continue; }
            double yaw = k[4], bx = Math.cos(yaw), bz = Math.sin(yaw);
            double H = Modules.get("kill_effect").s("height").num, sc = Modules.get("kill_effect").s("plane_size").num;
            // путь: сзади-сверху → в цель
            double[] P0 = { k[0] + bx * H * 2, k[1] + H, k[2] + bz * H * 2 }, P1 = { k[0], k[1] + 0.6, k[2] };
            if (t < DIVE) {
                double f = Math.pow(t / DIVE, 1.6);
                double wx = P0[0] + (P1[0] - P0[0]) * f, wy = P0[1] + (P1[1] - P0[1]) * f, wz = P0[2] + (P1[2] - P0[2]) * f;
                double dx = P1[0] - P0[0], dy = P1[1] - P0[1], dz = P1[2] - P0[2], dl = Math.sqrt(dx * dx + dy * dy + dz * dz);
                double dyaw = Math.atan2(dz, dx), dpitch = Math.asin(dy / dl);
                shahed(out, wx - cx, wy - cy, wz - cz, dyaw, dpitch, sc, t * 60);
                if (Math.random() < 0.5) try { Mc.particle("smoke", wx - dx / dl * 1.2, wy - dy / dl * 1.2, wz - dz / dl * 1.2, 0, 0.01, 0); } catch (Throwable ignored) {}
                cam(k, wx, wy, wz);
                continue;
            }
            double e = t - DIVE; // с момента взрыва
            double tx = k[0] - cx, ty = k[1] - cy, tz = k[2] - cz;
            if (k[5] == 0) {
                k[5] = 1;
                try {
                    boolean many = Modules.get("kill_effect").s("boom_particles").bool;
                    Mc.particle("explosion", k[0], k[1] + 0.5, k[2], 0, 0, 0);
                    for (int i = 0; i < (many ? 70 : 25); i++) {
                        double an = Math.random() * Math.PI * 2, sp = 0.08 + Math.random() * 0.45;
                        String kind = i % 4 == 0 ? "smoke" : i % 4 == 1 ? "smoke" : i % 4 == 2 ? "flame" : "lava";
                        Mc.particle(kind, k[0], k[1] + 0.4, k[2], Math.cos(an) * sp, 0.1 + Math.random() * 0.5, Math.sin(an) * sp);
                    }
                    for (int i = 0; i < 8; i++) Mc.particle("cosy", k[0] + (Math.random() - .5) * 1.5, k[1] + 0.3, k[2] + (Math.random() - .5) * 1.5, 0, 0.06, 0);
                } catch (Throwable ignored) {}
            }
            if (e < 0.8) cam(k, k[0], k[1] + 1, k[2]);
            // огненный шар
            if (e < 0.7) {
                double f = e / 0.7, r = 0.6 + f * 2.8; int al = (int) (240 * (1 - f));
                double[] dir = norm(new double[] { tx, ty + 1, tz }); if (dir != null) {
                    double[] u = norm(cross(dir, new double[] { 0, 1, 0 })); if (u == null) u = new double[] { 1, 0, 0 };
                    double[] v = norm(cross(u, dir));
                    arc(out, tx, ty + 1, tz, u, v, 0, r * 0.55, 0, Math.PI * 2, argb(al, 0xFFF1B0), argb(al, 0xFFA020), 32);
                    arc(out, tx, ty + 1, tz, u, v, r * 0.55, r, 0, Math.PI * 2, argb(al, 0xFF6A1A), argb(0, 0xC0301A), 32);
                }
            }
            // облако дыма: несколько клубов поднимаются и растут
            if (e < 4.0) {
                double[] dir = norm(new double[] { tx, ty + 2, tz }); if (dir != null) {
                    double[] u = norm(cross(dir, new double[] { 0, 1, 0 })); if (u == null) u = new double[] { 1, 0, 0 };
                    double[] v = norm(cross(u, dir));
                    java.util.Random rnd = new java.util.Random((long) k[3]);
                    for (int i = 0; i < 7; i++) {
                        double ox = (rnd.nextDouble() - .5) * 1.6, oz = (rnd.nextDouble() - .5) * 1.6, up = 0.6 + rnd.nextDouble() * 1.2;
                        double rr = (0.5 + rnd.nextDouble() * 0.6) * (0.5 + Math.min(1, e / 0.6) * 1.2);
                        int al = (int) (225 * Math.min(1, e / 0.25) * Math.max(0, 1 - e / 4.0));
                        int col = i % 2 == 0 ? 0x4A3428 : 0x2E2622;
                        arc(out, tx + ox, ty + up + e * 0.9, tz + oz, u, v, 0, rr, 0, Math.PI * 2, argb(al, col), argb(0, col), 24);
                    }
                }
            }
            // гарь на земле и обломки — лежат 15 секунд, в конце тают
            double fade = Math.min(1, (KEEP - e) / 2.0);
            int sa = (int) (200 * fade);
            ring(out, tx, ty + 0.02, tz, 0, 2.2, argb(sa, 0x1A1411), argb(sa / 2, 0x2E241C), 40);
            ring(out, tx, ty + 0.015, tz, 2.2, 3.6, argb(sa / 2, 0x2E241C), argb(0, 0x4A3A2A), 48);
            java.util.Random rnd = new java.util.Random((long) k[3] * 31);
            for (int i = 0; i < 12; i++) {
                double an = rnd.nextDouble() * Math.PI * 2, d = 0.6 + rnd.nextDouble() * 2.4;
                double fly = Math.min(1, e / 0.5); // разлёт
                double px = tx + Math.cos(an) * d * fly, pz = tz + Math.sin(an) * d * fly;
                double py = ty + 0.06 + Math.max(0, Math.sin(fly * Math.PI)) * 1.2 * (1 - fly * 0.0);
                if (fly >= 1) py = ty + 0.06;
                double l = 0.15 + rnd.nextDouble() * 0.35, w = 0.08 + rnd.nextDouble() * 0.2;
                int c1 = argb((int) (255 * fade), i % 3 == 0 ? 0x5A5852 : 0x8D8A80), c2 = argb((int) (255 * fade), 0x3A3834);
                obox(out, px, py, pz, an + e * (fly < 1 ? 8 : 0), l, 0.05, w, c1, c2);
                if (e < 6 && rnd.nextDouble() < 0.4 && Math.random() < 0.04) try { Mc.particle("flame", px + cx, py + cy + 0.1, pz + cz, 0, 0.02, 0); } catch (Throwable ignored) {}
            }
        }
    }
    /** Камера плавно смотрит на дрон/взрыв (если включено в настройках). */
    private static void cam(double[] k, double x, double y, double z) {
        try {
            if (!Modules.get("kill_effect").s("cam").bool) return;
            double[] me = Mc.myPos(); double dx = x - me[0], dy = y - (me[1] + 1.62), dz = z - me[2];
            float ty = (float) Math.toDegrees(Math.atan2(-dx, dz)), tp = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
            float cy = Mc.myYaw(), cp = Mc.myPitch();
            float d = ((ty - cy) % 360 + 540) % 360 - 180;
            Mc.setRot(cy + d * 0.2f, cp + (tp - cp) * 0.2f);
        } catch (Throwable ignored) {}
    }
    /** Модель дрона из Blender (shahed.mogm) с поворотом и наклоном носа; часть 1 — винт, крутится. */
    private static void shahed(List<Quad> out, double x, double y, double z, double yaw, double pitch, double sc, double spin) {
        double cs = Math.cos(yaw), sn = Math.sin(yaw), cp = Math.cos(pitch), sp = Math.sin(pitch), c1 = Math.cos(spin), s1 = Math.sin(spin);
        boolean[] any = { false };
        Models.each("shahed", (part, p, c) -> {
            any[0] = true;
            Quad q = new Quad();
            for (int i = 0; i < 4; i++) {
                double lx = p[i * 3], ly = p[i * 3 + 1], lz = p[i * 3 + 2];
                if (part == 1) { double oy = ly - 0.02, oz = lz; ly = 0.02 + oy * c1 - oz * s1; lz = oy * s1 + oz * c1; }
                lx *= sc; ly *= sc; lz *= sc;
                double px = lx * cp - ly * sp, py = lx * sp + ly * cp;
                q.p[i * 3] = (float) (x + px * cs - lz * sn); q.p[i * 3 + 1] = (float) (y + py); q.p[i * 3 + 2] = (float) (z + px * sn + lz * cs);
                q.c[i] = c[i];
            }
            out.add(q);
        });
        if (!any[0]) drone(out, x, y, z, yaw, pitch, sc, spin);
    }
    /** Дрон-камикадзе: треугольное крыло, корпус, кили на концах крыла, винт сзади. x — вперёд. */
    private static void drone(List<Quad> out, double x, double y, double z, double yaw, double pitch, double sc, double spin) {
        double cy = Math.cos(yaw), sy = Math.sin(yaw), cp = Math.cos(pitch), sp = Math.sin(pitch);
        java.util.function.Function<double[], double[]> T = (l) -> {
            double lx = l[0] * sc, ly = l[1] * sc, lz = l[2] * sc;
            double px = lx * cp - ly * sp, py = lx * sp + ly * cp; // тангаж
            return new double[] { x + px * cy - lz * sy, y + py, z + px * sy + lz * cy };
        };
        int wingT = 0xFFB9B6AA, wingB = 0xFF8E8B81, body = 0xFF9C998E, dark = 0xFF4A4843;
        // крыло (два треугольника)
        double[] N = T.apply(new double[] { 0.7, 0, 0 }), L = T.apply(new double[] { -0.7, 0, -1.25 }), R = T.apply(new double[] { -0.7, 0, 1.25 }), C = T.apply(new double[] { -0.55, 0, 0 });
        quad(out, N, L, C, C, wingT, wingT, wingT, wingT); quad(out, C, C, L, N, wingB, wingB, wingB, wingB);
        quad(out, N, C, R, R, wingT, wingT, wingT, wingT); quad(out, R, R, C, N, wingB, wingB, wingB, wingB);
        // корпус
        double[][] bx = { {1.0, .1, .11}, {1.0, .1, -.11}, {1.0, -.1, .11}, {1.0, -.1, -.11}, {-0.9, .1, .11}, {-0.9, .1, -.11}, {-0.9, -.1, .11}, {-0.9, -.1, -.11} };
        double[][] c = new double[8][]; for (int i = 0; i < 8; i++) c[i] = T.apply(bx[i]);
        int[][] f = { {0,1,5,4}, {2,6,7,3}, {0,4,6,2}, {1,3,7,5}, {0,2,3,1}, {4,5,7,6} };
        for (int[] q : f) { int col = q == f[4] ? dark : body; quad(out, c[q[0]], c[q[1]], c[q[2]], c[q[3]], col, col, col, col); quad(out, c[q[3]], c[q[2]], c[q[1]], c[q[0]], col, col, col, col); }
        // кили на концах крыла
        for (int sgn = -1; sgn <= 1; sgn += 2) {
            double[] a = T.apply(new double[] { -0.7, 0, 1.25 * sgn }), b = T.apply(new double[] { -0.35, 0, 1.1 * sgn }), d = T.apply(new double[] { -0.75, 0.42, 1.25 * sgn }), e2 = T.apply(new double[] { -0.5, 0.42, 1.18 * sgn });
            quad(out, a, b, e2, d, body, body, body, body); quad(out, d, e2, b, a, body, body, body, body);
        }
        // винт
        double s1 = Math.cos(spin), s2 = Math.sin(spin);
        double[] p0 = T.apply(new double[] { -0.95, 0.4 * s1 + 0.04 * s2, 0.4 * s2 - 0.04 * s1 }), p1 = T.apply(new double[] { -0.95, 0.4 * s1 - 0.04 * s2, 0.4 * s2 + 0.04 * s1 });
        double[] p2 = T.apply(new double[] { -0.95, -0.4 * s1 - 0.04 * s2, -0.4 * s2 + 0.04 * s1 }), p3 = T.apply(new double[] { -0.95, -0.4 * s1 + 0.04 * s2, -0.4 * s2 - 0.04 * s1 });
        quad(out, p0, p1, p2, p3, dark, dark, dark, dark); quad(out, p3, p2, p1, p0, dark, dark, dark, dark);
    }

    private static void jumpRings(List<Quad> out, double cx, double cy, double cz, long now) {
        int mode = Modules.get("jump_circles").s("color").mode;
        for (Iterator<double[]> it = jumps.iterator(); it.hasNext(); ) {
            double[] j = it.next();
            double age = (now - j[3]) / 900.0;
            if (age >= 1) { it.remove(); continue; }
            double ease = 1 - Math.pow(1 - age, 3);
            double sz = Modules.get("jump_circles").s("size").num;
            double r = (0.25 + ease * 1.15) * sz;
            int a = (int) (230 * (1 - age));
            // цвет меняется с каждым прыжком (режим «Радуга» — как раньше переливается)
            int col = mode == 0 ? mix(0xA855F7, hue(j[4]), 0.55) : mode == 1 ? 0x22D3EE : mode == 2 ? 0xFFFFFF : hue(j[4] + age * 0.3);
            int stl = Modules.get("jump_circles").s("style").mode;
            if (stl == 1) col = mix(0xFFFFFF, 0x7DD3FC, age);
            if (stl == 3) col = mix(0xF9A8D4, 0xFFFFFF, age);
            double hit = 1 - (now - lastHitAt) / 450.0;
            if (hit > 0) col = mix(col, 0xFF3B4E, hit);
            ring(out, j[0] - cx, j[1] - cy + 0.03, j[2] - cz, r - 0.07, r, argb(a, col), argb(0, col), 56);
            ring(out, j[0] - cx, j[1] - cy + 0.03, j[2] - cz, r - 0.2, r - 0.07, argb(0, col), argb(a, col), 56);
        }
    }
}
