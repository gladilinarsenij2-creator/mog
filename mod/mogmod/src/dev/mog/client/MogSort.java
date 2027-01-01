package dev.mog.client;

import dev.mog.client.core.Sort;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.class_1703;
import net.minecraft.class_1707;
import net.minecraft.class_1713;
import net.minecraft.class_1733;
import net.minecraft.class_1799;
import net.minecraft.class_310;
import net.minecraft.class_465;
import net.minecraft.class_7923;

/** Кнопка «Сортировать» в сундуках и шалкерах (1.21.11). */
public final class MogSort {
    private MogSort() {}
    public static void init() {
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof class_465<?> s)) return;
            class_1703 menu = s.method_17577();
            int n, ih;
            if (menu instanceof class_1707 c) { n = c.method_17388() * 9; ih = 114 + c.method_17388() * 18; }
            else if (menu instanceof class_1733) { n = 27; ih = 166; }
            else return;
            int left = (w - 176) / 2, top = (h - ih) / 2, count = n;
            Screens.getButtons(screen).add(new MogButton(left + 176 - 60, Math.max(2, top - 15), 60, 13, "Сортировать", null, true, b -> {
                String[] keys = new String[count];
                for (int i = 0; i < count; i++) {
                    class_1799 st = menu.method_7611(i).method_7677();
                    keys[i] = st.method_7960() ? null : class_7923.field_41178.method_10221(st.method_7909()) + "|" + st.method_7964().getString() + "|" + (1000 - st.method_7947());
                }
                Sort.start(menu.field_7763, keys);
            }));
        });
    }
    public static void tick(class_310 mc) {
        if (Sort.queue.isEmpty() || mc.field_1724 == null) return;
        if (mc.field_1724.field_7512.field_7763 != Sort.containerId) { Sort.queue.clear(); return; }
        for (int k = 0; k < 4 && !Sort.queue.isEmpty(); k++)
            mc.field_1761.method_2906(Sort.containerId, Sort.queue.poll(), 0, class_1713.field_7790, mc.field_1724);
    }
}
