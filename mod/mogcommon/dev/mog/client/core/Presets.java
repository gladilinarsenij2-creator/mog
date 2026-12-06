package dev.mog.client.core;

/** «Готовый стиль»: ноль настроек — один клик, и всё включено и настроено. */
public final class Presets {
    private Presets() {}
    public static final String[] NAMES = { "Зима", "Космос", "Неон", "Огонь", "Минимал (чистый PvP)" };

    private static void on(String id, boolean v) { try { Modules.get(id).set(v); } catch (Throwable ignored) {} }
    private static void mode(String id, String s, int v) { try { Modules.get(id).s(s).mode = v; } catch (Throwable ignored) {} }
    private static void num(String id, String s, double v) { try { Modules.get(id).s(s).num = v; } catch (Throwable ignored) {} }

    public static void tick() {
        try {
            Module m = Modules.get("style_presets");
            if (!m.on()) return;
            apply(m.s("style").mode);
            m.set(false);
            Mc.notify("Стиль «" + NAMES[m.s("style").mode] + "» включён");
        } catch (Throwable ignored) {}
    }

    public static void apply(int p) {
        switch (p) {
            case 0 -> { // зима
                on("weather", true); mode("weather", "mode", 5); num("weather", "frost", 80);
                on("sky", true); mode("sky", "color", 4);
                on("client_color", true); mode("client_color", "color", 2);
                on("world_particles", true); mode("world_particles", "type", 1); num("world_particles", "amount", 5);
                on("jump_circles", true); mode("jump_circles", "style", 2);
                on("kill_effect", true); mode("kill_effect", "type", 4);
                on("item_skins", true); mode("item_skins", "sword_art", 2);
                on("hand_glow", true); mode("hand_glow", "color", 6);
                on("trails", true); mode("trails", "type", 4);
            }
            case 1 -> { // космос
                on("sky", true); mode("sky", "color", 5);
                on("client_color", true); mode("client_color", "color", 0);
                on("world_particles", true); mode("world_particles", "type", 3); num("world_particles", "amount", 6);
                on("weather", false);
                on("kill_effect", true); mode("kill_effect", "type", 5);
                on("china_hat", true); mode("china_hat", "style", 1);
                on("hand_glow", true); mode("hand_glow", "color", 8);
                on("target_ring", true); mode("target_ring", "style", 3);
            }
            case 2 -> { // неон
                on("sky", true); mode("sky", "color", 1);
                on("client_color", true); mode("client_color", "color", 1);
                on("hand_glow", true); mode("hand_glow", "color", 9);
                on("target_ring", true); mode("target_ring", "style", 1);
                on("trails", true); mode("trails", "type", 4);
                on("jump_circles", true); mode("jump_circles", "style", 0);
                on("item_skins", true); mode("item_skins", "sword", 7);
                on("motion_blur", true); num("motion_blur", "strength", 35);
            }
            case 3 -> { // огонь
                on("sky", true); mode("sky", "color", 2);
                on("client_color", true); mode("client_color", "color", 3);
                on("item_skins", true); mode("item_skins", "sword_art", 0); mode("item_skins", "sword", 1); mode("item_skins", "totem", 1);
                on("hand_glow", true); mode("hand_glow", "color", 3);
                on("kill_effect", true); mode("kill_effect", "type", 6);
                on("trails", true); mode("trails", "type", 1);
                on("world_particles", false);
            }
            default -> { // минимал: только полезное, без лишних эффектов
                for (String id : new String[] { "weather", "world_particles", "trails", "china_hat", "motion_blur", "hand_glow", "jump_circles" }) on(id, false);
                on("target_ring", true); mode("target_ring", "style", 0);
                on("kill_effect", false);
                on("hud_style", true); num("hud_style", "alpha", 70);
            }
        }
        try { Modules.save(); } catch (Throwable ignored) {}
    }
}
