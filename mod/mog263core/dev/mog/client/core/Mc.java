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

/** Доступ к игре для общего кода (версия 26.2). */
public final class Mc {
    private Mc() {}
    public record Fx(String name, int amp, int ticks, int color, boolean bad, Object sprite) {}
    public record Near(String name, double dist, Object player) {}

    private static Minecraft mc() { return Minecraft.getInstance(); }
    public static boolean inGame() { return mc().player != null && mc().level != null; }
    public static boolean hudHidden() { return mc().gui.hud.isHidden(); }
    public static boolean screenFree() { return mc().gui.screen() == null; }
    public static void notify(String s) { Features.notify(s); }
    public static int textWidth(String s) { return mc().font.width(Gx.c(s)); }

    public static boolean keyDown(int k) {
        if (k >= 1000) return mouseDown(k - 1000);
        int n = SdlKeys.toNative(k);
        return k > 0 && n >= 0 && com.mojang.blaze3d.platform.InputConstants.isKeyDown(n);
    }
    public static boolean mouseDown(int b) {
        var m = mc().mouseHandler;
        if (b == 0) return m.isLeftPressed();
        if (b == 1) return m.isRightPressed();
        if (b == 2) return m.isMiddlePressed();
        try { return (org.lwjgl.sdl.SDLMouse.SDL_GetMouseState((java.nio.FloatBuffer) null, (java.nio.FloatBuffer) null) & (1 << SdlKeys.mouseToNative(b) - 1)) != 0; } catch (Throwable t) { return false; }
    }

    public static double[] entityPos(Object e) { Entity x = (Entity) e; return new double[] { x.getX(), x.getY(), x.getZ() }; }
    public static double entityHeight(Object e) { return ((Entity) e).getBbHeight(); }
    public static boolean alive(Object e) { return ((Entity) e).isAlive(); }
    public static boolean isPlayer(Object e) { return e instanceof AbstractClientPlayer; }
    public static boolean dead(Object e) { return e instanceof net.minecraft.world.entity.LivingEntity l && !l.isRemoved() && l.isDeadOrDying(); }
    public static boolean isEnemy(Object e) { return e instanceof net.minecraft.world.entity.monster.Enemy; }
    public static String entityName(Object e) { return ((Entity) e).getName().getString(); }
    public static float entityHp(Object e) { return e instanceof LivingEntity l ? l.getHealth() + l.getAbsorptionAmount() : 0; }
    public static float entityMaxHp(Object e) { return e instanceof LivingEntity l ? l.getMaxHealth() : 1; }
    private static final EquipmentSlot[] ARMOR = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
    public static Object entityArmor(Object e, int i) { return e instanceof LivingEntity l ? l.getItemBySlot(ARMOR[i]) : null; }
    public static Object entityHand(Object e) { return e instanceof LivingEntity l ? l.getMainHandItem() : null; }
    public static Object entityOffhand(Object e) { return e instanceof LivingEntity l ? l.getOffhandItem() : null; }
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
            Object sp = null; try { sp = net.minecraft.client.gui.Hud.getMobEffectSprite(e.getEffect()); } catch (Throwable ignored) {}
            out.add(new Fx(ef.getDisplayName().getString(), e.getAmplifier(), e.isInfiniteDuration() ? -1 : e.getDuration(), ef.getColor(), !ef.isBeneficial(), sp));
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
    /** Весь инвентарь: 36 ячеек + вторая рука. */
    public static List<Object> inventory() {
        List<Object> out = new ArrayList<>(); var inv = mc().player.getInventory();
        for (int i = 0; i < 36; i++) out.add(inv.getItem(i));
        out.add(mc().player.getOffhandItem());
        return out;
    }
    public static int count(Object st) { return ((ItemStack) st).getCount(); }
    public static String itemKey(Object st) { return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(((ItemStack) st).getItem()).getPath(); }
    public static Object mainHandItem() { return mc().player.getMainHandItem(); }
    /** Звук только для себя (как звук интерфейса). */
    public static void uiSound(String id, float pitch, float vol) {
        try { var ev = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(id)); if (ev != null) mc().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(ev, pitch, vol)); } catch (Throwable ignored) {}
    }
    /** Содержимое шалкера (null — не контейнер). */
    public static List<Object> containerItems(Object st) {
        var c = ((ItemStack) st).get(net.minecraft.core.component.DataComponents.CONTAINER);
        if (c == null) return null;
        for (String n : new String[] { "allItemsCopyStream", "nonEmptyItemCopyStream", "stream", "nonEmptyStream" }) {
            try { var mth = c.getClass().getMethod(n); return new ArrayList<>(((java.util.stream.Stream<?>) mth.invoke(c)).map(o -> (Object) o).toList()); } catch (Throwable ignored) {}
        }
        return null;
    }
    /** Что сейчас ест/пьёт сущность (null — ничего). */
    public static Object usingItem(Object e) { return e instanceof net.minecraft.world.entity.LivingEntity l && l.isUsingItem() ? l.getUseItem() : null; }
    public static String clip() { try { return mc().keyboardHandler.getClipboard(); } catch (Throwable e) { return ""; } }
    public static void setClip(String s) { try { mc().keyboardHandler.setClipboard(s); } catch (Throwable ignored) {} }
    public static double[] lookVec(Object e) { var v = ((net.minecraft.world.entity.Entity) e).getViewVector(1f); return new double[] { v.x, v.y, v.z, ((net.minecraft.world.entity.Entity) e).getEyeHeight() }; }
    public static int selectedSlot() { return mc().player.getInventory().getSelectedSlot(); }
    public static void setWeather(float r, float t) { mc().level.setRainLevel(r); mc().level.setThunderLevel(t); }
    /** Вид камеры: 0 — от первого лица, 1 — сзади, 2 — спереди. */
    public static int camMode() { return mc().options.getCameraType().ordinal(); }
    public static void setCamMode(int m) { mc().options.setCameraType(net.minecraft.client.CameraType.values()[m]); }
    public static boolean isMe(Object e) { return e == mc().player; }
    /** Перекрасить картинку предмета прямо в атласе (скины предметов). f == null — вернуть как было. */
    public interface PixelMap { int map(int x, int y, int w, int h, int argb); }
    public static int itemsAtlasStamp() { try { return System.identityHashCode(mc().getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.ITEMS).getTexture()); } catch (Throwable e) { return 0; } }
    public static boolean recolorItemSprite(String id, PixelMap f) throws Exception {
        var atlas = mc().getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.ITEMS);
        var sp = atlas.getSprite(net.minecraft.resources.Identifier.parse(id)); if (sp == null || sp == atlas.missingSprite()) return false;
        var c = sp.contents(); int w = c.width(), h = c.height(), sx = sp.getX(), sy = sp.getY();
        var tex = atlas.getTexture();
        com.mojang.blaze3d.platform.NativeImage orig = null;
        for (Class<?> k = c.getClass(); k != null && orig == null; k = k.getSuperclass())
            for (var fl : k.getDeclaredFields()) if (fl.getType() == com.mojang.blaze3d.platform.NativeImage.class) { fl.setAccessible(true); orig = (com.mojang.blaze3d.platform.NativeImage) fl.get(c); break; }
        if (orig == null) return false;
        com.mojang.blaze3d.platform.NativeImage img = new com.mojang.blaze3d.platform.NativeImage(w, h, false);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) img.setPixel(x, y, f == null ? orig.getPixel(x, y) : f.map(x, y, w, h, orig.getPixel(x, y)));
        var enc = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder();
        int mips = tex.getMipLevels();
        com.mojang.blaze3d.platform.NativeImage cur = img;
        for (int l = 0; l < mips; l++) {
            int lw = w >> l, lh = h >> l; if (lw < 1 || lh < 1) break;
            if (l > 0) { // уменьшенная копия для мип-уровня
                com.mojang.blaze3d.platform.NativeImage nx = new com.mojang.blaze3d.platform.NativeImage(lw, lh, false);
                for (int y = 0; y < lh; y++) for (int x = 0; x < lw; x++) {
                    int a = 0, r = 0, gg = 0, b = 0;
                    for (int dy = 0; dy < 2; dy++) for (int dx = 0; dx < 2; dx++) { int p = cur.getPixel(Math.min(cur.getWidth() - 1, x * 2 + dx), Math.min(cur.getHeight() - 1, y * 2 + dy)); a += p >>> 24; r += p >> 16 & 255; gg += p >> 8 & 255; b += p & 255; }
                    nx.setPixel(x, y, (a / 4) << 24 | (r / 4) << 16 | (gg / 4) << 8 | b / 4);
                }
                if (cur != img) cur.close(); cur = nx;
            }
            enc.writeToTexture(tex, cur, l, 0, sx >> l, sy >> l);
        }
        if (cur != img) cur.close(); img.close();
        return true;
    }
    /** Сбросить кэш картинок предметов в интерфейсе (хотбар, инвентарь), чтобы скины сразу обновились. */
    public static void invalidateGuiItems() {
        try {
            Object gr = mc().gameRenderer;
            for (Class<?> k = gr.getClass(); k != null; k = k.getSuperclass()) for (var f : k.getDeclaredFields()) {
                String tn = f.getType().getName();
                if (!tn.endsWith("GuiRenderer") && !tn.endsWith("class_11228")) continue;
                f.setAccessible(true); Object gui = f.get(gr);
                for (String mn : new String[] { "invalidateItemAtlas", "method_70896" }) try { var m = gui.getClass().getDeclaredMethod(mn); m.setAccessible(true); m.invoke(gui); return; } catch (NoSuchMethodException ignored) {}
            }
        } catch (Throwable ignored) {}
    }
    public static Object currentScreen() { return mc().gui.screen(); }
    public static void showScreen(Object s) { mc().gui.setScreen((net.minecraft.client.gui.screens.Screen) s); }
    public static void reloadChunks() {
        try { Object m = mc(); for (String fn : new String[] { "levelExtractor", "levelRenderer" }) try { Object o = m.getClass().getField(fn).get(m); o.getClass().getMethod("allChanged").invoke(o); return; } catch (NoSuchFieldException | NoSuchMethodException ignored) {} } catch (Throwable ignored) {}
    }
    public static int guiW() { return mc().getWindow().getGuiScaledWidth(); }
    public static int guiH() { return mc().getWindow().getGuiScaledHeight(); }
    /** Предмет переделан ресурспаком (своя текстура, модель или 3D)? Тогда наш скин его ломает — не трогаем. */
    public static java.io.InputStream resourceStream(String ns, String path) {
        try { var r = mc().getResourceManager().getResource(net.minecraft.resources.Identifier.fromNamespaceAndPath(ns, path)); return r.isPresent() ? r.get().open() : null; } catch (Throwable t) { return null; }
    }
    public static boolean customItem(String name) {
        try {
            var rm = mc().getResourceManager();
            for (String p : new String[] { "textures/item/" + name + ".png", "models/item/" + name + ".json", "items/" + name + ".json" }) {
                var r = rm.getResource(net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", p));
                if (r.isPresent() && !"vanilla".equals(r.get().sourcePackId())) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }
    public static boolean serverPack() { try { for (String id : mc().getResourcePackRepository().getSelectedIds()) { String l = id.toLowerCase(); if (l.startsWith("server") || l.startsWith("download") || l.contains("server/")) return true; } } catch (Throwable ignored) {} return false; }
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

    /** Высота земли под точкой (верх первого твёрдого блока вниз), NaN — пропасть. */
    public static double groundY(double x, double y, double z) {
        var lvl = mc().level; var pos = new net.minecraft.core.BlockPos.MutableBlockPos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        for (int i = 0; i < 128; i++) { var st = lvl.getBlockState(pos); if (!st.getCollisionShape(lvl, pos).isEmpty()) return pos.getY() + 1; pos.move(0, -1, 0); }
        return Double.NaN;
    }
    public static void particle(String kind, double x, double y, double z, double vx, double vy, double vz) {
        ParticleOptions p = switch (kind) {
            case "heart" -> ParticleTypes.HEART; case "magic" -> ParticleTypes.ENCHANTED_HIT; case "flame" -> ParticleTypes.FLAME;
            case "end_rod" -> ParticleTypes.END_ROD; case "cloud" -> ParticleTypes.CLOUD; case "firefly" -> ParticleTypes.FIREFLY;
            case "soul" -> ParticleTypes.SOUL_FIRE_FLAME; case "explosion" -> ParticleTypes.EXPLOSION; case "smoke" -> ParticleTypes.LARGE_SMOKE; case "lava" -> ParticleTypes.LAVA; case "totem" -> ParticleTypes.TOTEM_OF_UNDYING; case "explosion_big" -> ParticleTypes.EXPLOSION_EMITTER; case "ink" -> ParticleTypes.SQUID_INK; case "cosy" -> ParticleTypes.CAMPFIRE_COSY_SMOKE; case "happy" -> ParticleTypes.HAPPY_VILLAGER; case "note" -> ParticleTypes.NOTE; case "snow" -> ParticleTypes.SNOWFLAKE; case "glow" -> ParticleTypes.GLOW; case "cherry" -> ParticleTypes.CHERRY_LEAVES; case "leaf" -> net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, new int[] { 0xFFD97706, 0xFFEA580C, 0xFFB91C1C, 0xFFCA8A04, 0xFF92400E }[(int) (Math.random() * 5)]); default -> ParticleTypes.CRIT;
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
    public static Object heldItem(Object e) { if (e instanceof net.minecraft.world.entity.LivingEntity l && !l.getMainHandItem().isEmpty()) return l.getMainHandItem(); return null; }
    public static String itemName(Object st) { return ((net.minecraft.world.item.ItemStack) st).getHoverName().getString(); }
    public static double[] lerpPos(Object e) { var v = ((Entity) e).getPosition(mc().getDeltaTracker().getGameTimeDeltaPartialTick(true)); return new double[] { v.x, v.y, v.z }; }
    public static double entityWidth(Object e) { return ((Entity) e).getBbWidth(); }
    public static double distTo(Object e) { return ((Entity) e).distanceTo(mc().player); }
    public static double chatScale() { return mc().options.chatScale().get(); }
    public static void setChatScale(double v) { mc().options.chatScale().set(v); }
    public static float myYaw() { return mc().player.getYRot(); }
    public static float myPitch() { return mc().player.getXRot(); }
    public static void setRot(float yaw, float pitch) { var p = mc().player; if (p == null) return; p.setYRot(yaw); p.setXRot(Math.max(-90, Math.min(90, pitch))); p.yRotO = yaw; p.xRotO = p.getXRot(); }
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

    /** Счётчики блоков построек в чанке: [крепость, бастион, корабль, монумент, средняя высота]; null — чанк не загружен. */
    public static int[] scanChunk(int cx, int cz) {
        try {
            var ch = mc().level.getChunkSource().getChunk(cx, cz, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false);
            if (ch == null) return null;
            int[] r = new int[5]; long sy = 0; int n = 0;
            var secs = ch.getSections(); int base = ch.getMinSectionY();
            java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> any = s -> catOf(s) >= 0;
            for (int i = 0; i < secs.length; i++) {
                var sec = secs[i];
                if (sec == null || sec.hasOnlyAir() || !sec.maybeHas(any)) continue;
                for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    var st = sec.getBlockState(x, y, z);
                    int c = catOf(st);
                    if (c < 0) continue;
                    if (c == 2 && st.getFluidState().isEmpty()) continue; // корабль — только мокрое дерево (под водой)
                    r[c]++; sy += (base + i) * 16 + y; n++;
                }
            }
            r[4] = n > 0 ? (int) (sy / n) : 64;
            return r;
        } catch (Throwable t) { System.out.println("[MOG] призрак не создан: " + t); t.printStackTrace(System.out); return null; }
    }
    private static int catOf(net.minecraft.world.level.block.state.BlockState s) {
        var b = s.getBlock();
        Integer c = CAT.get(b);
        return c != null ? c : cat(b, net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).getPath());
    }
    public static boolean inNether() { try { return mc().level.dimension().identifier().getPath().equals("the_nether"); } catch (Throwable t) { return false; } }


    // ---------- звук и чат (для музыки лаунчера, команды) ----------
    private static net.minecraft.sounds.SoundSource src(String k) {
        return switch (k) { case "music" -> net.minecraft.sounds.SoundSource.MUSIC; case "hostile" -> net.minecraft.sounds.SoundSource.HOSTILE; case "neutral" -> net.minecraft.sounds.SoundSource.NEUTRAL; case "records" -> net.minecraft.sounds.SoundSource.RECORDS; default -> net.minecraft.sounds.SoundSource.MASTER; };
    }
    public static double volume(String k) { return mc().options.getSoundSourceOptionInstance(src(k)).get(); }
    public static void setVolume(String k, double v) { var o = mc().options.getSoundSourceOptionInstance(src(k)); if (Math.abs(o.get() - v) > 1e-4) o.set(v); }
    public static void chatLocal(String s) { mc().gui.hud.getChat().addClientSystemMessage(net.minecraft.network.chat.Component.literal(s)); }
    /** Игроки рядом с координатами: ник, x, y, z. */
    public static java.util.List<Object[]> playersPos(double r) {
        java.util.List<Object[]> out = new java.util.ArrayList<>(); var me = mc().player; if (me == null || mc().level == null) return out;
        for (var p : mc().level.players()) if (p != me && p.distanceTo(me) <= r) out.add(new Object[] { p.getScoreboardName(), p.getX(), p.getY() + p.getEyeHeight(), p.getZ() });
        return out;
    }
    public static double[] eye() { var p = mc().player; return new double[] { p.getX(), p.getY() + p.getEyeHeight(), p.getZ(), p.getYRot(), p.getXRot() }; }

    public static int guiScale() { return (int) mc().getWindow().getGuiScale(); }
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
    public static int ping(Object e) { try { var c = mc().getConnection(); if (c == null) return -1; var i = c.getPlayerInfo(((Entity) e).getUUID()); return i == null ? -1 : i.getLatency(); } catch (Throwable t) { return -1; } }
    public static boolean canSee(Object e) { try { return mc().player.hasLineOfSight((Entity) e); } catch (Throwable t) { return false; } }
    /** {еда, броня, воздух, макс. воздух, полоски видны 1/0, макс. ХП} */
    public static int[] stats() { try { var p = mc().player; return new int[] { p.getFoodData().getFoodLevel(), p.getArmorValue(), p.getAirSupply(), p.getMaxAirSupply(), mc().gameMode != null && mc().gameMode.canHurtPlayer() ? 1 : 0, Math.round(p.getMaxHealth()) }; } catch (Throwable t) { return null; } }
    public static Object lookedAt() { var e = mc().crosshairPickEntity; return e instanceof net.minecraft.world.entity.LivingEntity ? e : null; }

    // ---- «призрак» убитого: копия, которую видно только тебе (убегает, в неё бьёт шахед) ----
    private static int ghostIds = -2000000;
    public static final java.util.Set<Object> hidden = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    public static Object ghost(Object victim) {
        try {
            var lvl = mc().level; Entity v = (Entity) victim, g;
            if (v instanceof AbstractClientPlayer p) g = new net.minecraft.client.player.RemotePlayer(lvl, p.getGameProfile());
            else { g = v.getType().create(lvl, net.minecraft.world.entity.EntitySpawnReason.LOAD); if (g == null) return null; if (g instanceof net.minecraft.world.entity.Mob m) m.setNoAi(true); }
            g.setId(ghostIds--);
            g.snapTo(v.getX(), v.getY(), v.getZ(), v.getYRot(), 0);
            if (g instanceof net.minecraft.world.entity.LivingEntity l && v instanceof net.minecraft.world.entity.LivingEntity lv) {
                for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) try { l.setItemSlot(slot, lv.getItemBySlot(slot).copy()); } catch (Throwable ignored) {}
            }
            lvl.addEntity(g);
            v.setInvisible(true); hidden.add(v);
            return g;
        } catch (Throwable t) { System.out.println("[MOG] призрак не создан: " + t); t.printStackTrace(System.out); return null; }
    }
    public static void ghostMove(Object g, double x, double y, double z, float yaw, float speed) {
        Entity e = (Entity) g; e.setOldPosAndRot(); e.setPos(x, y, z); e.setYRot(yaw);
        if (e instanceof net.minecraft.world.entity.LivingEntity l) { l.yBodyRotO = l.yBodyRot; l.yHeadRotO = l.yHeadRot; l.yBodyRot = yaw; l.yHeadRot = yaw; l.walkAnimation.update(speed, 0.4f, 1f); }
    }
    public static void ghostRemove(Object g) { try { Entity e = (Entity) g; mc().level.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED); } catch (Throwable ignored) {} }
}
