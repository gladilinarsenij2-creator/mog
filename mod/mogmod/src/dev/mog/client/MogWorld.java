package dev.mog.client;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.class_1297;
import net.minecraft.class_12074;
import net.minecraft.class_12249;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_2338;
import net.minecraft.class_259;
import net.minecraft.class_310;
import net.minecraft.class_4587;
import net.minecraft.class_4588;
import net.minecraft.class_9974;

/** Рисование в мире: красивая подсветка блока и квадрат-хитбокс цели. */
public final class MogWorld {
    public static class_1297 target;

    private MogWorld() {}

    /** Переливающийся фиолетово-розовый цвет. */
    private static int pulse(int alpha) {
        double t = (System.currentTimeMillis() % 2000L) / 2000.0 * Math.PI * 2;
        float k = (float) (0.5 + 0.5 * Math.sin(t));
        int r = (int) (139 + (236 - 139) * k), g = (int) (63 + (72 - 63) * k), b = (int) (240 + (153 - 240) * k);
        return (alpha << 24) | (r << 16) | (g << 8) | b;
    }

    private static class_243 cam(WorldRenderContext ctx) { return ctx.worldState().field_63082.field_63078; }

    static void fillBox(class_4587 m, class_4588 v, class_238 b, double ox, double oy, double oz, int c) {
        float x1 = (float) (b.field_1323 + ox), y1 = (float) (b.field_1322 + oy), z1 = (float) (b.field_1321 + oz);
        float x2 = (float) (b.field_1320 + ox), y2 = (float) (b.field_1325 + oy), z2 = (float) (b.field_1324 + oz);
        var e = m.method_23760();
        float[][] q = {
            {x1,y1,z1, x2,y1,z1, x2,y1,z2, x1,y1,z2}, {x1,y2,z1, x1,y2,z2, x2,y2,z2, x2,y2,z1},
            {x1,y1,z1, x1,y2,z1, x2,y2,z1, x2,y1,z1}, {x1,y1,z2, x2,y1,z2, x2,y2,z2, x1,y2,z2},
            {x1,y1,z1, x1,y1,z2, x1,y2,z2, x1,y2,z1}, {x2,y1,z1, x2,y2,z1, x2,y2,z2, x2,y1,z2}
        };
        for (float[] f : q) for (int i = 0; i < 12; i += 3) v.method_56824(e, f[i], f[i + 1], f[i + 2]).method_39415(c);
    }

    /** Своя подсветка блока: полупрозрачная заливка + толстая переливающаяся обводка. */
    public static boolean blockOutline(WorldRenderContext ctx, class_12074 state) {
        if (!MogSettings.blockOutline || state.comp_4935().method_1110()) return true;
        class_243 c = cam(ctx);
        class_2338 p = state.comp_4932();
        double ox = p.method_10263() - c.field_1352, oy = p.method_10264() - c.field_1351, oz = p.method_10260() - c.field_1350;
        class_238 box = state.comp_4935().method_1107().method_1014(0.002);
        fillBox(ctx.matrices(), ctx.consumers().method_73477(class_12249.method_76023()), box, ox, oy, oz, dev.mog.client.core.WorldFx.outlineColor(dev.mog.client.core.WorldFx.outlineFill()));
        float w = class_310.method_1551().method_22683().method_75291() * 2.5f;
        // толстая рамка: несколько слоёв + мягкое свечение снаружи (видно и с шейдерами)
        var lines = ctx.consumers().method_73477(class_12249.method_76015());
        for (int i = 0; i < 4; i++) {
            class_238 b = box.method_1014(0.004 * i);
            class_9974.method_62296(ctx.matrices(), lines, class_259.method_1078(b), ox, oy, oz, dev.mog.client.core.WorldFx.outlineColor(0xFF), w);
        }
        for (int i = 1; i <= 3; i++) {
            class_238 b = box.method_1014(0.016 + 0.012 * i);
            class_9974.method_62296(ctx.matrices(), lines, class_259.method_1078(b), ox, oy, oz, dev.mog.client.core.WorldFx.outlineColor(0x90 - i * 0x25), w);
        }
        return false; // стандартную тонкую рамку не рисуем
    }

    /** Квадрат в центре хитбокса цели; пропадает, если цель дальше 3 блоков. */
    public static void targetBox(WorldRenderContext ctx) {
        class_310 mc = class_310.method_1551();
        if (!MogSettings.targetBox || target == null || mc.field_1724 == null) return;
        if (!target.method_5805() || target.method_5739(mc.field_1724) > 3.0f) { target = null; return; }
        class_243 c = cam(ctx);
        class_238 hb = target.method_5829();
        double cx = (hb.field_1323 + hb.field_1320) / 2, cy = (hb.field_1322 + hb.field_1325) / 2, cz = (hb.field_1321 + hb.field_1324) / 2;
        double s = 0.32; // больше квадрат
        class_238 sq = new class_238(cx - s, cy - s, cz - s, cx + s, cy + s, cz + s);
        float w = mc.method_22683().method_75291() * 3.0f;
        double ox = -c.field_1352, oy = -c.field_1351, oz = -c.field_1350;
        fillBox(ctx.matrices(), ctx.consumers().method_73477(class_12249.method_76023()), sq, ox, oy, oz, pulse(0x90));
        var lines = ctx.consumers().method_73477(class_12249.method_76015());
        // жирная рамка квадрата: много слоёв
        for (int i = 0; i < 7; i++) {
            class_9974.method_62296(ctx.matrices(), lines, class_259.method_1078(sq.method_1014(0.006 * i)), ox, oy, oz, pulse(0xFF), w);
        }
        // свечение вокруг
        for (int i = 1; i <= 3; i++) {
            class_9974.method_62296(ctx.matrices(), lines, class_259.method_1078(sq.method_1014(0.04 + 0.02 * i)), ox, oy, oz, pulse(0xA0 - i * 0x28), w);
        }
        class_9974.method_62296(ctx.matrices(), lines, class_259.method_1078(hb), ox, oy, oz, pulse(0x90), w * 0.6f);
    }

    /** Круг на цели, метка и круги прыжка (геометрия из WorldFx). */
    public static void fx(WorldRenderContext ctx) {
        class_243 c = cam(ctx);
        var qs = dev.mog.client.core.WorldFx.build(c.field_1352, c.field_1351, c.field_1350);
        qs.addAll(dev.mog.client.core.WorldFx.buildLate(c.field_1352, c.field_1351, c.field_1350));
        if (qs.isEmpty()) return;
        var v = ctx.consumers().method_73477(class_12249.method_76023());
        var e = ctx.matrices().method_23760();
        for (var q : qs) for (int i = 0; i < 4; i++) v.method_56824(e, q.p[i * 3], q.p[i * 3 + 1], q.p[i * 3 + 2]).method_39415(q.c[i]);
    }
}
