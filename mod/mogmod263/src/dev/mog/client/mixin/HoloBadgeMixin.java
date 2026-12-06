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
    // кэш: одна и та же строка не разбирается каждый кадр (на спавне сотни голограмм — это убивало FPS)
    private static final java.util.Map<Component, Component> MOG_CACHE = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private static final Component MOG_SAME = Component.literal("");
    private static int mogVer = -1;

    @Inject(remap = false, method = "getText", at = @At("RETURN"), cancellable = true, require = 0)
    private void hit$holo(CallbackInfoReturnable<Component> cir) {
        try {
            Component c = cir.getReturnValue(); if (c == null) return;
            int ver = dev.mog.client.MogMarkers.usersVersion();
            if (ver != mogVer) { MOG_CACHE.clear(); mogVer = ver; }
            Component hit = MOG_CACHE.get(c);
            if (hit == null) {
                hit = MOG_SAME;
                String s = c.getString();
                if (!s.isEmpty() && s.length() <= 80)
                    for (String w : s.split("[^A-Za-z0-9_]+"))
                        if (w.length() >= 3 && MogMarkers.isMogUser(w)) { hit = dev.mog.client.core.Gx.badge().append(c); break; }
                MOG_CACHE.put(c, hit);
            }
            if (hit != MOG_SAME) cir.setReturnValue(hit);
        } catch (Throwable ignored) {}
    }
}
