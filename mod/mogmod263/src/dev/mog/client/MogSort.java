package dev.mog.client;

import dev.mog.client.core.Sort;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.ItemStack;

/** Кнопка «Сортировать» в сундуках и шалкерах (справа сверху). */
public final class MogSort {
    private MogSort() {}
    public static void init() {
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof AbstractContainerScreen<?> s)) return;
            AbstractContainerMenu menu = s.getMenu();
            int n, ih;
            if (menu instanceof ChestMenu c) { n = c.getRowCount() * 9; ih = 114 + c.getRowCount() * 18; }
            else if (menu instanceof ShulkerBoxMenu) { n = 27; ih = 166; }
            else return;
            int left = (w - 176) / 2, top = (h - ih) / 2, count = n;
            Screens.getWidgets(screen).add(new MogButton(left + 176 - 60, Math.max(2, top - 15), 60, 13, "Сортировать", null, true, b -> {
                String[] keys = new String[count];
                for (int i = 0; i < count; i++) {
                    ItemStack st = menu.getSlot(i).getItem();
                    keys[i] = st.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(st.getItem()) + "|" + st.getHoverName().getString() + "|" + (1000 - st.getCount());
                }
                Sort.start(menu.containerId, keys);
            }));
        });
    }
    public static void tick(Minecraft mc) {
        if (Sort.queue.isEmpty() || mc.player == null) return;
        if (mc.player.containerMenu.containerId != Sort.containerId) { Sort.queue.clear(); return; }
        for (int k = 0; k < 4 && !Sort.queue.isEmpty(); k++)
            mc.gameMode.handleContainerInput(Sort.containerId, Sort.queue.poll(), 0, ContainerInput.PICKUP, mc.player);
    }
}
