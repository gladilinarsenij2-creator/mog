package dev.mog.client.mixin;

import dev.mog.client.core.Gx;
import dev.mog.client.core.InvSkin;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Свой фон у сундуков/печей и наведение на предмет: свечение вместо белой ванильной подсветки. */
@Mixin(value = AbstractContainerScreen.class, remap = false)
public abstract class InvMixin {
    private static List<int[]> mog$slots(AbstractContainerMenu m) { List<int[]> l = new ArrayList<>(); for (Slot s : m.slots) if (s.isActive()) l.add(new int[] { s.x, s.y }); return l; }

    @Inject(remap = false, method = "extractContents", at = @At("HEAD"), require = 0)
    private void mog$hover(GuiGraphicsExtractor g, int mx, int my, float d, CallbackInfo ci) {
        try { InvSkin.hovered = ((ContainerAcc) (Object) this).mog$hovered(); } catch (Throwable ignored) {}
    }
    @Inject(remap = false, method = "extractContents", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;extractLabels(Lnet/minecraft/client/gui/GuiGraphicsExtractor;II)V"), require = 0)
    private void mog$bg(GuiGraphicsExtractor g, int mx, int my, float d, CallbackInfo ci) {
        try {
            Object self = this;
            if (self instanceof InventoryScreen || self instanceof CreativeModeInventoryScreen || !InvSkin.on(false)) return;
            ContainerAcc a = (ContainerAcc) self;
            InvSkin.panel(new Gx(g), 0, 0, a.mog$w(), a.mog$h(), mog$slots(a.mog$menu()));
        } catch (Throwable ignored) {}
    }
    @Inject(remap = false, method = "extractSlotHighlightBack", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$back(GuiGraphicsExtractor g, CallbackInfo ci) {
        try {
            Slot s = ((ContainerAcc) (Object) this).mog$hovered();
            if (s != null && InvSkin.hoverOn()) InvSkin.back(new Gx(g), s.x, s.y);
            if (InvSkin.hideVanilla()) ci.cancel();
        } catch (Throwable ignored) {}
    }
    @Inject(remap = false, method = "extractSlotHighlightFront", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$front(GuiGraphicsExtractor g, CallbackInfo ci) { if (InvSkin.hideVanilla()) ci.cancel(); }
}
