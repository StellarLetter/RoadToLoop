package me.stellarletter.enchants.xp;

import me.stellarletter.enchants.config.ModConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.level.gamerules.GameRules;

public final class CrimsonOrbs {
    public static final String ORB_TAG = "roadtoloop_crimson_orb";
    public static final String MARKER_NAME = "roadtoloop:crimson_orb";
    private static final int MAX_ORB_VALUE = 100;

    private CrimsonOrbs() {
    }

    public static boolean isCrimson(ExperienceOrb orb) {
        return orb.entityTags().contains(ORB_TAG);
    }

    public static void onPlayerDeath(ServerPlayer victim) {
        ServerLevel level = victim.level();
        boolean keepInventory = level.getGameRules().get(GameRules.KEEP_INVENTORY);
        if (keepInventory && !ModConfig.dropCrimsonOnKeepInventory) {
            return;
        }

        CrimsonXpData data = CrimsonXpManager.get(victim);
        long total = CrimsonXpManager.totalPoints(data);
        if (total > 0L) {
            spawn(level, victim.getX(), victim.getY() + 0.5D, victim.getZ(),
                    (int) Math.min(total, Integer.MAX_VALUE));
        }
        if (data.level() > 0 || data.progress() > 0.0F) {
            // The player drops everything they had; keeping the absorbed flag means the HUD stays
            // unlocked for a player who had already picked up crimson experience before dying.
            CrimsonXpManager.set(victim, new CrimsonXpData(0, 0.0F, data.absorbed()));
        }
    }

    public static void spawn(ServerLevel level, double x, double y, double z, int total) {
        int remaining = Math.max(0, total);
        while (remaining > 0) {
            int value = Math.min(MAX_ORB_VALUE, remaining);
            ExperienceOrb orb = new ExperienceOrb(level, x, y, z, value);
            orb.addTag(ORB_TAG);
            orb.setCustomName(Component.literal(MARKER_NAME));
            orb.setCustomNameVisible(false);
            level.addFreshEntity(orb);
            remaining -= value;
        }
    }
}
