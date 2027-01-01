package dev.mog.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Снаряжение игрока, на которого смотришь (или ближайшего тиммейта): броня и предметы в руках. */
public class MogInspectScreen extends Screen {
    private final AbstractClientPlayer target;
    public MogInspectScreen(AbstractClientPlayer target) { super(Component.literal("Снаряжение")); this.target = target; }

    private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND };
    private static final String[] NAMES = { "Шлем", "Нагрудник", "Поножи", "Ботинки", "Правая рука", "Левая рука" };

    @Override
    protected void init() {
        addRenderableWidget(new MogButton(width / 2 - 50, height / 2 + 92, 100, 20, "Закрыть", "✕", false, b -> onClose()));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        int w = 260, h = 210, x = width / 2 - w / 2, y = height / 2 - 110;
        Ui.round(g, x, y, w, h, 0xE0100A1E);
        g.fill(x + 2, y, x + w - 2, y + 2, 0xFFA855F7);
        PlayerFaceExtractor.extractRenderState(g, target.getSkin(), x + 10, y + 10, 24);
        g.text(font, dev.mog.client.core.Gx.c(target.getScoreboardName()), x + 42, y + 12, 0xFFFFFFFF, true);
        float hp = target.getHealth(), max = Math.max(1f, target.getMaxHealth());
        String hpText = String.format("❤ %.1f / %.0f", hp + target.getAbsorptionAmount(), max);
        g.text(font, dev.mog.client.core.Gx.c(hpText), x + 42, y + 24, 0xFFF87171, false);
        g.text(font, dev.mog.client.core.Gx.c(String.format("%.1f бл.", target.distanceTo(minecraft.player))), x + w - 50, y + 12, 0xFF9C8FC0, false);
        int ry = y + 44;
        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack st = target.getItemBySlot(SLOTS[i]);
            int rx = x + 10 + (i % 2) * 124, row = ry + (i / 2) * 26;
            g.fill(rx, row, rx + 118, row + 22, 0x30FFFFFF);
            g.item(st, rx + 3, row + 3);
            g.itemDecorations(font, st, rx + 3, row + 3);
            String label = st.isEmpty() ? NAMES[i] + ": —" : st.getHoverName().getString();
            if (font.width(dev.mog.client.core.Gx.c(label)) > 90) label = font.plainSubstrByWidth(label, 86) + "…";
            g.text(font, dev.mog.client.core.Gx.c(label), rx + 22, row + 4, st.isEmpty() ? 0xFF7C6A9E : 0xFFE9DDFF, false);
            if (!st.isEmpty() && st.isDamageableItem() && st.getMaxDamage() > 0) {
                int left = st.getMaxDamage() - st.getDamageValue();
                float k = (float) left / st.getMaxDamage();
                int col = k > 0.6f ? 0xFF4ADE80 : k > 0.3f ? 0xFFFACC15 : 0xFFF43F5E;
                g.text(font, dev.mog.client.core.Gx.c(left + "/" + st.getMaxDamage()), rx + 22, row + 13, col, false);
            }
        }
        g.centeredText(font, "Сервер передаёт только броню и предметы в руках", width / 2, y + h - 16, 0xFF7C6A9E);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
