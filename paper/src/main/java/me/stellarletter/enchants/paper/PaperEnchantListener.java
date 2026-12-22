package me.stellarletter.enchants.paper;

import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.config.ModConfig;
import me.stellarletter.enchants.table.EfficiencyAscensionBonus;
import me.stellarletter.enchants.table.ShelfScanner;
import me.stellarletter.enchants.table.SpecialOfferService;
import me.stellarletter.enchants.xp.CrimsonXpManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.bukkit.block.Block;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.enchantments.CraftEnchantment;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.enchantments.EnchantmentOffer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.entity.Player;

/**
 * Paper equivalent of the Fabric {@code EnchantmentMenuMixin}: special offers, crimson cost
 * enforcement/deduction, the shield special and the efficiency ascension bonus.
 */
public final class PaperEnchantListener implements Listener {
    private final RoadToLoopPlugin plugin;

    public PaperEnchantListener(RoadToLoopPlugin plugin) {
        this.plugin = plugin;
    }

    /** Mirrors the mixin's injection into {@code getEnchantmentList} (offer generation). */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepare(PrepareItemEnchantEvent event) {
        EnchantmentMenu menu = menuOf(event.getEnchanter());
        if (menu == null) {
            return;
        }
        Block block = event.getEnchantBlock();
        if (block == null || !(block.getWorld() instanceof CraftWorld craftWorld)
                || event.getItem() == null) {
            return;
        }
        ServerLevel level = craftWorld.getHandle();
        BlockPos tablePos = new BlockPos(block.getX(), block.getY(), block.getZ());
        ItemStack stack = CraftItemStack.asNMSCopy(event.getItem());
        ShelfScanner.ScanResult scan = ShelfScanner.scan(level, tablePos);
        int slot = ModConfig.specialSlot;
        SpecialOfferService.OfferPlan plan = SpecialOfferService.plan(
                level.registryAccess(), stack, menu.getEnchantmentSeed(),
                slot, scan.specialCount(), scan.effectiveCount());
        if (plan == null) {
            return;
        }
        EnchantmentOffer[] offers = event.getOffers();
        if (slot < 0 || slot >= offers.length) {
            return;
        }
        if (stack.is(Items.SHIELD)) {
            // 26.4 shields have no ENCHANTABLE component, so vanilla zeroes all costs and cancels
            // the event. Re-open it only for a planned special, using the same sword cost curve
            // (and random consumption) as the Fabric redirect; other slots stay empty.
            int cost = shieldSlotCost(menu.getEnchantmentSeed(), event.getEnchantmentBonus(), slot);
            if (cost <= 0) {
                return;
            }
            offers[slot] = offer(plan, cost);
            event.setCancelled(false);
            return;
        }
        EnchantmentOffer original = offers[slot];
        // Vanilla may have no clue for this slot even though the cost is usable; the Fabric mixin
        // still injects its special into getEnchantmentList. Use the slot's vanilla cost either way.
        int cost = original != null ? original.getCost() : menu.costs[slot];
        if (cost <= slot) {
            return; // getEnchantmentList returns an empty list when cost <= slot
        }
        offers[slot] = offer(plan, cost);
    }

    /**
     * Mirrors the mixin's {@code getEnchantmentList} injection at click time: add the special to
     * the clicked special slot, enforce the crimson requirement and deduct the crimson levels.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onEnchant(EnchantItemEvent event) {
        if (event.isCancelled() || event.whichButton() != ModConfig.specialSlot) {
            return;
        }
        Player enchanter = event.getEnchanter();
        if (!(enchanter instanceof CraftPlayer craftPlayer)) {
            return;
        }
        ServerPlayer player = craftPlayer.getHandle();
        if (!(player.containerMenu instanceof EnchantmentMenu menu)) {
            return;
        }
        Block block = event.getEnchantBlock();
        if (block == null || !(block.getWorld() instanceof CraftWorld craftWorld)
                || event.getItem() == null) {
            return;
        }
        ServerLevel level = craftWorld.getHandle();
        BlockPos tablePos = new BlockPos(block.getX(), block.getY(), block.getZ());
        ItemStack stack = CraftItemStack.asNMSCopy(event.getItem());
        ShelfScanner.ScanResult scan = ShelfScanner.scan(level, tablePos);
        SpecialOfferService.OfferPlan plan = SpecialOfferService.plan(
                level.registryAccess(), stack, menu.getEnchantmentSeed(),
                ModConfig.specialSlot, scan.specialCount(), scan.effectiveCount());
        if (plan == null) {
            return;
        }
        int requirement = menu.costs[ModConfig.specialSlot];
        boolean creative = player.hasInfiniteMaterials();
        if (requirement > 0 && !creative && !CrimsonXpManager.canAfford(player, requirement)) {
            player.sendOverlayMessage(Component.translatableWithFallback(
                    ModInfo.MOD_ID + ".enchant.crimson_not_enough",
                    "需要 %s 级猩红经验才能使用特殊附魔",
                    requirement));
            event.setCancelled(true);
            return;
        }
        // Vanilla entries that conflict with the special (including the same enchantment at a
        // lower level) are dropped, then the special is added at the planned level.
        Holder<Enchantment> special = plan.enchantment();
        var enchants = event.getEnchantsToAdd();
        enchants.entrySet().removeIf(entry -> {
            Holder<Enchantment> other = CraftEnchantment.bukkitToMinecraftHolder(entry.getKey());
            return other != null
                    && (other.equals(special) || !Enchantment.areCompatible(other, special));
        });
        enchants.put(CraftEnchantment.minecraftHolderToBukkit(special), plan.level());
        // Paper still bails after the event when the (possibly plugin-modified) level cost is too
        // high; only charge crimson when the enchantment will actually be applied.
        if (!creative && event.getExpLevelCost() > player.experienceLevel) {
            return;
        }
        if (!creative) {
            CrimsonXpManager.spendLevels(player, ModConfig.specialSlot + 1);
        }
        // The event fires before Paper applies the enchantments, so the efficiency bonus is
        // applied next tick to the item that now holds the mutation.
        ItemStack before = menu.getSlot(0).getItem();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            ItemStack item = player.containerMenu == menu ? menu.getSlot(0).getItem() : before;
            if (!item.isEmpty()
                    && EnchantmentHelper.getItemEnchantmentLevel(special, item) == plan.level()) {
                EfficiencyAscensionBonus.apply(item);
            }
        });
    }

    private static EnchantmentMenu menuOf(Player enchanter) {
        if (!(enchanter instanceof CraftPlayer craftPlayer)) {
            return null;
        }
        return craftPlayer.getHandle().containerMenu instanceof EnchantmentMenu menu ? menu : null;
    }

    private static EnchantmentOffer offer(SpecialOfferService.OfferPlan plan, int cost) {
        return new EnchantmentOffer(
                CraftEnchantment.minecraftHolderToBukkit(plan.enchantment()), plan.level(), cost);
    }

    /**
     * Reproduces the vanilla three-slot cost roll with an enchantable stack, as the Fabric mixin
     * redirects shields to an iron sword. Only the requested slot matters.
     */
    private static int shieldSlotCost(int seed, int bookshelves, int slot) {
        RandomSource random = RandomSource.create(seed);
        int cost = 0;
        for (int i = 0; i <= slot; i++) {
            cost = EnchantmentHelper.getEnchantmentCost(
                    random, i, bookshelves, new ItemStack(Items.IRON_SWORD));
            if (cost <= i) {
                cost = 0;
            }
        }
        return cost;
    }
}
