package dev.mog.client.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Эффект убийства «Буханка»: убитый идёт дальше, сзади подъезжает УАЗ-буханка, открывается боковая дверь,
 * выходят двое военных, берут его под руки, затаскивают внутрь, закрывают дверь и уезжают. За стеклом сидит водитель.
 * Всё рисуется квадами (как остальные 3D-эффекты), убитый — «призрак» настоящей сущности со своим скином.
 */
public final class Bukhanka {
    private Bukhanka() {}

    public interface Out { void q(float[] p, int[] c); }

    // ---------- тайминг (секунды) ----------
    static final double WALK_END = 2.6, VAN_IN = 2.6, DOOR_OPEN0 = 2.85, DOOR_OPEN1 = 3.35, OUT0 = 3.35, OUT1 = 3.9,
        TO_VICTIM = 4.5, GRAB = 4.8, DRAG = 6.3, IN = 6.9, DOOR_CLOSE0 = 6.95, DOOR_CLOSE1 = 7.35, DRIVE = 7.7, END = 12.5;
    static final double SCALE = 1.0, VICTIM_SPEED = 1.4, APPROACH = 32, SIDE = 2.35, R_WHEEL = 0.43;
    // точки модели (блоки, X — вперёд, Y — вверх, Z — вправо, где дверь)
    static final double HINGE_X = 0.376, HINGE_Z = 0.95, DOOR_X = -0.08, FLOOR_Y = 0.55, FRONT_AX = 1.19, REAR_AX = -1.123, AXLE_Y = 0.427;

    static final class Run {
        double x, y, z, fx, fz; long start; Object ghost; int sounds; Run(double x, double y, double z, double fx, double fz, long s, Object g) { this.x = x; this.y = y; this.z = z; this.fx = fx; this.fz = fz; start = s; ghost = g; }
    }
    private static final List<Run> runs = new ArrayList<>();
    public static int count() { return runs.size(); }

    /** Запуск: (x,y,z) — где убит, (fx,fz) — куда он шёл, ghost — копия убитого (может быть null). */
    public static void start(double x, double y, double z, double fx, double fz, Object ghost) {
        double l = Math.hypot(fx, fz); if (l < 1e-3) { fx = 1; fz = 0; l = 1; }
        runs.add(new Run(x, y, z, fx / l, fz / l, System.currentTimeMillis(), ghost));
        while (runs.size() > 2) { Run r = runs.remove(0); if (r.ghost != null) try { Mc.ghostRemove(r.ghost); } catch (Throwable ignored) {} }
    }

    // ---------- скины ----------
    private static int[] military, steve;
    static int[] military() {
        if (military == null) military = png(Bukhanka.class.getResourceAsStream("/assets/moglauncher/skins/military.png"));
        return military;
    }
    static int[] steve() {
        if (steve == null) { try { steve = png(Mc.resourceStream("minecraft", "textures/entity/player/wide/steve.png")); } catch (Throwable ignored) {} if (steve == null) steve = military(); }
        return steve;
    }
    static int[] png(java.io.InputStream in) {
        try (in) {
            if (in == null) return null;
            java.awt.image.BufferedImage im = javax.imageio.ImageIO.read(in);
            if (im == null || im.getWidth() < 64) return null;
            int[] px = new int[64 * 64]; int k = im.getWidth() / 64;
            for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) px[y * 64 + x] = im.getRGB(x * k, y * k);
            return px;
        } catch (Throwable t) { return null; }
    }

    // ---------- человечек из пикселей скина ----------
    /** Квады одной части тела в координатах «пикселей» (1/16 блока): 12 координат + цвет. */
    static final class Limb { final List<float[]> q = new ArrayList<>(); final List<Integer> c = new ArrayList<>(); final double px, py, pz; Limb(double px, double py, double pz) { this.px = px; this.py = py; this.pz = pz; } }
    private static final Map<int[], Limb[]> bodies = new HashMap<>();
    /** 0 голова, 1 тело, 2 правая рука, 3 левая рука, 4 правая нога, 5 левая нога. */
    static Limb[] body(int[] sk) {
        return bodies.computeIfAbsent(sk, s -> {
            Limb[] L = new Limb[6];
            L[0] = box(s, 0, 0, 8, 8, 8, -4, 24, -4, 0, 24, 0);
            L[1] = box(s, 16, 16, 8, 12, 4, -2, 12, -4, 0, 24, 0);
            L[2] = box(s, 40, 16, 4, 12, 4, -2, 12, 4, 0, 22, 6);
            L[3] = box(s, 32, 48, 4, 12, 4, -2, 12, -8, 0, 22, -6);
            L[4] = box(s, 0, 16, 4, 12, 4, -2, 0, 0, 0, 12, 2);
            L[5] = box(s, 16, 48, 4, 12, 4, -2, 0, -4, 0, 12, -2);
            return L;
        });
    }
    /**
     * Коробка с развёрткой скина. (u,v) — угол развёртки; w — ширина (по Z), h — высота, d — глубина (по X).
     * x0,y0,z0 — минимальный угол коробки (X — вперёд, Z — вправо от персонажа).
     */
    static Limb box(int[] s, int u, int v, int w, int h, int d, double x0, double y0, double z0, double px, double py, double pz) {
        Limb L = new Limb(px, py, pz);
        double x1 = x0 + d, y1 = y0 + h, z1 = z0 + w;
        // перед (+X): столбец 0 — правый край персонажа (+Z)
        face(L, s, u + d, v + d, w, h, 0.82, (i, j) -> new double[] { x1, y1 - j, z1 - i }, new double[] { 0, -1, 0 }, new double[] { 0, 0, -1 });
        // спина (-X): столбец 0 — левый край (-Z)
        face(L, s, u + 2 * d + w, v + d, w, h, 0.62, (i, j) -> new double[] { x0, y1 - j, z0 + i }, new double[] { 0, -1, 0 }, new double[] { 0, 0, 1 });
        // правый бок (+Z): столбец 0 — сзади
        face(L, s, u, v + d, d, h, 0.7, (i, j) -> new double[] { x0 + i, y1 - j, z1 }, new double[] { 0, -1, 0 }, new double[] { 1, 0, 0 });
        // левый бок (-Z): столбец 0 — спереди
        face(L, s, u + d + w, v + d, d, h, 0.7, (i, j) -> new double[] { x1 - i, y1 - j, z0 }, new double[] { 0, -1, 0 }, new double[] { -1, 0, 0 });
        // верх: строка 0 — сзади, столбец 0 — справа
        face(L, s, u + d, v, w, d, 1.0, (i, j) -> new double[] { x0 + j, y1, z1 - i }, new double[] { 1, 0, 0 }, new double[] { 0, 0, -1 });
        // низ
        face(L, s, u + d + w, v, w, d, 0.5, (i, j) -> new double[] { x0 + j, y0, z1 - i }, new double[] { 1, 0, 0 }, new double[] { 0, 0, -1 });
        return L;
    }
    interface Corner { double[] at(int i, int j); }
    /** Грань из пикселей; одинаковые соседние пиксели в строке склеиваются в один квад. */
    static void face(Limb L, int[] s, int u, int v, int w, int h, double shade, Corner at, double[] down, double[] right) {
        for (int j = 0; j < h; j++) {
            int i = 0;
            while (i < w) {
                int col = s[(v + j) * 64 + u + i];
                int k = i + 1;
                while (k < w && s[(v + j) * 64 + u + k] == col) k++;
                if ((col >>> 24) > 16) {
                    double[] a = at.at(i, j);
                    double[] b = { a[0] + right[0] * (k - i), a[1] + right[1] * (k - i), a[2] + right[2] * (k - i) };
                    double[] c = { b[0] + down[0], b[1] + down[1], b[2] + down[2] };
                    double[] e = { a[0] + down[0], a[1] + down[1], a[2] + down[2] };
                    L.q.add(new float[] { (float) a[0], (float) a[1], (float) a[2], (float) b[0], (float) b[1], (float) b[2], (float) c[0], (float) c[1], (float) c[2], (float) e[0], (float) e[1], (float) e[2] });
                    int r = (int) (((col >> 16) & 255) * shade), g = (int) (((col >> 8) & 255) * shade), bl = (int) ((col & 255) * shade);
                    L.c.add(0xFF000000 | (r << 16) | (g << 8) | bl);
                }
                i = k;
            }
        }
    }
    /** Поза: углы (рад) поворота вперёд-назад для головы, рук, ног; lean — наклон всего тела вперёд. */
    static final class Pose { double head, armR, armL, legR, legL, lean, armSpread; }

    /** Рисует человечка: base — точка между ступнями (относительно камеры), (fx,fz) — куда смотрит. */
    static void human(Out o, int[] sk, double bx, double by, double bz, double fx, double fz, double sc, Pose p) {
        Limb[] L = body(sk);
        double rx = -fz, rz = fx, cl = Math.cos(p.lean), sl = Math.sin(p.lean);
        double[] ang = { p.head, 0, p.armR, p.armL, p.legR, p.legL };
        for (int li = 0; li < 6; li++) {
            Limb l = L[li]; double a = ang[li], ca = Math.cos(a), sa = Math.sin(a);
            double sp = li == 2 ? -p.armSpread : li == 3 ? p.armSpread : 0, cs = Math.cos(sp), ss = Math.sin(sp);
            for (int qi = 0; qi < l.q.size(); qi++) {
                float[] v = l.q.get(qi); float[] w = new float[12];
                for (int k = 0; k < 4; k++) {
                    double x = v[k * 3] - l.px, y = v[k * 3 + 1] - l.py, z = v[k * 3 + 2] - l.pz;
                    // развести руки в стороны (вокруг оси X)
                    double y2 = y * cs - z * ss, z2 = y * ss + z * cs; y = y2; z = z2;
                    // вперёд-назад (вокруг оси Z): висящая вниз рука при +90° смотрит вперёд
                    double x2 = x * ca - y * sa; y2 = x * sa + y * ca; x = x2 + l.px; y = y2 + l.py; z += l.pz;
                    // наклон всего тела вокруг ступней
                    x2 = x * cl + y * sl; y2 = -x * sl + y * cl; x = x2; y = y2;
                    x *= sc / 16; y *= sc / 16; z *= sc / 16;
                    w[k * 3] = (float) (bx + fx * x + rx * z); w[k * 3 + 1] = (float) (by + y); w[k * 3 + 2] = (float) (bz + fz * x + rz * z);
                }
                int c = l.c.get(qi);
                o.q(w, new int[] { c, c, c, c });
            }
        }
    }
    static Pose walk(double phase, double amp) {
        Pose p = new Pose(); double s = Math.sin(phase) * amp;
        p.legR = s; p.legL = -s; p.armR = -s * 0.8; p.armL = s * 0.8; return p;
    }

    // ---------- буханка ----------
    /** Квады модели УАЗ: часть 1 — боковая дверь, 2/3 — колёса, 4 — стёкла. */
    static void van(Out o, double bx, double by, double bz, double fx, double fz, double pitch, double roll, double door, double wheel, boolean glass) {
        double rx = -fz, rz = fx, cp = Math.cos(pitch), sp = Math.sin(pitch), cr = Math.cos(roll), sr = Math.sin(roll);
        double cd = Math.cos(door), sd = Math.sin(door), cw = Math.cos(wheel), sw = Math.sin(wheel);
        Models.each("uaz", (part, p, c) -> {
            if ((part == 4) != glass) return;
            float[] w = new float[12];
            for (int k = 0; k < 4; k++) {
                double x = p[k * 3], y = p[k * 3 + 1], z = p[k * 3 + 2];
                if (part == 1) { double dx = x - HINGE_X, dz = z - HINGE_Z; x = HINGE_X + dx * cd + dz * sd; z = HINGE_Z - dx * sd + dz * cd; }
                else if (part == 2 || part == 3) { double ax = part == 2 ? FRONT_AX : REAR_AX, dx = x - ax, dy = y - AXLE_Y; x = ax + dx * cw + dy * sw; y = AXLE_Y - dx * sw + dy * cw; }
                if (part != 2 && part != 3) { // кузов качается на подвеске, колёса — нет
                    double y1 = y - AXLE_Y;
                    double x2 = x * cp - y1 * sp, y2 = x * sp + y1 * cp; x = x2; y = y2 + AXLE_Y;
                    double y3 = (y - AXLE_Y) * cr - z * sr, z3 = (y - AXLE_Y) * sr + z * cr; y = y3 + AXLE_Y; z = z3;
                }
                w[k * 3] = (float) (bx + fx * x + rx * z); w[k * 3 + 1] = (float) (by + y); w[k * 3 + 2] = (float) (bz + fz * x + rz * z);
            }
            o.q(w, c);
        });
    }

    static double ease(double t) { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }
    static double clamp01(double t) { return Math.max(0, Math.min(1, t)); }

    /** Где убитый вдоль своего пути (s) в момент t. */
    static double victimS(double t) {
        if (t <= WALK_END - 0.4) return VICTIM_SPEED * t;
        double t0 = WALK_END - 0.4, e = Math.min(t, WALK_END) - t0;
        return VICTIM_SPEED * t0 + VICTIM_SPEED * (e - e * e / (2 * 0.4)); // плавно останавливается
    }
    /** Положение буханки вдоль линии (s) и скорость. */
    static double[] vanS(double t) {
        double stop = victimS(WALK_END) - DOOR_X;
        if (t < VAN_IN) { double k = 1 - t / VAN_IN; return new double[] { stop - APPROACH * k * k, 2 * APPROACH * k / VAN_IN }; }
        if (t < DRIVE) return new double[] { stop, 0 };
        double e = t - DRIVE, a = 7.5; return new double[] { stop + 0.5 * a * e * e, a * e };
    }

    public static void build(Out o, double cx, double cy, double cz, long now) {
        for (java.util.Iterator<Run> it = runs.iterator(); it.hasNext(); ) {
            Run r = it.next();
            double t = (now - r.start) / 1000.0;
            if (t > END) { if (r.ghost != null) try { Mc.ghostRemove(r.ghost); } catch (Throwable ignored) {} it.remove(); continue; }
            frame(o, r, t, cx, cy, cz);
        }
    }

    static void frame(Out o, Run r, double t, double cx, double cy, double cz) {
        double fx = r.fx, fz = r.fz, rx = -fz, rz = fx;
        double ox = r.x - cx, oy = r.y - cy, oz = r.z - cz;
        // ---- машина ----
        double[] vs = vanS(t); double s = vs[0], speed = vs[1];
        double lx = -rx * SIDE, lz = -rz * SIDE; // линия машины левее убитого: он оказывается у двери (справа)
        double vx = ox + lx + fx * s, vz = oz + lz + fz * s;
        // подвеска: торможение — нос вниз, разгон — нос вверх, на ходу трясёт
        double pitch = 0;
        if (t > VAN_IN - 0.35 && t < VAN_IN + 0.9) { double e = t - (VAN_IN - 0.35); pitch = -0.07 * Math.sin(Math.min(Math.PI, e * 4.2)) * Math.exp(-e * 1.5); }
        if (t > DRIVE) { double e = t - DRIVE; pitch += 0.045 * Math.min(1, e * 3) * Math.exp(-e * 0.9); }
        double bounce = speed > 0.5 ? (Math.sin(t * 23) * 0.012 + Math.sin(t * 9.7) * 0.018) * Math.min(1, speed / 8) : 0;
        double roll = speed > 0.5 ? Math.sin(t * 6.3) * 0.012 * Math.min(1, speed / 8) : 0;
        double door = 0;
        if (t > DOOR_OPEN0) door = -Math.toRadians(100) * ease((t - DOOR_OPEN0) / (DOOR_OPEN1 - DOOR_OPEN0));
        if (t > DOOR_CLOSE0) door = -Math.toRadians(100) * (1 - ease((t - DOOR_CLOSE0) / (DOOR_CLOSE1 - DOOR_CLOSE0)));
        double wheel = s / R_WHEEL;
        double vy = oy + bounce;
        van(o, vx, vy, vz, fx, fz, pitch, roll, door, wheel, false);

        // водитель за стеклом (левое место, руки на руле)
        Pose dp = new Pose(); dp.legR = dp.legL = Math.toRadians(85); dp.armR = dp.armL = Math.toRadians(55 + Math.sin(t * 3) * 4); dp.head = 0;
        double dX = 0.95, dZ = -0.42, dY = 0.12;
        human(o, steve(), vx + fx * dX + rx * dZ, vy + dY + pitch * dX, vz + fz * dX + rz * dZ, fx, fz, 0.88, dp);

        // ---- убитый ----
        double sV = victimS(Math.min(t, WALK_END));
        double[] vic = { ox + fx * sV, oy, oz + fz * sV }; double vfx = fx, vfz = fz, vSpeed = t < WALK_END ? 0.6 : 0;
        // дверь (снаружи), куда всех затаскивают
        double doorX = vx + fx * DOOR_X + rx * (HINGE_Z + 0.35), doorZ = vz + fz * DOOR_X + rz * (HINGE_Z + 0.35);
        double inX = vx + fx * DOOR_X + rx * 0.2, inZ = vz + fz * DOOR_X + rz * 0.2;
        if (t > WALK_END) { // оборачивается к машине
            double k = ease((t - WALK_END) / 0.5); vfx = fx * (1 - k) - rx * k; vfz = fz * (1 - k) - rz * k; double l = Math.hypot(vfx, vfz); vfx /= l; vfz /= l;
        }
        double dragK = 0, inK = 0;
        if (t > GRAB) { dragK = ease((t - GRAB) / (DRAG - GRAB)); vic[0] += (doorX + rx * 0.6 - vic[0]) * dragK; vic[2] += (doorZ + rz * 0.6 - vic[2]) * dragK; vSpeed = 0.35; }
        if (t > DRAG) { inK = ease((t - DRAG) / (IN - DRAG)); vic[0] += (inX - vic[0]) * inK; vic[2] += (inZ - vic[2]) * inK; vic[1] = oy + FLOOR_Y * Math.min(1, inK * 2); }
        boolean victimVisible = t < DRAG || inK < 0.4;
        if (r.ghost != null) {
            try {
                if (victimVisible) Mc.ghostMove(r.ghost, vic[0] + cx, vic[1] + cy, vic[2] + cz, (float) Math.toDegrees(Math.atan2(-vfx, vfz)), (float) vSpeed);
                else { Mc.ghostRemove(r.ghost); r.ghost = null; }
            } catch (Throwable ignored) {}
        } else if (victimVisible) {
            Pose vp = t < WALK_END ? walk(t * 7, 0.6) : walk(t * 9, dragK > 0 && dragK < 1 ? 0.35 : 0);
            if (t > GRAB) { vp.armR = vp.armL = Math.toRadians(40); vp.armSpread = Math.toRadians(25); vp.lean = -0.18; }
            human(o, steve(), vic[0], vic[1], vic[2], vfx, vfz, 1, vp);
        }

        // ---- двое военных ----
        if (t > OUT0 && t < IN + 0.05) {
            int[] mil = military();
            for (int side = -1; side <= 1; side += 2) {
                // свои места возле убитого: по бокам, лицом к нему
                double bx, bz, by = oy, hfx, hfz; Pose p;
                double sx = vx + fx * (DOOR_X + 0.3 * side) + rx * (HINGE_Z - 0.15), sz = vz + fz * (DOOR_X + 0.3 * side) + rz * (HINGE_Z - 0.15); // в проёме двери
                double ex = doorX + fx * 0.45 * side, ez = doorZ + fz * 0.45 * side; // у двери снаружи
                double gx = vic[0] + fx * 0.55 * side - rx * 0.15, gz = vic[2] + fz * 0.55 * side - rz * 0.15; // у плеча убитого
                if (t < OUT1) { // выпрыгивают из двери
                    double k = ease((t - OUT0) / (OUT1 - OUT0));
                    bx = sx + (ex - sx) * k; bz = sz + (ez - sz) * k; by = oy + FLOOR_Y * (1 - k) + Math.sin(k * Math.PI) * 0.25;
                    hfx = rx; hfz = rz; p = walk(t * 10, 0.5); p.lean = 0.5 * (1 - k);
                } else if (t < TO_VICTIM) { // идут к убитому
                    double k = ease((t - OUT1) / (TO_VICTIM - OUT1));
                    bx = ex + (gx - ex) * k; bz = ez + (gz - ez) * k;
                    double dx = gx - ex, dz = gz - ez, l = Math.max(1e-3, Math.hypot(dx, dz)); hfx = dx / l; hfz = dz / l;
                    p = walk(t * 10, 0.6 * (1 - k * 0.6));
                } else if (t < DRAG) { // хватают под руки и тащат к двери спиной вперёд
                    bx = gx; bz = gz; hfx = rx; hfz = rz;
                    p = walk(t * 8, dragK > 0 && dragK < 1 ? 0.4 : 0);
                    double reach = ease((t - TO_VICTIM) / (GRAB - TO_VICTIM));
                    p.armR = p.armL = Math.toRadians(80) * reach; p.lean = -0.12 * dragK * (1 - dragK) * 4;
                    // смотрят на убитого, стоят чуть сбоку
                    hfx = -rx; hfz = -rz;
                    double dx = vic[0] - bx, dz = vic[2] - bz, l = Math.hypot(dx, dz); if (l > 1e-3) { hfx = dx / l * 0.5 + hfx * 0.5; hfz = dz / l * 0.5 + hfz * 0.5; double m = Math.hypot(hfx, hfz); hfx /= m; hfz /= m; }
                } else { // залезают внутрь
                    double k = ease((t - DRAG) / (IN - DRAG));
                    bx = gx + (sx - gx) * k; bz = gz + (sz - gz) * k; by = oy + FLOOR_Y * Math.min(1, k * 1.6);
                    hfx = -rx; hfz = -rz; p = walk(t * 10, 0.4); p.armR = p.armL = Math.toRadians(70); p.lean = 0.55 * Math.min(1, k * 2.5);
                    if (k > 0.7) continue; // уже внутри
                }
                human(o, mil, bx, by, bz, hfx, hfz, 0.95, p);
            }
        }

        // стёкла — в самом конце, чтобы водителя было видно сквозь них
        van(o, vx, vy, vz, fx, fz, pitch, roll, door, wheel, true);

        // фары: мягкое свечение на подъезде
        if (t < DOOR_OPEN0 || t > DRIVE) for (int sd = -1; sd <= 1; sd += 2) glow(o, vx + fx * 2.2 + rx * 0.5 * sd, vy + 1.05 + pitch * 2.2, vz + fz * 2.2 + rz * 0.5 * sd, fx, fz, 0.22, 0xFFF2C0);

        // ---- частицы: пыль из-под колёс, выхлоп, звуки двери ----
        try {
            double wx = cx, wz = cz;
            if (speed > 3 && Math.random() < Math.min(0.35, speed / 40)) for (int sd = -1; sd <= 1; sd += 2) {
                double px = vx + fx * (REAR_AX - 0.4) + rx * 0.8 * sd, pz = vz + fz * (REAR_AX - 0.4) + rz * 0.8 * sd;
                Mc.particle("cloud", px + wx, oy + cy + 0.15, pz + wz, -fx * 0.05 + (Math.random() - .5) * 0.05, 0.03, -fz * 0.05 + (Math.random() - .5) * 0.05);
            }
            if (Math.random() < (speed > 0.5 ? 0.12 : 0.05) && t < END - 1.5) { // лёгкий выхлоп
                double px = vx - fx * 2.25 - rx * 0.55, pz = vz - fz * 2.25 - rz * 0.55;
                Mc.particle("cloud", px + wx, oy + cy + 0.3, pz + wz, -fx * 0.02, 0.01, -fz * 0.02);
            }
            if (t > VAN_IN - 0.3 && t < VAN_IN && Math.random() < 0.25) { // тормозной дымок
                double px = vx + fx * FRONT_AX + rx * 0.8, pz = vz + fz * FRONT_AX + rz * 0.8;
                Mc.particle("cloud", px + wx, oy + cy + 0.1, pz + wz, 0, 0.02, 0);
            }
            double dist = Math.sqrt(vx * vx + vy * vy + vz * vz), vol = (float) Math.max(0.15, Math.min(1, 1.2 - dist / 24));
            if ((r.sounds & 1) == 0 && t > DOOR_OPEN0) { r.sounds |= 1; Mc.uiSound("block.iron_door.open", 0.8f, (float) vol); }
            if ((r.sounds & 2) == 0 && t > DOOR_CLOSE1 - 0.1) { r.sounds |= 2; Mc.uiSound("block.iron_door.close", 0.7f, (float) vol); }
            if ((r.sounds & 4) == 0 && t > 0.4) { r.sounds |= 4; Mc.uiSound("entity.minecart.riding", 0.6f, (float) (vol * 0.5)); }
            if ((r.sounds & 8) == 0 && t > DRIVE) { r.sounds |= 8; Mc.uiSound("entity.minecart.riding", 0.7f, (float) (vol * 0.5)); }
        } catch (Throwable ignored) {}
    }

    /** Мягкий круг-свечение, повёрнутый вперёд (фара). */
    static void glow(Out o, double x, double y, double z, double fx, double fz, double r, int rgb) {
        double rx = -fz, rz = fx; int n = 14;
        for (int i = 0; i < n; i++) {
            double a0 = i * Math.PI * 2 / n, a1 = (i + 1) * Math.PI * 2 / n;
            float[] p = {
                (float) x, (float) y, (float) z,
                (float) x, (float) y, (float) z,
                (float) (x + rx * Math.cos(a0) * r), (float) (y + Math.sin(a0) * r), (float) (z + rz * Math.cos(a0) * r),
                (float) (x + rx * Math.cos(a1) * r), (float) (y + Math.sin(a1) * r), (float) (z + rz * Math.cos(a1) * r) };
            o.q(p, new int[] { 0xE0000000 | rgb, 0xE0000000 | rgb, rgb, rgb });
        }
    }
}
