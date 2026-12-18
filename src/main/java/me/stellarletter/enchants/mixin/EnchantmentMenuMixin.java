package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.config.ModConfig;
import me.stellarletter.enchants.table.EnchantmentTablePosAccess;
import me.stellarletter.enchants.table.ShelfScanner;
import me.stellarletter.enchants.table.SpecialOfferService;
import me.stellarletter.enchants.xp.CrimsonXpManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(EnchantmentMenu.class)
public abstract class EnchantmentMenuMixin implements EnchantmentTablePosAccess {
    @Shadow
    @Final
    private ContainerLevelAccess access;

    @Unique
    private BlockPos roadtoloop$tablePos;

    @Shadow
    @Final
    private Container enchantSlots;

    @Shadow
    @Final
    public int[] costs;

    @Shadow
    @Final
    public int[] enchantClue;

    @Shadow
    @Final
    public int[] levelClue;

    @Shadow
    public abstract int getEnchantmentSeed();

    @Unique
    private int roadtoloop$specialCount;

    @Unique
    private int roadtoloop$effectiveCount;

    @Unique
    private EnchantmentInstance roadtoloop$pendingSpecial;

    @Unique
    private int roadtoloop$pendingSpecialSlot = -1;

    @Unique
    private boolean roadtoloop$clickHasSpecial;

    @Unique
    private int roadtoloop$clickCrimsonCost;

    @Override
    public BlockPos roadtoloop$getTablePos() {
        if (this.roadtoloop$tablePos == null) {
            this.roadtoloop$tablePos = this.access.evaluate((level, pos) -> pos).orElse(null);
        }
        return this.roadtoloop$tablePos;
    }

    @Inject(method = "lambda$slotsChanged$0", at = @At("HEAD"))
    private void roadtoloop$scanShelves(ItemStack stack, Level level, BlockPos tablePos, CallbackInfo ci) {
        this.roadtoloop$tablePos = tablePos;
        ShelfScanner.ScanResult scan = ShelfScanner.scan(level, tablePos);
        this.roadtoloop$specialCount = scan.specialCount();
        this.roadtoloop$effectiveCount = scan.effectiveCount();
        this.roadtoloop$pendingSpecial = null;
        this.roadtoloop$pendingSpecialSlot = -1;
    }

    @Inject(method = "lambda$slotsChanged$0", at = @At("RETURN"))
    private void roadtoloop$forceSpecialClue(ItemStack stack, Level level, BlockPos tablePos, CallbackInfo ci) {
        if (this.roadtoloop$pendingSpecial == null
                || this.roadtoloop$pendingSpecialSlot != ModConfig.specialSlot) {
            return;
        }
        int slot = this.roadtoloop$pendingSpecialSlot;
        if (slot < 0 || slot >= this.enchantClue.length) {
            return;
        }
        var registry = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        this.enchantClue[slot] = registry.asHolderIdMap().getId(this.roadtoloop$pendingSpecial.enchantment());
        this.levelClue[slot] = this.roadtoloop$pendingSpecial.level();
    }

    @Inject(method = "getEnchantmentList", at = @At("RETURN"), cancellable = true)
    private void roadtoloop$injectSpecialOffer(
            HolderGetter.Provider registries,
            ItemStack stack,
            int slot,
            int cost,
            CallbackInfoReturnable<List<EnchantmentInstance>> cir
    ) {
        SpecialOfferService.OfferPlan plan = SpecialOfferService.plan(
                registries,
                stack,
                this.getEnchantmentSeed(),
                slot,
                this.roadtoloop$specialCount,
                this.roadtoloop$effectiveCount
        );
        if (plan == null) {
            return;
        }
        List<EnchantmentInstance> result = new ArrayList<>();
        if (cir.getReturnValue() != null) {
            result.addAll(cir.getReturnValue());
        }
        // Drop vanilla entries that conflict with the chosen special enchantment, including the same
        // enchantment at a lower level. The special entry then replaces it.
        result.removeIf(instance -> instance.enchantment().equals(plan.enchantment())
                || !Enchantment.areCompatible(instance.enchantment(), plan.enchantment()));
        EnchantmentInstance special = new EnchantmentInstance(plan.enchantment(), plan.level());
        result.add(special);
        this.roadtoloop$pendingSpecial = special;
        this.roadtoloop$pendingSpecialSlot = slot;
        cir.setReturnValue(result);
    }

    @Inject(method = "clickMenuButton", at = @At("HEAD"), cancellable = true)
    private void roadtoloop$checkCrimsonCost(Player player, int slot, CallbackInfoReturnable<Boolean> cir) {
        this.roadtoloop$clickHasSpecial = false;
        this.roadtoloop$clickCrimsonCost = 0;
        if (!(player instanceof ServerPlayer serverPlayer)
                || slot < 0
                || slot >= this.costs.length
                || slot != ModConfig.specialSlot) {
            return;
        }
        ItemStack stack = this.enchantSlots.getItem(0);
        SpecialOfferService.OfferPlan plan = SpecialOfferService.plan(
                serverPlayer.level().registryAccess(),
                stack,
                this.getEnchantmentSeed(),
                slot,
                this.roadtoloop$specialCount,
                this.roadtoloop$effectiveCount
        );
        if (plan == null) {
            return;
        }
        // Vanilla displays costs[slot] as the level requirement next to the offer, but actually
        // consumes slot + 1 levels (1/2/3). Mirror that: crimson levels must reach the displayed
        // requirement, and each use spends 1/2/3 crimson levels.
        int crimsonRequirement = this.costs[slot];
        int crimsonCost = slot + 1;
        if (crimsonRequirement > 0 && !serverPlayer.hasInfiniteMaterials()
                && !CrimsonXpManager.canAfford(serverPlayer, crimsonRequirement)) {
            serverPlayer.sendOverlayMessage(
                    Component.translatableWithFallback(
                            ModInfo.MOD_ID + ".enchant.crimson_not_enough",
                            "需要 %s 级猩红经验才能使用特殊附魔",
                            crimsonRequirement
                    )
            );
            cir.setReturnValue(false);
            cir.cancel();
            return;
        }
        this.roadtoloop$clickHasSpecial = true;
        this.roadtoloop$clickCrimsonCost = crimsonCost;
    }

    @Inject(method = "clickMenuButton", at = @At("RETURN"))
    private void roadtoloop$deductCrimsonCost(Player player, int slot, CallbackInfoReturnable<Boolean> cir) {
        if (!this.roadtoloop$clickHasSpecial) {
            return;
        }
        boolean applied = Boolean.TRUE.equals(cir.getReturnValue());
        if (applied && player instanceof ServerPlayer serverPlayer && !serverPlayer.hasInfiniteMaterials()) {
            CrimsonXpManager.spendLevels(serverPlayer, this.roadtoloop$clickCrimsonCost);
        }
        this.roadtoloop$clickHasSpecial = false;
        this.roadtoloop$clickCrimsonCost = 0;
    }
}
