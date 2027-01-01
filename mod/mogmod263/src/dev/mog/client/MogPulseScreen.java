package dev.mog.client;

import dev.mog.client.core.Gx;
import dev.mog.client.core.PulseGui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Меню на правый Shift в стиле Pulse (обёртка над общим PulseGui). */
public class MogPulseScreen extends Screen {
    private final PulseGui gui; private final Screen parent;
    public MogPulseScreen() { this(null, null); }
    public MogPulseScreen(Screen parent, PulseGui.Page page) {
        super(Component.literal("MogLauncher")); this.parent = parent;
        gui = page == null ? new PulseGui(this::onClose) : new PulseGui(this::onClose, page);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float d) { gui.render(new Gx(g), mx, my); }
    @Override public boolean mouseClicked(MouseButtonEvent e, boolean dbl) { return gui.click(e.x(), e.y(), dev.mog.client.core.SdlKeys.mouseToGlfw(e.button())); }
    @Override public boolean mouseReleased(MouseButtonEvent e) { gui.released(); return true; }
    @Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) { gui.dragged(e.x(), e.y()); return true; }
    @Override public boolean mouseScrolled(double x, double y, double h, double v) { gui.scrolled(x, y, v); return true; }
    @Override public boolean keyPressed(KeyEvent e) { return gui.key(dev.mog.client.core.SdlKeys.toGlfw(e.key())) || super.keyPressed(e); }
    @Override public boolean charTyped(CharacterEvent e) { return gui.chr(e.codepointAsString()) || super.charTyped(e); }
    @Override public void onClose() { gui.closed(); minecraft.gui.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
