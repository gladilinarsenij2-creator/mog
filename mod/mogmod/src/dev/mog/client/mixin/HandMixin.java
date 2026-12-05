package dev.mog.client.mixin;

import dev.mog.client.core.Module;
import dev.mog.client.core.Modules;
import net.minecraft.class_11659;
import net.minecraft.class_1268;
import net.minecraft.class_1799;
import net.minecraft.class_4587;
import net.minecraft.class_742;
import net.minecraft.class_759;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = class_759.class, remap = false)
public class HandMixin {
    @Inject(method = "method_3228", at = @At("HEAD"), require = 0, remap = false)
    private void mog$handIn(class_742 p, float a, float b, class_1268 hand, float c, class_1799 st, float d, class_4587 ps, class_11659 out, int light, CallbackInfo ci) {
        ps.method_22903();
        if (!Modules.on("custom_hand")) return;
        Module m = Modules.get("custom_hand");
        float side = hand == class_1268.field_5808 ? 1 : -1;
        ps.method_46416(side * (float) m.s("x").num, (float) m.s("y").num, (float) m.s("z").num);
        float k = (float) m.s("scale").num; ps.method_22905(k, k, k); ps.method_22907(new org.joml.Quaternionf().rotateX((float) Math.toRadians(m.s("rx").num)).rotateY((float) Math.toRadians(m.s("ry").num) * side).rotateZ((float) Math.toRadians(m.s("rz").num) * side));
        float[] r = dev.mog.client.core.Sky.swing(hand == class_1268.field_5808 ? c : 0);
        if (r != null) { float rad = (float) Math.toRadians(r[1]) * side; var q = new org.joml.Quaternionf(); if (r[0] == 0) q.rotateX(rad); else if (r[0] == 1) q.rotateY(rad); else q.rotateZ(rad); ps.method_22907(q); }
    }
    @Inject(method = "method_3228", at = @At("RETURN"), require = 0, remap = false)
    private void mog$handOut(class_742 p, float a, float b, class_1268 hand, float c, class_1799 st, float d, class_4587 ps, class_11659 out, int light, CallbackInfo ci) {
        ps.method_22909();
    }
}
