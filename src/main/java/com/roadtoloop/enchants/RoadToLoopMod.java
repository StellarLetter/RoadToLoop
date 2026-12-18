package com.roadtoloop.enchants;

import com.roadtoloop.enchants.command.ModCommands;
import com.roadtoloop.enchants.config.ModConfig;
import com.roadtoloop.enchants.enchant.HomingHandler;
import com.roadtoloop.enchants.expansion.ExpansionInventory;
import com.roadtoloop.enchants.expansion.ExpansionStorage;
import com.roadtoloop.enchants.network.CrimsonNetworking;
import com.roadtoloop.enchants.shelf.ShelfEvents;
import com.roadtoloop.enchants.xp.CrimsonOrbs;
import com.roadtoloop.enchants.xp.CrimsonXpManager;
import com.roadtoloop.enchants.xp.ModAttachments;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;

public final class RoadToLoopMod implements ModInitializer {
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
            ServerPlayer player = handler.getPlayer();
            // Modded clients get the expansion slots appended to their own inventory menu; the
            // fallback command/chest stays the only access path for clients without the mod.
            ExpansionInventory.attachServerSlots(player);
            CrimsonXpManager.refresh(player);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                ShelfEvents.forgetPlayer(handler.getPlayer()));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            ExpansionInventory.attachServerSlots(newPlayer);
            CrimsonXpManager.refresh(newPlayer);
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            HomingHandler.onServerTick(server);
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

        ModInfo.LOGGER.info("roadtoloop initialized");
    }
}
