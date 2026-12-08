package dev.mog.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.class_304;
import net.minecraft.class_3675;
import net.minecraft.class_742;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.class_1269;
import net.minecraft.class_1293;
import net.minecraft.class_1294;
import net.minecraft.class_2960;
import net.minecraft.class_442;

public class MogClient implements ClientModInitializer {
    private static class_304 menuKey, inspectKey, pingKey, pingKey2, emoteKey;

    /** Проверка: какие наши миксины реально встроились (пишем в лог и в уведомление). */
    public static String mixinReport() {
        String[][] c = { {"эффекты","net.minecraft.class_329","mog$effects"},{"анимации","net.minecraft.class_591","mog$emote"},{"предметы","net.minecraft.class_916","mog$flat"},{"Tab","net.minecraft.class_355","mog$badge"} };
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
        try { net.fabricmc.fabric.api.resource.ResourceManagerHelper.registerBuiltinResourcePack(net.minecraft.class_2960.method_60655("moglauncher", "smooth_font"), net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("moglauncher").get(), net.minecraft.class_2561.method_43470("Hit: гладкий шрифт"), net.fabricmc.fabric.api.resource.ResourcePackActivationType.DEFAULT_ENABLED); } catch (Throwable t) { System.out.println("[MOG] шрифт: " + t); }
        class_304.class_11900 cat;
        try { cat = class_304.class_11900.method_74698(class_2960.method_60655("moglauncher", "main")); }
        catch (Throwable t) { cat = class_304.class_11900.field_62556; }
        menuKey = KeyBindingHelper.registerKeyBinding(new class_304("key.moglauncher.menu", class_3675.class_307.field_1668, 344, cat));
        emoteKey = KeyBindingHelper.registerKeyBinding(new class_304("key.moglauncher.emotes", class_3675.class_307.field_1668, 77, cat));
        inspectKey = KeyBindingHelper.registerKeyBinding(new class_304("key.moglauncher.inspect", class_3675.class_307.field_1668, 86, cat));
        pingKey = KeyBindingHelper.registerKeyBinding(new class_304("key.moglauncher.ping", class_3675.class_307.field_1672, 2, cat)); // колёсико
        pingKey2 = KeyBindingHelper.registerKeyBinding(new class_304("key.moglauncher.ping2", class_3675.class_307.field_1668, 298, cat)); // F9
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
            public void sendMsg(String to, String text) { if (!dev.mog.client.core.SkinShare.okTo(to)) return; var c = net.minecraft.class_310.method_1551().method_1562(); if (c != null) c.method_45730("msg " + to + " " + text); }
            public java.util.List<String> online() { var c = net.minecraft.class_310.method_1551().method_1562(); java.util.List<String> l = new java.util.ArrayList<>(); if (c != null) for (var i : c.method_2880()) l.add(i.method_2966().name()); return l; }
            public String me() { var p = net.minecraft.class_310.method_1551().field_1724; return p == null ? "" : p.method_5820().toLowerCase(java.util.Locale.ROOT); }
            public Object texture(String key, int[] argb) {
                var img = new net.minecraft.class_1011(64, 64, true);
                for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) img.method_61941(x, y, argb[y * 64 + x]);
                var id = net.minecraft.class_2960.method_60655("moglauncher", "skins/" + key + "_" + Integer.toHexString(java.util.Arrays.hashCode(argb) & 0xFFFFFF));
                net.minecraft.class_310.method_1551().method_1531().method_4616(id, new net.minecraft.class_1043(id::toString, img));
                return id;
            }
        };
        // стандартное главное меню сразу заменяется на меню MogLauncher
        MogSort.init();
        // островок музыки: кнопки нажимаются, когда открыт чат
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((cl, screen, sw, sh) -> {
            if (screen instanceof net.minecraft.class_408)
                net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.allowMouseClick(screen).register((sc, e) -> !dev.mog.client.core.MusicIsland.click(e.comp_4798(), e.comp_4799()));
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!mogReported && mc.field_1724 != null) { mogReported = true; String bad = mixinReport(); if (!bad.isEmpty()) dev.mog.client.core.Mc.notify("Не встроилось: " + bad); }
            MogSort.tick(mc);
            while (menuKey.method_1436()) if (mc.field_1755 == null) mc.method_1507(new MogPulseScreen());
            if (dev.mog.client.core.Features.markKeys() == 1 && mc.field_1755 == null) mc.method_1507(new MogPulseScreen(null, dev.mog.client.core.PulseGui.Page.MARKS));
            while (emoteKey.method_1436()) if (mc.field_1755 == null && dev.mog.client.core.Modules.on("emotes")) mc.method_1507(new MogEmoteScreen());
            MogBinds.tick(mc);
            MogCosmetics.tick(mc);
            MogSkinApply.tick(mc);
            dev.mog.client.core.SkinShare.tick(MogMarkers.mogUsers, MogSettings.friends);
            MogMarkers.scanBossBars();
            MogMarkers.scanStructures();
            dev.mog.client.core.Bridge.tick(MogMarkers.mogUsers);
            dev.mog.client.core.Features.tick();
            if (mc.field_1755 instanceof net.minecraft.class_433 ps && ps.method_53558()) mc.method_1507(new MogPauseScreen());
            if (mc.field_1724 != null) dev.mog.client.core.Modules.tickKeys(mc.field_1755 == null);
            while (pingKey.method_1436()) if (mc.field_1755 == null) MogMarkers.ping();
            while (pingKey2.method_1436()) if (mc.field_1755 == null) MogMarkers.ping();
            while (inspectKey.method_1436()) {
                if (mc.field_1755 != null || mc.field_1724 == null) continue;
                class_742 t = mc.field_1692 instanceof class_742 p ? p : null;
                if (t == null) { var m = MogTeam.mates(mc, 1); if (!m.isEmpty()) t = m.get(0); }
                if (t != null) mc.method_1507(new MogInspectScreen(t));
            }
            if (mc.field_1755 instanceof class_442) mc.method_1507(new MogTitleScreen());
            // светло в темноте: бесконечное ночное зрение без иконки и частиц (работает и с шейдерами)
            if (mc.field_1724 != null) {
                if (MogSettings.fullbright) {
                    if (!mc.field_1724.method_6059(class_1294.field_5925))
                        mc.field_1724.method_6092(new class_1293(class_1294.field_5925, -1, 0, true, false, false));
                } else if (mc.field_1724.method_6059(class_1294.field_5925) && mc.field_1724.method_6112(class_1294.field_5925).method_5584() == -1) {
                    mc.field_1724.method_6016(class_1294.field_5925);
                }
            }
        });
        MogSettings.load();
        MogCrosshair.load();
        MogBinds.load();
        MogCosmetics.load();
        dev.mog.client.core.Modules.load();
        dev.mog.client.core.HudEditor.openHandSettings = () -> { net.minecraft.class_310.method_1551().method_1507(new MogPulseScreen(null, dev.mog.client.core.PulseGui.Page.MODULES)); dev.mog.client.core.PulseGui.openSettings(dev.mog.client.core.Modules.get("custom_hand")); };
        dev.mog.client.core.HudEditor.openSkins = () -> { net.minecraft.class_310.method_1551().method_1507(new MogPulseScreen(null, dev.mog.client.core.PulseGui.Page.MODULES)); dev.mog.client.core.PulseGui.openSettings(dev.mog.client.core.Modules.get("item_skins")); };
        dev.mog.client.core.HudEditor.openModule = (mod) -> { net.minecraft.class_310.method_1551().method_1507(new MogPulseScreen(null, dev.mog.client.core.PulseGui.Page.MODULES)); dev.mog.client.core.PulseGui.openSettings(mod); };
        dev.mog.client.core.Modules.get("hud_editor").action = () -> net.minecraft.class_310.method_1551().method_1507(new MogHudScreen(null));
        dev.mog.client.core.Modules.get("friends_inv").action = () -> net.minecraft.class_310.method_1551().method_1507(new MogFriendsScreen(null));
        dev.mog.client.core.Modules.get("cosmetics").action = () -> net.minecraft.class_310.method_1551().method_1507(new MogCosmeticsScreen(null));
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register(MogWorld::blockOutline);
        WorldRenderEvents.AFTER_ENTITIES.register(MogWorld::targetBox);
        WorldRenderEvents.AFTER_ENTITIES.register(MogWorld::fx);
        net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, ctx) -> {
            if (renderer instanceof net.minecraft.class_1007<?> r)
                { helper.register(new MogCosmeticLayer((net.minecraft.class_3883) r)); }
        });
        // запоминаем, кого ударили — для квадрата-хитбокса
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.method_8608()) { MogWorld.target = entity; dev.mog.client.core.Features.onAttack(entity); }
            return class_1269.field_5811;
        });
        HudElementRegistry.addFirst(class_2960.method_60655("moglauncher", "motion_blur"), (g, tick) -> {
            if (dev.mog.client.core.Modules.on("motion_blur")) new dev.mog.client.core.Gx(g).motionBlur((float) (dev.mog.client.core.Modules.get("motion_blur").s("strength").num / 100.0));
            else dev.mog.client.core.Gx.motionBlurReset();
        });
        HudElementRegistry.addLast(class_2960.method_60655("moglauncher", "hud"), MogHud::render);
        // свой прицел вместо стандартного
        HudElementRegistry.replaceElement(net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.CROSSHAIR, vanilla -> (g, tick) -> {
            if (!dev.mog.client.core.Cross.enabled) { vanilla.render(g, tick); return; }
            var mc = net.minecraft.class_310.method_1551();
            if (mc.field_1690.field_1842 || mc.field_1690.method_31044() != net.minecraft.class_5498.field_26664 || mc.field_1724 == null || mc.field_1724.method_7325()) return;
            // рисуем в настоящих пикселях экрана — ровно по центру, без сдвига на полпикселя
            var win = mc.method_22683();
            int sc = Math.max(1, win.method_4495());
            var m = g.method_51448();
            m.pushMatrix(); m.scale(1f / sc, 1f / sc);
            MogCrosshair.draw(g, win.method_4489() / 2, win.method_4506() / 2, win.method_4506());
            m.popMatrix();
        });
    }
}
