package dev.mog.client;

import net.minecraft.class_1304;
import net.minecraft.class_1799;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_640;
import net.minecraft.class_746;
import net.minecraft.class_9779;

/** Плашка «MogLauncher / пинг / FPS», броня с прочностью и инвентарь на экране. */
public final class MogHud {
    private MogHud() {}

    public static void render(class_332 g, class_9779 tick) {
        class_310 mc = class_310.method_1551();
        if (mc.field_1690.field_1842 || mc.field_1724 == null) return; // F1 — HUD скрыт
        // пока открыт сундук/меню сервера, HUD не рисуем: иначе предметы из HUD (уменьшенные)
        // попадают в общий кэш предметов, и головы/сферы в слотах съезжают в левый нижний угол
        if (mc.field_1755 instanceof net.minecraft.class_465<?> && !dev.mog.client.core.HudLayout.editing) return;
        dev.mog.client.core.Gx gx = new dev.mog.client.core.Gx(g);
        MogMarkers.render(g);
        dev.mog.client.core.Waypoints.render(gx);
        // весь HUD в одном размере — «Размер HUD» в меню (по умолчанию мельче, чтобы не мешал PvP)
        float K = dev.mog.client.core.HudLayout.K = (float) dev.mog.client.core.Modules.hudScale();
        gx.k = K;
        dev.mog.client.core.HudLayout.begin(gx.w(), gx.h());
        gx.push(K);
        if (MogSettings.watermark) watermark(g, mc);
        if (MogSettings.armor) armor(g, mc, mc.field_1724);
        if (MogSettings.inventory) inventory(g, mc, mc.field_1724);
        if (MogSettings.teammates) teammates(g, mc);
        dev.mog.client.core.Features.render(gx);
        gx.pop();
    }

    /** Тиммейты слева: голова, ник, здоровье, броня и предметы в руках с прочностью. */
    private static void teammates(class_332 g, class_310 mc) {
        var list = MogTeam.mates(mc, 4);
        if (list.isEmpty()) return;
        var tr = mc.field_1772;
        int rowH = 23, w = 118;
        int fullH = 18 + list.size() * rowH;
        int[] pp = dev.mog.client.core.HudLayout.pos("teammates", Math.round(w * S), Math.round(fullH * S));
        var m = g.method_51448();
        m.pushMatrix(); m.translate(pp[0], pp[1]); m.scale(S, S);
        Ui.round(g, 0, 0, w, fullH, 0xE0111116);
        Ui.round(g, 7, 6, 3, 11, 0xFF7C5CFF);
        g.method_51439(tr, dev.mog.client.core.Gx.c("Тиммейты"), 14, 7, 0xFFE9E7F2, false);
        g.method_25294(7, 19, w - 7, 20, 0x18FFFFFF);
        int y = 22;
        for (var p : list) {
            net.minecraft.class_7532.method_52722(g, p.method_52814(), 6, y + 2, 12);
            g.method_51439(tr, dev.mog.client.core.Gx.c(p.method_5820()), 22, y + 2, 0xFFFFFFFF, false);
            float hp = p.method_6032() + p.method_6067(), max = Math.max(1f, p.method_6063());
            String hs = Math.round(hp) + "❤";
            g.method_51439(tr, dev.mog.client.core.Gx.c(hs), w - 6 - tr.method_27525(dev.mog.client.core.Gx.c(hs)), y + 2, hp / max > 0.5f ? 0xFF4ADE80 : hp / max > 0.25f ? 0xFFFACC15 : 0xFFF43F5E, false);
            g.method_25294(22, y + 11, w - 6, y + 12, 0x40FFFFFF);
            g.method_25294(22, y + 11, 22 + Math.round((w - 28) * Math.min(1f, hp / max)), y + 12, 0xFFF43F5E);
            int bx = 22, by = y + 12;
            class_1304[] gear = { class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166, class_1304.field_6173, class_1304.field_6171 };
            for (class_1304 s : gear) {
                class_1799 st = p.method_6118(s);
                if (!st.method_7960()) {
                    m.pushMatrix(); m.translate(bx, by); m.scale(0.6f, 0.6f); g.method_51427(st, 0, 0); m.popMatrix();
                    if (st.method_7963() && st.method_7936() > 0) {
                        float k = 1f - (float) st.method_7919() / st.method_7936();
                        int col = k > 0.6f ? 0xFF4ADE80 : k > 0.3f ? 0xFFFACC15 : 0xFFF43F5E;
                        g.method_25294(bx, by + 10, bx + Math.round(9 * k), by + 11, col);
                    }
                }
                bx += 12;
                if (s == class_1304.field_6166) bx += 4;
            }
            y += rowH;
        }
        m.popMatrix();
    }

    private static void watermark(class_332 g, class_310 mc) {
        var tr = mc.field_1772;
        int ping = 0;
        if (mc.method_1562() != null) {
            class_640 e = mc.method_1562().method_2871(mc.field_1724.method_5667());
            if (e != null) ping = e.method_2959();
        }
        String a = "MogLauncher", sep = "  /  ";
        var wm = dev.mog.client.core.Modules.get("watermark");
        StringBuilder sb = new StringBuilder();
        boolean music = dev.mog.client.core.Bridge.connected && dev.mog.client.core.Bridge.musicHas && dev.mog.client.core.Modules.on("launcher_music") && dev.mog.client.core.Modules.get("launcher_music").s("hud").bool;
        if (wm.s("ping").bool && !music) sb.append(sep).append(ping).append(" ms");
        if (wm.s("fps").bool && !music) sb.append(sep).append(mc.method_47599()).append(" FPS");
        if (wm.s("time").bool) sb.append(sep).append(java.time.LocalTime.now().withNano(0).toString().substring(0, 5));
        String b = "", c = sb.toString(); sep = "";
        int w = 12 + tr.method_27525(dev.mog.client.core.Gx.c(a + sep + b + sep + c)) + 10;
        int h = 16, x = 0, y = 0;
        int[] pp = dev.mog.client.core.HudLayout.pos("watermark", Math.round((w + 4) * S), Math.round(h * S));
        dev.mog.client.core.HudLayout.wmX = pp[0]; dev.mog.client.core.HudLayout.wmY = pp[1]; dev.mog.client.core.HudLayout.wmW = (w + 4) * S; dev.mog.client.core.HudLayout.wmH = h * S;
        var m = g.method_51448();
        m.pushMatrix();
        m.translate(pp[0], pp[1]);
        m.scale(S, S);
        Ui.round(g, x, y, w + 4, h, 0xE0111116);
        Ui.crown(g, x + 5, y + 4, 1);
        int tx = x + 16;
        g.method_51439(tr, dev.mog.client.core.Gx.c(a), tx, y + 4, 0xFFE9DDFF, false); tx += tr.method_27525(dev.mog.client.core.Gx.c(a));
        g.method_51439(tr, dev.mog.client.core.Gx.c(sep), tx, y + 4, 0xFF7C6A9E, false); tx += tr.method_27525(dev.mog.client.core.Gx.c(sep));
        g.method_51439(tr, dev.mog.client.core.Gx.c(b), tx, y + 4, 0xFFFFFFFF, false); tx += tr.method_27525(dev.mog.client.core.Gx.c(b));
        g.method_51439(tr, dev.mog.client.core.Gx.c(sep), tx, y + 4, 0xFF7C6A9E, false); tx += tr.method_27525(dev.mog.client.core.Gx.c(sep));
        g.method_51439(tr, dev.mog.client.core.Gx.c(c), tx, y + 4, 0xFFFFFFFF, false);
        m.popMatrix();
    }

    /** Масштаб плашки и инвентаря (в 1.5 раза меньше обычного). */
    private static final float S = 1f / 1.5f;

    private static final class_1304[] SLOTS = { class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166 };

    /** Броня справа от хотбара с полосками прочности. */
    private static void armor(class_332 g, class_310 mc, class_746 p) {
        int n = 0; for (class_1304 slot : SLOTS) if (!p.method_6118(slot).method_7960()) n++;
        if (n == 0) return;
        int[] pp = dev.mog.client.core.HudLayout.pos("armor", n * 18, 19);
        int x = pp[0], y = pp[1];
        for (class_1304 slot : SLOTS) {
            class_1799 st = p.method_6118(slot);
            if (st.method_7960()) continue;
            g.method_51427(st, x, y);
            if (st.method_7963() && st.method_7936() > 0) {
                float k = 1f - (float) st.method_7919() / st.method_7936();
                int col = k > 0.6f ? 0xFF4ADE80 : k > 0.3f ? 0xFFFACC15 : 0xFFF43F5E;
                g.method_25294(x + 1, y + 17, x + 15, y + 19, 0xFF000000);
                g.method_25294(x + 1, y + 17, x + 1 + Math.round(14 * k), y + 18, col);
            }
            x += 18;
        }
    }

    /** Инвентарь (3 ряда) в центре экрана — правее и ниже прицела. */
    private static void inventory(class_332 g, class_310 mc, class_746 p) {
        if (mc.field_1755 instanceof net.minecraft.class_465<?> && !dev.mog.client.core.HudLayout.editing) return;
        int cell = 18, cols = 9, x0 = 0, y0 = 0;
        var inv0 = p.method_31548(); boolean any = false; for (int q = 0; q < 27 && !any; q++) any = !inv0.method_5438(9 + q).method_7960();
        if (!any) return; // пустой инвентарь — плашку не показываем
        int[] pp = dev.mog.client.core.HudLayout.pos("inventory", Math.round((cols * cell + 8) * S), Math.round((3 * cell + 8) * S));
        var m = g.method_51448();
        m.pushMatrix();
        m.translate(pp[0] + 4 * S, pp[1] + 4 * S);
        m.scale(S, S);
        Ui.round(g, x0 - 4, y0 - 4, cols * cell + 8, 3 * cell + 8, 0xE0111116);
        var inv = p.method_31548();
        for (int i = 0; i < 27; i++) {
            class_1799 st = inv.method_5438(9 + i);
            int x = x0 + (i % cols) * cell, y = y0 + (i / cols) * cell;
            g.method_25294(x, y, x + 16, y + 16, 0x14FFFFFF);
            if (!st.method_7960()) {
                g.method_51427(st, x, y);
                g.method_51431(mc.field_1772, st, x, y);
            }
        }
        m.popMatrix();
    }
}
