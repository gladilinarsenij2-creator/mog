package dev.mog.client;

import dev.mog.client.core.Gx;
import dev.mog.client.core.PulseGui;
import net.minecraft.class_11905;
import net.minecraft.class_11908;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_437;

/** Меню на правый Shift в стиле Pulse (обёртка над общим PulseGui), 1.21.11. */
public class MogPulseScreen extends class_437 {
    private final PulseGui gui; private final class_437 parent;
    public MogPulseScreen() { this(null, null); }
    public MogPulseScreen(class_437 parent, PulseGui.Page page) {
        super(class_2561.method_43470("MogLauncher")); this.parent = parent;
        gui = page == null ? new PulseGui(this::method_25419) : new PulseGui(this::method_25419, page);
    }

    @Override public void method_25394(class_332 g, int mx, int my, float d) { gui.render(new Gx(g), mx, my); }
    @Override public boolean method_25402(class_11909 e, boolean dbl) { return gui.click(e.comp_4798(), e.comp_4799(), e.method_74245()); }
    @Override public boolean method_25406(class_11909 e) { gui.released(); return true; }
    @Override public boolean method_25403(class_11909 e, double dx, double dy) { gui.dragged(e.comp_4798(), e.comp_4799()); return true; }
    @Override public boolean method_25401(double x, double y, double h, double v) { gui.scrolled(x, y, v); return true; }
    @Override public boolean method_25404(class_11908 e) { return gui.key(e.comp_4795()) || super.method_25404(e); }
    @Override public boolean method_25400(class_11905 e) { return gui.chr(e.method_74226()) || super.method_25400(e); }
    @Override public void method_25419() { gui.closed(); this.field_22787.method_1507(parent); }
    @Override public boolean method_25421() { return false; }
}
