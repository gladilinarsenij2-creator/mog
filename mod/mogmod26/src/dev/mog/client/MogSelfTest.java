package dev.mog.client;

import java.nio.file.Files;
import net.minecraft.client.Minecraft;

/** Самопроверка для GitHub Actions: только если есть config/moglauncher-selftest.txt (у игроков его нет). */
public final class MogSelfTest {
    private MogSelfTest() {}
    private static int stage = -1, t;
    public static void tick(Minecraft mc) {
        if (stage == -1) stage = Files.exists(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("moglauncher-selftest.txt")) ? 0 : 99;
        if (stage >= 99) return;
        t++;
        try {
            if (stage == 0 && mc.level == null && mc.gui.screen() instanceof net.minecraft.client.gui.screens.TitleScreen || stage == 0 && t > 200 && mc.level == null) {
                stage = 1; t = 0;
                System.out.println("[MOGTEST] создаю мир");
                var ls = new net.minecraft.world.level.LevelSettings("MogTest" + System.currentTimeMillis() % 10000, net.minecraft.world.level.GameType.CREATIVE,
                    net.minecraft.world.level.LevelSettings.DifficultySettings.DEFAULT, true, net.minecraft.world.level.WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(ls.levelName(), ls, net.minecraft.world.level.levelgen.WorldOptions.defaultWithRandomSeed(),
                    reg -> reg.lookupOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET).getOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT).value().createWorldDimensions(),
                    mc.gui.screen());
            } else if (stage == 1 && mc.player != null && t > 60) {
                stage = 2; t = 0;
                System.out.println("[MOGTEST] в мире, миксины: " + (MogClient.mixinReport().isEmpty() ? "все" : "НЕТ " + MogClient.mixinReport()));
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                dev.mog.client.core.Emotes.play(dev.mog.client.core.Emotes.ALL[0]);
                System.out.println("[MOGTEST] эмоция запущена, поза=" + java.util.Arrays.toString(dev.mog.client.core.Emotes.pose()));
            } else if (stage == 2 && t > 80) {
                stage = 3; t = 0;
                System.out.println("[MOGTEST] эмоция ещё идёт: " + (dev.mog.client.core.Emotes.pose() != null));
                net.minecraft.client.Screenshot.grab(mc, false);
                dev.mog.client.core.Emotes.stop();
                var c = mc.getConnection();
                for (String g : new String[] { "minecraft:player_head", "minecraft:chest 3", "minecraft:grass_block 64", "minecraft:diamond_sword", "minecraft:totem_of_undying", "minecraft:ender_chest", "minecraft:netherite_chestplate", "minecraft:golden_apple 5", "minecraft:oak_stairs 16" })
                    c.sendCommand("give @s " + g);
                String big = "minecraft:stone[minecraft:item_model=\"mogtest:big\"]";
                c.sendCommand("item replace entity @s weapon.offhand with " + big);
                c.sendCommand("item replace entity @s inventory.0 with " + big);
                c.sendCommand("item replace entity @s inventory.5 with minecraft:player_head");
                c.sendCommand("gamemode survival");
                MogSettings.inventory = true; MogSettings.teammates = true;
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
            } else if (stage == 5 && t > 60) { stage = 99; System.out.println("[MOGTEST] готово"); mc.stop(); }
        } catch (Throwable e) { System.out.println("[MOGTEST] ошибка: " + e); e.printStackTrace(System.out); stage = 99; }
    }
}
