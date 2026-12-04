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
    public static final String[] CAPE_NAMES = { "Нет", "MogLauncher", "Галактика", "Пламя", "Лёд", "Изумруд", "Закат" };
    public static final String[] HATS = { "none", "crown3d", "halo3d", "horns", "cat_ears", "china_hat", "witch_hat", "cowboy_hat", "beanie", "mouse_ears", "top_hat", "cap_red", "cap_black", "cap_back", "cap_propeller", "cap_frog", "cap_cat", "crown_px", "headphones", "viking" };
    public static final String[] HAT_NAMES = { "Нет", "Корона", "Нимб", "Рожки", "Ушки", "Шляпа", "Ведьма", "Ковбой", "Бини", "Мышь", "Цилиндр", "Кепка красная", "Кепка чёрная", "Кепка назад", "Кепка с пропеллером", "Кепка-лягушка", "Кепка-кошка", "Пиксельная корона", "Наушники", "Шлем викинга" };
    public static final String[] BACKS = { "none", "angel_wings", "dragon_wings", "bat_wings", "demon_wings", "butterfly_wings", "katana", "backpack", "wings_px", "sword_px", "pickaxe_px" };
    public static final String[] BACK_NAMES = { "Нет", "Ангел", "Дракон", "Летучая мышь", "Демон", "Бабочка", "Катана", "Рюкзак", "Пиксельные крылья", "Алмазный меч", "Кирка" };

    public static String myCape = "moglauncher", myHat = "none", myBack = "none";
    private static final Map<String, String[]> others = new HashMap<>();
    private static final Set<String> sentTo = new HashSet<>();
    private static final Map<String, ClientAsset.Texture> textures = new HashMap<>();
    private static long nextScan;

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("moglauncher-cosmetics.properties"); }

    public static void load() {
        try (Reader r = Files.newBufferedReader(file())) {
            Properties p = new Properties(); p.load(r);
            myCape = valid(p.getProperty("cape", myCape), CAPES); myHat = valid(p.getProperty("hat", myHat), HATS); myBack = valid(p.getProperty("back", myBack), BACKS);
        } catch (Exception ignored) {}
    }

    public static void save() {
        Properties p = new Properties(); p.setProperty("cape", myCape); p.setProperty("hat", myHat); p.setProperty("back", myBack);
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
        if (mc.player != null && mc.player.getScoreboardName().equalsIgnoreCase(name)) return new String[] { myCape, myHat, myBack };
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
    public static void receive(String who, String cape, String hat, String back) {
        String n = who.toLowerCase(Locale.ROOT);
        others.put(n, new String[] { valid(cape, CAPES), valid(hat, HATS), valid(back == null ? "none" : back, BACKS) });
        if (!sentTo.contains(n)) send(who); // отвечаем своей, чтобы друг тоже видел нашу
    }

    private static void send(String who) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) return;
        sentTo.add(who.toLowerCase(Locale.ROOT));
        mc.getConnection().sendCommand("msg " + who + " " + MogMarkers.TAG + "C " + myCape + " " + myHat + " " + myBack);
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
            if (MogSettings.friends.contains(l) || MogMarkers.mogUsers.contains(l)) { send(n); return; }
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
