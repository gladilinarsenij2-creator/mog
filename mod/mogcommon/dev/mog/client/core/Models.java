package dev.mog.client.core;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 3D-косметика из Blender (файлы assets/moglauncher/models/*.mogm).
 * Строка: часть x1 y1 z1 … x4 y4 z4 цвет. Часть 0 — неподвижно, 1/2 — левое/правое крыло (машут).
 */
public final class Models {
    private Models() {}

    public interface Sink { void quad(float[] p, int[] argb); }

    private static final class Model { final List<float[]> q = new ArrayList<>(); final List<int[]> meta = new ArrayList<>(); } // meta: часть, 4 цвета вершин
    private static final Map<String, Model> cache = new HashMap<>();

    public interface RawSink { void quad(int part, float[] p, int[] argb); }
    /** Все квады модели как есть (координаты модели). */
    public static void each(String id, RawSink out) {
        Model m = get(id);
        for (int i = 0; i < m.q.size(); i++) { int[] mt = m.meta.get(i); out.quad(mt[0], m.q.get(i), new int[] { mt[1], mt[2], mt[3], mt[4] }); }
    }
    public static boolean isBack(String id) { return id.endsWith("wings"); }

    private static Model get(String id) {
        return cache.computeIfAbsent(id, k -> {
            Model m = new Model();
            try (InputStream bin = Models.class.getResourceAsStream("/assets/moglauncher/models/" + k + ".mogb")) {
                if (bin != null) {
                    java.io.DataInputStream d = new java.io.DataInputStream(new java.io.BufferedInputStream(bin));
                    d.readInt(); int n = d.readInt();
                    for (int q = 0; q < n; q++) {
                        int[] mt = new int[5]; mt[0] = d.readUnsignedByte();
                        float[] v = new float[12];
                        for (int i = 0; i < 12; i++) v[i] = d.readShort() / 2048f;
                        for (int j = 0; j < 4; j++) mt[j + 1] = 0xFF000000 | (d.readUnsignedByte() << 16) | (d.readUnsignedByte() << 8) | d.readUnsignedByte();
                        m.q.add(v); m.meta.add(mt);
                    }
                    return m;
                }
            } catch (Exception ignored) {}
            try (InputStream in = Models.class.getResourceAsStream("/assets/moglauncher/models/" + k + ".mogm")) {
                if (in == null) return m;
                BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                for (String l; (l = r.readLine()) != null; ) {
                    String[] p = l.trim().split(" ");
                    if (p.length < 14) continue;
                    float[] v = new float[12];
                    for (int i = 0; i < 12; i++) v[i] = Float.parseFloat(p[i + 1]);
                    int[] mt = new int[5]; mt[0] = Integer.parseInt(p[0]);
                    for (int j = 0; j < 4; j++) mt[j + 1] = (int) Long.parseLong(p[Math.min(p.length - 1, 13 + j)], 16);
                    m.q.add(v); m.meta.add(mt);
                }
            } catch (Exception ignored) {}
            return m;
        });
    }

    /**
     * Рисует модель на игроке. (px,py,pz) — позиция ног относительно камеры, eye — высота глаз,
     * bodyYaw/headYaw/pitch — в градусах (как в игре), t — время в секундах.
     */
    public static void draw(String id, double px, double py, double pz, double eye, float bodyYaw, float headYaw, float pitch, double t, Sink out) {
        Model m = get(id);
        if (m.q.isEmpty()) return;
        boolean back = isBack(id);
        double yaw = Math.toRadians(back ? bodyYaw : headYaw), pr = back ? 0 : Math.toRadians(pitch);
        double cy = Math.cos(yaw), sy = Math.sin(yaw), cp = Math.cos(pr), sp = Math.sin(pr);
        double pivotY = back ? eye - 0.33 : eye - 0.12, backZ = back ? -0.17 : 0;
        double flap = 0.45 + 0.28 * Math.sin(t * 2.6);
        double cf = Math.cos(flap), sf = Math.sin(flap);
        float[] o = new float[12];
        for (int i = 0; i < m.q.size(); i++) {
            float[] v = m.q.get(i); int part = m.meta.get(i)[0];
            for (int k = 0; k < 4; k++) {
                double x = v[k * 3], y = v[k * 3 + 1], z = v[k * 3 + 2];
                if (part == 1) { double nx = x * cf, nz = z - x * sf; x = nx; z = nz; }      // левое крыло отводим назад
                else if (part == 2) { double nx = x * cf, nz = z + x * sf; x = nx; z = nz; } // правое — зеркально
                z += backZ;
                // наклон головы (вниз — положительный)
                double y2 = y * cp - z * sp, z2 = y * sp + z * cp;
                // поворот по рысканию: вперёд (0,0,1) → (−sin, 0, cos)
                double x3 = x * cy - z2 * sy, z3 = x * sy + z2 * cy;
                o[k * 3] = (float) (px + x3); o[k * 3 + 1] = (float) (py + pivotY + y2); o[k * 3 + 2] = (float) (pz + z3);
            }
            out.quad(o, java.util.Arrays.copyOfRange(m.meta.get(i), 1, 5));
        }
    }

    /**
     * Модель в координатах части тела игрока (после ModelPart.translateAndRotate):
     * y вниз, лицо смотрит в −z. Шапки — от шеи (голова), крылья — от шеи туловища.
     */
    public static void local(String id, double t, boolean moving, Sink out) { local(id, t, moving, 1, false, out); }

    /**
     * open: 0 — крылья сложены за спиной, 1 — раскрыты. glide: полёт на элитрах — крылья широко расправлены.
     */
    public static void local(String id, double t, boolean moving, double open, boolean glide, Sink out) {
        Model m = get(id);
        if (m.q.isEmpty()) return;
        boolean back = isBack(id), flaps = id.contains("wings");
        double bob = 0.022 * Math.sin(t * 3.2);
        double anim = moving ? 0.55 + 0.35 * Math.sin(t * 6.0) : 0.45 + 0.18 * Math.sin(t * 2.2);
        double flap = !flaps ? 0 : glide ? 0.10 + 0.07 * Math.sin(t * 2.4) : 1.05 + (anim - 1.05) * open;
        double droop = !flaps ? 0 : glide ? -0.12 : (1 - open) * 1.15;
        double cf = Math.cos(flap), sf = Math.sin(flap), cd = Math.cos(droop), sd = Math.sin(droop), py = -0.19;
        float[] o = new float[12];
        for (int i = 0; i < m.q.size(); i++) {
            float[] v = m.q.get(i); int part = m.meta.get(i)[0];
            for (int k = 0; k < 4; k++) {
                double x = v[k * 3], y = v[k * 3 + 1], z = v[k * 3 + 2];
                if (part == 1) { double dy = y - py, nx = x * cd + dy * sd; y = -x * sd + dy * cd + py; x = nx; nx = x * cf; double nz = z - x * sf; x = nx; z = nz; }
                else if (part == 2) { double dy = y - py, nx = x * cd - dy * sd; y = x * sd + dy * cd + py; x = nx; nx = x * cf; double nz = z + x * sf; x = nx; z = nz; }
                else if (part == 3) y += bob;
                if (back) { o[k * 3] = (float) x; o[k * 3 + 1] = (float) (-y + 0.25); o[k * 3 + 2] = (float) (-z + 0.16); }
                else { o[k * 3] = (float) x; o[k * 3 + 1] = (float) -y; o[k * 3 + 2] = (float) -z; }
            }
            out.quad(o, java.util.Arrays.copyOfRange(m.meta.get(i), 1, 5));
        }
    }
}
