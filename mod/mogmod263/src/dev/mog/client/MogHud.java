package dev.mog.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public final class MogHud {
    private MogHud() {}
    private static final float S = 1f / 1.5f;

    public static void render(GuiGraphicsExtractor g, DeltaTracker tick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.hud.isHidden() || mc.player == null) return;
        // пока открыт сундук/меню сервера, HUD не рисуем: иначе предметы из HUD (уменьшенные)
        // попадают в общий кэш предметов, и головы/сферы в слотах съезжают в левый нижний угол
        if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> && !dev.mog.client.core.HudLayout.editing) return;
        dev.mog.client.core.Gx gx = new dev.mog.client.core.Gx(g);
        MogMarkers.render(g);
        dev.mog.client.core.Waypoints.render(gx);
        // весь HUD в одном размере — «Размер HUD» в меню (по умолчанию мельче, чтобы не мешал PvP)
        float K = dev.mog.client.core.HudLayout.K = (float) dev.mog.client.core.Modules.hudScale();
        gx.k = K;
        dev.mog.client.core.HudLayout.begin(gx.w(), gx.h());
        gx.push(K);
        if (MogSettings.watermark) watermark(g, mc);
        if (MogSettings.armor) armor(g, mc.player);
        if (MogSettings.inventory) inventory(g, mc, mc.player);
        if (MogSettings.teammates) teammates(g, mc);
        dev.mog.client.core.Features.render(gx);
        gx.pop();
    }

    /** Тиммейты слева: голова, ник, здоровье, броня и предметы в руках с прочностью. */
    private static void teammates(GuiGraphicsExtractor g, Minecraft mc) {
        var list = MogTeam.mates(mc, 4);
        if (list.isEmpty()) return;
        var tr = mc.font;
        int rowH = 23, w = 118;
        int fullH = 18 + list.size() * rowH;
        int[] pp = dev.mog.client.core.HudLayout.pos("teammates", Math.round(w * S), Math.round(fullH * S));
        var m = g.pose();
        m.pushMatrix(); m.translate(pp[0], pp[1]); m.scale(S, S);
        Ui.round(g, 0, 0, w, fullH, 0xE0111116);
        Ui.round(g, 7, 6, 3, 11, 0xFF7C5CFF);
        g.text(tr, dev.mog.client.core.Gx.c("Тиммейты"), 14, 7, 0xFFE9E7F2, false);
        g.fill(7, 19, w - 7, 20, 0x18FFFFFF);
        int y = 22;
        for (var p : list) {
            net.minecraft.client.gui.components.PlayerFaceExtractor.extractRenderState(g, p.getSkin(), 6, y + 2, 12);
            g.text(tr, dev.mog.client.core.Gx.c(p.getScoreboardName()), 22, y + 2, 0xFFFFFFFF, false);
            float hp = p.getHealth() + p.getAbsorptionAmount(), max = Math.max(1f, p.getMaxHealth());
            String hs = Math.round(hp) + "❤";
            g.text(tr, dev.mog.client.core.Gx.c(hs), w - 6 - tr.width(dev.mog.client.core.Gx.c(hs)), y + 2, hp / max > 0.5f ? 0xFF4ADE80 : hp / max > 0.25f ? 0xFFFACC15 : 0xFFF43F5E, false);
            int bx = 22, by = y + 12;
            g.fill(22, y + 11, w - 6, y + 12, 0x40FFFFFF);
            g.fill(22, y + 11, 22 + Math.round((w - 28) * Math.min(1f, hp / max)), y + 12, 0xFFF43F5E);
            EquipmentSlot[] gear = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND };
            for (EquipmentSlot s : gear) {
                ItemStack st = p.getItemBySlot(s);
                if (!st.isEmpty()) {
                    m.pushMatrix(); m.translate(bx, by); m.scale(0.6f, 0.6f); g.item(st, 0, 0); m.popMatrix();
                    if (st.isDamageableItem() && st.getMaxDamage() > 0) {
                        float k = 1f - (float) st.getDamageValue() / st.getMaxDamage();
                        int col = k > 0.6f ? 0xFF4ADE80 : k > 0.3f ? 0xFFFACC15 : 0xFFF43F5E;
                        g.fill(bx, by + 10, bx + Math.round(9 * k), by + 11, col);
                    }
                }
                bx += 12;
                if (s == EquipmentSlot.FEET) bx += 4;
            }
            y += rowH;
        }
        m.popMatrix();
    }

    private static void watermark(GuiGraphicsExtractor g, Minecraft mc) {
        var tr = mc.font;
        int ping = 0;
        if (mc.getConnection() != null) {
            PlayerInfo e = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            if (e != null) ping = e.getLatency();
        }
        String a = "MogLauncher", sep = "  /  ";
        var wm = dev.mog.client.core.Modules.get("watermark");
        StringBuilder sb = new StringBuilder();
        boolean music = dev.mog.client.core.Bridge.connected && dev.mog.client.core.Bridge.musicHas && dev.mog.client.core.Modules.on("launcher_music") && dev.mog.client.core.Modules.get("launcher_music").s("hud").bool;
        if (wm.s("ping").bool && !music) sb.append(sep).append(ping).append(" ms");
        if (wm.s("fps").bool && !music) sb.append(sep).append(mc.getFps()).append(" FPS");
        if (wm.s("time").bool) sb.append(sep).append(java.time.LocalTime.now().withNano(0).toString().substring(0, 5));
        String b = "", c = sb.toString(); sep = "";
        int w = 12 + tr.width(dev.mog.client.core.Gx.c(a + sep + b + sep + c)) + 10, h = 16, x = 0, y = 0;
        int[] pp = dev.mog.client.core.HudLayout.pos("watermark", Math.round((w + 4) * S), Math.round(h * S));
        dev.mog.client.core.HudLayout.wmX = pp[0]; dev.mog.client.core.HudLayout.wmY = pp[1]; dev.mog.client.core.HudLayout.wmW = (w + 4) * S; dev.mog.client.core.HudLayout.wmH = h * S;
        var m = g.pose();
        m.pushMatrix(); m.translate(pp[0], pp[1]); m.scale(S, S);
        Ui.round(g, x, y, w + 4, h, 0xE0111116);
        Ui.crown(g, x + 5, y + 4, 1);
        int tx = x + 16;
        g.text(tr, dev.mog.client.core.Gx.c(a), tx, y + 4, 0xFFE9DDFF, false); tx += tr.width(dev.mog.client.core.Gx.c(a));
        g.text(tr, dev.mog.client.core.Gx.c(sep), tx, y + 4, 0xFF7C6A9E, false); tx += tr.width(dev.mog.client.core.Gx.c(sep));
        g.text(tr, dev.mog.client.core.Gx.c(b), tx, y + 4, 0xFFFFFFFF, false); tx += tr.width(dev.mog.client.core.Gx.c(b));
        g.text(tr, dev.mog.client.core.Gx.c(sep), tx, y + 4, 0xFF7C6A9E, false); tx += tr.width(dev.mog.client.core.Gx.c(sep));
        g.text(tr, dev.mog.client.core.Gx.c(c), tx, y + 4, 0xFFFFFFFF, false);
        m.popMatrix();
    }

    private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

    private static void armor(GuiGraphicsExtractor g, LocalPlayer p) {
        int n = 0; for (EquipmentSlot slot : SLOTS) if (!p.getItemBySlot(slot).isEmpty()) n++;
        if (n == 0) return;
        int[] pp = dev.mog.client.core.HudLayout.pos("armor", n * 18, 19);
        int x = pp[0], y = pp[1];
        for (EquipmentSlot slot : SLOTS) {
            ItemStack st = p.getItemBySlot(slot);
            if (st.isEmpty()) continue;
            g.item(st, x, y);
            if (st.isDamageableItem() && st.getMaxDamage() > 0) {
                float k = 1f - (float) st.getDamageValue() / st.getMaxDamage();
                int col = k > 0.6f ? 0xFF4ADE80 : k > 0.3f ? 0xFFFACC15 : 0xFFF43F5E;
                g.fill(x + 1, y + 17, x + 15, y + 19, 0xFF000000);
                g.fill(x + 1, y + 17, x + 1 + Math.round(14 * k), y + 18, col);
            }
            x += 18;
        }
    }

    private static void inventory(GuiGraphicsExtractor g, Minecraft mc, LocalPlayer p) {
        if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> && !dev.mog.client.core.HudLayout.editing) return;
        int cell = 18, cols = 9;
        var inv0 = p.getInventory(); boolean any = false; for (int q = 0; q < 27 && !any; q++) any = !inv0.getItem(9 + q).isEmpty();
        if (!any) return; // пустой инвентарь — плашку не показываем
        int[] pp = dev.mog.client.core.HudLayout.pos("inventory", Math.round((cols * cell + 8) * S), Math.round((3 * cell + 8) * S));
        var m = g.pose();
        m.pushMatrix(); m.translate(pp[0] + 4 * S, pp[1] + 4 * S); m.scale(S, S);
        Ui.round(g, -4, -4, cols * cell + 8, 3 * cell + 8, 0xE0111116);
        var inv = p.getInventory();
        for (int i = 0; i < 27; i++) {
            ItemStack st = inv.getItem(9 + i);
            int x = (i % cols) * cell, y = (i / cols) * cell;
            g.fill(x, y, x + 16, y + 16, 0x14FFFFFF);
            if (!st.isEmpty()) { g.item(st, x, y); g.itemDecorations(mc.font, st, x, y); }
        }
        m.popMatrix();
    }
}
