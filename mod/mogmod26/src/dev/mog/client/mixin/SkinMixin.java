package dev.mog.client.mixin;

import dev.mog.client.MogCosmetics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Плащ MogLauncher (и элитры того же цвета) у игроков, выбравших косметику. */
@Mixin(value = AbstractClientPlayer.class, remap = false)
public class SkinMixin {
    @Inject(remap = false, method = "getSkin", at = @At("RETURN"), cancellable = true, require = 0)
    private void mog$cape(CallbackInfoReturnable<PlayerSkin> cir) {
        try {
        PlayerSkin s = cir.getReturnValue();
        if (s == null) return;
        ClientAsset.Texture cape = MogCosmetics.capeFor(((AbstractClientPlayer) (Object) this).getScoreboardName());
        if (cape != null) cir.setReturnValue(new PlayerSkin(s.body(), cape, cape, s.model(), s.secure()));
        } catch (Throwable ignored) {}
    }
}
