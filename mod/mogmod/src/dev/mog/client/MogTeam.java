package dev.mog.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.class_1657;
import net.minecraft.class_310;
import net.minecraft.class_742;

/** Тиммейты: игроки из твоей команды на сервере или друзья из лаунчера, которые рядом. */
public final class MogTeam {
    private MogTeam() {}

    public static boolean isMate(class_310 mc, class_1657 p) {
        if (p == mc.field_1724) return false;
        if (mc.field_1724.method_5781() != null && p.method_5722(mc.field_1724)) return true;
        return MogSettings.friends.contains(p.method_5820().toLowerCase());
    }

    public static List<class_742> mates(class_310 mc, int max) {
        List<class_742> out = new ArrayList<>();
        if (mc.field_1687 == null || mc.field_1724 == null) return out;
        for (class_742 p : mc.field_1687.method_18456()) if (isMate(mc, p)) out.add(p);
        out.sort(Comparator.comparingDouble(p -> p.method_5739(mc.field_1724)));
        return out.size() > max ? out.subList(0, max) : out;
    }
}
