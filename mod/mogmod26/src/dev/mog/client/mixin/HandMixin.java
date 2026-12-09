package dev.mog.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.mog.client.core.Module;
import dev.mog.client.core.Modules;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Своя рука: сдвиг и размер руки с предметом. */
@Mixin(value = ItemInHandRenderer.class, remap = false)
public class HandMixin {
    @Inject(remap = false, method = "submitArmWithItem", at = @At("HEAD"), require = 0)
    private void mog$handIn(AbstractClientPlayer p, float a, float b, InteractionHand hand, float c, ItemStack st, float d, PoseStack ps, SubmitNodeCollector out, int light, CallbackInfo ci) {
        ps.pushPose();
        if (!Modules.on("custom_hand") || (hand == InteractionHand.MAIN_HAND && !dev.mog.client.core.Features.handApplies(st))) return;
        Module m = Modules.get("custom_hand");
        float side = hand == InteractionHand.MAIN_HAND ? 1 : -1;
        String pf = side > 0 ? "" : "o";
        // Ближе к камере не пускаем: иначе перспектива растягивает толщину меча и он выглядит кривым
        ps.translate(side * (float) dev.mog.client.core.ViewModel.get(st, pf, "x"), (float) dev.mog.client.core.ViewModel.get(st, pf, "y"), Math.min(0f, (float) dev.mog.client.core.ViewModel.get(st, pf, "z")));
        float px = side * 0.56f, py = -0.52f, pz = -0.72f, k = (float) dev.mog.client.core.ViewModel.get(st, pf, "scale");
        // Меч рисуем дальше от камеры и увеличиваем картинку ровно настолько же — размер тот же, а искажений перспективы почти нет.
        // Размер меча — честный зум картинки вокруг руки: форма не плющится при любых поворотах.
        float D = 0.8f, f = (0.72f + D) / 0.72f, s0x = px / 0.72f, s0y = py / 0.72f;
        ps.mulPose(new org.joml.Matrix4f().m00(k * f).m11(k * f).m20(-(1 - k) * s0x).m21(-(1 - k) * s0y));
        ps.translate(0f, 0f, -D);
        ps.translate(px, py, pz);
        ps.mulPose(new org.joml.Quaternionf().rotateX((float) Math.toRadians(dev.mog.client.core.ViewModel.get(st, pf, "rx"))).rotateY((float) Math.toRadians(dev.mog.client.core.ViewModel.get(st, pf, "ry")) * side).rotateZ((float) Math.toRadians(dev.mog.client.core.ViewModel.get(st, pf, "rz")) * side));
        ps.translate(-px, -py, -pz);
        float[] r = dev.mog.client.core.Sky.swing(hand == InteractionHand.MAIN_HAND ? c : 0);
        if (r != null) { float rad = (float) Math.toRadians(r[1]) * side; var q = new org.joml.Quaternionf(); if (r[0] == 0) q.rotateX(rad); else if (r[0] == 1) q.rotateY(rad); else q.rotateZ(rad); ps.mulPose(q); }
    }
    @Inject(remap = false, method = "submitArmWithItem", at = @At("RETURN"), require = 0)
    private void mog$handOut(AbstractClientPlayer p, float a, float b, InteractionHand hand, float c, ItemStack st, float d, PoseStack ps, SubmitNodeCollector out, int light, CallbackInfo ci) {
        ps.popPose();
    }
    /** Motion Blur: рука не отстаёт от камеры при повороте — иначе прошлый кадр рисует второй меч рядом. */
    @Inject(remap = false, method = "submitHandsWithItems", at = @At("HEAD"), require = 0)
    private void mog$noLag(float pt, PoseStack ps, SubmitNodeCollector out, net.minecraft.client.player.LocalPlayer p, int light, CallbackInfo ci) {
        if (!Modules.on("motion_blur") || p == null) return;
        p.xBob = p.xBobO = p.getXRot(); p.yBob = p.yBobO = p.getYRot();
    }
}
