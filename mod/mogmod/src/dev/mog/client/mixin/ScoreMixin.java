package dev.mog.client.mixin;

import dev.mog.client.core.HudLayout;
import dev.mog.client.core.Modules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Скорборд сервера: свой размер и место, или скрыть (1.21.11). */
@Mixin(net.minecraft.class_329.class)
public class ScoreMixin {
    @Unique private boolean mog$pushed;
    @Inject(method = "method_1757", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void mog$in(net.minecraft.class_332 g, net.minecraft.class_266 o, CallbackInfo ci) {
        mog$pushed = false;
        try {
            if (!Modules.on("scoreboard")) return;
            if (Modules.get("scoreboard").s("hide").bool && !HudLayout.editing) { ci.cancel(); return; }
            var f = net.minecraft.class_310.method_1551().field_1772;
            net.minecraft.class_269 sb = o.method_1117(); net.minecraft.class_9022 nf = o.method_55380(net.minecraft.class_9025.field_47567);
            int w = f.method_27525(o.method_1114()), sep = f.method_1727(": "), n = 0;
            for (net.minecraft.class_9011 e : sb.method_1184(o)) {
                if (e.method_55385()) continue; if (n >= 15) break; n++;
                var name = net.minecraft.class_268.method_1142(sb.method_1164(e.comp_2127()), e.method_55387());
                int vw = f.method_27525(e.method_55386(nf));
                w = Math.max(w, f.method_27525(name) + (vw > 0 ? sep + vw : 0));
            }
            float[] t = HudLayout.sidebar(g.method_51421(), g.method_51443(), w, n);
            if (t == null) return;
            var m = g.method_51448(); m.pushMatrix(); m.translate(t[0], t[1]); m.scale(t[2], t[2]); m.translate(-t[3], -t[4]);
            mog$pushed = true;
        } catch (Throwable ignored) {}
    }
    @Inject(method = "method_1757", at = @At("RETURN"), require = 0, remap = false)
    private void mog$out(net.minecraft.class_332 g, net.minecraft.class_266 o, CallbackInfo ci) {
        if (mog$pushed) { g.method_51448().popMatrix(); mog$pushed = false; }
    }
}
