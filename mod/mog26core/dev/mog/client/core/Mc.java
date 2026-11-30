package dev.mog.client.core;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/** Доступ к игре для общего кода (версия 26.2). */
public final class Mc {
    private Mc() {}
    public record Fx(String name, int amp, int ticks, int color, boolean bad) {}
    public record Near(String name, double dist, Object player) {}

    private static Minecraft mc() { return Minecraft.getInstance(); }
    public static boolean inGame() { return mc().player != null && mc().level != null; }
    public static boolean hudHidden() { return mc().gui.hud.isHidden(); }
    public static boolean screenFree() { return mc().gui.screen() == null; }
    public static void notify(String s) { Features.notify(s); }
    public static int textWidth(String s) { return mc().font.width(Gx.c(s)); }

    public static boolean keyDown(int k) {
        long h = mc().getWindow().handle();
        if (k >= 1000) return GLFW.glfwGetMouseButton(h, k - 1000) == GLFW.GLFW_PRESS;
        return k > 0 && GLFW.glfwGetKey(h, k) == GLFW.GLFW_PRESS;
    }
    public static boolean mouseDown(int b) { return GLFW.glfwGetMouseButton(mc().getWindow().handle(), b) == GLFW.GLFW_PRESS; }

    public static double[] entityPos(Object e) { Entity x = (Entity) e; return new double[] { x.getX(), x.getY(), x.getZ() }; }
    public static double entityHeight(Object e) { return ((Entity) e).getBbHeight(); }
    public static boolean alive(Object e) { return ((Entity) e).isAlive(); }
    public static boolean isPlayer(Object e) { return e instanceof AbstractClientPlayer; }
    public static String entityName(Object e) { return ((Entity) e).getName().getString(); }
    public static float entityHp(Object e) { return e instanceof LivingEntity l ? l.getHealth() + l.getAbsorptionAmount() : 0; }
    public static float entityMaxHp(Object e) { return e instanceof LivingEntity l ? l.getMaxHealth() : 1; }
    private static final EquipmentSlot[] ARMOR = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
    public static Object entityArmor(Object e, int i) { return e instanceof LivingEntity l ? l.getItemBySlot(ARMOR[i]) : null; }
    public static Object entityHand(Object e) { return e instanceof LivingEntity l ? l.getMainHandItem() : null; }
    public static boolean empty(Object st) { return ((ItemStack) st).isEmpty(); }

    public static double[] myPos() { Player p = mc().player; return new double[] { p.getX(), p.getY(), p.getZ() }; }
    public static boolean onGround() { return mc().player.onGround(); }
    public static double yVel() { return mc().player.getDeltaMovement().y; }
    public static boolean moving() { Vec3 v = mc().player.getDeltaMovement(); return v.x * v.x + v.z * v.z > 0.003; }
    public static double fallDistance() { return mc().player.fallDistance; }
    public static float hp() { return mc().player.getHealth(); }
    public static float absorb() { return mc().player.getAbsorptionAmount(); }
    public static float saturation() { return mc().player.getFoodData().getSaturationLevel(); }

    public static List<Fx> effects() {
        List<Fx> out = new ArrayList<>();
        for (MobEffectInstance e : mc().player.getActiveEffects()) {
            var ef = e.getEffect().value();
            out.add(new Fx(ef.getDisplayName().getString(), e.getAmplifier(), e.isInfiniteDuration() ? -1 : e.getDuration(), ef.getColor(), !ef.isBeneficial()));
        }
        return out;
    }

    public static float useProgress() {
        Player p = mc().player;
        if (!p.isUsingItem()) return -1;
        ItemStack st = p.getUseItem();
        int used = p.getTicksUsingItem();
        if (st.getItem() instanceof BowItem) return used / 20f;
        if (st.getItem() instanceof CrossbowItem) return used / 25f;
        int dur = st.getUseDuration(p);
        return dur <= 0 || dur > 1000 ? -1 : used / (float) dur;
    }

    public static int totems() {
        var inv = mc().player.getInventory(); int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) { ItemStack s = inv.getItem(i); if (s.is(Items.TOTEM_OF_UNDYING)) n += s.getCount(); }
        return n;
    }
    private static ItemStack totem;
    public static Object totemStack() { if (totem == null) totem = new ItemStack(Items.TOTEM_OF_UNDYING); return totem; }
    public static List<Object> hotbar() {
        List<Object> out = new ArrayList<>(); var inv = mc().player.getInventory();
        for (int i = 0; i < 9; i++) out.add(inv.getItem(i));
        out.add(mc().player.getOffhandItem());
        return out;
    }
    public static float cooldown(Object st) { ItemStack s = (ItemStack) st; return s.isEmpty() ? 0 : mc().player.getCooldowns().getCooldownPercent(s, 0f); }

    public static List<Near> nearPlayers(double r) {
        List<Near> out = new ArrayList<>(); Player me = mc().player;
        for (AbstractClientPlayer p : mc().level.players()) {
            if (p == me) continue;
            double d = p.distanceTo(me);
            if (d <= r) out.add(new Near(p.getScoreboardName(), d, p));
        }
        out.sort((a, b) -> Double.compare(a.dist(), b.dist()));
        return out;
    }
    public static List<double[]> tnts() {
        List<double[]> out = new ArrayList<>(); Player me = mc().player;
        for (Entity e : mc().level.entitiesForRendering()) if (e instanceof PrimedTnt t && t.distanceTo(me) < 48) out.add(new double[] { t.getX(), t.getY(), t.getZ(), t.getFuse() });
        return out;
    }

    public static void particle(String kind, double x, double y, double z, double vx, double vy, double vz) {
        ParticleOptions p = switch (kind) {
            case "heart" -> ParticleTypes.HEART; case "magic" -> ParticleTypes.ENCHANTED_HIT; case "flame" -> ParticleTypes.FLAME;
            case "end_rod" -> ParticleTypes.END_ROD; case "cloud" -> ParticleTypes.CLOUD; case "firefly" -> ParticleTypes.FIREFLY;
            case "soul" -> ParticleTypes.SOUL_FIRE_FLAME; case "explosion" -> ParticleTypes.EXPLOSION; case "smoke" -> ParticleTypes.LARGE_SMOKE; case "lava" -> ParticleTypes.LAVA; case "totem" -> ParticleTypes.TOTEM_OF_UNDYING; default -> ParticleTypes.CRIT;
        };
        mc().level.addParticle(p, x, y, z, vx, vy, vz);
    }
    public static void noRain() { mc().level.setRainLevel(0); mc().level.setThunderLevel(0); }
    public static void sprint() { Player p = mc().player; if (mc().options.keyUp.isDown() && !p.isSprinting() && p.getFoodData().getFoodLevel() > 6) p.setSprinting(true); }
    public static void autoRespawn() { if (mc().gui.screen() instanceof DeathScreen && mc().player != null) { mc().player.respawn(); mc().gui.setScreen(null); } }
    public static int fov() { return mc().options.fov().get(); }
    public static void setFov(int v) { mc().options.fov().set(v); }

    public static String serverId() {
        String s = mc().getCurrentServer() != null ? mc().getCurrentServer().ip
            : mc().getSingleplayerServer() != null ? "sp:" + mc().getSingleplayerServer().getWorldData().getLevelName() : "local";
        return s + "|" + mc().level.dimension().identifier();
    }

    /** Мировая точка → экран (координаты интерфейса), null — за спиной. */
    public static double[] project(double x, double y, double z) {
        var cam = mc().gameRenderer.mainCamera();
        Vec3 c = cam.position();
        double yaw = Math.toRadians(cam.yRot()), pitch = Math.toRadians(cam.xRot());
        double fx = -Math.sin(yaw) * Math.cos(pitch), fy = -Math.sin(pitch), fz = Math.cos(yaw) * Math.cos(pitch);
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        double ux = -rz * fy, uy = rz * fx - rx * fz, uz = rx * fy;
        double dx = x - c.x, dy = y - c.y, dz = z - c.z;
        double zc = dx * fx + dy * fy + dz * fz;
        if (zc < 0.1) return null;
        double xc = dx * rx + dz * rz, yc = dx * ux + dy * uy + dz * uz;
        int w = mc().getWindow().getGuiScaledWidth(), h = mc().getWindow().getGuiScaledHeight();
        double k = (h / 2.0) / Math.tan(Math.toRadians(cam.getFov()) / 2.0);
        return new double[] { w / 2.0 + xc / zc * k, h / 2.0 - yc / zc * k };
    }

    // ---------------- аккаунты (смена ника прямо в игре) ----------------
    public static String userName() { return mc().getUser().getName(); }
    public static boolean setUser(String nick) {
        try {
            net.minecraft.client.User u = new net.minecraft.client.User(nick, java.util.UUID.nameUUIDFromBytes(("OfflinePlayer:" + nick).getBytes(java.nio.charset.StandardCharsets.UTF_8)), "0", java.util.Optional.empty(), java.util.Optional.empty());
            for (java.lang.reflect.Field f : net.minecraft.client.Minecraft.class.getDeclaredFields())
                if (f.getType() == net.minecraft.client.User.class) { f.setAccessible(true); f.set(mc(), u); return true; }
        } catch (Throwable ignored) {}
        return false;
    }

    public static Object player() { return mc().player; }
    /** Сколько прочности осталось (0..1), −1 — у предмета нет прочности. */
    public static float durability(Object st) { net.minecraft.world.item.ItemStack s = (net.minecraft.world.item.ItemStack) st; if (s == null || s.isEmpty() || !s.isDamageableItem()) return -1; return 1f - (float) s.getDamageValue() / s.getMaxDamage(); }
    public static String itemName(Object st) { return ((net.minecraft.world.item.ItemStack) st).getHoverName().getString(); }
    public static double[] lerpPos(Object e) { var v = ((Entity) e).getPosition(mc().getDeltaTracker().getGameTimeDeltaPartialTick(true)); return new double[] { v.x, v.y, v.z }; }
    public static double entityWidth(Object e) { return ((Entity) e).getBbWidth(); }
    public static double distTo(Object e) { return ((Entity) e).distanceTo(mc().player); }
    public static double chatScale() { return mc().options.chatScale().get(); }
    public static void setChatScale(double v) { mc().options.chatScale().set(v); }
    public static float myYaw() { return mc().player.getYRot(); }
    public static int playerId() { return mc().player == null ? -1 : mc().player.getId(); }
    public static Object cameraFront() { var o = mc().options; Object prev = o.getCameraType(); o.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); return prev; }
    public static void restoreCamera(Object prev) { mc().options.setCameraType((net.minecraft.client.CameraType) prev); }
    public static Object playUi(String id) {
        var snd = net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvent.createVariableRangeEvent(net.minecraft.resources.Identifier.parse(id)), 1f, 1f);
        mc().getSoundManager().play(snd); return snd;
    }
    public static void stopSound(Object s) { mc().getSoundManager().stop((net.minecraft.client.resources.sounds.SoundInstance) s); }
    public static double[] look() { var v = mc().player.getLookAngle(); return new double[] { v.x, v.y, v.z }; }
    public static void closeScreen() { mc().gui.setScreen(null); }
    /** Тексты боссбаров (там серверы часто пишут ивенты: «Аирдроп | x: … z: …»). */
    public static java.util.List<String> bossBars() {
        java.util.List<String> out = new java.util.ArrayList<>();
        try {
            Object ov = mc().gui.hud.getBossOverlay();
            for (var f : ov.getClass().getDeclaredFields()) if (java.util.Map.class.isAssignableFrom(f.getType())) {
                f.setAccessible(true);
                for (Object ev : ((java.util.Map<?, ?>) f.get(ov)).values()) out.add(((net.minecraft.world.BossEvent) ev).getName().getString());
            }
        } catch (Throwable ignored) {}
        return out;
    }
    public static Object lookedAt() { var e = mc().crosshairPickEntity; return e instanceof net.minecraft.world.entity.LivingEntity ? e : null; }
}
