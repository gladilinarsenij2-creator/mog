package dev.mog.client;

import dev.mog.client.core.Emotes;
import dev.mog.client.core.Gx;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Меню анимаций (клавиша M). */
public class MogEmoteScreen extends Screen {
    public MogEmoteScreen() { super(Component.literal("Анимации")); }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float d) { Emotes.renderWheel(new Gx(g), mx, my); }
    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float d) {}
    @Override public boolean mouseClicked(MouseButtonEvent e, boolean dbl) { if (Emotes.clickWheel()) onClose(); return true; }
    @Override public boolean isPauseScreen() { return false; }
}
