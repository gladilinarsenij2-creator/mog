package dev.mog.client;

import dev.mog.client.core.Gx;
import dev.mog.client.core.HudEditor;
import dev.mog.client.core.HudLayout;
import net.minecraft.class_11908;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_437;

/** Редактор HUD (перетаскивание плашек), 1.21.11. */
public class MogHudScreen extends class_437 {
    private final HudEditor ed = new HudEditor(); private final class_437 parent;
    public MogHudScreen(class_437 parent) { super(class_2561.method_43470("HUD")); this.parent = parent; HudLayout.editing = true; }
    @Override public void method_25394(class_332 g, int mx, int my, float d) { ed.render(new Gx(g), mx, my); }
    @Override public void method_25420(class_332 g, int mx, int my, float d) {}
    @Override public boolean method_25402(class_11909 e, boolean dbl) { return ed.click(e.comp_4798(), e.comp_4799(), e.method_74245()); }
    @Override public boolean method_25406(class_11909 e) { ed.released(); return true; }
    @Override public boolean method_25403(class_11909 e, double dx, double dy) { ed.dragged(e.comp_4798(), e.comp_4799(), this.field_22789, this.field_22790); return true; }
    @Override public boolean method_25404(class_11908 e) { return ed.key(e.comp_4795()) || super.method_25404(e); }
    @Override public void method_25419() { HudLayout.editing = false; ed.released(); this.field_22787.method_1507(parent); }
    @Override public boolean method_25421() { return false; }
    @Override public boolean method_25401(double x, double y, double h, double v) { return ed.scrolled(x, y, v); }
}
