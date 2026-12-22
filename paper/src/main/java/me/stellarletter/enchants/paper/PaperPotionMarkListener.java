package me.stellarletter.enchants.paper;

import me.stellarletter.enchants.potion.PotionStatusManager;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/**
 * Mark potion hook. Registered one tick after enable so its MONITOR handler runs after the
 * damage-script listener (also MONITOR), making {@code getFinalDamage()} the value that is
 * actually applied. The Fabric AFTER_DAMAGE callback had the same ordering.
 */
final class PaperPotionMarkListener implements Listener {
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (event.getFinalDamage() <= 0.0D) {
            return;
        }
        org.bukkit.entity.Entity attacker = event.getDamageSource().getCausingEntity();
        if (!(attacker instanceof Player player)
                || !(event.getEntity() instanceof LivingEntity target)) {
            return;
        }
        net.minecraft.world.entity.Entity nmsTarget = ((CraftEntity) target).getHandle();
        if (!(nmsTarget instanceof net.minecraft.world.entity.LivingEntity livingTarget)) {
            return;
        }
        PotionStatusManager.onEntityDamagedByPlayer(
                ((CraftPlayer) player).getHandle(), livingTarget, false, (float) event.getFinalDamage());
    }
}
