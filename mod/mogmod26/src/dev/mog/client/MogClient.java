package dev.mog.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.AbstractClientPlayer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

public class MogClient implements ClientModInitializer {
    private static KeyMapping menuKey, inspectKey, pingKey, pingKey2, emoteKey;

    /** Проверка: какие наши миксины реально встроились (пишем в лог и в уведомление). */
    public static String mixinReport() {
        String[][] c = { {"эффекты","net.minecraft.client.gui.Hud","mog$effects"},{"анимации","net.minecraft.client.model.player.PlayerModel","mog$emote"},{"предметы","net.minecraft.client.renderer.entity.ItemEntityRenderer","mog$flat"},{"Tab","net.minecraft.client.gui.components.PlayerTabOverlay","mog$badge"} };
        StringBuilder bad = new StringBuilder();
        for (String[] x : c) {
            boolean ok = false;
            try { for (var m : Class.forName(x[1]).getDeclaredMethods()) if (m.getName().contains(x[2])) { ok = true; break; } } catch (Throwable ignored) {}
            System.out.println("[MOG] mixin " + x[0] + ": " + (ok ? "OK" : "НЕ ВСТРОЕН"));
            if (!ok) bad.append(bad.length() > 0 ? ", " : "").append(x[0]);
        }
        return bad.toString();
    }
    private static boolean mogReported;
    @Override
    public void onInitializeClient() {
        try { net.fabricmc.fabric.api.resource.v1.ResourceLoader.registerBuiltinPack(net.minecraft.resources.Identifier.fromNamespaceAndPath("moglauncher", "smooth_font"), net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("moglauncher").get(), net.minecraft.network.chat.Component.literal("Hit: гладкий шрифт"), net.fabricmc.fabric.api.resource.v1.pack.PackActivationType.DEFAULT_ENABLED); } catch (Throwable t) { System.out.println("[MOG] шрифт: " + t); }
        MogSettings.load();
        MogCrosshair.load();
        MogBinds.load();
        MogCosmetics.load();
        dev.mog.client.core.Modules.load();
        dev.mog.client.core.HudEditor.openHandSettings = () -> { net.minecraft.client.Minecraft.getInstance().gui.setScreen(new MogPulseScreen(null, dev.mog.client.core.PulseGui.Page.MODULES)); dev.mog.client.core.PulseGui.openSettings(dev.mog.client.core.Modules.get("custom_hand")); };
        dev.mog.client.core.HudEditor.openSkins = () -> { net.minecraft.client.Minecraft.getInstance().gui.setScreen(new MogPulseScreen(null, dev.mog.client.core.PulseGui.Page.MODULES)); dev.mog.client.core.PulseGui.openSettings(dev.mog.client.core.Modules.get("item_skins")); };
        dev.mog.client.core.HudEditor.openModule = (mod) -> { net.minecraft.client.Minecraft.getInstance().gui.setScreen(new MogPulseScreen(null, dev.mog.client.core.PulseGui.Page.MODULES)); dev.mog.client.core.PulseGui.openSettings(mod); };
        dev.mog.client.core.Modules.get("hud_editor").action = () -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(new MogHudScreen(null));
        dev.mog.client.core.Modules.get("friends_inv").action = () -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(new MogFriendsScreen(null));
        dev.mog.client.core.Modules.get("cosmetics").action = () -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(new MogCosmeticsScreen(null));
        KeyMapping.Category cat;
        try { cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("moglauncher", "main")); }
        catch (Throwable t) { cat = KeyMapping.Category.MISC; }
        menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.moglauncher.menu", InputConstants.Type.KEYSYM, 344, cat));
        emoteKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.moglauncher.emotes", InputConstants.Type.KEYSYM, 77, cat));
        inspectKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.moglauncher.inspect", InputConstants.Type.KEYSYM, 86, cat));
        pingKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.moglauncher.ping", InputConstants.Type.MOUSE, 2, cat)); // колёсико
        pingKey2 = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.moglauncher.ping2", InputConstants.Type.KEYSYM, 298, cat)); // F9 — та же метка
        // чат: ивенты с координатами и служебные метки друзей [MOG]
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.ALLOW_GAME.register((msg, overlay) -> {
            if (overlay) return true;
            String t = msg.getString();
            if (MogMarkers.onTagged(t, null)) return false;
            MogMarkers.onServerMessage(t);
            return true;
        });
        // сообщение с @ в начале — в командный чат MogLauncher, а не всем
        net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents.ALLOW_CHAT.register(msg -> {
            if (msg.startsWith("@") && dev.mog.client.core.Squad.inSquad()) { dev.mog.client.core.Squad.chat(msg.substring(1)); return false; }
            return true;
        });
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.ALLOW_CHAT.register((msg, signed, sender, params, time) -> {
            String t = msg.getString();
            if (t.contains(MogMarkers.TAG)) return !MogMarkers.onTagged(t, sender != null ? sender.name() : null);
            return true;
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> { MogMarkers.clear(); MogCosmetics.reset(); dev.mog.client.core.SkinShare.reset(); dev.mog.client.core.Squad.reset(); });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((h, s, c) -> dev.mog.client.core.SkinShare.load(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir()));
        dev.mog.client.core.Bridge.configDir = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir();
        dev.mog.client.core.SkinShare.host = new dev.mog.client.core.SkinShare.Host() {
            public void sendMsg(String to, String text) { if (!dev.mog.client.core.SkinShare.okTo(to)) return; var c = net.minecraft.client.Minecraft.getInstance().getConnection(); if (c != null) c.sendCommand("msg " + to + " " + text); }
            public java.util.List<String> online() { var c = net.minecraft.client.Minecraft.getInstance().getConnection(); java.util.List<String> l = new java.util.ArrayList<>(); if (c != null) for (var i : c.getOnlinePlayers()) l.add(i.getProfile().name()); return l; }
            public String me() { var p = net.minecraft.client.Minecraft.getInstance().player; return p == null ? "" : p.getScoreboardName().toLowerCase(java.util.Locale.ROOT); }
            public Object texture(String key, int[] argb) {
                var img = new com.mojang.blaze3d.platform.NativeImage(64, 64, true);
                for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) img.setPixel(x, y, argb[y * 64 + x]);
                var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("moglauncher", "skins/" + key + "_" + Integer.toHexString(java.util.Arrays.hashCode(argb) & 0xFFFFFF));
                net.minecraft.client.Minecraft.getInstance().getTextureManager().register(id, new net.minecraft.client.renderer.texture.DynamicTexture(id::toString, img));
                return id;
            }
        };
        MogSort.init();
        // островок музыки: кнопки нажимаются, когда открыт чат
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((cl, screen, sw, sh) -> {
            if (screen instanceof net.minecraft.client.gui.screens.ChatScreen)
                net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.allowMouseClick(screen).register((sc, e) -> !dev.mog.client.core.MusicIsland.click(e.x(), e.y()));
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!mogReported && mc.player != null) { mogReported = true; String bad = mixinReport(); if (!bad.isEmpty()) dev.mog.client.core.Mc.notify("Не встроилось: " + bad); }
            MogSort.tick(mc);
            while (menuKey.consumeClick()) if (mc.gui.screen() == null) mc.gui.setScreen(new MogPulseScreen());
            if (dev.mog.client.core.Features.markKeys() == 1 && mc.gui.screen() == null) mc.gui.setScreen(new MogPulseScreen(null, dev.mog.client.core.PulseGui.Page.MARKS));
            while (emoteKey.consumeClick()) if (mc.gui.screen() == null && dev.mog.client.core.Modules.on("emotes")) mc.gui.setScreen(new MogEmoteScreen());
            MogBinds.tick(mc);
            MogCosmetics.tick(mc);
            MogSkinApply.tick(mc);
            MogSelfTest.tick(mc);
            dev.mog.client.core.SkinShare.tick(MogMarkers.mogUsers, MogSettings.friends);
            MogMarkers.scanBossBars();
            MogMarkers.scanStructures();
            dev.mog.client.core.Bridge.tick(MogMarkers.mogUsers);
            dev.mog.client.core.Features.tick();
            if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen ps && ps.showsPauseMenu()) mc.gui.setScreen(new MogPauseScreen());
            if (mc.player != null) dev.mog.client.core.Modules.tickKeys(mc.gui.screen() == null);
            while (pingKey.consumeClick()) if (mc.gui.screen() == null) MogMarkers.ping();
            while (pingKey2.consumeClick()) if (mc.gui.screen() == null) MogMarkers.ping();
            while (inspectKey.consumeClick()) {
                if (mc.gui.screen() != null || mc.player == null) continue;
                AbstractClientPlayer t = mc.crosshairPickEntity instanceof AbstractClientPlayer p ? p : null;
                if (t == null) { var m = MogTeam.mates(mc, 1); if (!m.isEmpty()) t = m.get(0); }
                if (t != null) mc.gui.setScreen(new MogInspectScreen(t));
            }
            if (mc.gui.screen() instanceof TitleScreen) mc.gui.setScreen(new MogTitleScreen());
            if (mc.player != null) {
                if (MogSettings.fullbright) {
                    if (!mc.player.hasEffect(MobEffects.NIGHT_VISION))
                        mc.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, -1, 0, true, false, false));
                } else if (mc.player.hasEffect(MobEffects.NIGHT_VISION) && mc.player.getEffect(MobEffects.NIGHT_VISION).getDuration() == -1) {
                    mc.player.removeEffect(MobEffects.NIGHT_VISION);
                }
            }
        });
        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register(MogWorld::blockOutline);
        LevelRenderEvents.AFTER_SOLID_FEATURES.register(MogWorld::targetBox);
        LevelRenderEvents.AFTER_SOLID_FEATURES.register(MogWorld::fx);
        LevelRenderEvents.AFTER_SOLID_FEATURES.register(MogWorld::fxLate);
        net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, ctx) -> {
            if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> r)
                { helper.register(new MogCosmeticLayer((net.minecraft.client.renderer.entity.RenderLayerParent) r)); }
        });
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClientSide()) { MogWorld.target = entity; dev.mog.client.core.Features.onAttack(entity); }
            return InteractionResult.PASS;
        });
        HudElementRegistry.addFirst(Identifier.fromNamespaceAndPath("moglauncher", "motion_blur"), (g, tick) -> {
            if (dev.mog.client.core.Modules.on("motion_blur")) new dev.mog.client.core.Gx(g).motionBlur((float) (dev.mog.client.core.Modules.get("motion_blur").s("strength").num / 100.0));
            else dev.mog.client.core.Gx.motionBlurReset();
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("moglauncher", "hud"), MogHud::render);
        // свой прицел вместо стандартного
        HudElementRegistry.replaceElement(net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.CROSSHAIR, vanilla -> (g, tick) -> {
            if (!dev.mog.client.core.Cross.enabled) { vanilla.extractRenderState(g, tick); return; }
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.gui.hud.isHidden() || !mc.options.getCameraType().isFirstPerson() || mc.player == null || mc.player.isSpectator()) return;
            // рисуем в настоящих пикселях экрана — ровно по центру, без сдвига на полпикселя
            var win = mc.getWindow();
            int sc = Math.max(1, win.getGuiScale());
            var m = g.pose();
            m.pushMatrix(); m.scale(1f / sc, 1f / sc);
            MogCrosshair.draw(g, win.getWidth() / 2, win.getHeight() / 2, win.getHeight());
            m.popMatrix();
        });
    }
}
