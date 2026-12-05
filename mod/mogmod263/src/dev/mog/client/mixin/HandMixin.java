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
    @Inject(remap = false, method = "submitArmWithItem(Lnet/minecraft/client/player/AbstractClientPlayer;FFLnet/minecraft/world/InteractionHand;FLnet/minecraft/world/item/ItemStack;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V", at = @At("HEAD"), require = 0)
    private void mog$handIn(AbstractClientPlayer p, float a, float b, InteractionHand hand, float c, ItemStack st, float d, PoseStack ps, SubmitNodeCollector out, int light, CallbackInfo ci) {
        ps.pushPose();
        if (!Modules.on("custom_hand")) return;
        Module m = Modules.get("custom_hand");
        float side = hand == InteractionHand.MAIN_HAND ? 1 : -1;
        ps.translate(side * (float) m.s("x").num, (float) m.s("y").num, (float) m.s("z").num);
        float k = (float) m.s("scale").num; ps.scale(k, k, k); ps.rotate(new org.joml.Quaternionf().rotateX((float) Math.toRadians(m.s("rx").num)).rotateY((float) Math.toRadians(m.s("ry").num) * side).rotateZ((float) Math.toRadians(m.s("rz").num) * side));
        float[] r = dev.mog.client.core.Sky.swing(hand == InteractionHand.MAIN_HAND ? c : 0);
        if (r != null) { float rad = (float) Math.toRadians(r[1]) * side; var q = new org.joml.Quaternionf(); if (r[0] == 0) q.rotateX(rad); else if (r[0] == 1) q.rotateY(rad); else q.rotateZ(rad); ps.rotate(q); }
    }
    @Inject(remap = false, method = "submitArmWithItem(Lnet/minecraft/client/player/AbstractClientPlayer;FFLnet/minecraft/world/InteractionHand;FLnet/minecraft/world/item/ItemStack;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V", at = @At("RETURN"), require = 0)
    private void mog$handOut(AbstractClientPlayer p, float a, float b, InteractionHand hand, float c, ItemStack st, float d, PoseStack ps, SubmitNodeCollector out, int light, CallbackInfo ci) {
        ps.popPose();
    }
}
