package dev.mog.client.core;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_1293;
import net.minecraft.class_1297;
import net.minecraft.class_1304;
import net.minecraft.class_1309;
import net.minecraft.class_1541;
import net.minecraft.class_1657;
import net.minecraft.class_1753;
import net.minecraft.class_1764;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_2394;
import net.minecraft.class_2398;
import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_418;
import net.minecraft.class_742;
import org.lwjgl.glfw.GLFW;

/** Доступ к игре для общего кода (версия 1.21.11, имена intermediary). */
public final class Mc {
    private Mc() {}
    public record Fx(String name, int amp, int ticks, int color, boolean bad, Object sprite) {}
    public record Near(String name, double dist, Object player) {}

    private static class_310 mc() { return class_310.method_1551(); }
    public static boolean inGame() { return mc().field_1724 != null && mc().field_1687 != null; }
    public static boolean hudHidden() { return mc().field_1690.field_1842; }
    public static boolean screenFree() { return mc().field_1755 == null; }
    public static void notify(String s) { Features.notify(s); }
    public static int textWidth(String s) { return mc().field_1772.method_27525(Gx.c(s)); }

    public static boolean keyDown(int k) {
        long h = mc().method_22683().method_4490();
        if (k >= 1000) return GLFW.glfwGetMouseButton(h, k - 1000) == GLFW.GLFW_PRESS;
        return k > 0 && GLFW.glfwGetKey(h, k) == GLFW.GLFW_PRESS;
    }
    public static boolean mouseDown(int b) { return GLFW.glfwGetMouseButton(mc().method_22683().method_4490(), b) == GLFW.GLFW_PRESS; }

    public static double[] entityPos(Object e) { class_1297 x = (class_1297) e; return new double[] { x.method_23317(), x.method_23318(), x.method_23321() }; }
    public static double entityHeight(Object e) { return ((class_1297) e).method_17682(); }
    public static boolean alive(Object e) { return ((class_1297) e).method_5805(); }
    public static boolean isPlayer(Object e) { return e instanceof class_742; }
    public static boolean dead(Object e) { return e instanceof net.minecraft.class_1309 l && !l.method_31481() && l.method_29504(); }
    public static boolean isEnemy(Object e) { return e instanceof net.minecraft.class_1569; }
    public static String entityName(Object e) { return ((class_1297) e).method_5477().getString(); }
    public static float entityHp(Object e) { return e instanceof class_1309 l ? l.method_6032() + l.method_6067() : 0; }
    public static float entityMaxHp(Object e) { return e instanceof class_1309 l ? l.method_6063() : 1; }
    private static final class_1304[] ARMOR = { class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166 };
    public static Object entityArmor(Object e, int i) { return e instanceof class_1309 l ? l.method_6118(ARMOR[i]) : null; }
    public static Object entityHand(Object e) { return e instanceof class_1309 l ? l.method_6047() : null; }
    public static Object entityOffhand(Object e) { return e instanceof class_1309 l ? l.method_6079() : null; }
    public static boolean empty(Object st) { return ((class_1799) st).method_7960(); }

    public static double[] myPos() { class_1657 p = mc().field_1724; return new double[] { p.method_23317(), p.method_23318(), p.method_23321() }; }
    public static boolean onGround() { return mc().field_1724.method_24828(); }
    public static double yVel() { return mc().field_1724.method_18798().field_1351; }
    public static boolean moving() { class_243 v = mc().field_1724.method_18798(); return v.field_1352 * v.field_1352 + v.field_1350 * v.field_1350 > 0.003; }
    public static double fallDistance() { return mc().field_1724.field_6017; }
    public static float hp() { return mc().field_1724.method_6032(); }
    public static float absorb() { return mc().field_1724.method_6067(); }
    public static float saturation() { return mc().field_1724.method_7344().method_7589(); }

    public static List<Fx> effects() {
        List<Fx> out = new ArrayList<>();
        for (class_1293 e : mc().field_1724.method_6026()) {
            var ef = e.method_5579().comp_349();
            Object sp = null; try { sp = net.minecraft.class_329.method_71644(e.method_5579()); } catch (Throwable ignored) {}
            out.add(new Fx(ef.method_5560().getString(), e.method_5578(), e.method_48559() ? -1 : e.method_5584(), ef.method_5556(), !ef.method_5573(), sp));
        }
        return out;
    }

    public static float useProgress() {
        class_1657 p = mc().field_1724;
        if (!p.method_6115()) return -1;
        class_1799 st = p.method_6030();
        int used = p.method_6048();
        if (st.method_7909() instanceof class_1753) return used / 20f;
        if (st.method_7909() instanceof class_1764) return used / 25f;
        int dur = st.method_7935(p);
        return dur <= 0 || dur > 1000 ? -1 : used / (float) dur;
    }

    public static int totems() {
        var inv = mc().field_1724.method_31548(); int n = 0;
        for (int i = 0; i < inv.method_5439(); i++) { class_1799 s = inv.method_5438(i); if (s.method_31574(class_1802.field_8288)) n += s.method_7947(); }
        return n;
    }
    private static class_1799 totem;
    public static Object totemStack() { if (totem == null) totem = new class_1799(class_1802.field_8288); return totem; }
    public static List<Object> hotbar() {
        List<Object> out = new ArrayList<>(); var inv = mc().field_1724.method_31548();
        for (int i = 0; i < 9; i++) out.add(inv.method_5438(i));
        out.add(mc().field_1724.method_6079());
        return out;
    }
    public static List<Object> inventory() {
        List<Object> out = new ArrayList<>(); var inv = mc().field_1724.method_31548();
        for (int i = 0; i < 36; i++) out.add(inv.method_5438(i));
        out.add(mc().field_1724.method_6079());
        return out;
    }
    public static int count(Object st) { return ((class_1799) st).method_7947(); }
    public static String itemKey(Object st) { return net.minecraft.class_7923.field_41178.method_10221(((class_1799) st).method_7909()).method_12832(); }
    public static Object mainHandItem() { return mc().field_1724.method_6047(); }
    public static void uiSound(String id, float pitch, float vol) {
        try { var ev = net.minecraft.class_7923.field_41172.method_63535(net.minecraft.class_2960.method_60656(id)); if (ev != null) mc().method_1483().method_4873(net.minecraft.class_1109.method_4757(ev, pitch, vol)); } catch (Throwable ignored) {}
    }
    public static List<Object> containerItems(Object st) {
        var c = ((class_1799) st).method_58694(net.minecraft.class_9334.field_49622);
        if (c == null) return null;
        return new ArrayList<>(((net.minecraft.class_9288) c).method_57489().toList());
    }
    public static Object usingItem(Object e) { return e instanceof net.minecraft.class_1309 l && l.method_6115() ? l.method_6030() : null; }
    public static String clip() { try { return mc().field_1774.method_1460(); } catch (Throwable e) { return ""; } }
    public static void setClip(String s) { try { mc().field_1774.method_1455(s); } catch (Throwable ignored) {} }
    public static double[] lookVec(Object e) { var v = ((net.minecraft.class_1297) e).method_5828(1f); return new double[] { v.field_1352, v.field_1351, v.field_1350, ((net.minecraft.class_1297) e).method_5751() }; }
    public static int selectedSlot() { return mc().field_1724.method_31548().method_67532(); }
    public static void setWeather(float r, float t) { mc().field_1687.method_8519(r); mc().field_1687.method_8496(t); }
    public static int camMode() { return mc().field_1690.method_31044().ordinal(); }
    public static void setCamMode(int m) { mc().field_1690.method_31043(net.minecraft.class_5498.values()[m]); }
    public static boolean isMe(Object e) { return e == mc().field_1724; }
    public interface PixelMap { int map(int x, int y, int w, int h, int argb); }
    private static net.minecraft.class_1059 itemsAtlas() {
        net.minecraft.class_1059[] out = new net.minecraft.class_1059[1];
        mc().method_72703().method_73156((id, a) -> { if (id.method_12832().contains("items")) out[0] = a; });
        return out[0];
    }
    public static int itemsAtlasStamp() { try { return System.identityHashCode(itemsAtlas().method_68004()); } catch (Throwable e) { return 0; } }
    public static boolean recolorItemSprite(String id, PixelMap f) throws Exception {
        var atlas = itemsAtlas(); if (atlas == null) return false;
        var sp = atlas.method_4608(net.minecraft.class_2960.method_60654(id)); if (sp == null || sp == atlas.method_73023()) return false;
        var c = sp.method_45851(); int w = c.method_45807(), h = c.method_45815(), sx = sp.method_35806(), sy = sp.method_35807();
        var tex = atlas.method_68004();
        net.minecraft.class_1011 orig = null;
        for (Class<?> k = c.getClass(); k != null && orig == null; k = k.getSuperclass())
            for (var fl : k.getDeclaredFields()) if (fl.getType() == net.minecraft.class_1011.class) { fl.setAccessible(true); orig = (net.minecraft.class_1011) fl.get(c); break; }
        if (orig == null) return false;
        net.minecraft.class_1011 img = new net.minecraft.class_1011(w, h, false);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) img.method_61941(x, y, f == null ? orig.method_61940(x, y) : f.map(x, y, w, h, orig.method_61940(x, y)));
        var enc = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder();
        int mips = tex.getMipLevels();
        net.minecraft.class_1011 cur = img;
        for (int l = 0; l < mips; l++) {
            int lw = w >> l, lh = h >> l; if (lw < 1 || lh < 1) break;
            if (l > 0) { // уменьшенная копия для мип-уровня
                net.minecraft.class_1011 nx = new net.minecraft.class_1011(lw, lh, false);
                for (int y = 0; y < lh; y++) for (int x = 0; x < lw; x++) {
                    int a = 0, r = 0, gg = 0, b = 0;
                    for (int dy = 0; dy < 2; dy++) for (int dx = 0; dx < 2; dx++) { int p = cur.method_61940(Math.min(cur.method_4307() - 1, x * 2 + dx), Math.min(cur.method_4323() - 1, y * 2 + dy)); a += p >>> 24; r += p >> 16 & 255; gg += p >> 8 & 255; b += p & 255; }
                    nx.method_61941(x, y, (a / 4) << 24 | (r / 4) << 16 | (gg / 4) << 8 | b / 4);
                }
                if (cur != img) cur.close(); cur = nx;
            }
            enc.writeToTexture(tex, cur, l, 0, sx >> l, sy >> l, lw, lh, 0, 0);
        }
        if (cur != img) cur.close(); img.close();
        return true;
    }
    /** Сбросить кэш картинок предметов в интерфейсе (хотбар, инвентарь), чтобы скины сразу обновились. */
    public static void invalidateGuiItems() {
        try {
            Object gr = mc().field_1773;
            for (Class<?> k = gr.getClass(); k != null; k = k.getSuperclass()) for (var f : k.getDeclaredFields()) {
                String tn = f.getType().getName();
                if (!tn.endsWith("GuiRenderer") && !tn.endsWith("class_11228")) continue;
                f.setAccessible(true); Object gui = f.get(gr);
                for (String mn : new String[] { "invalidateItemAtlas", "method_70896" }) try { var m = gui.getClass().getDeclaredMethod(mn); m.setAccessible(true); m.invoke(gui); return; } catch (NoSuchMethodException ignored) {}
            }
        } catch (Throwable ignored) {}
    }
    public static Object currentScreen() { return mc().field_1755; }
    public static void showScreen(Object s) { mc().method_1507((net.minecraft.class_437) s); }
    public static void reloadChunks() { try { mc().field_1769.method_3279(); } catch (Throwable ignored) {} }
    public static int guiW() { return mc().method_22683().method_4486(); }
    public static int guiH() { return mc().method_22683().method_4502(); }
    /** Предмет переделан ресурспаком (своя текстура, модель или 3D)? Тогда наш скин его ломает — не трогаем. */
    public static java.io.InputStream resourceStream(String ns, String path) {
        try { var r = mc().method_1478().method_14486(net.minecraft.class_2960.method_60655(ns, path)); return r.isPresent() ? r.get().method_14482() : null; } catch (Throwable t) { return null; }
    }
    public static boolean customItem(String name) {
        try {
            var rm = mc().method_1478();
            for (String p : new String[] { "textures/item/" + name + ".png", "models/item/" + name + ".json", "items/" + name + ".json" }) {
                var r = rm.method_14486(net.minecraft.class_2960.method_60655("minecraft", p));
                if (r.isPresent() && !"vanilla".equals(r.get().method_14480())) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }
    public static boolean serverPack() { try { for (String id : mc().method_1520().method_29210()) { String l = id.toLowerCase(); if (l.startsWith("server") || l.startsWith("download") || l.contains("server/")) return true; } } catch (Throwable ignored) {} return false; }
    public static float cooldown(Object st) { class_1799 s = (class_1799) st; return s.method_7960() ? 0 : mc().field_1724.method_7357().method_7905(s, 0f); }

    public static List<Near> nearPlayers(double r) {
        List<Near> out = new ArrayList<>(); class_1657 me = mc().field_1724;
        for (class_742 p : mc().field_1687.method_18456()) {
            if (p == me) continue;
            double d = p.method_5739(me);
            if (d <= r) out.add(new Near(p.method_5820(), d, p));
        }
        out.sort((a, b) -> Double.compare(a.dist(), b.dist()));
        return out;
    }
    public static List<double[]> tnts() {
        List<double[]> out = new ArrayList<>(); class_1657 me = mc().field_1724;
        for (class_1297 e : mc().field_1687.method_18112()) if (e instanceof class_1541 t && t.method_5739(me) < 48) out.add(new double[] { t.method_23317(), t.method_23318(), t.method_23321(), t.method_6969() });
        return out;
    }

    public static double groundY(double x, double y, double z) {
        var lvl = mc().field_1687; var pos = new net.minecraft.class_2338.class_2339((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        for (int i = 0; i < 128; i++) { var st = lvl.method_8320(pos); if (!st.method_26220(lvl, pos).method_1110()) return pos.method_10264() + 1; pos.method_10100(0, -1, 0); }
        return Double.NaN;
    }
    public static void particle(String kind, double x, double y, double z, double vx, double vy, double vz) {
        class_2394 p = switch (kind) {
            case "heart" -> class_2398.field_11201; case "magic" -> class_2398.field_11208; case "flame" -> class_2398.field_11240;
            case "end_rod" -> class_2398.field_11207; case "cloud" -> class_2398.field_11204; case "firefly" -> class_2398.field_56509;
            case "soul" -> class_2398.field_22246; case "explosion" -> class_2398.field_11236; case "smoke" -> class_2398.field_11237; case "lava" -> class_2398.field_11239; case "totem" -> class_2398.field_11220; case "explosion_big" -> class_2398.field_11221; case "ink" -> class_2398.field_11233; case "cosy" -> class_2398.field_17430; case "happy" -> class_2398.field_11211; case "note" -> class_2398.field_11224; case "snow" -> class_2398.field_28013; case "glow" -> class_2398.field_28479; case "cherry", "leaf" -> class_2398.field_43379; default -> class_2398.field_11205;
        };
        mc().field_1687.method_8406(p, x, y, z, vx, vy, vz);
    }
    public static void noRain() { mc().field_1687.method_8519(0); mc().field_1687.method_8496(0); }
    public static void sprint() { class_1657 p = mc().field_1724; if (mc().field_1690.field_1894.method_1434() && !p.method_5624() && p.method_7344().method_7586() > 6) p.method_5728(true); }
    public static void autoRespawn() { if (mc().field_1755 instanceof class_418 && mc().field_1724 != null) { mc().field_1724.method_7331(); mc().method_1507(null); } }
    public static int fov() { return mc().field_1690.method_41808().method_41753(); }
    public static void setFov(int v) { mc().field_1690.method_41808().method_41748(v); }

    public static String serverId() {
        String s = mc().method_1558() != null ? mc().method_1558().field_3761
            : mc().method_1576() != null ? "sp:" + mc().method_1576().method_27728().method_150() : "local";
        return s + "|" + mc().field_1687.method_27983().method_29177();
    }

    /** Мировая точка → экран (координаты интерфейса), null — за спиной. */
    public static double[] project(double x, double y, double z) {
        var cam = mc().field_1773.method_19418();
        class_243 c = cam.method_71156();
        double yaw = Math.toRadians(cam.method_19330()), pitch = Math.toRadians(cam.method_19329());
        double fx = -Math.sin(yaw) * Math.cos(pitch), fy = -Math.sin(pitch), fz = Math.cos(yaw) * Math.cos(pitch);
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        double ux = -rz * fy, uy = rz * fx - rx * fz, uz = rx * fy;
        double dx = x - c.field_1352, dy = y - c.field_1351, dz = z - c.field_1350;
        double zc = dx * fx + dy * fy + dz * fz;
        if (zc < 0.1) return null;
        double xc = dx * rx + dz * rz, yc = dx * ux + dy * uy + dz * uz;
        int w = mc().method_22683().method_4486(), h = mc().method_22683().method_4502();
        double k = (h / 2.0) / Math.tan(Math.toRadians(mc().field_1690.method_41808().method_41753()) / 2.0);
        return new double[] { w / 2.0 + xc / zc * k, h / 2.0 - yc / zc * k };
    }

    // ---------------- аккаунты (смена ника прямо в игре) ----------------
    public static String userName() { return mc().method_1548().method_1676(); }
    public static boolean setUser(String nick) {
        try {
            net.minecraft.class_320 u = new net.minecraft.class_320(nick, java.util.UUID.nameUUIDFromBytes(("OfflinePlayer:" + nick).getBytes(java.nio.charset.StandardCharsets.UTF_8)), "0", java.util.Optional.empty(), java.util.Optional.empty());
            for (java.lang.reflect.Field f : net.minecraft.class_310.class.getDeclaredFields())
                if (f.getType() == net.minecraft.class_320.class) { f.setAccessible(true); f.set(mc(), u); return true; }
        } catch (Throwable ignored) {}
        return false;
    }

    public static Object player() { return mc().field_1724; }
    public static float durability(Object st) { net.minecraft.class_1799 s = (net.minecraft.class_1799) st; if (s == null || s.method_7960() || !s.method_7963()) return -1; return 1f - (float) s.method_7919() / s.method_7936(); }
    public static Object heldItem(Object e) { if (e instanceof net.minecraft.class_1309 l && !l.method_6047().method_7960()) return l.method_6047(); return null; }
    public static String itemName(Object st) { return ((net.minecraft.class_1799) st).method_7964().getString(); }
    public static double[] lerpPos(Object e) { var v = ((net.minecraft.class_1297) e).method_30950(mc().method_61966().method_60637(true)); return new double[] { v.field_1352, v.field_1351, v.field_1350 }; }
    public static double entityWidth(Object e) { return ((net.minecraft.class_1297) e).method_17681(); }
    public static double distTo(Object e) { return ((net.minecraft.class_1297) e).method_5739(mc().field_1724); }
    public static double chatScale() { return mc().field_1690.method_42554().method_41753(); }
    public static void setChatScale(double v) { mc().field_1690.method_42554().method_41748(v); }
    public static float myYaw() { return mc().field_1724.method_36454(); }
    public static float myPitch() { return mc().field_1724.method_36455(); }
    public static void setRot(float yaw, float pitch) { var p = mc().field_1724; if (p == null) return; p.method_36456(yaw); p.method_36457(Math.max(-90, Math.min(90, pitch))); p.field_5982 = yaw; p.field_6004 = p.method_36455(); }
    public static int playerId() { return mc().field_1724 == null ? -1 : mc().field_1724.method_5628(); }
    public static Object cameraFront() { var o = mc().field_1690; Object prev = o.method_31044(); o.method_31043(net.minecraft.class_5498.field_26666); return prev; }
    public static void restoreCamera(Object prev) { mc().field_1690.method_31043((net.minecraft.class_5498) prev); }
    public static Object playUi(String id) {
        var snd = net.minecraft.class_1109.method_4757(net.minecraft.class_3414.method_47908(net.minecraft.class_2960.method_60654(id)), 1f, 1f);
        mc().method_1483().method_4873(snd); return snd;
    }
    public static void stopSound(Object s) { mc().method_1483().method_4870((net.minecraft.class_1113) s); }
    public static double[] look() { var v = mc().field_1724.method_5720(); return new double[] { v.field_1352, v.field_1351, v.field_1350 }; }
    public static void closeScreen() { mc().method_1507(null); }

    // ---------- поиск построек в загруженных чанках ----------
    private static final java.util.Map<Object, Integer> CAT = new java.util.IdentityHashMap<>();
    private static final java.util.regex.Pattern WOOD = java.util.regex.Pattern.compile("^(oak|spruce|birch|jungle|acacia|dark_oak|mangrove)_(stairs|fence|trapdoor|slab)$");
    /** 0 крепость в аду, 1 бастион, 2 дерево корабля, 3 подводный монумент, -1 ничего. */
    private static int cat(Object block, String path) {
        Integer c = CAT.get(block);
        if (c != null) return c;
        int v = -1;
        if (path.equals("nether_bricks") || path.equals("nether_brick_fence") || path.equals("nether_brick_stairs")) v = 0;
        else if (path.equals("polished_blackstone_bricks") || path.equals("cracked_polished_blackstone_bricks") || path.equals("gilded_blackstone") || path.equals("chiseled_polished_blackstone")) v = 1;
        else if (WOOD.matcher(path).matches()) v = 2;
        else if (path.equals("prismarine_bricks") || path.equals("dark_prismarine") || path.equals("sea_lantern")) v = 3;
        CAT.put(block, v);
        return v;
    }

    public static int[] scanChunk(int cx, int cz) {
        try {
            var ch = mc().field_1687.method_2935().method_12121(cx, cz, net.minecraft.class_2806.field_12803, false);
            if (ch == null) return null;
            int[] r = new int[5]; long sy = 0; int n = 0;
            var secs = ch.method_12006(); int base = mc().field_1687.method_31607() >> 4;
            java.util.function.Predicate<net.minecraft.class_2680> any = s -> catOf(s) >= 0;
            for (int i = 0; i < secs.length; i++) {
                var sec = secs[i];
                if (sec == null || !sec.method_19523(any)) continue;
                for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    var st = sec.method_12254(x, y, z);
                    int c = catOf(st);
                    if (c < 0) continue;
                    if (c == 2 && st.method_26227().method_15769()) continue;
                    r[c]++; sy += (base + i) * 16 + y; n++;
                }
            }
            r[4] = n > 0 ? (int) (sy / n) : 64;
            return r;
        } catch (Throwable t) { return null; }
    }
    private static int catOf(net.minecraft.class_2680 s) {
        var b = s.method_26204();
        Integer c = CAT.get(b);
        return c != null ? c : cat(b, net.minecraft.class_7923.field_41175.method_10221(b).method_12832());
    }
    public static boolean inNether() { try { return mc().field_1687.method_27983().method_29177().method_12832().equals("the_nether"); } catch (Throwable t) { return false; } }


    private static net.minecraft.class_3419 src(String k) {
        return switch (k) { case "music" -> net.minecraft.class_3419.field_15253; case "hostile" -> net.minecraft.class_3419.field_15251; case "neutral" -> net.minecraft.class_3419.field_15254; case "records" -> net.minecraft.class_3419.field_15247; default -> net.minecraft.class_3419.field_15250; };
    }
    public static double volume(String k) { return mc().field_1690.method_45578(src(k)).method_41753(); }
    public static void setVolume(String k, double v) { var o = mc().field_1690.method_45578(src(k)); if (Math.abs(o.method_41753() - v) > 1e-4) o.method_41748(v); }
    public static void chatLocal(String s) { mc().field_1705.method_1743().method_1812(net.minecraft.class_2561.method_43470(s)); }
    public static java.util.List<Object[]> playersPos(double r) {
        java.util.List<Object[]> out = new java.util.ArrayList<>(); var me = mc().field_1724; if (me == null || mc().field_1687 == null) return out;
        for (var p : mc().field_1687.method_18456()) if (p != me && p.method_5739(me) <= r) out.add(new Object[] { p.method_5820(), p.method_23317(), p.method_23318() + p.method_5751(), p.method_23321() });
        return out;
    }
    public static double[] eye() { var p = mc().field_1724; return new double[] { p.method_23317(), p.method_23318() + p.method_5751(), p.method_23321(), p.method_36454(), p.method_36455() }; }

    public static int guiScale() { return mc().method_22683().method_4495(); }
    /** Тексты боссбаров. */
    public static java.util.List<String> bossBars() {
        java.util.List<String> out = new java.util.ArrayList<>();
        try {
            Object ov = mc().field_1705.method_1740();
            for (var f : ov.getClass().getDeclaredFields()) if (java.util.Map.class.isAssignableFrom(f.getType())) {
                f.setAccessible(true);
                for (Object ev : ((java.util.Map<?, ?>) f.get(ov)).values()) out.add(((net.minecraft.class_1259) ev).method_5414().getString());
            }
        } catch (Throwable ignored) {}
        return out;
    }
    public static int ping(Object e) { try { var c = mc().method_1562(); if (c == null) return -1; var i = c.method_2871(((net.minecraft.class_1297) e).method_5667()); return i == null ? -1 : i.method_2959(); } catch (Throwable t) { return -1; } }
    public static boolean canSee(Object e) { try { return mc().field_1724.method_6057((net.minecraft.class_1297) e); } catch (Throwable t) { return false; } }
    /** {еда, броня, воздух, макс. воздух, полоски видны 1/0, макс. ХП} */
    public static int[] stats() { try { var p = mc().field_1724; return new int[] { p.method_7344().method_7586(), p.method_6096(), p.method_5669(), p.method_5748(), mc().field_1761 != null && mc().field_1761.method_2908() ? 1 : 0, Math.round(p.method_6063()) }; } catch (Throwable t) { return null; } }
    public static Object lookedAt() { var e = mc().field_1692; return e instanceof net.minecraft.class_1309 ? e : null; }

    public static final java.util.Set<Object> hidden = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    public static Object ghost(Object victim) { return null; }
    public static void ghostMove(Object g, double x, double y, double z, float yaw, float speed) {}
    public static void ghostRemove(Object g) {}
}
