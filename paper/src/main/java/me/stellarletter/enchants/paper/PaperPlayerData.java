package me.stellarletter.enchants.paper;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import me.stellarletter.enchants.ModInfo;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/**
 * Per-player persistent storage replacing the Fabric data attachments. Values are encoded with
 * the existing data-record codecs and stored as JSON strings in the player's Bukkit PDC
 * (the vanilla {@code custom_data}-style persistent container), so they survive restarts and
 * deaths exactly like the old {@code copyOnDeath} attachments.
 */
public final class PaperPlayerData {
    private PaperPlayerData() {
    }

    public static NamespacedKey key(String path) {
        return new NamespacedKey(ModInfo.MOD_ID, path);
    }

    private static PersistentDataContainer pdc(ServerPlayer player) {
        return player.getBukkitEntity().getPersistentDataContainer();
    }

    public static <T> T get(ServerPlayer player, NamespacedKey key, Codec<T> codec, T fallback) {
        String raw = pdc(player).get(key, PersistentDataType.STRING);
        if (raw == null || raw.isEmpty()) {
            return fallback;
        }
        try {
            JsonElement json = JsonParser.parseString(raw);
            return codec.parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(error -> ModInfo.LOGGER.warn("Failed to decode {}: {}", key, error))
                    .orElse(fallback);
        } catch (RuntimeException e) {
            ModInfo.LOGGER.warn("Failed to decode {}: {}", key, e.getMessage());
            return fallback;
        }
    }

    public static <T> void set(ServerPlayer player, NamespacedKey key, Codec<T> codec, T value) {
        codec.encodeStart(JsonOps.INSTANCE, value)
                .resultOrPartial(error -> ModInfo.LOGGER.warn("Failed to encode {}: {}", key, error))
                .ifPresent(json -> pdc(player).set(key, PersistentDataType.STRING, json.toString()));
    }
}
