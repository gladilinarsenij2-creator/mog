package dev.mog.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** «Стример-режим»: подменяем ник и номер анархии во всём выводимом тексте. */
@Mixin(net.minecraft.util.StringDecomposer.class)
public class StreamerMixin {
    @ModifyVariable(method = "iterateFormatted(Ljava/lang/String;ILnet/minecraft/network/chat/Style;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z", at = @At("HEAD"), argsOnly = true, index = 0, require = 0)
    private static String mog$a(String s) { return dev.mog.client.core.Streamer.filter(s); }
    @ModifyVariable(method = "iterate(Ljava/lang/String;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z", at = @At("HEAD"), argsOnly = true, index = 0, require = 0)
    private static String mog$b(String s) { return dev.mog.client.core.Streamer.filter(s); }
}
