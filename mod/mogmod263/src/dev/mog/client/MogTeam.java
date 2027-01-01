package dev.mog.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.Player;

/** Тиммейты: игроки из твоей команды на сервере или друзья из лаунчера, которые рядом. */
public final class MogTeam {
    private MogTeam() {}

    public static boolean isMate(Minecraft mc, Player p) {
        if (p == mc.player) return false;
        if (mc.player.getTeam() != null && p.isAlliedTo(mc.player)) return true;
        return MogSettings.friends.contains(p.getScoreboardName().toLowerCase());
    }

    public static List<AbstractClientPlayer> mates(Minecraft mc, int max) {
        List<AbstractClientPlayer> out = new ArrayList<>();
        if (mc.level == null || mc.player == null) return out;
        for (AbstractClientPlayer p : mc.level.players()) if (isMate(mc, p)) out.add(p);
        out.sort(Comparator.comparingDouble(p -> p.distanceTo(mc.player)));
        return out.size() > max ? out.subList(0, max) : out;
    }
}
