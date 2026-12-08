package dev.mog.client.mixin;

import dev.mog.client.core.HudLayout;
import dev.mog.client.core.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Скорборд сервера: свой размер и место (двигается в «Редакторе HUD»), или скрыть. */
@Mixin(value = Hud.class, remap = false)
public class ScoreMixin {
    @Unique private boolean mog$pushed;
    @Inject(remap = false, method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true, require = 0)
    private void mog$in(GuiGraphicsExtractor g, Objective o, CallbackInfo ci) {
        mog$pushed = false;
        try {
            if (!Modules.on("scoreboard")) return;
            if (Modules.get("scoreboard").s("hide").bool && !HudLayout.editing) { ci.cancel(); return; }
            var f = Minecraft.getInstance().font;
            Scoreboard sb = o.getScoreboard(); NumberFormat nf = o.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT);
            int w = f.width(o.getDisplayName()), sep = f.width(": "), n = 0;
            for (PlayerScoreEntry e : sb.listPlayerScores(o)) {
                if (e.isHidden()) continue; if (n >= 15) break; n++;
                Component name = PlayerTeam.formatNameForTeam(sb.getPlayersTeam(e.owner()), e.ownerName());
                int vw = f.width(e.formatValue(nf));
                w = Math.max(w, f.width(name) + (vw > 0 ? sep + vw : 0));
            }
            float[] t = HudLayout.sidebar(g.guiWidth(), g.guiHeight(), w, n);
            if (t == null) return;
            var m = g.pose(); m.pushMatrix(); m.translate(t[0], t[1]); m.scale(t[2], t[2]); m.translate(-t[3], -t[4]);
            mog$pushed = true;
        } catch (Throwable ignored) {}
    }
    @Inject(remap = false, method = "displayScoreboardSidebar", at = @At("RETURN"), require = 0)
    private void mog$out(GuiGraphicsExtractor g, Objective o, CallbackInfo ci) {
        if (mog$pushed) { g.pose().popMatrix(); mog$pushed = false; }
    }
}
