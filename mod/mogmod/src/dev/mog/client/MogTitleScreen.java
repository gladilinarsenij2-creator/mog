package dev.mog.client;

import dev.mog.client.core.Gx;
import dev.mog.client.core.PulseGui;
import dev.mog.client.core.TitleGui;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_437;
import net.minecraft.class_500;
import net.minecraft.class_526;

/** Главное меню MogLauncher в стиле Pulse (1.21.11). */
public class MogTitleScreen extends class_437 {
    private final TitleGui gui = new TitleGui("1.21.11");
    public MogTitleScreen() { super(class_2561.method_43470("MogLauncher")); }

    @Override
    public void method_25394(class_332 g, int mx, int my, float d) { gui.render(new Gx(g), mx, my); }

    @Override
    public boolean method_25402(class_11909 e, boolean dbl) {
        TitleGui.Act a = gui.click(e.comp_4798(), e.comp_4799());
        if (a == null) return false;
        class_310 mc = this.field_22787;
        switch (a) {
            case SINGLE -> mc.method_1507(new class_526(this));
            case MULTI -> mc.method_1507(new class_500(this));
            case VISUALS -> mc.method_1507(new MogPulseScreen(this, PulseGui.Page.MODULES));
            case OPTIONS -> mc.method_1507(new net.minecraft.class_429(this, mc.field_1690));
            case LANGUAGE -> mc.method_1507(new net.minecraft.class_426(this, mc.field_1690, mc.method_1526()));
            case MODS -> mc.method_1507(new MogPulseScreen(this, PulseGui.Page.CONFIGS));
            case FRIENDS -> mc.method_1507(new MogPulseScreen(this, PulseGui.Page.BINDS));
            case QUIT -> mc.method_1592();
            case ACCOUNT -> mc.method_1507(new MogPulseScreen(this, PulseGui.Page.ACCOUNTS));
            case COSMETICS -> mc.method_1507(new MogPulseScreen(this, PulseGui.Page.COSMETICS));
        }
        return true;
    }

    @Override public boolean method_25422() { return false; }
}
