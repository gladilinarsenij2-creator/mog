package dev.mog.client;

import dev.mog.client.core.Cross;
import net.minecraft.class_332;

/** Прицел как в CS2 (1.21.11). */
public final class MogCrosshair {
    private MogCrosshair() {}
    public static void load() { Cross.load(); }
    public static void save() { Cross.save(); }
    public static void draw(class_332 g, int cx, int cy, int screenH) {
        for (int[] r : Cross.rects(cx, cy, screenH)) g.method_25294(r[0], r[1], r[2], r[3], r[4]);
    }
}
