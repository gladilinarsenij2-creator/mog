package dev.mog.client;

import dev.mog.client.core.Gx;
import dev.mog.client.core.PauseGui;
import net.minecraft.class_11908;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_2588;
import net.minecraft.class_332;
import net.minecraft.class_4264;
import net.minecraft.class_433;
import net.minecraft.class_437;
import net.minecraft.class_6599;

/** Меню паузы в стиле Pulse (1.21.11). Достижения, статистика, настройки и выход — через настоящие кнопки игры. */
public class MogPauseScreen extends class_437 {
    private PauseGui gui;
    public MogPauseScreen() { super(class_2561.method_43471("menu.game")); }

    private void vanilla(String... keys) {
        class_433 p = new class_433(true);
        p.method_25423(this.field_22789, this.field_22790);
        for (var c : p.method_25396()) {
            if (c instanceof class_4264 b && b.method_25369().method_10851() instanceof class_2588 t) {
                for (String k : keys) if (t.method_11022().equals(k)) { this.field_22787.method_1507(p); b.method_25306(new class_11908(257, 0, 0)); return; }
            }
        }
    }

    @Override
    protected void method_25426() {
        gui = new PauseGui(new Runnable[] {
            () -> this.field_22787.method_1507(null),
            () -> vanilla("gui.advancements"),
            () -> vanilla("gui.stats"),
            () -> vanilla("menu.options"),
            () -> this.field_22787.method_1507(new MogPulseScreen(this, dev.mog.client.core.PulseGui.Page.BINDS)),
            () -> this.field_22787.method_1507(new MogPulseScreen()),
            () -> { if (!dev.mog.client.core.Features.pvpGuard()) vanilla("menu.returnToMenu", "menu.disconnect"); }
        });
    }

    @Override public void method_25394(class_332 g, int mx, int my, float d) { gui.render(new Gx(g), mx, my); }
    @Override public boolean method_25402(class_11909 e, boolean dbl) { return gui.click(e.comp_4798(), e.comp_4799()) || super.method_25402(e, dbl); }
    @Override public boolean method_25421() { return true; }
}
