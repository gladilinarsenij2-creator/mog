package dev.mog.client;

import dev.mog.client.core.Cross;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Прицел как в CS2 (настройки и геометрия — в общем классе Cross). */
public final class MogCrosshair {
    private MogCrosshair() {}
    public static void load() { Cross.load(); }
    public static void save() { Cross.save(); }
    /** Рисует в пикселях экрана (pose уже масштабирован 1/guiScale). */
    public static void draw(GuiGraphicsExtractor g, int cx, int cy, int screenH) {
        for (int[] r : Cross.rects(cx, cy, screenH)) g.fill(r[0], r[1], r[2], r[3], r[4]);
    }
}
