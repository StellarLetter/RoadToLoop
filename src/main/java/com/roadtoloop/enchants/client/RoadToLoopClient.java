package com.roadtoloop.enchants.client;

import com.roadtoloop.enchants.ModInfo;
import com.roadtoloop.enchants.network.CrimsonSyncPayload;
import com.roadtoloop.enchants.network.ShelfUiPayload;
import com.roadtoloop.enchants.network.SpecialShelvesPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudStatusBarHeightRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;

public final class RoadToLoopClient implements ClientModInitializer {
    private static KeyMapping backpackKey;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(CrimsonSyncPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientCrimsonState.set(payload)));
        ClientPlayNetworking.registerGlobalReceiver(SpecialShelvesPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientShelfState.setShelves(payload.shelves())));
        // Glyph colours are world-space; drop the last server's shelf set when leaving so it cannot
        // leak into another world that happens to have a table at the same coordinates.
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientShelfState.clear());
        ClientPlayNetworking.registerGlobalReceiver(ShelfUiPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    var client = context.client();
                    if (client.player != null
                            && client.player.containerMenu instanceof ChestMenu menu
                            && menu.containerId == payload.containerId()) {
                        client.gui.setScreen(new ShelfScreen(
                                menu,
                                client.player.getInventory(),
                                Component.literal("书架")
                        ));
                    }
                }));
        // The crimson bar sits directly above the vanilla experience bar. Attaching it after the
        // vanilla info bar (and before the experience-level layer) means the vanilla level number
        // is drawn on top of the crimson bar, while our own element stays visible beneath it.
        var crimsonHudId = ModInfo.id("crimson_hud");
        HudElementRegistry.attachElementAfter(VanillaHudElements.INFO_BAR, crimsonHudId, new CrimsonHud());
        // Reserve the crimson bar's height as a status bar on both sides. Once the player has
        // absorbed crimson experience, Fabric translates every vanilla bar registered after this
        // element (health, armor, food, air, mount health) upward by STATUS_BAR_HEIGHT, and the
        // held-item tooltip / overlay message follow the new stack height as well.
        HudStatusBarHeightRegistry.addLeft(crimsonHudId,
                player -> ClientCrimsonState.absorbed() ? CrimsonHud.STATUS_BAR_HEIGHT : 0);
        HudStatusBarHeightRegistry.addRight(crimsonHudId,
                player -> ClientCrimsonState.absorbed() ? CrimsonHud.STATUS_BAR_HEIGHT : 0);
        // Once unlocked, drop the vanilla level number a couple of pixels so the crimson number
        // can sit centred directly above it without overlapping it.
        HudElementRegistry.replaceElement(VanillaHudElements.EXPERIENCE_LEVEL, element -> graphics -> {
            if (ClientCrimsonState.absorbed()) {
                graphics.pose().pushMatrix();
                graphics.pose().translate(0.0F, CrimsonHud.VANILLA_NUMBER_SHIFT);
                element.extractRenderState(graphics);
                graphics.pose().popMatrix();
            } else {
                element.extractRenderState(graphics);
            }
        });

        KeyMapping.Category category = KeyMapping.Category.register(ModInfo.id("controls"));
        backpackKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.roadtoloop.backpack",
                InputConstants.Type.KEYBOARD,
                66,
                category
        ));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (backpackKey.consumeClick()) {
                if (client.player != null && client.player.connection != null) {
                    client.player.connection.sendCommand("roadtoloop backpack");
                }
            }
        });
    }
}
