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
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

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
    private static final Map<String, ClientAsset.Texture> textures = new HashMap<>();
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
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getScoreboardName().equalsIgnoreCase(name)) return new String[] { myCape, myHat, myBack, myNeck, myPet };
        return others.get(name.toLowerCase(Locale.ROOT));
    }

    /** Текстура плаща игрока или null. */
    public static ClientAsset.Texture capeFor(String name) {
        String[] c = of(name);
        if (c == null || c[0].equals("none")) return null;
        return textures.computeIfAbsent(c[0], id -> new ClientAsset.ResourceTexture(
            Identifier.fromNamespaceAndPath("moglauncher", "cape/" + id), Identifier.fromNamespaceAndPath("moglauncher", "textures/cape/" + id + ".png")));
    }

    /** Пришла косметика друга. */
    public static void receive(String who, String cape, String hat, String back, String neck, String pet) {
        String n = who.toLowerCase(Locale.ROOT);
        others.put(n, new String[] { valid(cape, CAPES), valid(hat, HATS), valid(back == null ? "none" : back, BACKS), valid(neck == null ? "none" : neck, NECKS), valid(pet == null ? "none" : pet, PETS) });
        if (!sentTo.contains(n)) send(who); // отвечаем своей, чтобы друг тоже видел нашу
    }

    private static void send(String who) {
        if (!dev.mog.client.core.SkinShare.okTo(who)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) return;
        sentTo.add(who.toLowerCase(Locale.ROOT));
        mc.getConnection().sendCommand("msg " + who + " " + MogMarkers.TAG + "C " + myCape + " " + myHat + " " + myBack + " " + myNeck + " " + myPet);
    }

    /** Раз в пару секунд: новым друзьям в Tab отправляем свою косметику (по одному сообщению за раз). */
    public static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (now < nextScan || mc.player == null || mc.getConnection() == null) return;
        nextScan = now + 2500;
        String me = mc.player.getScoreboardName();
        for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
            String n = info.getProfile().name(), l = n.toLowerCase(Locale.ROOT);
            if (n.equalsIgnoreCase(me) || sentTo.contains(l)) continue;
            if (MogMarkers.mogUsers.contains(l)) { send(n); return; }
        }
    }

    // ---------------- 3D-косметика из Blender ----------------
    public static void renderHats(LevelRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 c = ctx.levelState().cameraRenderState.pos;
        double t = (System.currentTimeMillis() % 600000L) / 1000.0;
        java.util.List<Object[]> todo = new java.util.ArrayList<>();
        for (AbstractClientPlayer p : mc.level.players()) {
            String[] cs = of(p.getScoreboardName());
            if (cs == null || p.isInvisible()) continue;
            if (p == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
            Vec3 pos = p.getPosition(pt);
            float body = p.yBodyRotO + (p.yBodyRot - p.yBodyRotO) * pt, head = p.yHeadRotO + (p.yHeadRot - p.yHeadRotO) * pt, pitch = p.getViewXRot(pt);
            for (String id : new String[] { cs[1], cs.length > 2 ? cs[2] : "none" })
                if (!id.equals("none")) todo.add(new Object[] { id, pos.x - c.x, pos.y - c.y, pos.z - c.z, (double) p.getEyeHeight(), body, head, pitch });
        }
        if (todo.isEmpty()) return;
        ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads(), (pose, v) -> {
            for (Object[] d : todo)
                dev.mog.client.core.Models.draw((String) d[0], (double) d[1], (double) d[2], (double) d[3], (double) d[4], (float) d[5], (float) d[6], (float) d[7], t, (q, col) -> {
                    for (int k = 0; k < 4; k++) v.addVertex(pose, q[k * 3], q[k * 3 + 1], q[k * 3 + 2]).setColor(col[k]);
                    for (int k = 3; k >= 0; k--) v.addVertex(pose, q[k * 3], q[k * 3 + 1], q[k * 3 + 2]).setColor(col[k]); // с обеих сторон
                });
        });
    }
}
