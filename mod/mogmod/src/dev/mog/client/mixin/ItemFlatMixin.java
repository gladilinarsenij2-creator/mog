package dev.mog.client.mixin;

import net.minecraft.class_10039;
import net.minecraft.class_11659;
import net.minecraft.class_12075;
import net.minecraft.class_4587;
import net.minecraft.class_5819;
import net.minecraft.class_916;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Выкинутые предметы лежат на земле плашмя и не крутятся/не прыгают. */
@Mixin(class_916.class)
public class ItemFlatMixin {
    private static final class_5819 MOG_RND = class_5819.method_43047();
    @Inject(method = "method_3996(Lnet/minecraft/class_10039;Lnet/minecraft/class_4587;Lnet/minecraft/class_11659;Lnet/minecraft/class_12075;)V", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void mog$flat(class_10039 s, class_4587 ps, class_11659 c, class_12075 cam, CallbackInfo ci) {
        if (!dev.mog.client.core.Modules.on("flat_items")) return;
        try {
            if (s.field_55310.method_65606()) return;
            var bb = s.field_55310.method_72173();
            boolean flat = bb.field_1324 - bb.field_1321 < 0.2;
            ps.method_22903();
            ps.method_22907(new Quaternionf().rotationY(s.field_53435));
            if (flat) {
                ps.method_46416(0, (float) (bb.field_1324 - bb.field_1321) / 2 + 0.01f, 0);
                ps.method_22907(new Quaternionf().rotationX((float) (Math.PI / 2)));
            } else {
                ps.method_46416(0, (float) -bb.field_1322 + 0.001f, 0);
            }
            class_916.method_72986(ps, c, s.field_61820, s, MOG_RND, bb);
            ps.method_22909();
            ci.cancel();
        } catch (Throwable ignored) {}
    }
}
