package dev.mog.client.mixin;

import dev.mog.client.MogMarkers;
import dev.mog.client.MogSettings;
import net.minecraft.class_124;
import net.minecraft.class_2561;
import net.minecraft.class_355;
import net.minecraft.class_640;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Буква M в Tab у игроков с MogLauncher (имена intermediary — без remap). */
@Mixin(value = class_355.class, remap = false)
public class TabMixin {
    @Inject(method = "method_1918", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void mog$badge(class_640 info, CallbackInfoReturnable<class_2561> cir) {
        try {
        class_2561 base = cir.getReturnValue();
        if (!MogSettings.tabBadge || base == null || info == null || info.method_2966() == null || info.method_2966().name() == null) return;
        if (!MogMarkers.isMogUser(info.method_2966().name())) return;
        cir.setReturnValue(class_2561.method_43470("M ").method_27695(class_124.field_1076, class_124.field_1067).method_10852(base));
        } catch (Throwable ignored) {}
    }
}
