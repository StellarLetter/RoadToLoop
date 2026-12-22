package me.stellarletter.enchants.paper;

import me.stellarletter.enchants.cost.CostStatusManager;
import me.stellarletter.enchants.expansion.ExpansionInventory;
import me.stellarletter.enchants.expansion.ExpansionStorage;
import me.stellarletter.enchants.potion.PotionStatusManager;
import me.stellarletter.enchants.xp.CrimsonOrbs;
import me.stellarletter.enchants.xp.CrimsonXpManager;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

/** Join/quit/death/respawn wiring that replaced the Fabric server connection events. */
public final class PaperCoreListener implements Listener {
    private final RoadToLoopPlugin plugin;

    public PaperCoreListener(RoadToLoopPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        ServerPlayer player = ((CraftPlayer) event.getPlayer()).getHandle();
        CrimsonXpManager.refresh(player);
        PotionStatusManager.onJoin(player);
        CostStatusManager.onJoin(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.onPlayerQuit(event.getPlayer());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        ServerPlayer player = ((CraftPlayer) event.getPlayer()).getHandle();
        CrimsonOrbs.onPlayerDeath(player);
        ExpansionStorage.onDeath(player);
        PotionStatusManager.clearAll(player);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player bukkit = event.getPlayer();
        ServerPlayer player = ((CraftPlayer) bukkit).getHandle();
        if (plugin.isModClient(bukkit.getUniqueId())) {
            ExpansionInventory.attachServerSlots(player);
        }
        CrimsonXpManager.refresh(player);
        PotionStatusManager.onJoin(player);
        CostStatusManager.onJoin(player);
    }
}
