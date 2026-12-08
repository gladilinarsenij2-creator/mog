package dev.mog.client.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Доступ к месту окна инвентаря, его размеру, слотам и слоту под курсором. */
@Mixin(value = AbstractContainerScreen.class, remap = false)
public interface ContainerAcc {
    @Accessor(value = "leftPos", remap = false) int mog$left();
    @Accessor(value = "topPos", remap = false) int mog$top();
    @Accessor(value = "imageWidth", remap = false) int mog$w();
    @Accessor(value = "imageHeight", remap = false) int mog$h();
    @Accessor(value = "hoveredSlot", remap = false) Slot mog$hovered();
    @Accessor(value = "menu", remap = false) AbstractContainerMenu mog$menu();
}
