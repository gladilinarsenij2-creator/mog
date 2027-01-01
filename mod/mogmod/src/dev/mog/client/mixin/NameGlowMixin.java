package dev.mog.client.mixin;

import dev.mog.client.MogTeam;
import dev.mog.client.core.Modules;
import net.minecraft.class_1297;
import net.minecraft.class_1657;
import net.minecraft.class_310;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = class_310.class, remap = false)
public class NameGlowMixin {
    @Inject(method = "method_27022", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void mog$glow(class_1297 e, CallbackInfoReturnable<Boolean> cir) {
        if (!Modules.on("body_glow") || !(e instanceof class_1657 p)) return;
        class_310 mc = (class_310) (Object) this;
        if (p != mc.field_1724 && MogTeam.isMate(mc, p)) cir.setReturnValue(true);
    }
}
