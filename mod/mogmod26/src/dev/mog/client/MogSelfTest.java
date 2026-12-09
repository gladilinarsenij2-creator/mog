package dev.mog.client;

import java.nio.file.Files;
import net.minecraft.client.Minecraft;

/** Самопроверка для GitHub Actions: только если есть config/moglauncher-selftest.txt (у игроков его нет). */
public final class MogSelfTest {
    private MogSelfTest() {}
    private static double[] p0(net.minecraft.client.Minecraft mc) { var c = mc.gameRenderer.mainCamera().position(); return new double[] { c.x, c.y, c.z }; }
    private static int stage = -1, t, mogWait; private static java.util.concurrent.CompletableFuture<?> mogReload;
    public static void tick(Minecraft mc) {
        if (stage == -1) {
            var f = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("moglauncher-selftest.txt");
            stage = Files.exists(f) ? 0 : 99;
            try { if (stage == 0 && Files.readString(f).contains("server")) { stage = 1; System.out.println("[MOGTEST] жду входа на сервер"); } } catch (Exception ignored) {}
        }
        if (stage >= 99) return;
        t++;
        if (stage >= 6 && stage < 99) dev.mog.client.core.Bridge.connected = true;
        try {
            if (stage == 0 && mc.gui.screen() instanceof MogTitleScreen && t > 120 && t < 125) net.minecraft.client.Screenshot.grab(mc, false); // главное меню
            if (stage == 0 && mc.level == null && mc.gui.screen() instanceof net.minecraft.client.gui.screens.TitleScreen && t > 130 || stage == 0 && t > 160 && mc.level == null) {
                stage = 1; t = 0;
                net.minecraft.client.Screenshot.grab(mc, false);
                System.out.println("[MOGTEST] создаю мир");
                MogCosmetics.myHat = "crown_royal"; MogCosmetics.myBack = "wings_fire"; MogCosmetics.myNeck = "chain_gold"; MogCosmetics.myPet = "pet_panda";
                var ls = new net.minecraft.world.level.LevelSettings("MogTest" + System.currentTimeMillis() % 10000, net.minecraft.world.level.GameType.CREATIVE,
                    net.minecraft.world.level.LevelSettings.DifficultySettings.DEFAULT, true, net.minecraft.world.level.WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(ls.levelName(), ls, net.minecraft.world.level.levelgen.WorldOptions.defaultWithRandomSeed(),
                    reg -> reg.lookupOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET).getOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT).value().createWorldDimensions(),
                    mc.gui.screen());
            } else if (stage == 1 && mc.player != null && t > 60) {
                System.out.println("[MOGTEST] вошёл, сервер=" + (mc.getCurrentServer() != null));
                stage = 2; t = 0;
                System.out.println("[MOGTEST] в мире, миксины: " + (MogClient.mixinReport().isEmpty() ? "все" : "НЕТ " + MogClient.mixinReport()));
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                dev.mog.client.core.Emotes.play(dev.mog.client.core.Emotes.ALL[0]);
                System.out.println("[MOGTEST] эмоция запущена, поза=" + java.util.Arrays.toString(dev.mog.client.core.Emotes.pose()));
            } else if (stage == 2 && t == 15) {
                var c = mc.getConnection();
                c.sendCommand("item replace entity @s armor.chest with minecraft:elytra");
                c.sendCommand("tp @s ~ ~40 ~ 0 0");
            } else if (stage == 2 && t == 22) {
                var srv = mc.getSingleplayerServer(); var id = mc.player.getUUID();
                if (srv != null) srv.execute(() -> { var sp = srv.getPlayerList().getPlayer(id); if (sp != null) sp.startFallFlying(); });
            } else if (stage == 2 && t == 34) {
                System.out.println("[MOGTEST] полёт на элитрах: " + mc.player.isFallFlying());
                net.minecraft.client.Screenshot.grab(mc, false);
                var c = mc.getConnection();
                c.sendCommand("item replace entity @s armor.chest with minecraft:air");
                c.sendCommand("tp @s ~ -60 ~ 0 0");
            } else if (stage == 2 && t > 80) {
                stage = 3; t = 0;
                System.out.println("[MOGTEST] эмоция ещё идёт: " + (dev.mog.client.core.Emotes.pose() != null));
                net.minecraft.client.Screenshot.grab(mc, false);
                dev.mog.client.core.Emotes.stop();
                var c = mc.getConnection();
                for (String g : new String[] { "minecraft:player_head", "minecraft:diamond_sword", "minecraft:golden_apple 5" })
                    c.sendCommand("give @s " + g);
                String big = "minecraft:stone[minecraft:item_model=\"mogtest:big\"]";
                c.sendCommand("item replace entity @s weapon.offhand with " + big);
                c.sendCommand("item replace entity @s inventory.0 with " + big);
                c.sendCommand("item replace entity @s inventory.5 with minecraft:player_head");
                c.sendCommand("gamemode survival");
                c.sendCommand("tp @s ~ ~ ~ 0 0");
                c.sendCommand("summon zombie ~ ~ ~3 {NoAI:1b,Rotation:[180f,0f],equipment:{mainhand:{id:\"minecraft:golden_apple\",count:1}}}");
                for (String ar : new String[] { "head diamond_helmet", "chest netherite_chestplate", "legs diamond_leggings", "feet diamond_boots" }) c.sendCommand("item replace entity @s armor." + ar.split(" ")[0] + " with minecraft:" + ar.split(" ")[1]);
                c.sendCommand("effect give @s regeneration 8 0");
                dev.mog.client.core.Modules.get("keystrokes").set(true); MogSettings.armor = true;
                c.sendCommand("effect give @s strength 600 1"); c.sendCommand("effect give @s speed 600 1"); c.sendCommand("effect give @s absorption 120 0");
                dev.mog.client.core.Modules.get("target_ring").s("players").bool = false;
                mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                MogSettings.inventory = true; MogSettings.teammates = true;
            } else if (stage == 3 && t == 29) { // проверка карточки музыки без лаунчера
                dev.mog.client.core.Bridge.connected = true; dev.mog.client.core.Bridge.musicHas = true; dev.mog.client.core.Bridge.musicPlaying = true;
                dev.mog.client.core.Bridge.musicTitle = "Тестовый трек — очень длинное название"; dev.mog.client.core.Bridge.musicArtist = "Исполнитель";
                dev.mog.client.core.Bridge.musicSource = "Яндекс Музыка"; dev.mog.client.core.Bridge.musicPos = 83; dev.mog.client.core.Bridge.musicDur = 214;
            } else if (stage == 3 && t == 30) {
                net.minecraft.client.Screenshot.grab(mc, false); // HUD с предметами
            } else if (stage == 3 && t > 50) {
                stage = 4; t = 0;
                mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            } else if (stage == 4 && t > 40) {
                stage = 5; t = 0;
                net.minecraft.client.Screenshot.grab(mc, false);
                System.out.println("[MOGTEST] инвентарь снят");
            } else if (stage == 5 && t > 30) {
                stage = 6; t = 0;
                mc.gui.setScreen(null);
                MogMarkers.onServerMessage("Обычный АирДроп | Не активирован | x: 12 y: -60 z: 30");
                MogMarkers.onServerMessage("Мистический сундук появился на x: -40 y: -60 z: 25");
                var B = dev.mog.client.core.Bridge.class;
                dev.mog.client.core.Bridge.connected = true; dev.mog.client.core.Bridge.musicHas = true; dev.mog.client.core.Bridge.musicPlaying = true;
                dev.mog.client.core.Bridge.musicTitle = "Kordhell — Murder In My Mind (phonk remix)"; dev.mog.client.core.Bridge.musicDur = 150; dev.mog.client.core.Bridge.musicPos = 40;
                java.util.List<String[]> r = new java.util.ArrayList<>();
                for (int i = 0; i < 20; i++) r.add(new String[] { "Phonk Track " + (i + 1), "Artist " + i, i % 5 == 0 ? "radio" : "track" });
                dev.mog.client.core.Bridge.results = r; dev.mog.client.core.Bridge.resultsTitle = "Фонк"; dev.mog.client.core.Bridge.musicIndex = 2;
            } else if (stage == 6 && t == 1) {
                var c = mc.getConnection();
                c.sendCommand("item replace entity @s hotbar.0 with minecraft:netherite_sword[minecraft:enchantments={\"minecraft:sharpness\":255}]");
                c.sendCommand("kill @e[type=zombie]");
                c.sendCommand("summon husk ^ ^ ^2.5 {NoAI:1b}");
                for (int i = 0; i < 4; i++) c.sendCommand("summon item ^" + (i - 1.5) + " ^2 ^3 {Item:{id:\"minecraft:diamond_sword\",count:1},Motion:[0.0,0.5,0.0],PickupDelay:32767s}");
                dev.mog.client.core.Modules.get("motion_blur").set(true);
                dev.mog.client.core.Modules.get("motion_blur").s("strength").num = 35;
                dev.mog.client.core.Modules.get("item_skins").s("sword_art").mode = 2;
                dev.mog.client.core.Modules.get("item_skins").s("totem_art").mode = 1;
                dev.mog.client.core.Modules.get("style_presets").s("style").mode = 0;
                dev.mog.client.core.Modules.get("style_presets").set(true);
                dev.mog.client.core.Modules.get("custom_hand").set(true);
                dev.mog.client.core.Modules.get("custom_hand").s("scale").num = 1.6;
                dev.mog.client.core.Modules.get("custom_hand").s("rx").num = -25;
                dev.mog.client.core.Modules.get("custom_hand").s("ry").num = 30;
                dev.mog.client.core.Modules.get("custom_hand").s("rz").num = 35;
                dev.mog.client.core.Modules.get("custom_hand").s("x").num = -0.2;
                c.sendCommand("give @s totem_of_undying 1");
                c.sendCommand("item replace entity @s weapon.offhand with totem_of_undying");
                c.sendCommand("give @s diamond_sword 1");
                mc.player.getInventory().setSelectedSlot(0);
            } else if (stage == 6 && t == 6) {
                net.minecraft.world.entity.Entity best = null; double bd = 99;
                for (var e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.monster.Enemy && e != mc.player) { double d = e.distanceTo(mc.player); if (d < bd) { bd = d; best = e; } }
                System.out.println("[MOGTEST] хаск найден: " + (best != null) + " dist=" + bd);
                if (best != null) mc.gameMode.attack(mc.player, best);
            } else if (stage == 6 && t == 10) {
                System.out.println("[MOGTEST] эффектов убийства в очереди: " + dev.mog.client.core.WorldFx.killCount());
            } else if (stage == 6 && (t == 41 || t == 52)) {
                if (t == 41) mc.gui.setScreen(new MogHudScreen(null)); else mc.gui.setScreen(null);
            } else if (stage == 6 && (t == 12 || t == 24 || t == 36 || t == 46 || t == 60)) {
                if (t == 36 || t == 46) mc.player.setYRot(mc.player.getYRot() + 25);
                net.minecraft.client.Screenshot.grab(mc, false);
            } else if (stage == 6 && t == 70) {
                dev.mog.client.core.Bridge.connected = true;
                net.minecraft.client.Screenshot.grab(mc, false);
                System.out.println("[MOGTEST] HUD с метками и музыкой снят");
            } else if (stage == 6 && t > 50) {
                stage = 7; t = 0;
                mc.gui.setScreen(new MogPulseScreen(null, dev.mog.client.core.PulseGui.Page.MODULES));
            } else if (stage == 7) {
                dev.mog.client.core.Bridge.connected = true;
                if (t == 30) net.minecraft.client.Screenshot.grab(mc, false);
                if (t == 35) mc.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen("", false));
                if (t == 60) net.minecraft.client.Screenshot.grab(mc, false);
                if (t == 72) mc.reloadResourcePacks();
                if (t == 90) net.minecraft.client.Screenshot.grab(mc, false);
                if (t > 140) { stage = 8; t = 0; mc.gui.setScreen(null); }

            } else if (stage == 8) {
                var H = dev.mog.client.core.Modules.get("custom_hand");
                if (t == 1) {
                    dev.mog.client.core.Modules.get("item_skins").set(true); dev.mog.client.core.Modules.get("item_skins").s("sword_art").mode = 2;
                    dev.mog.client.core.Modules.get("motion_blur").set(false);
                    dev.mog.client.core.Modules.get("style_presets").set(false);
                    var d = mc.getResourcePackDirectory().resolve("hit3d");
                    var m = d.resolve("assets/minecraft/models/item"); Files.createDirectories(m);
                    Files.writeString(d.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"3d\",\"min_format\":[88,0],\"max_format\":[88,0]}}");
                    var tx = d.resolve("assets/minecraft/textures/item"); Files.createDirectories(tx);
                    var bi = new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) bi.setRGB(x, y, 0xFF000000 | ((x + y) % 3 == 0 ? 0x7A3FE0 : 0xB088FF));
                    javax.imageio.ImageIO.write(bi, "png", tx.resolve("netherite_sword.png").toFile());
                    StringBuilder el = new StringBuilder();
                    for (int i = 0; i < 11; i++) { int a = 2 + i; el.append(i > 0 ? "," : "").append("{\"from\":[" + a + "," + a + ",7],\"to\":[" + (a + 2) + "," + (a + 2) + ",9],\"faces\":{\"north\":{\"uv\":[0,0,2,2],\"texture\":\"#t\"},\"south\":{\"uv\":[0,0,2,2],\"texture\":\"#t\"},\"east\":{\"uv\":[0,0,2,2],\"texture\":\"#t\"},\"west\":{\"uv\":[0,0,2,2],\"texture\":\"#t\"},\"up\":{\"uv\":[0,0,2,2],\"texture\":\"#t\"},\"down\":{\"uv\":[0,0,2,2],\"texture\":\"#t\"}}}"); }
                    el.append(",{\"from\":[1,6,7.5],\"to\":[11,7,8.5],\"rotation\":{\"angle\":-45,\"axis\":\"z\",\"origin\":[6,6,8]},\"faces\":{\"north\":{\"uv\":[0,0,10,1],\"texture\":\"#t\"},\"south\":{\"uv\":[0,0,10,1],\"texture\":\"#t\"},\"up\":{\"uv\":[0,0,10,1],\"texture\":\"#t\"},\"down\":{\"uv\":[0,0,10,1],\"texture\":\"#t\"},\"east\":{\"uv\":[0,0,1,1],\"texture\":\"#t\"},\"west\":{\"uv\":[0,0,1,1],\"texture\":\"#t\"}}}");
                    Files.writeString(m.resolve("netherite_sword.json"), "{\"parent\":\"minecraft:item/handheld\",\"textures\":{\"t\":\"minecraft:item/netherite_sword\",\"particle\":\"minecraft:item/netherite_sword\"},\"elements\":[" + el + "]}");
                    var repo = mc.getResourcePackRepository(); repo.reload();
                    var sel = new java.util.ArrayList<>(repo.getSelectedIds()); sel.add("file/hit3d"); repo.setSelected(sel);
                    System.out.println("[MOGTEST] 3д-пак: " + repo.getSelectedIds());
                    mogReload = mc.reloadResourcePacks();
                    var c = mc.getConnection();
                    c.sendCommand("tp @s ~ ~ ~ 0 10"); c.sendCommand("fill ~-2 ~ ~1 ~2 ~3 ~1 oak_planks"); c.sendCommand("fill ~1 ~ ~-1 ~1 ~3 ~1 spruce_planks");
                    mc.player.getInventory().setSelectedSlot(0);
                    H.set(false);
                }
                if (t > 2 && t < 1000) { if (mogReload == null || !mogReload.isDone()) { t = 3; return; } if (++mogWait < 80) return; t = 1000; }
                if (t == 1020) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] 3d: рука выкл, свой меч=" + dev.mog.client.core.Mc.customItem("netherite_sword")); H.set(true); H.s("scale").num = 1.0; H.s("rx").num = 0; H.s("ry").num = 0; H.s("rz").num = 0; H.s("x").num = 0; H.s("y").num = 0; H.s("z").num = 0; }
                if (t == 1026) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] 3d: рука вкл 1.0"); H.s("scale").num = 1.6; H.s("rx").num = -25; H.s("ry").num = 45; H.s("rz").num = 35; H.s("x").num = -0.1; H.s("z").num = 0.35; }
                if (t == 1032) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] 3d: рука 1.4"); }
                if (t > 1040) { stage = 9; t = 0; }

            } else if (stage == 9) {
                if (t == 1) {
                    dev.mog.client.core.Modules.get("custom_hand").set(false);
                    for (String id : new String[] { "coords_hud", "module_list", "session_stats", "totem_tracker" }) dev.mog.client.core.Modules.get(id).set(true);
                    var c = mc.getConnection();
                    c.sendCommand("fill ~-14 ~ ~-14 ~14 ~4 ~14 air"); c.sendCommand("fill ~-14 ~-2 ~-14 ~14 ~-2 ~14 water"); c.sendCommand("fill ~-14 ~-1 ~-14 ~14 ~-1 ~14 ice");
                    c.sendCommand("tp @s ~ ~ ~ -90 12");
                }
                for (int st = 0; st < 1; st++) {
                    int base = 20 + st * 300;
                    if (t == base) { var p = mc.player; double yaw = Math.toRadians(p.getYRot()); double lx = -Math.sin(yaw), lz = Math.cos(yaw);
                        dev.mog.client.core.Bukhanka.start(p.getX() + lx * 6, p.getY(), p.getZ() + lz * 6, -lz, lx, null); System.out.println("[MOGTEST] буханка, этап " + st); }
                    for (int k : new int[] { 60, 100 }) if (t == base + k) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] буханка этап=" + st + " t=" + k / 20.0); }
                }
                if (t == 340) { dev.mog.client.core.Modules.get("weather").set(true); dev.mog.client.core.Modules.get("weather").s("mode").mode = 6;
                    mc.getConnection().sendCommand("summon husk ^ ^ ^4 {NoAI:1b,PersistenceRequired:1b}"); }
                if (t == 360) { for (var e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.monster.zombie.Husk h && h.distanceTo(mc.player) < 8) { dev.mog.client.core.Features.deathTest(h, 2); System.out.println("[MOGTEST] смерть: телекинез"); break; } }
                if (t == 378) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] телекинез + осень"); }
                if (t == 400) { mc.getConnection().sendCommand("tp @s ~ ~25 ~ ~ 80"); }
                if (t == 412) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] круг приземления, падение=" + mc.player.fallDistance); }
                if (t == 445) { mc.getConnection().sendCommand("tp @s ~ -59 ~ ~ 10"); dev.mog.client.core.Modules.get("weather").set(false); dev.mog.client.core.Modules.get("potions").set(true); mc.getConnection().sendCommand("effect give @s speed 300 1"); mc.getConnection().sendCommand("effect give @s strength 300 2"); }
                if (t == 455) { dev.mog.client.core.StudioGui.test(0); mc.gui.setScreen(new MogPulseScreen(null, dev.mog.client.core.PulseGui.Page.STUDIO)); }
                if (t == 470) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] студия: модули, Зелья"); dev.mog.client.core.StudioGui.test(1); }
                if (t == 478) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] студия: схема HUD"); dev.mog.client.core.StudioGui.test(2); }
                if (t == 486) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] студия: профиль Compact HUD"); dev.mog.client.core.StudioGui.test(4); }
                if (t == 494) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] студия: профиль Wide HUD"); dev.mog.client.core.StudioGui.test(3); }
                if (t == 504) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] студия: применён Compact HUD"); System.out.println("[MOGTEST] профили: " + dev.mog.client.core.StudioGui.test(5)); }
                if (t == 512) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] студия: мои профили"); mc.gui.setScreen(null); }
                if (t == 520) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] игра после Compact HUD"); }
                if (t == 522) {
                    var c = mc.getConnection();
                    c.sendCommand("scoreboard objectives add mogtest dummy \"ГРИФ #1\""); c.sendCommand("scoreboard objectives setdisplay sidebar mogtest");
                    c.sendCommand("scoreboard players set Баланс mogtest 2098916"); c.sendCommand("scoreboard players set Рилликов mogtest 9870"); c.sendCommand("scoreboard players set Пинг mogtest 96"); dev.mog.client.core.Modules.get("weather").set(true); dev.mog.client.core.Modules.get("weather").s("mode").mode = 3; dev.mog.client.core.Modules.get("hud_style").s("look").mode = 1;
                    try { var img = new java.awt.image.BufferedImage(320, 200, java.awt.image.BufferedImage.TYPE_INT_RGB); var g2 = img.createGraphics();
                        g2.setPaint(new java.awt.GradientPaint(0, 0, new java.awt.Color(0x7C3AED), 320, 200, new java.awt.Color(0x06B6D4))); g2.fillRect(0, 0, 320, 200);
                        g2.setColor(new java.awt.Color(255, 255, 255, 90)); for (int i = 0; i < 12; i++) g2.fillOval(20 + i * 25, 30 + (i % 3) * 40, 30, 30); g2.dispose();
                        java.nio.file.Path tmp = java.nio.file.Files.createTempFile("mogbg", ".jpg"); javax.imageio.ImageIO.write(img, "jpg", tmp.toFile());
                        dev.mog.client.core.InvSkin.save(tmp); System.out.println("[MOGTEST] картинка инвентаря: " + dev.mog.client.core.InvSkin.hasImage());
                    } catch (Throwable e) { System.out.println("[MOGTEST] картинка: ошибка " + e); }
                }
                if (t == 534) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] скорборд обычный"); dev.mog.client.core.HudLayout.ALL.get("scoreboard").s = 0.6f; }
                if (t == 540) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] скорборд 0.6"); mc.gui.setScreen(new MogHudScreen(null)); }
                if (t == 548) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] редактор HUD: все плашки"); mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)); }
                if (t == 552) { try { var sc = (net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) mc.gui.screen(); var a = (dev.mog.client.mixin.ContainerAcc) sc;
                        var sl = a.mog$menu().slots.get(20); double k = mc.getWindow().getGuiScale();
                        org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().handle(), (a.mog$left() + sl.x + 8) * k, (a.mog$top() + sl.y + 8) * k);
                    } catch (Throwable e) { System.out.println("[MOGTEST] мышь: " + e); } }
                if (t == 560) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] инвентарь с картинкой, наведение=" + (dev.mog.client.core.InvSkin.hovered != null)); }
                if (t == 566) { mc.gui.setScreen(new MogPulseScreen(null, dev.mog.client.core.PulseGui.Page.STUDIO)); dev.mog.client.core.StudioGui.test(6); }
                if (t == 574) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] меню: все модули"); dev.mog.client.core.StudioGui.test(7); }
                if (t == 580) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] меню: поиск «размер»"); mc.gui.setScreen(null); }
                if (t == 586) { var M = dev.mog.client.core.Modules.get("trails"); M.set(true); M.s("type").mode = 5; dev.mog.client.core.Modules.get("weather").set(false);
                    mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); mc.getConnection().sendCommand("effect give @s slowness 30 1"); }
                if (t > 586 && t < 650 && t % 2 == 0) mc.getConnection().sendCommand("tp @s ~0.3 ~ ~ 0 15");
                if (t == 606) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] дебафф + след кристаллы"); dev.mog.client.core.Modules.get("trails").s("type").mode = 6; }
                if (t == 626) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] след аврора " + dev.mog.client.core.WorldFx.trailDbg + " build=" + dev.mog.client.core.WorldFx.buildLate(0,0,0).size()); dev.mog.client.core.Modules.get("trails").s("type").mode = 7; }
                if (t == 646) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] след плазма"); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); }
                if (t == 652) { dev.mog.client.core.Modules.get("trails").set(false);
                    var hg = dev.mog.client.core.Modules.get("hand_glow"); hg.set(true); hg.s("color").mode = 6; hg.s("color2").mode = 4;
                    mc.getConnection().sendCommand("item replace entity @s weapon.offhand with totem_of_undying"); mc.getConnection().sendCommand("item replace entity @s weapon.mainhand with diamond_sword");
                    try { var img = new java.awt.image.BufferedImage(300, 300, java.awt.image.BufferedImage.TYPE_INT_RGB); var g2 = img.createGraphics();
                        g2.setPaint(new java.awt.GradientPaint(0, 0, new java.awt.Color(0xF43F5E), 300, 300, new java.awt.Color(0x3B0764))); g2.fillRect(0, 0, 300, 300);
                        g2.setColor(java.awt.Color.WHITE); g2.fillOval(90, 90, 120, 120); g2.dispose();
                        var f = java.nio.file.Files.createTempFile("mogart", ".jpg"); javax.imageio.ImageIO.write(img, "jpg", f.toFile());
                        dev.mog.client.core.Cover.setTest(f.toString());
                    } catch (Throwable e) { System.out.println("[MOGTEST] обложка: " + e); } }
                if (t > 652 && t < 700) { var B = dev.mog.client.core.Bridge.class; dev.mog.client.core.Bridge.connected = true; dev.mog.client.core.Bridge.musicHas = true; dev.mog.client.core.Bridge.musicPlaying = true;
                    dev.mog.client.core.Bridge.musicTitle = "Murder In My Mind (phonk remix)"; dev.mog.client.core.Bridge.musicArtist = "Kordhell"; dev.mog.client.core.Bridge.musicSource = "Яндекс Музыка"; dev.mog.client.core.Bridge.musicDur = 180; dev.mog.client.core.Bridge.musicPos = 61; }
                if (t == 670) { var H = dev.mog.client.core.Modules.get("custom_hand"); H.set(true); H.s("ox").num = 0.6; H.s("oy").num = 0.25; H.s("orz").num = 30; } if (t == 679) dev.mog.client.core.Features.dbg = ""; if (t == 680) { System.out.println("[MOGTEST] glow dbg: " + dev.mog.client.core.Features.dbg); net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] подсветка меча и тотема, обложка: " + dev.mog.client.core.Cover.get()); }
                if (t == 686) { mc.gui.setScreen(new MogPulseScreen(null, dev.mog.client.core.PulseGui.Page.STUDIO)); dev.mog.client.core.StudioGui.test(6); }
                if (t == 694) { int ok = 0; for (int i = 0; i < dev.mog.client.core.Profiles.ALL.length; i++) { try { dev.mog.client.core.Profiles.apply(i); ok++; } catch (Throwable e) { System.out.println("[MOGTEST] ошибка профиля " + dev.mog.client.core.Profiles.ALL[i].name() + ": " + e); } } System.out.println("[MOGTEST] профили применены: " + ok + "/" + dev.mog.client.core.Profiles.ALL.length); }
                if (t == 696) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] меню: гладкий текст"); mc.gui.setScreen(null); }
                if (t == 698) { mc.getConnection().sendCommand("summon husk ^ ^ ^3 {NoAI:1b,PersistenceRequired:1b}"); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); }
                if (t == 708) { var tr = dev.mog.client.core.Modules.get("target_ring"); tr.set(true); tr.s("style").mode = 2; dev.mog.client.core.Modules.get("hit_color").set(true);
                    for (var e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.monster.zombie.Husk h && h.distanceTo(mc.player) < 5) { dev.mog.client.core.Features.onAttack(h); System.out.println("[MOGTEST] удар: цвет контура " + Integer.toHexString(dev.mog.client.core.Features.hitGlowColor(h))); break; } }
                if (t == 711) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] наводка квадрат + подсветка при ударе"); }
                if (t == 716) { try { if (mc.crosshairPickEntity instanceof net.minecraft.world.entity.LivingEntity le && mc.getSingleplayerServer() != null) { var se = mc.getSingleplayerServer().overworld().getEntity(le.getUUID()); if (se instanceof net.minecraft.world.entity.LivingEntity sl) sl.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE)); } } catch (Throwable ignored) {} var tp = dev.mog.client.core.Modules.get("target_plate"); tp.set(true); tp.s("mobs").bool = true; tp.s("hold").num = 5;
                    dev.mog.client.core.Modules.get("winter_ui").set(true); dev.mog.client.core.Modules.get("pvp_status").set(true); dev.mog.client.core.Modules.get("target_ring").set(false); }
                if (t == 724) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] табличка над целью + PvP статус + зимний хотбар, пинг=" + dev.mog.client.core.Mc.ping(mc.player) + " видно=" + dev.mog.client.core.Mc.canSee(mc.player)); }
                if (t == 728) { mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)); }
                if (t == 729) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] анимация открытия инвентаря"); }
                if (t == 736) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] зимний инвентарь"); mc.gui.setScreen(null); }
                if (t == 740) { mc.player.getInventory().setItem(mc.player.getInventory().getSelectedSlot(), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD));
                    dev.mog.client.core.Modules.get("chat_editor").set(true); dev.mog.client.core.ViewModel.open = true; dev.mog.client.core.ViewModel.cat = 1;
                    dev.mog.client.core.ViewModel.set(1, "", 4, 90); dev.mog.client.core.ViewModel.set(1, "", 5, 35);
                    mc.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen("", false)); }
                if (t == 750) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] View Model: меч боком, ry=" + dev.mog.client.core.ViewModel.get(mc.player.getMainHandItem(), "", "ry") + " группа=" + dev.mog.client.core.ViewModel.cat(mc.player.getMainHandItem())); mc.gui.setScreen(null); }
                if (t == 751) { MogCosmetics.myHat = "crown_royal"; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); }
                if (t == 755) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] новая корона"); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); }
                if (t == 757) { dev.mog.client.core.AiChat.ask("сделай лёд", null); dev.mog.client.core.AiChat.reply("Конфиг «Лёд»: зимний инвентарь, ледяные сердца, снежинки и голубые эффекты.", java.util.List.of(new String[] { "Применить «Лёд»", "мод: winter_ui on 1" }, new String[] { "Отмена", "мод: winter_ui on 0" })); dev.mog.client.core.AiChat.open = true; mc.gui.setScreen(new MogPulseScreen()); }
                if (t == 763) { net.minecraft.client.Screenshot.grab(mc, false); System.out.println("[MOGTEST] помощник в правом шифте"); mc.gui.setScreen(null); }
                if (t > 766) { stage = 99; System.out.println("[MOGTEST] готово"); mc.stop(); }
            }
        } catch (Throwable e) { System.out.println("[MOGTEST] ошибка: " + e); e.printStackTrace(System.out); stage = 99; }
    }
}
