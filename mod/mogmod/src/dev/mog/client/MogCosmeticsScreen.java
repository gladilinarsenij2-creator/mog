package dev.mog.client;

import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_437;

/** Выбор косметики прямо в игре. */
public class MogCosmeticsScreen extends class_437 {
    private final class_437 parent;
    public MogCosmeticsScreen(class_437 parent) { super(class_2561.method_43470("Косметика")); this.parent = parent; }

    private static int idx(String v, String[] l) { for (int i = 0; i < l.length; i++) if (l[i].equals(v)) return i; return 0; }

    @Override
    protected void method_25426() {
        int x = this.field_22789 / 2 - 100, y = this.field_22790 / 2 - 30;
        int ci = idx(MogCosmetics.myCape, MogCosmetics.CAPES), hi = idx(MogCosmetics.myHat, MogCosmetics.HATS), bi = idx(MogCosmetics.myBack, MogCosmetics.BACKS);
        method_37063(new MogButton(x, y, 200, 20, "Плащ: " + MogCosmetics.CAPE_NAMES[ci], "◧", ci > 0, b -> {
            MogCosmetics.myCape = MogCosmetics.CAPES[(ci + 1) % MogCosmetics.CAPES.length]; MogCosmetics.save(); this.field_22787.method_1507(new MogCosmeticsScreen(parent));
        }));
        method_37063(new MogButton(x, y + 24, 200, 20, "Над головой: " + MogCosmetics.HAT_NAMES[hi], "♛", hi > 0, b -> {
            MogCosmetics.myHat = MogCosmetics.HATS[(hi + 1) % MogCosmetics.HATS.length]; MogCosmetics.save(); this.field_22787.method_1507(new MogCosmeticsScreen(parent));
        }));
        method_37063(new MogButton(x, y + 48, 200, 20, "На спине: " + MogCosmetics.BACK_NAMES[bi], "✦", bi > 0, b -> {
            MogCosmetics.myBack = MogCosmetics.BACKS[(bi + 1) % MogCosmetics.BACKS.length]; MogCosmetics.save(); this.field_22787.method_1507(new MogCosmeticsScreen(parent));
        }));
        method_37063(new MogButton(this.field_22789 / 2 - 50, y + 76, 100, 20, "Готово", "✔", true, b -> method_25419()));
    }

    @Override
    public void method_25394(class_332 g, int mouseX, int mouseY, float delta) {
        super.method_25394(g, mouseX, mouseY, delta);
        Ui.crown(g, this.field_22789 / 2 - 50, this.field_22790 / 2 - 62, 2);
        g.method_51439(this.field_22793, dev.mog.client.core.Gx.c("Косметика"), this.field_22789 / 2 - 32, this.field_22790 / 2 - 59, 0xFFFFFFFF, true);
        g.method_25300(this.field_22793, "Бесплатно. Видят друзья с MogLauncher на этом сервере. F5 — посмотреть на себя", this.field_22789 / 2, this.field_22790 / 2 + 88, 0xFF7C6A9E);
    }

    @Override
    public void method_25419() { this.field_22787.method_1507(parent); }

    @Override
    public boolean method_25421() { return false; }
}
