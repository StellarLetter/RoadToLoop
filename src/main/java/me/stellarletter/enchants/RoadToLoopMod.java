package me.stellarletter.enchants;

import me.stellarletter.enchants.anvil.EilesAnvilEvents;
import me.stellarletter.enchants.anvil.EilesAnvilManager;
import me.stellarletter.enchants.anvil.EilesAnvilStructure;
import me.stellarletter.enchants.command.ModCommands;
import me.stellarletter.enchants.config.ModConfig;
import me.stellarletter.enchants.cost.CostAttachments;
import me.stellarletter.enchants.cost.CostKind;
import me.stellarletter.enchants.cost.CostStatusManager;
import me.stellarletter.enchants.cost.MindDamageText;
import me.stellarletter.enchants.damage.DamageScriptManager;
import me.stellarletter.enchants.enchant.HomingHandler;
import me.stellarletter.enchants.expansion.ExpansionInventory;
import me.stellarletter.enchants.expansion.ExpansionStorage;
import me.stellarletter.enchants.network.CostNetworking;
import me.stellarletter.enchants.network.CrimsonNetworking;
import me.stellarletter.enchants.network.EilesDisplayPayload;
import me.stellarletter.enchants.network.HandshakePayload;
import me.stellarletter.enchants.network.PotionNetworking;
import me.stellarletter.enchants.potion.PotionAttachments;
import me.stellarletter.enchants.potion.PotionScoreboard;
import me.stellarletter.enchants.potion.PotionStatusManager;
import me.stellarletter.enchants.shelf.ShelfEvents;
import me.stellarletter.enchants.xp.CrimsonOrbs;
import me.stellarletter.enchants.xp.CrimsonXpManager;
import me.stellarletter.enchants.xp.ModAttachments;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class RoadToLoopMod implements ModInitializer {
    private static int tickCounter;

    @Override
    public void onInitialize() {
        // The client mod's handshake payload is only consumed by the Paper plugin; a Fabric
        // server registers the type so it is decoded and ignored, keeping two-sided behaviour.
        PayloadTypeRegistry.serverboundPlay().register(HandshakePayload.TYPE, HandshakePayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(HandshakePayload.TYPE, (payload, context) -> {
        });
        ModConfig.load();
        configureDamageScript();
        EilesAnvilStructure.refresh();
        EilesDisplayPayload.init();
        CostAttachments.init();
        CostNetworking.init();
        EilesAnvilEvents.init();
        ModAttachments.init();
        ExpansionStorage.init();
        CrimsonNetworking.init();
        PotionNetworking.init();
        PotionAttachments.init();
        ShelfEvents.init();
        ModCommands.init();

        // 心灵损伤：玩家发出的聊天在广播前先替换成原版乱码；其他人看到并收到的是乱码。
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, chatType) -> {
            if (!CostStatusManager.has(sender, CostKind.MIND_DAMAGE)) {
                return true;
            }
            Component garbled = MindDamageText.garble(message.decoratedContent());
            sender.level().getServer().getPlayerList().broadcastSystemMessage(garbled, false);
            return false;
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity instanceof ServerPlayer player) {
                CrimsonOrbs.onPlayerDeath(player);
                ExpansionStorage.onDeath(player);
                PotionStatusManager.clearAll(player);
            }
        });

        // 标记药水：攻击命中后给目标 25 秒发光（近战、弓箭等玩家造成的伤害都算）。
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, damageSource, baseDamageTaken, damageTaken, blocked) -> {
            if (damageSource.getEntity() instanceof ServerPlayer attacker) {
                PotionStatusManager.onEntityDamagedByPlayer(attacker, entity, blocked, damageTaken);
            }
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            // Modded clients get the expansion slots appended to their own inventory menu; the
            // fallback command/chest stays the only access path for clients without the mod.
            ExpansionInventory.attachServerSlots(player);
            CrimsonXpManager.refresh(player);
            PotionStatusManager.onJoin(player);
            CostStatusManager.onJoin(player);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            PotionStatusManager.onDisconnect(handler.getPlayer());
            ShelfEvents.forgetPlayer(handler.getPlayer());
            EilesAnvilManager.onDisconnect(handler.getPlayer());
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            ExpansionInventory.attachServerSlots(newPlayer);
            CrimsonXpManager.refresh(newPlayer);
            PotionStatusManager.onJoin(newPlayer);
            CostStatusManager.onJoin(newPlayer);
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            HomingHandler.onServerTick(server);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                PotionStatusManager.serverTick(player);
                CostStatusManager.serverTick(player);
            }
            if (++tickCounter % 20 == 0) {
                DamageScriptManager.get().tick();
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    ExpansionStorage.dropOverflow(player);
                    CrimsonXpManager.refresh(player);
                    PotionScoreboard.update(player);
                }
            }
            // 结构交互/变化后在本刻末尾立即重发显示状态（晚于同刻的方块更新与 ack）；20 刻一次的全量同步兜底。
            if (EilesAnvilManager.consumeSyncRequest() || tickCounter % 20 == 0) {
                EilesAnvilManager.serverTick(server);
            }
            if (tickCounter % 10 == 0) {
                ShelfEvents.serverTick(server);
            }
        });

        ModInfo.LOGGER.info("roadtoloop initialized");
    }

    /** 启动与 /roadtoloop reload 共用：按最新配置重新加载伤害脚本（必要时释放默认文件）。 */
    public static void configureDamageScript() {
        DamageScriptManager.get().configure(
                FabricLoader.getInstance().getConfigDir(),
                ModConfig.damageScriptEnabled,
                ModConfig.damageScriptFile,
                ModConfig.damageProductionScriptEnabled,
                ModConfig.damageProductionScriptFile,
                ModConfig.damageScriptHotReload);
    }
}
