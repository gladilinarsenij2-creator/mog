package dev.mog.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Выбор косметики прямо в игре. */
public class MogCosmeticsScreen extends Screen {
    private final Screen parent;
    public MogCosmeticsScreen(Screen parent) { super(Component.literal("Косметика")); this.parent = parent; }

    private static int idx(String v, String[] l) { for (int i = 0; i < l.length; i++) if (l[i].equals(v)) return i; return 0; }

    @Override
    protected void init() {
        int x = width / 2 - 100, y = height / 2 - 30;
        int ci = idx(MogCosmetics.myCape, MogCosmetics.CAPES), hi = idx(MogCosmetics.myHat, MogCosmetics.HATS), bi = idx(MogCosmetics.myBack, MogCosmetics.BACKS);
        addRenderableWidget(new MogButton(x, y, 200, 20, "Плащ: " + MogCosmetics.CAPE_NAMES[ci], "◧", ci > 0, b -> {
            MogCosmetics.myCape = MogCosmetics.CAPES[(ci + 1) % MogCosmetics.CAPES.length]; MogCosmetics.save(); minecraft.gui.setScreen(new MogCosmeticsScreen(parent));
        }));
        addRenderableWidget(new MogButton(x, y + 24, 200, 20, "Над головой: " + MogCosmetics.HAT_NAMES[hi], "♛", hi > 0, b -> {
            MogCosmetics.myHat = MogCosmetics.HATS[(hi + 1) % MogCosmetics.HATS.length]; MogCosmetics.save(); minecraft.gui.setScreen(new MogCosmeticsScreen(parent));
        }));
        addRenderableWidget(new MogButton(x, y + 48, 200, 20, "На спине: " + MogCosmetics.BACK_NAMES[bi], "✦", bi > 0, b -> {
            MogCosmetics.myBack = MogCosmetics.BACKS[(bi + 1) % MogCosmetics.BACKS.length]; MogCosmetics.save(); minecraft.gui.setScreen(new MogCosmeticsScreen(parent));
        }));
        addRenderableWidget(new MogButton(width / 2 - 50, y + 76, 100, 20, "Готово", "✔", true, b -> onClose()));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        Ui.crown(g, width / 2 - 50, height / 2 - 62, 2);
        g.text(font, dev.mog.client.core.Gx.c("Косметика"), width / 2 - 32, height / 2 - 59, 0xFFFFFFFF, true);
        g.centeredText(font, "Бесплатно. Видят друзья с MogLauncher на этом сервере. F5 — посмотреть на себя", width / 2, height / 2 + 88, 0xFF7C6A9E);
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(parent); }

    @Override
    public boolean isPauseScreen() { return false; }
}
