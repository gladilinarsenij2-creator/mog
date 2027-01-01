package dev.mog.client.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ванильные иконки эффектов справа сверху прячем, когда включён наш список эффектов — иначе всё друг на друге. */
@Mixin(value = Hud.class, remap = false)
public class EffectsMixin {
    @Inject(remap = false, method = "extractEffects", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$effects(GuiGraphicsExtractor g, DeltaTracker d, CallbackInfo ci) {
        try { if (dev.mog.client.core.Modules.on("potions")) ci.cancel(); } catch (Throwable ignored) {}
    }
}
