package com.cosmos.enchants.client;

import com.cosmos.enchants.ModInfo;
import com.cosmos.enchants.network.CrimsonSyncPayload;
import com.cosmos.enchants.network.ShelfUiPayload;
import com.cosmos.enchants.network.SpecialTablesPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;

public final class CosmosEnchantClient implements ClientModInitializer {
    private static KeyMapping backpackKey;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(CrimsonSyncPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientCrimsonState.set(payload)));
        ClientPlayNetworking.registerGlobalReceiver(SpecialTablesPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientShelfState.setTables(payload.tables())));
        ClientPlayNetworking.registerGlobalReceiver(ShelfUiPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    var client = context.client();
                    if (client.player != null
                            && client.player.containerMenu instanceof ChestMenu menu
                            && menu.containerId == payload.containerId()) {
                        client.gui.setScreen(new ShelfChestScreen(
                                menu,
                                client.player.getInventory(),
                                Component.literal("书架")
                        ));
                    }
                }));
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.EXPERIENCE_LEVEL,
                ModInfo.id("crimson_hud"),
                new CrimsonHud()
        );

        KeyMapping.Category category = KeyMapping.Category.register(ModInfo.id("controls"));
        backpackKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.cosmosench.backpack",
                InputConstants.Type.KEYBOARD,
                66,
                category
        ));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (backpackKey.consumeClick()) {
                if (client.player != null && client.player.connection != null) {
                    client.player.connection.sendCommand("cosmosench backpack");
                }
            }
        });
    }
}
