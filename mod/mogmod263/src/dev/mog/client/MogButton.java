package dev.mog.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

public class MogButton extends Button {
    private final boolean accent;
    private final String icon;
    public MogButton(int x, int y, int w, int h, String label, String icon, boolean accent, Button.OnPress onPress) {
        super(x, y, w, h, Component.literal(label), onPress, DEFAULT_NARRATION);
        this.accent = accent; this.icon = icon;
    }
    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        boolean hot = isHoveredOrFocused();
        int bg = accent ? (hot ? 0xF09D4DFF : 0xE07C3AED) : (hot ? 0xC03A2A5C : 0xA0141020);
        Ui.round(g, x, y, w, h, bg);
        if (!accent) g.fill(x + 2, y + h - 1, x + w - 2, y + h, hot ? 0xFFB56CFF : 0x40FFFFFF);
        String label = getMessage().getString();
        String full = icon == null ? label : (label.isEmpty() ? icon : icon + "  " + label);
        g.centeredText(Minecraft.getInstance().font, dev.mog.client.core.Gx.c(full), x + w / 2, y + (h - 8) / 2, hot || accent ? 0xFFFFFFFF : 0xFFE4DAFF);
    }
}
