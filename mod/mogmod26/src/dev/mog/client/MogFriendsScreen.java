package dev.mog.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;

/** Инвентарь друзей: список друзей и тиммейтов на сервере, нажал на ник — снаряжение игрока. */
public class MogFriendsScreen extends Screen {
    private final Screen parent;
    private final List<PlayerInfo> rows = new ArrayList<>();
    private final List<AbstractClientPlayer> near = new ArrayList<>();
    public MogFriendsScreen(Screen parent) { super(Component.literal("Инвентарь друзей")); this.parent = parent; }

    private AbstractClientPlayer loaded(String name) {
        if (minecraft.level == null) return null;
        for (AbstractClientPlayer p : minecraft.level.players()) if (p.getScoreboardName().equalsIgnoreCase(name)) return p;
        return null;
    }

    @Override
    protected void init() {
        rows.clear(); near.clear();
        if (minecraft.getConnection() != null && minecraft.player != null) {
            String me = minecraft.player.getScoreboardName();
            for (PlayerInfo info : minecraft.getConnection().getOnlinePlayers()) {
                String n = info.getProfile().name();
                if (n.equalsIgnoreCase(me)) continue;
                AbstractClientPlayer p = loaded(n);
                boolean friend = MogSettings.friends.contains(n.toLowerCase(Locale.ROOT)) || MogMarkers.isMogUser(n) || (p != null && MogTeam.isMate(minecraft, p));
                if (friend) rows.add(info);
            }
        }
        rows.sort((a, b) -> Boolean.compare(loaded(b.getProfile().name()) != null, loaded(a.getProfile().name()) != null));
        int w = 240, x = width / 2 - w / 2, y = height / 2 - 70;
        int shown = Math.min(rows.size(), 7);
        for (int i = 0; i < shown; i++) {
            PlayerInfo info = rows.get(i);
            String n = info.getProfile().name();
            AbstractClientPlayer p = loaded(n);
            String label = p != null ? n + "  ·  " + (int) p.distanceTo(minecraft.player) + " м" : n + "  ·  далеко";
            MogButton b = new MogButton(x + 22, y + i * 22, w - 22, 20, label, p != null ? "▣" : "○", false, bt -> {
                AbstractClientPlayer t = loaded(n);
                if (t != null) minecraft.gui.setScreen(new MogInspectScreen(t));
            });
            b.active = p != null;
            addRenderableWidget(b);
        }
        addRenderableWidget(new MogButton(width / 2 - 50, y + Math.max(1, shown) * 22 + 28, 100, 20, "Назад", "←", false, b -> onClose()));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        int w = 240, x = width / 2 - w / 2, y = height / 2 - 70;
        Ui.crown(g, width / 2 - 64, y - 28, 2);
        g.text(font, dev.mog.client.core.Gx.c("Инвентарь друзей"), width / 2 - 46, y - 25, 0xFFFFFFFF, true);
        int shown = Math.min(rows.size(), 7);
        for (int i = 0; i < shown; i++) PlayerFaceExtractor.extractRenderState(g, rows.get(i).getSkin(), x, y + i * 22 + 1, 18);
        if (rows.isEmpty()) g.centeredText(font, "Друзей и тиммейтов на сервере сейчас нет", width / 2, y + 4, 0xFF9C8FC0);
        g.centeredText(font, "Видно броню и предметы в руках у тех, кто рядом", width / 2, y + Math.max(1, shown) * 22 + 6, 0xFF7C6A9E);
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(parent); }

    @Override
    public boolean isPauseScreen() { return false; }
}
