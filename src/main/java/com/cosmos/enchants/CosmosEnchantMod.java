package com.cosmos.enchants;

import com.cosmos.enchants.command.ModCommands;
import com.cosmos.enchants.config.ModConfig;
import com.cosmos.enchants.expansion.ExpansionStorage;
import com.cosmos.enchants.shelf.ShelfEvents;
import com.cosmos.enchants.xp.CrimsonOrbs;
import com.cosmos.enchants.xp.ModAttachments;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;

public final class CosmosEnchantMod implements ModInitializer {
    private static int tickCounter;

    @Override
    public void onInitialize() {
        ModConfig.load();
        ModAttachments.init();
        ShelfEvents.init();
        ModCommands.init();

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity instanceof ServerPlayer player) {
                CrimsonOrbs.onPlayerDeath(player);
                ExpansionStorage.onDeath(player);
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++tickCounter % 20 == 0) {
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    ExpansionStorage.dropOverflow(player);
                }
            }
        });

        ModInfo.LOGGER.info("cosmosench initialized");
    }
}
