package me.stellarletter.enchants.paper;

import io.netty.buffer.Unpooled;
import me.stellarletter.enchants.anvil.EilesAnvilManager;
import me.stellarletter.enchants.anvil.EilesAnvilStructure;
import me.stellarletter.enchants.config.ModConfig;
import me.stellarletter.enchants.cost.CostStatusManager;
import me.stellarletter.enchants.damage.DamageScriptManager;
import me.stellarletter.enchants.enchant.HomingHandler;
import me.stellarletter.enchants.expansion.ExpansionInventory;
import me.stellarletter.enchants.expansion.ExpansionStorage;
import me.stellarletter.enchants.network.CostNetworking;
import me.stellarletter.enchants.network.CrimsonNetworking;
import me.stellarletter.enchants.network.EilesDisplayPayload;
import me.stellarletter.enchants.network.PotionNetworking;
import me.stellarletter.enchants.potion.PotionScoreboard;
import me.stellarletter.enchants.potion.PotionStatusManager;
import me.stellarletter.enchants.xp.CrimsonXpManager;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Paper entry point. The Fabric server side (RoadToLoopMod + mixins) is replaced by this
 * plugin's event layer; the client-side Fabric mod is unchanged apart from the handshake.
 */
public final class RoadToLoopPlugin extends JavaPlugin {
    public static final String HANDSHAKE_CHANNEL = "roadtoloop:handshake";
    public static final int HANDSHAKE_PROTOCOL = 1;

    private static RoadToLoopPlugin instance;

    /** Players whose roadtoloop client mod completed the handshake in this session. */
    private final Set<UUID> modClients = ConcurrentHashMap.newKeySet();

    private int tickCounter;

    public static RoadToLoopPlugin get() {
        return instance;
    }

    public boolean isModClient(UUID uuid) {
        return modClients.contains(uuid);
    }

    @Override
    public void onEnable() {
        instance = this;
        ModConfig.setDirectory(getDataFolder().toPath());
        ModConfig.load();
        configureDamageScript();
        EilesAnvilStructure.refresh();
        ExpansionStorage.init();

        CrimsonNetworking.init();
        CostNetworking.init();
        PotionNetworking.init();
        EilesDisplayPayload.init();

        var manager = getServer().getPluginManager();
        manager.registerEvents(new PaperCoreListener(this), this);
        manager.registerEvents(new PaperCostListener(this), this);
        manager.registerEvents(new PaperPotionListener(this), this);
        manager.registerEvents(new PaperEnchantListener(this), this);
        manager.registerEvents(new PaperAnvilListener(this), this);
        manager.registerEvents(new PaperShelfListener(this), this);
        manager.registerEvents(new PaperDamageListener(this), this);
        manager.registerEvents(new PaperAscensionListener(this), this);
        PaperAscensionLoot.install(nmsServer());

        logRegistryCheck();

        getServer().getMessenger().registerIncomingPluginChannel(this, HANDSHAKE_CHANNEL,
                (channel, player, message) -> {
                    // Plugin-message callbacks run on the netty thread; player/menu state and
                    // manager syncs must run on the server thread.
                    getServer().getScheduler().runTask(this, () -> {
                        if (isEnabled() && player.isOnline()) {
                            onHandshake(player, message);
                        }
                    });
                });

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register("roadtoloop", new PaperCommands(this)));

        // All plugins are enabled after ours: try the optional voicechat hook on the next tick.
        // Check the plugin first so the voicechat API classes are never loaded when it is absent.
        getServer().getScheduler().runTask(this, () -> {
            if (getServer().getPluginManager().getPlugin("voicechat") != null) {
                me.stellarletter.enchants.compat.VoiceChatIntegration.tryRegister();
            }
        });

        getServer().getScheduler().runTaskTimer(this, this::tick, 0L, 1L);
    }

    @Override
    public void onDisable() {
        PaperAscensionLoot.uninstall();
        modClients.clear();
        instance = null;
    }

    /** Startup sanity check for the bootstrap-registered entries and their item tags. */
    private void logRegistryCheck() {
        try {
            org.bukkit.enchantments.Enchantment expansion =
                    org.bukkit.Registry.ENCHANTMENT.get(org.bukkit.NamespacedKey.fromString("roadtoloop:expansion"));
            org.bukkit.enchantments.Enchantment homing =
                    org.bukkit.Registry.ENCHANTMENT.get(org.bukkit.NamespacedKey.fromString("roadtoloop:homing"));
            org.bukkit.enchantments.Enchantment rally =
                    org.bukkit.Registry.ENCHANTMENT.get(org.bukkit.NamespacedKey.fromString("roadtoloop:rally"));
            me.stellarletter.enchants.ModInfo.LOGGER.info(
                    "roadtoloop registries: expansion={} chest={}, homing={} bow={}, rally={} shield={}, "
                            + "absolute={}, burning={}, searing={}",
                    expansion != null,
                    expansion != null && expansion.canEnchantItem(new org.bukkit.inventory.ItemStack(org.bukkit.Material.DIAMOND_CHESTPLATE)),
                    homing != null,
                    homing != null && homing.canEnchantItem(new org.bukkit.inventory.ItemStack(org.bukkit.Material.BOW)),
                    rally != null,
                    rally != null && rally.canEnchantItem(new org.bukkit.inventory.ItemStack(org.bukkit.Material.SHIELD)),
                    org.bukkit.Registry.DAMAGE_TYPE.get(org.bukkit.NamespacedKey.fromString("roadtoloop:absolute")) != null,
                    org.bukkit.Registry.DAMAGE_TYPE.get(org.bukkit.NamespacedKey.fromString("roadtoloop:burning")) != null,
                    org.bukkit.Registry.DAMAGE_TYPE.get(org.bukkit.NamespacedKey.fromString("roadtoloop:searing")) != null);
        } catch (RuntimeException e) {
            me.stellarletter.enchants.ModInfo.LOGGER.warn("roadtoloop registry check failed: {}", e.toString());
        }
    }

    public void configureDamageScript() {
        DamageScriptManager.get().configure(
                ModConfig.directory(),
                ModConfig.damageScriptEnabled,
                ModConfig.damageScriptFile,
                ModConfig.damageProductionScriptEnabled,
                ModConfig.damageProductionScriptFile,
                ModConfig.damageScriptHotReload);
    }

    private void onHandshake(Player player, byte[] message) {
        int protocol;
        try {
            protocol = new FriendlyByteBuf(Unpooled.wrappedBuffer(message)).readVarInt();
        } catch (RuntimeException e) {
            return;
        }
        if (protocol != HANDSHAKE_PROTOCOL) {
            me.stellarletter.enchants.ModInfo.LOGGER.warn(
                    "Ignoring roadtoloop handshake with unsupported protocol {} from {}", protocol, player.getName());
            return;
        }
        if (!modClients.add(player.getUniqueId())) {
            return;
        }
        ServerPlayer serverPlayer = ((CraftPlayer) player).getHandle();
        // The handshake arrives after PlayerJoinEvent: run the modded-client join work now.
        ExpansionInventory.attachServerSlots(serverPlayer);
        CrimsonXpManager.refresh(serverPlayer);
        PotionStatusManager.onJoin(serverPlayer);
        CostStatusManager.onJoin(serverPlayer);
        EilesAnvilManager.requestSync();
        // Undo the no-mod heaviness food cap that was sent before the handshake.
        serverPlayer.connection.send(new ClientboundSetHealthPacket(
                serverPlayer.getHealth(),
                serverPlayer.getFoodData().getFoodLevel(),
                serverPlayer.getFoodData().getSaturationLevel()));
    }

    public void onPlayerQuit(Player player) {
        ServerPlayer serverPlayer = ((CraftPlayer) player).getHandle();
        PotionStatusManager.onDisconnect(serverPlayer);
        PaperShelfListener.forgetPlayer(serverPlayer);
        EilesAnvilManager.onDisconnect(serverPlayer);
        modClients.remove(player.getUniqueId());
    }

    private MinecraftServer nmsServer() {
        return ((CraftServer) getServer()).getServer();
    }

    private void tick() {
        MinecraftServer server = nmsServer();
        tickCounter++;
        HomingHandler.onServerTick(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PotionStatusManager.serverTick(player);
            CostStatusManager.serverTick(player);
        }
        if (tickCounter % 20 == 0) {
            DamageScriptManager.get().tick();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                ExpansionStorage.dropOverflow(player);
                CrimsonXpManager.refresh(player);
                PotionScoreboard.update(player);
            }
        }
        if (EilesAnvilManager.consumeSyncRequest() || tickCounter % 20 == 0) {
            EilesAnvilManager.serverTick(server);
        }
        if (tickCounter % 10 == 0) {
            PaperShelfListener.serverTick(server);
        }
    }
}
