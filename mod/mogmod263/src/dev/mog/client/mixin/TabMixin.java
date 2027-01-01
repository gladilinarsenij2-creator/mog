package dev.mog.client.mixin;

import dev.mog.client.MogMarkers;
import dev.mog.client.MogSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Буква M в Tab у игроков с MogLauncher. */
@Mixin(value = PlayerTabOverlay.class, remap = false)
public class TabMixin {
    @Inject(remap = false, method = "getNameForDisplay", at = @At("RETURN"), cancellable = true, require = 0)
    private void mog$badge(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
        try {
        Component base = cir.getReturnValue();
        if (!MogSettings.tabBadge || base == null || info == null || info.getProfile() == null || info.getProfile().name() == null) return;
        if (!MogMarkers.isMogUser(info.getProfile().name())) return;
        cir.setReturnValue(Component.literal("M ").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD).append(base));
        } catch (Throwable ignored) {}
    }
}
