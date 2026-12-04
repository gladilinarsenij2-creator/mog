package dev.mog.client.mixin;

import dev.mog.client.MogCosmetics;
import dev.mog.client.core.WingState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Если надеты крылья — элитры не рисуем: летишь на своих крыльях. */
@Mixin(WingsLayer.class)
public class ElytraWingsMixin {
    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$hideElytra(com.mojang.blaze3d.vertex.PoseStack ps, net.minecraft.client.renderer.SubmitNodeCollector out, int light, HumanoidRenderState st, float a, float b, CallbackInfo ci) {
        if (!(st instanceof AvatarRenderState av)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity e = mc.level.getEntity(av.id);
        if (e instanceof Player p && WingState.wears(MogCosmetics.of(p.getScoreboardName()))) ci.cancel();
    }
}
