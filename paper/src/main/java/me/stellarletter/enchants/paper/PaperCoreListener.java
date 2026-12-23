package me.stellarletter.enchants.paper;

import com.destroystokyo.paper.event.entity.ExperienceOrbMergeEvent;
import com.destroystokyo.paper.event.player.PlayerPickupExperienceEvent;
import me.stellarletter.enchants.cost.CostStatusManager;
import me.stellarletter.enchants.expansion.ExpansionInventory;
import me.stellarletter.enchants.expansion.ExpansionStorage;
import me.stellarletter.enchants.potion.PotionStatusManager;
import me.stellarletter.enchants.xp.CrimsonOrbs;
import me.stellarletter.enchants.xp.CrimsonXpManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import org.bukkit.craftbukkit.entity.CraftExperienceOrb;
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
    public void onPickupExperience(PlayerPickupExperienceEvent event) {
        if (!(event.getExperienceOrb() instanceof CraftExperienceOrb bukkitOrb)) {
            return;
        }
        ExperienceOrb orb = bukkitOrb.getHandle();
        if (!CrimsonOrbs.isCrimson(orb)) {
            return;
        }
        // 猩红经验球不走原版拾取：取消后再按原版节奏（2 tick 冷却）手动吸收，避免喂给原版经验/经验修补。
        event.setCancelled(true);
        ServerPlayer player = ((CraftPlayer) event.getPlayer()).getHandle();
        if (!player.isAlive() || player.takeXpDelay != 0) {
            return;
        }
        player.takeXpDelay = 2;
        player.take(orb, 1);
        CrimsonXpManager.absorbPoints(player, orb.getValue());
        orb.discard();
    }

    @EventHandler
    public void onExperienceOrbMerge(ExperienceOrbMergeEvent event) {
        if (!(event.getMergeTarget() instanceof CraftExperienceOrb target)
                || !(event.getMergeSource() instanceof CraftExperienceOrb source)) {
            return;
        }
        // 猩红球与普通经验球合并会丢掉猩红标记，二者永远不合并。
        if (CrimsonOrbs.isCrimson(target.getHandle()) != CrimsonOrbs.isCrimson(source.getHandle())) {
            event.setCancelled(true);
        }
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
