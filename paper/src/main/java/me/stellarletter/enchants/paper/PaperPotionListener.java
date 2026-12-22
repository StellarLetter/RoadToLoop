package me.stellarletter.enchants.paper;

import com.destroystokyo.paper.event.entity.PreCreatureSpawnEvent;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.config.ModConfig;
import me.stellarletter.enchants.potion.DangerEquipment;
import me.stellarletter.enchants.potion.PotionKind;
import me.stellarletter.enchants.potion.PotionStatusManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.entity.SpawnCategory;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.server.RemoteServerCommandEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Paper replacement for the potion-related Fabric server hooks:
 * brewing recipes, the invisible-luck marker conversion, effect clearing, fake-wing gliding,
 * danger/peace spawn influence, danger equipment, and the mark potion's glowing.
 */
public final class PaperPotionListener implements Listener {
    private static final String GLIDE_HANDLER = "roadtoloop_glide";
    /** Set while our own extra spawn attempt runs, so it does not queue more attempts. */
    private static final ThreadLocal<Boolean> EXTRA_SPAWN = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private final RoadToLoopPlugin plugin;
    private final BukkitTask tickTask;
    private final Map<UUID, Channel> glideChannels = new HashMap<>();

    private long decisionTick = Long.MIN_VALUE;
    private final Map<ChunkKey, SpawnDecision> decisions = new HashMap<>();
    private final Set<ChunkKey> dangerQueue = new HashSet<>();

    public PaperPotionListener(RoadToLoopPlugin plugin) {
        this.plugin = plugin;
        PaperPotionBrewing.register(plugin);
        for (Player player : Bukkit.getOnlinePlayers()) {
            installGlideHandler(((CraftPlayer) player).getHandle());
        }
        // Register the mark listener after onEnable has registered PaperDamageListener, so its
        // MONITOR handler sees the damage value after the damage script's settlement.
        Bukkit.getScheduler().runTask(plugin, () ->
                Bukkit.getPluginManager().registerEvents(new PaperPotionMarkListener(), plugin));
        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    // ---- brewing ----

    // Registered in the constructor through PaperPotionBrewing.

    // ---- marker effect conversion and clearing ----

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPotionEffect(EntityPotionEffectEvent event) {
        if (event.getAction() != EntityPotionEffectEvent.Action.ADDED
                && event.getAction() != EntityPotionEffectEvent.Action.CHANGED) {
            return;
        }
        PotionEffect effect = event.getNewEffect();
        if (effect == null || !PotionEffectType.LUCK.equals(effect.getType())) {
            return;
        }
        if (effect.isAmbient() || effect.hasParticles() || effect.hasIcon()) {
            return;
        }
        PotionKind kind = PotionKind.byMarkerAmplifier(effect.getAmplifier());
        if (kind == null || !kind.hasMarker()) {
            return;
        }
        // The marker never becomes a real luck effect on any entity (Fabric drops it for
        // non-players too); a player instead gets the custom status.
        event.setCancelled(true);
        if (event.getEntity() instanceof Player player) {
            PotionStatusManager.applyMarker(
                    ((CraftPlayer) player).getHandle(), kind, effect.getDuration());
        }
    }

    /** Milk / {@code /effect clear} with at least one vanilla effect; ClearEffectsMixin used RETURN. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPotionEffectCleared(EntityPotionEffectEvent event) {
        if (event.getAction() == EntityPotionEffectEvent.Action.CLEARED
                && event.getEntity() instanceof Player player) {
            PotionStatusManager.clearAll(((CraftPlayer) player).getHandle());
        }
    }

    /** Milk clears custom status even when no vanilla effect is present for CLEARED to fire on. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        if (event.getItem().getType() != Material.MILK_BUCKET) {
            return;
        }
        PotionStatusManager.clearAll(((CraftPlayer) event.getPlayer()).getHandle());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerCommand(PlayerCommandPreprocessEvent event) {
        handleEffectClear(event.getPlayer(), event.getMessage());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onServerCommand(ServerCommandEvent event) {
        handleEffectClear(event.getSender(), event.getCommand());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRemoteCommand(RemoteServerCommandEvent event) {
        handleEffectClear(event.getSender(), event.getCommand());
    }

    /**
     * {@code removeAllEffects} fires no event when the entity has zero vanilla effects, so
     * {@code /effect clear [targets]} needs this extra path. A single-effect clear
     * ({@code /effect clear <targets> <effect>}) is not a clear-all and is ignored.
     */
    private void handleEffectClear(CommandSender sender, String raw) {
        if (raw == null) {
            return;
        }
        String text = raw.trim();
        if (text.startsWith("/")) {
            text = text.substring(1);
        }
        String[] parts = text.split("\\s+");
        if (parts.length != 2 && parts.length != 3) {
            return;
        }
        String root = parts[0].toLowerCase();
        if (!root.equals("effect") && !root.equals("minecraft:effect")) {
            return;
        }
        if (!parts[1].equalsIgnoreCase("clear")
                || (!sender.isOp() && !sender.hasPermission("minecraft.command.effect"))) {
            return;
        }
        List<org.bukkit.entity.Entity> targets;
        if (parts.length == 2) {
            // /effect clear: no targets means the executing player.
            if (!(sender instanceof Player player)) {
                return;
            }
            targets = List.<org.bukkit.entity.Entity>of(player);
        } else {
            try {
                targets = Bukkit.selectEntities(sender, parts[2]);
            } catch (IllegalArgumentException e) {
                return;
            }
        }
        if (targets.isEmpty()) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            for (org.bukkit.entity.Entity target : targets) {
                if (target instanceof Player player && player.isOnline()) {
                    PotionStatusManager.clearAll(((CraftPlayer) player).getHandle());
                }
            }
        });
    }

    // ---- fake wings ----

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        ServerPlayer player = ((CraftPlayer) event.getPlayer()).getHandle();
        installGlideHandler(player);
        // The pipeline is normally ready by now; retry once next tick if it was not.
        plugin.getServer().getScheduler().runTask(plugin, () -> installGlideHandler(player));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        removeGlideHandler(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onPluginDisable(PluginDisableEvent event) {
        if (event.getPlugin() != plugin) {
            return;
        }
        tickTask.cancel();
        for (UUID player : new ArrayList<>(glideChannels.keySet())) {
            removeGlideHandler(player);
        }
    }

    private void installGlideHandler(ServerPlayer player) {
        if (player.hasDisconnected()) {
            return;
        }
        Channel channel = player.connection.connection.channel;
        if (channel == null || channel.pipeline().get(GLIDE_HANDLER) != null) {
            return;
        }
        if (channel.pipeline().get("packet_handler") == null) {
            return;
        }
        if (player.level().getServer() == null) {
            return;
        }
        channel.pipeline().addBefore("packet_handler", GLIDE_HANDLER, new GlidePacketHandler(player.connection));
        glideChannels.put(player.getUUID(), channel);
    }

    private void removeGlideHandler(UUID player) {
        Channel channel = glideChannels.remove(player);
        if (channel == null) {
            return;
        }
        try {
            if (channel.pipeline().get(GLIDE_HANDLER) != null) {
                channel.pipeline().remove(GLIDE_HANDLER);
            }
        } catch (RuntimeException ignored) {
            // The channel is already gone.
        }
    }

    /**
     * The server's {@code Player#canGlide} only accepts a vanilla glider. A modded client with
     * fake wings still sends START_FALL_FLYING (its own canGlide mixin allowed the local start),
     * so accept that packet by starting the vanilla fall-flying state. The task runs next tick,
     * after the packet's own (failing) tryToStartFallFlying/stopFallFlying has run, so it cannot
     * be undone by the same packet.
     */
    private final class GlidePacketHandler extends ChannelInboundHandlerAdapter {
        private final ServerGamePacketListenerImpl connection;

        private GlidePacketHandler(ServerGamePacketListenerImpl connection) {
            this.connection = connection;
        }

        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
            if (msg instanceof ServerboundPlayerCommandPacket packet
                    && packet.getAction() == ServerboundPlayerCommandPacket.Action.START_FALL_FLYING) {
                // Resolve the current player at packet time: after a respawn the connection
                // object survives but points at a new ServerPlayer.
                ServerPlayer player = connection.player;
                if (player != null) {
                    plugin.getServer().getScheduler().runTask(plugin, () -> tryStartFakeGlide(player));
                }
            }
            ctx.fireChannelRead(msg);
        }
    }

    private void tryStartFakeGlide(ServerPlayer player) {
        if (player.hasDisconnected() || player.isRemoved() || player.isFallFlying()) {
            return;
        }
        if (!PotionStatusManager.fakeWingsActive(player) || PotionStatusManager.wearsGlider(player)) {
            return;
        }
        if (player.isInLiquid()) {
            return;
        }
        if (player.getAbilities().flying || player.onGround() || player.isPassenger()
                || player.hasEffect(MobEffects.LEVITATION)) {
            return;
        }
        player.startFallFlying();
    }

    /**
     * Vanilla stops gliding when canGlide fails. Fake wings provide that state without an item,
     * so keep the gliding flag while the normal conditions hold. A real glider, levitation,
     * riding, flight, being on the ground, or vanilla's climbable stop (travelFallFlying) is
     * allowed through.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onToggleGlide(EntityToggleGlideEvent event) {
        if (event.isGliding() || !(event.getEntity() instanceof Player bukkitPlayer)) {
            return;
        }
        ServerPlayer player = ((CraftPlayer) bukkitPlayer).getHandle();
        if (PotionStatusManager.wearsGlider(player) || !PotionStatusManager.fakeWingsActive(player)) {
            return;
        }
        if (player.getAbilities().flying || player.onGround() || player.isPassenger()
                || player.hasEffect(MobEffects.LEVITATION) || player.onClimbable()) {
            return;
        }
        event.setCancelled(true);
    }

    // ---- danger / peace spawn influence ----

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPreCreatureSpawn(PreCreatureSpawnEvent event) {
        if (event.getReason() != CreatureSpawnEvent.SpawnReason.NATURAL
                || event.getType().getSpawnCategory() != SpawnCategory.MONSTER
                || EXTRA_SPAWN.get()) {
            return;
        }
        Location location = event.getSpawnLocation();
        World world = location.getWorld();
        if (!(world instanceof CraftWorld craftWorld)) {
            return;
        }
        ServerLevel level = craftWorld.getHandle();
        ChunkPos chunk = new ChunkPos(location.getBlockX() >> 4, location.getBlockZ() >> 4);
        ChunkKey key = new ChunkKey(world.getUID(), chunk.x(), chunk.z());
        SpawnDecision decision = spawnDecision(level, chunk, key);

        if (decision.skip()) {
            event.setCancelled(true);
            event.setShouldAbortSpawn(true);
        } else if (decision.kind() == PotionKind.DANGER && ModConfig.dangerExtraSpawnAttempts > 0) {
            dangerQueue.add(key);
        }
    }

    private SpawnDecision spawnDecision(ServerLevel level, ChunkPos chunk, ChunkKey key) {
        long gameTime = level.getGameTime();
        if (gameTime != decisionTick) {
            decisionTick = gameTime;
            decisions.clear();
        }
        return decisions.computeIfAbsent(key, ignored -> {
            PotionKind kind = PotionStatusManager.spawnInfluence(level, chunk);
            boolean skip = kind == PotionKind.PEACE
                    && level.getRandom().nextFloat() < ModConfig.peaceSpawnReduction;
            return new SpawnDecision(kind, skip);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL) {
            return;
        }
        net.minecraft.world.entity.Entity entity = ((CraftEntity) event.getEntity()).getHandle();
        if (!(entity instanceof Mob mob) || mob.getType().getCategory() != MobCategory.MONSTER) {
            return;
        }
        if (!(mob.level() instanceof ServerLevel level)) {
            return;
        }
        if (PotionStatusManager.spawnInfluence(level, ChunkPos.containing(mob.blockPosition()))
                == PotionKind.DANGER) {
            DangerEquipment.upgrade(mob);
        }
    }

    /**
     * Best-effort danger extra attempts: a chunk that had a natural monster spawn candidate is
     * re-run next tick (dangerExtraSpawnAttempts times) at random positions with the vanilla
     * position spawner. Unlike the Fabric mixin this does not share the spawn state's mob-cap
     * bookkeeping, so it can exceed the per-tick cap by a small amount; spawn rules and events
     * still apply.
     */
    private void processDangerQueue() {
        if (dangerQueue.isEmpty()) {
            return;
        }
        List<ChunkKey> chunks = new ArrayList<>(dangerQueue);
        dangerQueue.clear();
        int attempts = ModConfig.dangerExtraSpawnAttempts;
        if (attempts <= 0) {
            return;
        }
        for (ChunkKey key : chunks) {
            World world = Bukkit.getWorld(key.world());
            if (!(world instanceof CraftWorld craftWorld)) {
                continue;
            }
            ServerLevel level = craftWorld.getHandle();
            LevelChunk chunk = level.getChunkIfLoaded(key.x(), key.z());
            if (chunk == null) {
                continue;
            }
            if (PotionStatusManager.spawnInfluence(level, new ChunkPos(key.x(), key.z()))
                    != PotionKind.DANGER) {
                continue;
            }
            EXTRA_SPAWN.set(true);
            try {
                for (int i = 0; i < attempts; i++) {
                    BlockPos pos = randomSpawnPos(level, chunk);
                    if (!level.isPositionEntityTicking(pos)) {
                        continue;
                    }
                    NaturalSpawner.spawnCategoryForPosition(MobCategory.MONSTER, level, pos);
                }
            } catch (RuntimeException e) {
                ModInfo.LOGGER.warn("Danger potion extra spawn attempt failed", e);
            } finally {
                EXTRA_SPAWN.set(false);
            }
        }
    }

    private static BlockPos randomSpawnPos(ServerLevel level, LevelChunk chunk) {
        ChunkPos chunkPos = chunk.getPos();
        int x = chunkPos.getMinBlockX() + level.getRandom().nextInt(16);
        int z = chunkPos.getMinBlockZ() + level.getRandom().nextInt(16);
        int surface = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) + 1;
        int y = Mth.randomBetweenInclusive(level.getRandom(), level.getMinY(), surface);
        return new BlockPos(x, y, z);
    }

    // ---- mark potion: see PaperPotionMarkListener ----

    // ---- per-tick work ----

    private void tick() {
        processDangerQueue();
        for (Player bukkitPlayer : Bukkit.getOnlinePlayers()) {
            ServerPlayer player = ((CraftPlayer) bukkitPlayer).getHandle();
            if (!player.isFallFlying() || PotionStatusManager.wearsGlider(player)
                    || !PotionStatusManager.fakeWingsActive(player)) {
                continue;
            }
            int ticks = player.getFallFlyingTicks();
            if (ticks > 0 && ticks % 10 == 0) {
                // Vanilla's updateFallFlying never reaches its game event for fake wings
                // because canGlide fails; keep the same 10-tick ELYTRA_GLIDE cadence.
                player.gameEvent(GameEvent.ELYTRA_GLIDE);
            }
        }
    }

    private record ChunkKey(UUID world, int x, int z) {
    }

    private record SpawnDecision(PotionKind kind, boolean skip) {
    }
}
