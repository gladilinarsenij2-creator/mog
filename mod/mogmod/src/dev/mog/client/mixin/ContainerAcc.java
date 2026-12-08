package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Доступ к месту окна инвентаря, его размеру, слотам и слоту под курсором. */
@Mixin(net.minecraft.class_465.class)
public interface ContainerAcc {
    @Accessor(value = "field_2776", remap = false) int mog$left();
    @Accessor(value = "field_2800", remap = false) int mog$top();
    @Accessor(value = "field_2792", remap = false) int mog$w();
    @Accessor(value = "field_2779", remap = false) int mog$h();
    @Accessor(value = "field_2787", remap = false) net.minecraft.class_1735 mog$hovered();
    @Accessor(value = "field_2797", remap = false) net.minecraft.class_1703 mog$menu();
}
