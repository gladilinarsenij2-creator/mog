package dev.mog.client;

import dev.mog.client.core.Gx;
import dev.mog.client.core.PauseGui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/** Меню паузы в стиле Pulse. Достижения, статистика, настройки и выход — через настоящие кнопки игры. */
public class MogPauseScreen extends Screen {
    private PauseGui gui;
    public MogPauseScreen() { super(Component.translatable("menu.game")); }

    /** Нажать кнопку стандартного меню паузы по ключу перевода. */
    private void vanilla(String... keys) {
        PauseScreen p = new PauseScreen(true);
        p.init(width, height);
        for (var c : p.children()) {
            if (c instanceof AbstractButton b && b.getMessage().getContents() instanceof TranslatableContents t) {
                for (String k : keys) if (t.getKey().equals(k)) { minecraft.gui.setScreen(p); b.onPress(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0)); return; }
            }
        }
    }

    @Override
    protected void init() {
        gui = new PauseGui(new Runnable[] {
            () -> minecraft.gui.setScreen(null),
            () -> vanilla("gui.advancements"),
            () -> vanilla("gui.stats"),
            () -> vanilla("menu.options"),
            () -> minecraft.gui.setScreen(new MogPulseScreen(this, dev.mog.client.core.PulseGui.Page.BINDS)),
            () -> minecraft.gui.setScreen(new MogPulseScreen()),
            () -> { if (!dev.mog.client.core.Features.pvpGuard()) vanilla("menu.returnToMenu", "menu.disconnect"); }
        });
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float d) { gui.render(new Gx(g), mx, my); }
    @Override public boolean mouseClicked(MouseButtonEvent e, boolean dbl) { return gui.click(e.x(), e.y()) || super.mouseClicked(e, dbl); }
    @Override public boolean isPauseScreen() { return true; }
}
