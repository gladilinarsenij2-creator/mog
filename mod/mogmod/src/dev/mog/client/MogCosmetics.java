package dev.mog.client;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.class_12079;
import net.minecraft.class_12249;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_4588;
import net.minecraft.class_5498;
import net.minecraft.class_640;
import net.minecraft.class_742;

/**
 * Бесплатная косметика MogLauncher: плащи и украшения над головой.
 * Своего сервера нет — выбор передаётся друзьям с MogLauncher на том же сервере через /msg ([MOG]C плащ шапка).
 */
public final class MogCosmetics {
    private MogCosmetics() {}

    public static final String[] CAPES = { "none", "moglauncher", "galaxy", "flame", "ice", "emerald", "sunset" };
    public static final String[] CAPE_NAMES = { "Нет", "Hit Launcher", "Галактика", "Пламя", "Лёд", "Изумруд", "Закат" };
    public static final String[] HATS = { "none", "cap_black", "cap_white", "cap_grey", "cap_red", "cap_black_back", "cap_white_back", "cap_purple", "crown_ruby", "crown_sapphire", "crown_amethyst", "crown_royal", "crown_royal_violet", "crown_dark", "crown_dark2", "crown_silver", "crown_ice", "crown_fire", "hp_neon", "hp_white", "hp_purple", "hp_star", "hp_star_white", "hp_gamer_red", "hp_gamer_white", "ears_black", "ears_white", "crown3d", "halo3d", "horns", "cat_ears", "china_hat", "witch_hat", "cowboy_hat", "beanie", "mouse_ears", "top_hat" };
    public static final String[] HAT_NAMES = { "Нет", "Чёрная кепка", "Белая кепка", "Серая кепка", "Красная кепка", "Чёрная назад", "Белая назад", "Фиолетовая кепка", "Корона с рубинами", "Корона с сапфирами", "Корона с аметистами", "Королевская корона", "Фиолетовая королевская", "Тёмная корона", "Корона ночи", "Серебряная корона", "Ледяная корона", "Огненная корона", "Наушники неон", "Белые наушники", "Фиолетовые наушники", "Наушники со звездой", "Белые со звездой", "Игровые красные", "Игровые белые", "Ушки чёрные", "Ушки белые", "Корона (гладкая)", "Нимб", "Рожки", "Ушки (гладкие)", "Шляпа", "Ведьма", "Ковбой", "Бини", "Мышь", "Цилиндр" };
    public static final String[] BACKS = { "none", "wings_angel", "wings_black", "wings_fire", "wings_mech", "wings_mech_white", "wings_bat", "wings_dragon", "wings_void", "wings_ice", "cape_void", "bp_black", "bp_white", "bp_red", "bp_purple", "bp_gold", "bp_lava", "bp_medic", "bp_slime", "bp_panda", "tail_fox", "tail_wolf", "angel_wings", "dragon_wings", "bat_wings", "demon_wings", "butterfly_wings", "katana", "backpack" };
    public static final String[] BACK_NAMES = { "Нет", "Крылья ангела", "Чёрные крылья", "Огненные крылья", "Мех-крылья", "Белые мех-крылья", "Крылья мыши", "Крылья дракона", "Крылья бездны", "Ледяные крылья", "Плащ бездны", "Чёрный рюкзак", "Белый рюкзак", "Красный рюкзак", "Рюкзак с короной", "Чёрно-золотой рюкзак", "Лавовый рюкзак", "Аптечка", "Слайм-рюкзак", "Рюкзак-панда", "Хвост лисы", "Хвост волка", "Ангел (гладкие)", "Дракон (гладкие)", "Летучая мышь (гладкие)", "Демон", "Бабочка", "Катана", "Рюкзак (старый)" };
    public static final String[] NECKS = { "none", "scarf_red", "scarf_black", "scarf_long", "bandana_red", "bandana_black", "chain_gold", "chain_silver", "chain_black", "poncho_black", "poncho_white" };
    public static final String[] NECK_NAMES = { "Нет", "Красный шарф", "Чёрный шарф", "Длинный шарф", "Бандана красная", "Бандана чёрная", "Золотая цепь", "Серебряная цепь", "Чётки с крестом", "Чёрная накидка", "Белая накидка" };
    public static final String[] PETS = { "none", "pet_panda", "pet_bear", "pet_penguin", "pet_duck", "pet_frog", "pet_cat", "pet_slime", "pet_dragon", "pet_angel", "pet_devil" };
    public static final String[] PET_NAMES = { "Нет", "Панда", "Мишка", "Король-пингвин", "Утка с цепью", "Король-лягушка", "Белый котик", "Слайм", "Дракончик", "Ангелочек", "Чертёнок" };

    public static String myCape = "moglauncher", myHat = "none", myBack = "none", myNeck = "none", myPet = "none";
    private static final Map<String, String[]> others = new HashMap<>();
    private static final Set<String> sentTo = new HashSet<>();
    private static final Map<String, class_12079.class_12081> textures = new HashMap<>();
    private static long nextScan;

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("moglauncher-cosmetics.properties"); }

    public static void load() {
        try (Reader r = Files.newBufferedReader(file())) {
            Properties p = new Properties(); p.load(r);
            myCape = valid(p.getProperty("cape", myCape), CAPES); myHat = valid(p.getProperty("hat", myHat), HATS); myBack = valid(p.getProperty("back", myBack), BACKS);
            myNeck = valid(p.getProperty("neck", myNeck), NECKS); myPet = valid(p.getProperty("pet", myPet), PETS);
        } catch (Exception ignored) {}
    }

    public static void save() {
        Properties p = new Properties(); p.setProperty("cape", myCape); p.setProperty("hat", myHat); p.setProperty("back", myBack); p.setProperty("neck", myNeck); p.setProperty("pet", myPet);
        try (Writer w = Files.newBufferedWriter(file())) { p.store(w, "MogLauncher cosmetics"); } catch (Exception ignored) {}
        sentTo.clear(); // друзьям отправим новый выбор
    }

    public static String valid(String v, String[] list) {
        if ("crown".equals(v)) v = "crown3d"; if ("halo".equals(v)) v = "halo3d";
        for (String s : list) if (s.equals(v)) return v; return list[0];
    }

    public static void reset() { others.clear(); sentTo.clear(); }

    public static String[] of(String name) {
        class_310 mc = class_310.method_1551();
        if (mc.field_1724 != null && mc.field_1724.method_5820().equalsIgnoreCase(name)) return new String[] { myCape, myHat, myBack, myNeck, myPet };
        return others.get(name.toLowerCase(Locale.ROOT));
    }

    /** Текстура плаща игрока или null. */
    public static class_12079.class_12081 capeFor(String name) {
        String[] c = of(name);
        if (c == null || c[0].equals("none")) return null;
        return textures.computeIfAbsent(c[0], id -> new class_12079.class_10726(
            class_2960.method_60655("moglauncher", "cape/" + id), class_2960.method_60655("moglauncher", "textures/cape/" + id + ".png")));
    }

    /** Пришла косметика друга. */
    public static void receive(String who, String cape, String hat, String back, String neck, String pet) {
        String n = who.toLowerCase(Locale.ROOT);
        others.put(n, new String[] { valid(cape, CAPES), valid(hat, HATS), valid(back == null ? "none" : back, BACKS), valid(neck == null ? "none" : neck, NECKS), valid(pet == null ? "none" : pet, PETS) });
        if (!sentTo.contains(n)) send(who); // отвечаем своей, чтобы друг тоже видел нашу
    }

    private static void send(String who) {
        if (!dev.mog.client.core.SkinShare.okTo(who)) return;
        class_310 mc = class_310.method_1551();
        if (mc.method_1562() == null) return;
        sentTo.add(who.toLowerCase(Locale.ROOT));
        mc.method_1562().method_45730("msg " + who + " " + MogMarkers.TAG + "C " + myCape + " " + myHat + " " + myBack + " " + myNeck + " " + myPet);
    }

    /** Раз в пару секунд: новым друзьям в Tab отправляем свою косметику (по одному сообщению за раз). */
    public static void tick(class_310 mc) {
        long now = System.currentTimeMillis();
        if (now < nextScan || mc.field_1724 == null || mc.method_1562() == null) return;
        nextScan = now + 2500;
        String me = mc.field_1724.method_5820();
        for (class_640 info : mc.method_1562().method_2880()) {
            String n = info.method_2966().name(), l = n.toLowerCase(Locale.ROOT);
            if (n.equalsIgnoreCase(me) || sentTo.contains(l)) continue;
            if (MogMarkers.mogUsers.contains(l)) { send(n); return; }
        }
    }

    // ---------------- 3D-косметика из Blender ----------------
    public static void renderHats(WorldRenderContext ctx) {
        class_310 mc = class_310.method_1551();
        if (mc.field_1687 == null || mc.field_1724 == null) return;
        float pt = mc.method_61966().method_60637(false);
        class_243 c = ctx.worldState().field_63082.field_63078;
        double t = (System.currentTimeMillis() % 600000L) / 1000.0;
        class_4588 v = ctx.consumers().method_73477(class_12249.method_76023());
        var e = ctx.matrices().method_23760();
        for (class_742 p : mc.field_1687.method_18456()) {
            String[] cs = of(p.method_5820());
            if (cs == null || p.method_5767()) continue;
            if (p == mc.field_1724 && mc.field_1690.method_31044() == class_5498.field_26664) continue;
            class_243 pos = p.method_30950(pt);
            float body = p.field_6220 + (p.field_6283 - p.field_6220) * pt, head = p.field_6259 + (p.field_6241 - p.field_6259) * pt, pitch = p.method_5695(pt);
            for (String id : new String[] { cs[1], cs.length > 2 ? cs[2] : "none" }) {
                if (id.equals("none")) continue;
                dev.mog.client.core.Models.draw(id, pos.field_1352 - c.field_1352, pos.field_1351 - c.field_1351, pos.field_1350 - c.field_1350, p.method_5751(), body, head, pitch, t, (q, col) -> {
                    for (int k = 0; k < 4; k++) v.method_56824(e, q[k * 3], q[k * 3 + 1], q[k * 3 + 2]).method_39415(col[k]);
                    for (int k = 3; k >= 0; k--) v.method_56824(e, q[k * 3], q[k * 3 + 1], q[k * 3 + 2]).method_39415(col[k]);
                });
            }
        }
    }
}
