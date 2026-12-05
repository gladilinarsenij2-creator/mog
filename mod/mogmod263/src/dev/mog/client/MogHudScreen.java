package dev.mog.client;

import dev.mog.client.core.Gx;
import dev.mog.client.core.HudEditor;
import dev.mog.client.core.HudLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Редактор HUD (перетаскивание плашек). */
public class MogHudScreen extends Screen {
    private final HudEditor ed = new HudEditor(); private final Screen parent;
    public MogHudScreen(Screen parent) { super(Component.literal("HUD")); this.parent = parent; HudLayout.editing = true; }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float d) { ed.render(new Gx(g), mx, my); }
    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float d) {}
    @Override public boolean mouseClicked(MouseButtonEvent e, boolean dbl) { return ed.click(e.x(), e.y(), dev.mog.client.core.SdlKeys.mouseToGlfw(e.button())); }
    @Override public boolean mouseReleased(MouseButtonEvent e) { ed.released(); return true; }
    @Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) { ed.dragged(e.x(), e.y(), width, height); return true; }
    @Override public boolean keyPressed(KeyEvent e) { return ed.key(dev.mog.client.core.SdlKeys.toGlfw(e.key())) || super.keyPressed(e); }
    @Override public void onClose() { HudLayout.editing = false; ed.released(); minecraft.gui.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean mouseScrolled(double x, double y, double h, double v) { return ed.scrolled(x, y, v); }
}
