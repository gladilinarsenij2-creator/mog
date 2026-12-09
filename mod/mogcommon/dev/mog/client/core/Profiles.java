package dev.mog.client.core;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Встроенные визуальные профили. Каждый — набор ключей поверх текущих настроек (те же ключи, что в файлах конфигов):
 * «модуль.on», «модуль.настройка» и «hud.плашка» (якорь, сдвиг, размер). Только существующие модули и настройки.
 * Применение не трогает пользовательские профили; сохранить результат — отдельная кнопка «Сохранить как мой».
 */
public final class Profiles {
    private Profiles() {}
    public record Builtin(String name, String tagline, Properties keys) {}

    private static final class B {
        final Properties p = new Properties();
        B on(String id, boolean v) { p.setProperty(id + ".on", "" + v); return this; }
        B set(String id, String s, Object v) { p.setProperty(id + "." + s, "" + v); return this; }
        /** Плашка в стопке у края/угла (без своего места): якорь + размер. */
        B stack(String el, String anchor, double scale) { p.setProperty("hud." + el, anchor + ",0,0," + (float) scale + ",-"); return this; }
        /** Плашка с отступом от якоря (центр, низ по центру, верх по центру). */
        B at(String el, String anchor, int dx, int dy, double scale) { p.setProperty("hud." + el, anchor + "," + dx + "," + dy + "," + (float) scale + ",-"); return this; }
        /** Общий вид HUD: масштаб, непрозрачность, рамка, отступ, интервал, акцент. */
        B look(double scale, int alpha, boolean border, int margin, int gap, int accent) {
            on("hud_size", true).set("hud_size", "scale", scale);
            on("hud_style", true).set("hud_style", "alpha", alpha).set("hud_style", "border", border).set("hud_style", "margin", margin).set("hud_style", "gap", gap);
            return on("client_color", true).set("client_color", "color", accent);
        }
        B fx(boolean v, String... ids) { for (String id : ids) on(id, v); return this; }
    }

    // цвета «Цвета клиента»: 0 фиолетовый, 1 розовый, 2 голубой, 3 красный, 4 зелёный, 5 оранжевый, 6 белый
    public static final Builtin[] ALL = {
        new Builtin("Clean PvP", "Ничего лишнего: мелкий HUD, без эффектов мира, чёткий прицел",
            new B().look(0.70, 60, false, 4, 2, 6).fx(false, "weather", "world_particles", "trails", "china_hat", "motion_blur", "jump_circles", "module_list", "session_stats", "keystrokes", "coords_hud")
                .on("crosshair", true).on("block_overlay", true).set("block_overlay", "color", 1).set("block_overlay", "fill", 8)
                .on("watermark", true).set("watermark", "ping", true).set("watermark", "fps", true).set("watermark", "time", false)
                .on("target_hud", true).set("target_hud", "style", 1).on("potions", true).set("potions", "head", false)
                .stack("potions", "ML", 0.9).at("cooldowns_hud", "C", 120, -112, 0.9).p),
        new Builtin("Dark Violet", "Фирменный фиолетовый: плотные плашки с рамкой, фиолетовое небо и лента-след",
            new B().look(0.80, 92, true, 6, 4, 0).on("sky", true).set("sky", "color", 0)
                .on("trails", true).set("trails", "type", 4).on("jump_circles", true).set("jump_circles", "style", 0)
                .on("block_overlay", true).set("block_overlay", "color", 0).set("block_overlay", "fill", 22)
                .on("target_ring", true).set("target_ring", "color", 3).on("potions", true).set("potions", "head", true).p),
        new Builtin("Cyan Focus", "Голубой акцент, весь HUD справа сверху — центр экрана свободен",
            new B().look(0.75, 80, true, 6, 3, 2).on("sky", true).set("sky", "color", 4)
                .on("block_overlay", true).set("block_overlay", "color", 3).set("block_overlay", "fill", 14)
                .on("jump_circles", true).set("jump_circles", "color", 1).on("target_ring", true).set("target_ring", "color", 2)
                .stack("potions", "TR", 1.0).stack("cooldowns_hud", "TR", 1.0).stack("teammates", "TR", 1.0).fx(false, "module_list").p),
        new Builtin("Amber Classic", "Тёплый оранжевый, классическая карточка цели, время в водяном знаке, закатное небо",
            new B().look(0.85, 88, true, 6, 4, 5).on("sky", true).set("sky", "color", 2)
                .on("target_hud", true).set("target_hud", "style", 1).on("watermark", true).set("watermark", "time", true)
                .on("trails", true).set("trails", "type", 0).on("world_particles", true).set("world_particles", "type", 0).set("world_particles", "amount", 3)
                .stack("potions", "ML", 1.0).stack("keystrokes", "BL", 1.0).on("keystrokes", true).p),
        new Builtin("Crimson Contrast", "Красный акцент, непрозрачные плашки, яркие удары и предупреждение о здоровье",
            new B().look(0.85, 100, true, 6, 4, 3).on("hit_color", true).set("hit_color", "color", 3)
                .on("low_hp", true).set("low_hp", "hp", 5).on("block_overlay", true).set("block_overlay", "color", 4).set("block_overlay", "fill", 26)
                .on("target_ring", true).set("target_ring", "style", 2).on("kill_effect", true).on("sky", false).p),
        new Builtin("Frost", "Зима: снегопад и иней на траве, ледяные круги прыжка, бирюзовое небо",
            new B().look(0.80, 75, true, 6, 4, 2).set("hud_style", "look", 2).on("weather", true).set("weather", "mode", 5).set("weather", "frost", 80)
                .on("sky", true).set("sky", "color", 4).on("world_particles", true).set("world_particles", "type", 1).set("world_particles", "amount", 5)
                .on("jump_circles", true).set("jump_circles", "style", 2).set("jump_circles", "color", 1).on("trails", true).set("trails", "type", 2).p),
        new Builtin("Midnight Glass", "Почти прозрачные плашки-стекло, ночное небо и вечер, звёзды вокруг",
            new B().look(0.80, 34, true, 8, 5, 0).set("hud_style", "look", 1).on("sky", true).set("sky", "color", 3)
                .on("time_changer", true).set("time_changer", "hour", 21).on("world_particles", true).set("world_particles", "type", 3).set("world_particles", "amount", 4)
                .on("china_hat", true).set("china_hat", "style", 1).set("china_hat", "alpha", 40).p),
        new Builtin("Compact HUD", "Самый плотный HUD: мелко, без отступов, всё сложено в правый верхний угол",
            new B().look(0.55, 85, false, 2, 1, 0).on("small_chat", true).set("small_chat", "scale", 0.4)
                .on("potions", true).set("potions", "head", false).set("potions", "icons", true)
                .stack("potions", "TR", 0.9).stack("cooldowns_hud", "TR", 0.9).stack("teammates", "TR", 0.9).stack("module_list", "TR", 0.9)
                .stack("players_near", "TR", 0.9).fx(false, "session_stats", "coords_hud", "keystrokes").p),
        new Builtin("Wide HUD", "Крупно и просторно: большие отступы, плашки по обоим краям, координаты и статистика",
            new B().look(1.0, 85, true, 16, 8, 2).on("small_chat", false)
                .on("coords_hud", true).on("session_stats", true).on("keystrokes", true).on("module_list", true).set("module_list", "max", 10)
                .stack("potions", "ML", 1.1).stack("session_stats", "ML", 1.0).stack("coords_hud", "BL", 1.0).stack("keystrokes", "BL", 1.0)
                .stack("module_list", "TR", 1.0).stack("teammates", "MR", 1.0).stack("cooldowns_hud", "MR", 1.0).p),
        new Builtin("Streamer Clean", "Для записи и стрима: ник и сервер скрыты, нет координат и списков, мелкий чат",
            new B().look(0.75, 70, false, 6, 4, 6).on("streamer", false)
                .fx(false, "coords_hud", "players_near", "module_list", "session_stats", "keystrokes").on("small_chat", true).set("small_chat", "scale", 0.45)
                .on("watermark", true).set("watermark", "ping", false).set("watermark", "fps", false).set("watermark", "time", true).p),
        new Builtin("High Contrast", "Максимальная читаемость: белый акцент, непрозрачный фон, толстый контурный прицел",
            new B().look(0.95, 100, true, 6, 5, 6).on("crosshair", true).set("crosshair", "outline", true).set("crosshair", "thickness", 1.5)
                .on("block_overlay", true).set("block_overlay", "color", 1).set("block_overlay", "fill", 40)
                .on("low_hp", true).on("potions", true).set("potions", "head", true).set("potions", "level", true)
                .fx(false, "motion_blur", "world_particles", "weather").p),
        new Builtin("Showcase", "Всё красивое сразу: небо, атмосфера, след, круги, шапка, эффекты и полный HUD",
            new B().look(0.85, 85, true, 8, 5, 1).on("sky", true).set("sky", "color", 5).on("world_particles", true).set("world_particles", "type", 3).set("world_particles", "amount", 6)
                .on("trails", true).set("trails", "type", 4).on("jump_circles", true).set("jump_circles", "style", 3).on("china_hat", true).set("china_hat", "style", 1)
                .on("kill_effect", true).on("totem_effect", true).on("motion_blur", true).set("motion_blur", "strength", 25)
                .on("module_list", true).on("session_stats", true).on("watermark", true).set("watermark", "time", true)
                .stack("module_list", "TR", 1.0).stack("session_stats", "ML", 1.0).p),
        // PvP-визуалы — подборки по мотивам популярных визуальных модов (Target ESP, Jump Circles, Trails, China Hat). Только внешний вид, ничего не меняет в бою.
        new Builtin("PvP Неон", "Призраки вокруг цели, плазменный след, круги-лотосы, космическое небо и нимб",
            new B().look(0.80, 85, true, 6, 4, 0).on("target_ring", true).set("target_ring", "style", 3).set("target_ring", "color", 3)
                .on("trails", true).set("trails", "type", 7).set("trails", "client_color", false).set("trails", "color1", 0).set("trails", "second", true).set("trails", "color2", 1)
                .on("jump_circles", true).set("jump_circles", "style", 3).set("jump_circles", "color", 3)
                .on("hit_color", true).set("hit_color", "color", 0).on("block_overlay", true).set("block_overlay", "color", 0).set("block_overlay", "fill", 18)
                .on("hand_glow", true).set("hand_glow", "color", 0).on("china_hat", true).set("china_hat", "style", 1).set("china_hat", "alpha", 45)
                .on("sky", true).set("sky", "color", 5).p),
        new Builtin("PvP Лёд", "Голубой круг у цели, ледяные кристаллы за спиной, иней от прыжков, бирюзовое небо",
            new B().look(0.78, 80, true, 6, 4, 2).on("target_ring", true).set("target_ring", "style", 2).set("target_ring", "color", 2)
                .on("trails", true).set("trails", "type", 5).set("trails", "client_color", false).set("trails", "color1", 2).set("trails", "second", true).set("trails", "color2", 6)
                .on("jump_circles", true).set("jump_circles", "style", 1).set("jump_circles", "color", 1)
                .on("hit_color", true).set("hit_color", "color", 2).on("block_overlay", true).set("block_overlay", "color", 3).set("block_overlay", "fill", 14)
                .on("hand_glow", true).set("hand_glow", "color", 6).on("sky", true).set("sky", "color", 4).p),
        new Builtin("PvP Закат", "Радужные уголки на цели, аврора из оранжевого в розовый, закатное небо, тёплые удары",
            new B().look(0.82, 88, true, 6, 4, 5).on("target_ring", true).set("target_ring", "style", 2).set("target_ring", "color", 1)
                .on("trails", true).set("trails", "type", 6).set("trails", "client_color", false).set("trails", "color1", 5).set("trails", "second", true).set("trails", "color2", 1)
                .on("jump_circles", true).set("jump_circles", "style", 0).set("jump_circles", "color", 0)
                .on("hit_color", true).set("hit_color", "color", 5).on("block_overlay", true).set("block_overlay", "color", 2).set("block_overlay", "fill", 16)
                .on("hand_glow", true).set("hand_glow", "color", 3).on("sky", true).set("sky", "color", 2).p),
        new Builtin("PvP Кровь", "Красная лента-след, красный контур меча, частицы от прыжков, тревога при низком здоровье",
            new B().look(0.80, 95, true, 6, 4, 3).on("target_ring", true).set("target_ring", "style", 3).set("target_ring", "color", 0)
                .on("trails", true).set("trails", "type", 4).set("trails", "client_color", false).set("trails", "color1", 3).set("trails", "second", false)
                .on("jump_circles", true).set("jump_circles", "style", 4).set("jump_circles", "color", 2)
                .on("hit_color", true).set("hit_color", "color", 3).on("low_hp", true).set("low_hp", "hp", 6)
                .on("block_overlay", true).set("block_overlay", "color", 4).set("block_overlay", "fill", 20)
                .on("hand_glow", true).set("hand_glow", "color", 2).on("sky", false).p),
        new Builtin("PvP Звёзды", "Ночное небо со звёздами, звёздный след, снежинки от прыжков, фиолетовый круг у цели и шапка",
            new B().look(0.78, 85, true, 6, 4, 0).on("target_ring", true).set("target_ring", "style", 2).set("target_ring", "color", 3)
                .on("trails", true).set("trails", "type", 0).on("jump_circles", true).set("jump_circles", "style", 2).set("jump_circles", "color", 2)
                .on("world_particles", true).set("world_particles", "type", 3).set("world_particles", "amount", 4)
                .on("china_hat", true).set("china_hat", "style", 0).set("china_hat", "alpha", 55)
                .on("hand_glow", true).set("hand_glow", "color", 8).on("sky", true).set("sky", "color", 3).p)
    };

    /** Применить встроенный профиль поверх текущих настроек (пользовательские профили не меняются). */
    public static void apply(int i) {
        Modules.applyPartial(ALL[i].keys());
        Mc.notify("Профиль «" + ALL[i].name() + "» применён. Чтобы сохранить — «Сохранить как мой»");
    }

    /** Значение ключа в профиле или текущее (для предпросмотра). */
    private static Properties cur; private static long curAt;
    private static Properties current() { long now = System.currentTimeMillis(); if (cur == null || now - curAt > 500) { cur = Modules.snapshot(); curAt = now; } return cur; }
    public static String value(Properties prof, String key) {
        String v = prof.getProperty(key);
        return v != null ? v : current().getProperty(key, "");
    }
    /** Короткое описание профиля: главные цифры. */
    public static Map<String, String> summary(Properties prof) {
        Map<String, String> m = new LinkedHashMap<>();
        java.util.function.Function<String, String> g = k -> value(prof, k);
        try { m.put("Масштаб HUD", String.format(java.util.Locale.ROOT, "%.2f×", Double.parseDouble(g.apply("hud_size.scale")))); } catch (Exception ignored) {}
        try { m.put("Непрозрачность", (int) Double.parseDouble(g.apply("hud_style.alpha")) + " %"); } catch (Exception ignored) {}
        try { m.put("Отступ / интервал", (int) Double.parseDouble(g.apply("hud_style.margin")) + " / " + (int) Double.parseDouble(g.apply("hud_style.gap"))); } catch (Exception ignored) {}
        try { m.put("Рамка", Boolean.parseBoolean(g.apply("hud_style.border")) ? "есть" : "нет"); } catch (Exception ignored) {}
        try { m.put("Акцент", Modules.get("client_color").s("color").modes[Integer.parseInt(g.apply("client_color.color"))]); } catch (Exception ignored) {}
        int on = 0, total = 0;
        for (Module x : Modules.ALL) { if (x.action != null) continue; total++; if (Boolean.parseBoolean(g.apply(x.id + ".on"))) on++; }
        m.put("Модулей включено", on + " из " + total);
        return m;
    }
}
