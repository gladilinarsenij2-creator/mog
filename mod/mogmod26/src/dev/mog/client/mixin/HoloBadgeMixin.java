package dev.mog.client.mixin;

import dev.mog.client.MogMarkers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Сервер рисует ники голограммами (TextDisplay) — добавляем огонёк перед строкой с ником игрока Hit Launcher. */
@Mixin(value = Display.TextDisplay.class, remap = false)
public class HoloBadgeMixin {
    @Inject(remap = false, method = "getText", at = @At("RETURN"), cancellable = true, require = 0)
    private void hit$holo(CallbackInfoReturnable<Component> cir) {
        try {
            if (!"Render thread".equals(Thread.currentThread().getName())) return;
            Component c = cir.getReturnValue(); if (c == null) return;
            String s = c.getString(); if (s.isEmpty() || s.length() > 80 || s.startsWith("")) return;
            for (String w : s.split("[^A-Za-z0-9_]+")) {
                if (w.length() >= 3 && MogMarkers.isMogUser(w)) { cir.setReturnValue(dev.mog.client.core.Gx.badge().append(c)); return; }
            }
        } catch (Throwable ignored) {}
    }
}
