package dev.mog.client.mixin;

import dev.mog.client.core.Gx;
import dev.mog.client.core.InvSkin;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Инвентарь (E): своя картинка вместо серого окна, персонаж рисуется поверх неё. */
@Mixin(value = InventoryScreen.class, remap = false)
public abstract class InvBgMixin {
    @Inject(remap = false, method = "extractBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/InventoryScreen;extractEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIIFFFLnet/minecraft/world/entity/LivingEntity;)V"), require = 0)
    private void mog$bg(GuiGraphicsExtractor g, int mx, int my, float d, CallbackInfo ci) {
        try {
            if (!InvSkin.on(true)) return;
            ContainerAcc a = (ContainerAcc) (Object) this;
            List<int[]> l = new ArrayList<>(); for (Slot s : a.mog$menu().slots) if (s.isActive()) l.add(new int[] { s.x, s.y });
            InvSkin.panel(new Gx(g), a.mog$left(), a.mog$top(), a.mog$w(), a.mog$h(), l);
        } catch (Throwable ignored) {}
    }
}
