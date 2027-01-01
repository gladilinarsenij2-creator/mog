package dev.mog.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_437;
import net.minecraft.class_640;
import net.minecraft.class_742;
import net.minecraft.class_7532;

/** Инвентарь друзей: список друзей и тиммейтов на сервере, нажал на ник — снаряжение игрока. */
public class MogFriendsScreen extends class_437 {
    private final class_437 parent;
    private final List<class_640> rows = new ArrayList<>();
    private final List<class_742> near = new ArrayList<>();
    public MogFriendsScreen(class_437 parent) { super(class_2561.method_43470("Инвентарь друзей")); this.parent = parent; }

    private class_742 loaded(String name) {
        if (this.field_22787.field_1687 == null) return null;
        for (class_742 p : this.field_22787.field_1687.method_18456()) if (p.method_5820().equalsIgnoreCase(name)) return p;
        return null;
    }

    @Override
    protected void method_25426() {
        rows.clear(); near.clear();
        if (this.field_22787.method_1562() != null && this.field_22787.field_1724 != null) {
            String me = this.field_22787.field_1724.method_5820();
            for (class_640 info : this.field_22787.method_1562().method_2880()) {
                String n = info.method_2966().name();
                if (n.equalsIgnoreCase(me)) continue;
                class_742 p = loaded(n);
                boolean friend = MogSettings.friends.contains(n.toLowerCase(Locale.ROOT)) || MogMarkers.isMogUser(n) || (p != null && MogTeam.isMate(this.field_22787, p));
                if (friend) rows.add(info);
            }
        }
        rows.sort((a, b) -> Boolean.compare(loaded(b.method_2966().name()) != null, loaded(a.method_2966().name()) != null));
        int w = 240, x = this.field_22789 / 2 - w / 2, y = this.field_22790 / 2 - 70;
        int shown = Math.min(rows.size(), 7);
        for (int i = 0; i < shown; i++) {
            class_640 info = rows.get(i);
            String n = info.method_2966().name();
            class_742 p = loaded(n);
            String label = p != null ? n + "  ·  " + (int) p.method_5739(this.field_22787.field_1724) + " м" : n + "  ·  далеко";
            MogButton b = new MogButton(x + 22, y + i * 22, w - 22, 20, label, p != null ? "▣" : "○", false, bt -> {
                class_742 t = loaded(n);
                if (t != null) this.field_22787.method_1507(new MogInspectScreen(t));
            });
            b.field_22763 = p != null;
            method_37063(b);
        }
        method_37063(new MogButton(this.field_22789 / 2 - 50, y + Math.max(1, shown) * 22 + 28, 100, 20, "Назад", "←", false, b -> method_25419()));
    }

    @Override
    public void method_25394(class_332 g, int mouseX, int mouseY, float delta) {
        super.method_25394(g, mouseX, mouseY, delta);
        int w = 240, x = this.field_22789 / 2 - w / 2, y = this.field_22790 / 2 - 70;
        Ui.crown(g, this.field_22789 / 2 - 64, y - 28, 2);
        g.method_51439(this.field_22793, dev.mog.client.core.Gx.c("Инвентарь друзей"), this.field_22789 / 2 - 46, y - 25, 0xFFFFFFFF, true);
        int shown = Math.min(rows.size(), 7);
        for (int i = 0; i < shown; i++) class_7532.method_52722(g, rows.get(i).method_52810(), x, y + i * 22 + 1, 18);
        if (rows.isEmpty()) g.method_25300(this.field_22793, "Друзей и тиммейтов на сервере сейчас нет", this.field_22789 / 2, y + 4, 0xFF9C8FC0);
        g.method_25300(this.field_22793, "Видно броню и предметы в руках у тех, кто рядом", this.field_22789 / 2, y + Math.max(1, shown) * 22 + 6, 0xFF7C6A9E);
    }

    @Override
    public void method_25419() { this.field_22787.method_1507(parent); }

    @Override
    public boolean method_25421() { return false; }
}
