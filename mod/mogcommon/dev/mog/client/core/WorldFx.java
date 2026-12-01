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
        jumps.add(new double[] { x, y, z, System.currentTimeMillis(), (jumpCount * 0.137) % 1.0 });
        if (jumps.size() > 12) jumps.remove(0);
    }
    public static void onHit() { lastHitAt = System.currentTimeMillis(); }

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
        List<Quad> out = new ArrayList<>();
        if (!Mc.inGame()) return out;
        long now = System.currentTimeMillis();
        double t = now / 1000.0;
        try { if (Modules.on("target_ring")) targetRing(out, cx, cy, cz, now, t); } catch (Throwable ignored) {}
        try { if (Modules.on("jump_circles")) jumpRings(out, cx, cy, cz, now); } catch (Throwable ignored) {}
        try { killFx(out, cx, cy, cz, now); } catch (Throwable ignored) {}
        return out;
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
        int col = mode == 1 ? hue(t * 0.25) : mode == 2 ? 0xFFFFFF : mode == 3 ? accent(t * 3) : 0x6FB6FF;
        double hit = 1 - (now - lastHitAt) / 450.0;
        double pop = 1;
        if (hit > 0) { col = mix(col, 0xFF3B4E, hit); pop = 0.88 + 0.12 * (1 - hit); }
        R *= pop * 0.95;
        double th = 0.045 + 0.02 * m.s("width").num;
        // как в Pulse: 4 «уголка» по вершинам повёрнутого квадрата, медленно крутятся, мягкое свечение
        double rot = t * 0.9 + Math.PI / 4, arm = R * 0.62;
        for (int i = 0; i < 4; i++) {
            double ca = rot + i * Math.PI / 2;
            double[] C = { Math.cos(ca) * R, Math.sin(ca) * R };
            for (int s2 = -1; s2 <= 1; s2 += 2) {
                double na = ca + s2 * Math.PI / 2; // к соседней вершине
                double[] N = { Math.cos(na) * R, Math.sin(na) * R };
                double dx = N[0] - C[0], dy = N[1] - C[1], ln = Math.hypot(dx, dy);
                double[] E2 = { C[0] + dx / ln * arm, C[1] + dy / ln * arm };
                seg(out, x, y, z, u, v, C, E2, th * 3.2, argb(60, col), argb(0, col));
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
    public static void onKill(double x, double y, double z) { onKill(x, y, z, 0); }
    public static void onKill(double x, double y, double z, long delayMs) {
        kills.add(new double[] { x, y, z, System.currentTimeMillis() + delayMs, Math.random() * Math.PI * 2, 0 });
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
    private static void killFx(List<Quad> out, double cx, double cy, double cz, long now) {
        for (java.util.Iterator<double[]> it = kills.iterator(); it.hasNext(); ) {
            double[] k = it.next();
            double t = (now - k[3]) / 1000.0;
            if (t < 0) continue;
            if (t > 3.2) { it.remove(); continue; }
            double yaw = k[4], fx = Math.cos(yaw), fz = Math.sin(yaw);
            double tx = k[0] - cx, ty = k[1] - cy, tz = k[2] - cz;
            double H = 11;
            // самолёт пролетает над целью в t=1.0
            double s = (t - 1.0) * 18;
            if (t < 2.6) {
                double px = tx + fx * s, py = ty + H + Math.sin(t * 3) * 0.2, pz = tz + fz * s;
                model(out, "plane", px, py, pz, yaw, 1.0, t * 45, Math.sin(t * 2) * 0.12);
            }
            // бомба: сброшена в t=0.85, падает до t=1.55
            if (t > 0.85 && t < 1.55) {
                double f = (t - 0.85) / 0.7;
                double bx = tx + fx * (-0.15 * 18) * (1 - f), bz = tz + fz * (-0.15 * 18) * (1 - f);
                double by = ty + H - 0.5 - (H - 0.6) * f * f;
                model(out, "bomb", bx, by, bz, yaw + t * 4, 1.6, 0, 0);
            }
            // взрыв: огненный шар + частицы
            if (t >= 1.55) {
                if (k[5] == 0) {
                    k[5] = 1;
                    try {
                        Mc.particle("explosion", k[0], k[1] + 0.5, k[2], 0, 0, 0);
                        for (int i = 0; i < 25; i++) {
                            double a = Math.random() * Math.PI * 2, sp = 0.1 + Math.random() * 0.35;
                            Mc.particle(i % 3 == 0 ? "smoke" : i % 3 == 1 ? "flame" : "lava", k[0], k[1] + 0.3, k[2], Math.cos(a) * sp, Math.random() * 0.4, Math.sin(a) * sp);
                        }
                    } catch (Throwable ignored) {}
                }
                double f = (t - 1.55) / 1.0; if (f > 1) continue;
                double r = 0.4 + f * 2.6; int a = (int) (230 * (1 - f));
                double[] dir = norm(new double[] { tx, ty + 0.8, tz }); if (dir == null) continue;
                double[] u = norm(cross(dir, new double[] { 0, 1, 0 })); if (u == null) u = new double[] { 1, 0, 0 };
                double[] v = norm(cross(u, dir));
                arc(out, tx, ty + 0.8, tz, u, v, 0, r * 0.6, 0, Math.PI * 2, argb(a, 0xFFF3B0), argb(a, 0xFFB020), 32);
                arc(out, tx, ty + 0.8, tz, u, v, r * 0.6, r, 0, Math.PI * 2, argb(a, 0xFF7A1A), argb(0, 0xFF3B1A), 32);
                ring(out, tx, ty + 0.05, tz, r * 0.8, r * 1.3, argb(a, 0xFF8A2A), argb(0, 0xFF8A2A), 48);
            }
        }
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
            double hit = 1 - (now - lastHitAt) / 450.0;
            if (hit > 0) col = mix(col, 0xFF3B4E, hit);
            ring(out, j[0] - cx, j[1] - cy + 0.03, j[2] - cz, r - 0.07, r, argb(a, col), argb(0, col), 56);
            ring(out, j[0] - cx, j[1] - cy + 0.03, j[2] - cz, r - 0.2, r - 0.07, argb(0, col), argb(a, col), 56);
        }
    }
}
