package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** «Просмотр шалкера»: вместо подсказки — сетка содержимого. */
@Mixin(net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class)
public class ShulkerMixin {
    @Inject(method = "extractTooltip", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$sh(net.minecraft.client.gui.GuiGraphicsExtractor g, int mx, int my, CallbackInfo ci) {
        try {
            for (Class<?> c = getClass(); c != null; c = c.getSuperclass()) for (var f : c.getDeclaredFields()) if (f.getType() == net.minecraft.world.inventory.Slot.class && f.getName().equals("hoveredSlot")) {
                f.setAccessible(true); var s = (net.minecraft.world.inventory.Slot) f.get(this);
                if (s != null && s.hasItem() && dev.mog.client.core.Features.shulkerPreview(new dev.mog.client.core.Gx(g), s.getItem(), mx, my)) ci.cancel();
                return;
            }
        } catch (Throwable ignored) {}
    }
}
