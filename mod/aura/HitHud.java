package dev.mog.client.core;

import java.util.Arrays;

final class HitHud {
    private static void extend(Setting setting, String... extra) {
        int old = setting.modes.length;
        String[] next = Arrays.copyOf(setting.modes, old + extra.length);
        System.arraycopy(extra, 0, next, old, extra.length);
        setting.modes = next;
    }

    static String count(int active, int total, int category) {
        return category == -2 ? Integer.toString(total) : active + "/" + total;
    }

    static void register() {
        ReviewFx.register();
        Modules.get("armor_hud").add(Setting.bool("vertical", "Столбец с процентами", false));
        extend(Modules.get("hud_style").s("look"), "Графит");
        Module target = Modules.get("target_hud");
        extend(target.s("style"), "Компактный", "Графит", "Стекло", "Линия", "Мини", "Закат", "Лес", "Моно", "Спектр");
        target.add(Setting.mode("accent", "Акцент новых стилей", 1, "Лайм", "Лёд", "Сирень", "Коралл", "Золото"))
              .add(Setting.bool("distance", "Расстояние", true))
              .add(Setting.bool("animate", "Плавное появление", true))
              .add(Setting.num("opacity", "Фон цели (%)", 90, 0, 100, 1));
    }

    static void handles(Gx g, int x, int y, int width, int height) {
        int color = 0xC078E2F0;
        for (int i = 0; i < 4; i++) {
            int px = (i & 1) == 0 ? x - 2 : x + width + 1;
            int py = i < 2 ? y - 2 : y + height + 1;
            int dx = (i & 1) == 0 ? 4 : -4, dy = i < 2 ? 4 : -4;
            g.fill(Math.min(px, px + dx), py, Math.max(px, px + dx) + 1, py + 1, color);
            g.fill(px, Math.min(py, py + dy), px + 1, Math.max(py, py + dy) + 1, color);
        }
    }

    static boolean target(Gx g, Object recent, long hitAt) {
        Module module = Modules.get("target_hud");
        if (module.s("style").mode == 1) return false;
        Object entity = Mc.lookedAt();
        if (entity == null || !Mc.alive(entity)) {
            entity = recent != null && System.currentTimeMillis() - hitAt < module.s("hold").num * 1000
                && Mc.alive(recent) ? recent : null;
        }
        TargetCard.render(g, module, entity);
        return true;
    }

    static boolean card(Gx g, int x, int y, int w, int h) {
        if (Plates.look() != 3) return false;
        int alpha = Plates.bg() >>> 24;
        if (alpha == 0) return true;
        boolean rim = Plates.border() && w > 3 && h > 3;
        if (rim) g.round(x, y, w, h, ((alpha / 4) << 24) | 0x9EBECC);
        int inset = rim ? 1 : 0;
        g.round(x + inset, y + inset, w - inset * 2, h - inset * 2, (alpha << 24) | 0x101923);
        return true;
    }

    static boolean armor(Gx g) {
        if (!Modules.get("armor_hud").s("vertical").bool) return false;
        Object player = Mc.player();
        if (player == null) return true;
        Object[] items = new Object[4];
        int count = 0;
        for (int i = 0; i < 4; i++) {
            Object item = Mc.entityArmor(player, i);
            if (item != null && !Mc.empty(item)) items[count++] = item;
        }
        if (count == 0) return true;
        int[] pos = HudLayout.pos("armor", 58, count * 24 - 2);
        int x = pos[0], y = pos[1];
        for (int i = 0; i < count; i++, y += 24) {
            Plates.card(g, x, y, 58, 22);
            g.item(items[i], x + 3, y + 3);
            float value = Mc.durability(items[i]);
            if (value < 0) continue;
            int color = value < .25f ? 0xFFFF817B : 0xFF78E2F0;
            String text = Math.round(value * 100) + "%";
            g.text(text, x + 53 - g.width(text), y + 5, 0xFFF2F7FB);
            g.fill(x + 22, y + 16, x + 53, y + 18, 0xFF394857);
            g.fill(x + 22, y + 16, x + 22 + Math.round(31 * value), y + 18, color);
        }
        return true;
    }
}
