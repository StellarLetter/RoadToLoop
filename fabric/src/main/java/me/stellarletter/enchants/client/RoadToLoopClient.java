package me.stellarletter.enchants.client;

import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.anvil.EilesAnvilBlocks;
import me.stellarletter.enchants.cost.CostKind;
import me.stellarletter.enchants.network.CostNetworking;
import me.stellarletter.enchants.network.CostStatusPayload;
import me.stellarletter.enchants.network.CrimsonNetworking;
import me.stellarletter.enchants.network.CrimsonSyncPayload;
import me.stellarletter.enchants.network.EilesDisplayPayload;
import me.stellarletter.enchants.network.HandshakePayload;
import me.stellarletter.enchants.network.PotionNetworking;
import me.stellarletter.enchants.network.PotionStatusPayload;
import me.stellarletter.enchants.network.ShelfUiPayload;
import me.stellarletter.enchants.network.SpecialShelvesPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudStatusBarHeightRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;

public final class RoadToLoopClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // 自建的 C2S 载荷必须注册后才能发出；否则 JOIN 时发送的握手会失败，服务端一直把
        // 模组客户端当作无模组客户端，计分板等回退显示就会残留。
        PayloadTypeRegistry.serverboundPlay().register(HandshakePayload.TYPE, HandshakePayload.STREAM_CODEC);
        // 服务端会发送的 clientbound 载荷也必须先注册，否则注册接收器时会因找不到载荷类型而崩溃。
        CrimsonNetworking.init();
        PotionNetworking.init();
        CostNetworking.init();
        EilesDisplayPayload.init();
        // 显示方块只在客户端注册；服务端版本不含这个方块，故不会出现在 registry sync 里。
        EilesAnvilBlocks.init();
        ClientPlayNetworking.registerGlobalReceiver(EilesDisplayPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    if (context.client().level == null) {
                        return;
                    }
                    ClientEilesDisplayState.onPayload(context.client().level, payload.entries());
                }));
        ClientPlayNetworking.registerGlobalReceiver(CrimsonSyncPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientCrimsonState.set(payload)));
        ClientPlayNetworking.registerGlobalReceiver(SpecialShelvesPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientShelfState.setShelves(payload.shelves())));
        ClientPlayNetworking.registerGlobalReceiver(PotionStatusPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientPotionState.set(payload)));
        ClientPlayNetworking.registerGlobalReceiver(CostStatusPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientCostState.set(payload)));
        // Glyph colours are world-space; drop the last server's shelf set when leaving so it cannot
        // leak into another world that happens to have a table at the same coordinates.
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientShelfState.clear();
            ClientPotionState.clear();
            ClientCostState.clear();
            ClientEilesDisplayState.clear();
        });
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
        // 自定义药水状态的图标接在原版效果图标之后。
        HudElementRegistry.attachElementAfter(VanillaHudElements.MOB_EFFECTS,
                ModInfo.id("potion_effects_hud"), new PotionEffectsHud());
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

        // The expansion backpack is shown inside the vanilla inventory screen (the slots are
        // appended to the player's own InventoryMenu), so no key binding is needed any more.
        // Keep /roadtoloop backpack as the chest-shaped fallback for clients without the mod.

        // Tell a Paper plugin server that this client has roadtoloop. Fabric servers register the
        // payload type but ignore it, so the original two-sided mod behaviour is unchanged.
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
                ClientPlayNetworking.send(new HandshakePayload(HandshakePayload.PROTOCOL_VERSION)));
    }
}
