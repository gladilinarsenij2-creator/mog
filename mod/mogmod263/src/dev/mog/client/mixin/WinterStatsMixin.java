package dev.mog.client.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Зимний HUD: свои сердца, еда, броня и воздух вместо стандартных. */
@Mixin(net.minecraft.client.gui.Hud.class)
public abstract class WinterStatsMixin {
    @Inject(method = "extractPlayerHealth", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$stats(GuiGraphicsExtractor g, CallbackInfo ci) {
        try { if (dev.mog.client.core.PvpVisuals.winterStats()) ci.cancel(); } catch (Throwable ignored) {}
    }
}
