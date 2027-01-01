package dev.mog.client.mixin;

import dev.mog.client.MogCosmetics;
import net.minecraft.class_12079;
import net.minecraft.class_742;
import net.minecraft.class_8685;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Плащ MogLauncher (и элитры того же цвета) у игроков, выбравших косметику. Имена intermediary — без remap. */
@Mixin(value = class_742.class, remap = false)
public class SkinMixin {
    @Inject(method = "method_52814", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void mog$cape(CallbackInfoReturnable<class_8685> cir) {
        try {
        class_8685 s = cir.getReturnValue();
        if (s == null) return;
        class_12079.class_12081 cape = MogCosmetics.capeFor(((class_742) (Object) this).method_5820());
        if (cape != null) cir.setReturnValue(new class_8685(s.comp_1626(), cape, cape, s.comp_1629(), s.comp_1630()));
        } catch (Throwable ignored) {}
    }
}
