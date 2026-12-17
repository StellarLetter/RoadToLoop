package com.cosmos.enchants;

import com.cosmos.enchants.command.ModCommands;
import com.cosmos.enchants.config.ModConfig;
import com.cosmos.enchants.expansion.ExpansionStorage;
import com.cosmos.enchants.network.CrimsonNetworking;
import com.cosmos.enchants.shelf.ShelfEvents;
import com.cosmos.enchants.xp.CrimsonOrbs;
import com.cosmos.enchants.xp.CrimsonXpManager;
import com.cosmos.enchants.xp.ModAttachments;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;

public final class CosmosEnchantMod implements ModInitializer {
    private static int tickCounter;

    @Override
    public void onInitialize() {
        ModConfig.load();
        ModAttachments.init();
        ExpansionStorage.init();
        CrimsonNetworking.init();
        ShelfEvents.init();
        ModCommands.init();

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity instanceof ServerPlayer player) {
                CrimsonOrbs.onPlayerDeath(player);
                ExpansionStorage.onDeath(player);
            }
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ShelfEvents.onPlayerJoin(handler.getPlayer());
            CrimsonXpManager.refresh(handler.getPlayer());
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) ->
                CrimsonXpManager.refresh(newPlayer));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++tickCounter % 20 == 0) {
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    ExpansionStorage.dropOverflow(player);
                    CrimsonXpManager.refresh(player);
                }
            }
            if (tickCounter % 10 == 0) {
                ShelfEvents.serverTick(server);
            }
        });

        ModInfo.LOGGER.info("cosmosench initialized");
    }
}
