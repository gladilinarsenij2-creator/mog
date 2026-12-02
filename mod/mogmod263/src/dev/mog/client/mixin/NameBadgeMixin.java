package dev.mog.client.mixin;

import dev.mog.client.MogMarkers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Огонёк Hit Launcher перед ником над головой (как значок у Pulse). */
@Mixin(value = Player.class, remap = false)
public class NameBadgeMixin {
    @Inject(remap = false, method = "getDisplayName", at = @At("RETURN"), cancellable = true, require = 0)
    private void hit$badge(CallbackInfoReturnable<Component> cir) {
        try {
            Player p = (Player) (Object) this;
            if (!"Render thread".equals(Thread.currentThread().getName()) || cir.getReturnValue() == null) return;
            if (!MogMarkers.isMogUser(p.getGameProfile().name())) return;
            cir.setReturnValue(dev.mog.client.core.Gx.badge().append(cir.getReturnValue()));
        } catch (Throwable ignored) {}
    }
}
