package dev.mog.client;

import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_4185;

/** Кнопка в стиле MogLauncher: тёмная полупрозрачная или фиолетовая. */
public class MogButton extends class_4185 {
    private final boolean accent;
    private final String icon;

    public MogButton(int x, int y, int w, int h, String label, String icon, boolean accent, class_4185.class_4241 onPress) {
        super(x, y, w, h, class_2561.method_43470(label), onPress, field_40754);
        this.accent = accent;
        this.icon = icon;
    }

    @Override
    protected void method_75752(class_332 g, int mouseX, int mouseY, float delta) {
        int x = method_46426(), y = method_46427(), w = method_25368(), h = method_25364();
        boolean hot = method_25367();
        int bg = accent ? (hot ? 0xF09D4DFF : 0xE07C3AED) : (hot ? 0xC03A2A5C : 0xA0141020);
        Ui.round(g, x, y, w, h, bg);
        if (!accent) g.method_25294(x + 2, y + h - 1, x + w - 2, y + h, hot ? 0xFFB56CFF : 0x40FFFFFF);
        var tr = class_310.method_1551().field_1772;
        String label = method_25369().getString();
        String full = icon == null ? label : (label.isEmpty() ? icon : icon + "  " + label);
        int color = hot || accent ? 0xFFFFFFFF : 0xFFE4DAFF;
        g.method_27534(tr, dev.mog.client.core.Gx.c(full), x + w / 2, y + (h - 8) / 2, color);
    }
}
