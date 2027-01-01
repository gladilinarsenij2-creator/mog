package dev.mog.client;

import dev.mog.client.core.Gx;
import dev.mog.client.core.PulseGui;
import dev.mog.client.core.TitleGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Главное меню MogLauncher в стиле Pulse. */
public class MogTitleScreen extends Screen {
    private final TitleGui gui = new TitleGui("26.2");
    public MogTitleScreen() { super(Component.literal("MogLauncher")); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float d) { gui.render(new Gx(g), mx, my); }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        TitleGui.Act a = gui.click(e.x(), e.y());
        if (a == null) return false;
        Minecraft mc = minecraft;
        switch (a) {
            case SINGLE -> mc.gui.setScreen(new SelectWorldScreen(this));
            case MULTI -> mc.gui.setScreen(new JoinMultiplayerScreen(this));
            case VISUALS -> mc.gui.setScreen(new MogPulseScreen(this, PulseGui.Page.MODULES));
            case OPTIONS -> mc.gui.setScreen(new OptionsScreen(this, mc.options, false));
            case LANGUAGE -> mc.gui.setScreen(new LanguageSelectScreen(this, mc.options, mc.getLanguageManager()));
            case MODS -> mc.gui.setScreen(new MogPulseScreen(this, PulseGui.Page.CONFIGS));
            case FRIENDS -> mc.gui.setScreen(new MogPulseScreen(this, PulseGui.Page.BINDS));
            case QUIT -> mc.stop();
            case ACCOUNT -> mc.gui.setScreen(new MogPulseScreen(this, PulseGui.Page.ACCOUNTS));
            case COSMETICS -> mc.gui.setScreen(new MogPulseScreen(this, PulseGui.Page.COSMETICS));
        }
        return true;
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
}
