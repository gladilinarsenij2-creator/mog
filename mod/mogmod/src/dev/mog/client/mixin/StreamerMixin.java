package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** «Стример-режим»: подменяем ник и номер анархии во всём выводимом тексте. */
@Mixin(net.minecraft.class_5223.class)
public class StreamerMixin {
    @ModifyVariable(method = "method_27473(Ljava/lang/String;ILnet/minecraft/class_2583;Lnet/minecraft/class_2583;Lnet/minecraft/class_5224;)Z", at = @At("HEAD"), argsOnly = true, index = 0, require = 0)
    private static String mog$a(String s) { return dev.mog.client.core.Streamer.filter(s); }
    @ModifyVariable(method = "method_27474(Ljava/lang/String;Lnet/minecraft/class_2583;Lnet/minecraft/class_5224;)Z", at = @At("HEAD"), argsOnly = true, index = 0, require = 0)
    private static String mog$b(String s) { return dev.mog.client.core.Streamer.filter(s); }
}
