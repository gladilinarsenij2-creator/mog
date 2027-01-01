package dev.mog.client;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import dev.mog.client.core.SkinShare;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/** Свой скин из редактора: подменяем скин игрока прямо в игре (полностью, с внешним слоем), у игроков с MogLauncher. */
public final class MogSkinApply {
    private MogSkinApply() {}
    private static Field f;
    private static final Map<PlayerInfo, Supplier<PlayerSkin>> orig = new WeakHashMap<>();
    private static final Map<PlayerInfo, Identifier> applied = new WeakHashMap<>();
    private static int tick;

    @SuppressWarnings("unchecked")
    public static void tick(Minecraft mc) {
        if (mc.getConnection() == null || ++tick % 10 != 0) return;
        try {
            if (f == null) { for (Field x : PlayerInfo.class.getDeclaredFields()) if (Supplier.class.isAssignableFrom(x.getType())) { f = x; f.setAccessible(true); } }
            if (f == null) return;
            for (PlayerInfo pi : mc.getConnection().getOnlinePlayers()) {
                Object tex = SkinShare.textureFor(pi.getProfile().name());
                if (tex instanceof Identifier id) {
                    if (id.equals(applied.get(pi))) continue;
                    Supplier<PlayerSkin> o = orig.computeIfAbsent(pi, k -> { try { return (Supplier<PlayerSkin>) f.get(k); } catch (Exception e) { return null; } });
                    if (o == null) continue;
                    ClientAsset.Texture body = new ClientAsset.ResourceTexture(id, id);
                    f.set(pi, (Supplier<PlayerSkin>) () -> { PlayerSkin s = o.get(); return new PlayerSkin(body, s.cape(), s.elytra(), PlayerModelType.WIDE, false); });
                    applied.put(pi, id);
                } else if (applied.containsKey(pi)) {
                    f.set(pi, orig.remove(pi)); applied.remove(pi);
                }
            }
        } catch (Throwable ignored) {}
    }
}
