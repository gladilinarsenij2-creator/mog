package dev.mog.client.mixin;

import dev.mog.client.MogTeam;
import dev.mog.client.core.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Подсветка друзей и тиммейтов контуром. */
@Mixin(value = Minecraft.class, remap = false)
public class NameGlowMixin {
    @Inject(remap = false, method = "shouldEntityAppearGlowing", at = @At("RETURN"), cancellable = true, require = 0)
    private void mog$glow(Entity e, CallbackInfoReturnable<Boolean> cir) {
        if (!Modules.on("body_glow") || !(e instanceof Player p)) return;
        Minecraft mc = (Minecraft) (Object) this;
        if (p != mc.player && MogTeam.isMate(mc, p)) cir.setReturnValue(true);
    }
}
