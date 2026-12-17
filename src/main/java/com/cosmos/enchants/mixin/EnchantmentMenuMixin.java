package com.cosmos.enchants.mixin;

import com.cosmos.enchants.config.ModConfig;
import com.cosmos.enchants.table.ShelfScanner;
import com.cosmos.enchants.table.SpecialOfferService;
import com.cosmos.enchants.xp.CrimsonXpManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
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
public abstract class EnchantmentMenuMixin {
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
    private int cosmosench$specialCount;

    @Unique
    private int cosmosench$effectiveCount;

    @Unique
    private EnchantmentInstance cosmosench$pendingSpecial;

    @Unique
    private int cosmosench$pendingSpecialSlot = -1;

    @Unique
    private boolean cosmosench$clickHasSpecial;

    @Unique
    private int cosmosench$clickCrimsonCost;

    @Inject(method = "lambda$slotsChanged$0", at = @At("HEAD"))
    private void cosmosench$scanShelves(ItemStack stack, Level level, BlockPos tablePos, CallbackInfo ci) {
        ShelfScanner.ScanResult scan = ShelfScanner.scan(level, tablePos);
        this.cosmosench$specialCount = scan.specialCount();
        this.cosmosench$effectiveCount = scan.effectiveCount();
        this.cosmosench$pendingSpecial = null;
        this.cosmosench$pendingSpecialSlot = -1;
    }

    @Inject(method = "lambda$slotsChanged$0", at = @At("RETURN"))
    private void cosmosench$forceSpecialClue(ItemStack stack, Level level, BlockPos tablePos, CallbackInfo ci) {
        if (this.cosmosench$pendingSpecial == null
                || this.cosmosench$pendingSpecialSlot != ModConfig.specialSlot) {
            return;
        }
        int slot = this.cosmosench$pendingSpecialSlot;
        if (slot < 0 || slot >= this.enchantClue.length) {
            return;
        }
        var registry = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        this.enchantClue[slot] = registry.asHolderIdMap().getId(this.cosmosench$pendingSpecial.enchantment());
        this.levelClue[slot] = this.cosmosench$pendingSpecial.level();
    }

    @Inject(method = "getEnchantmentList", at = @At("RETURN"), cancellable = true)
    private void cosmosench$injectSpecialOffer(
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
                this.cosmosench$specialCount,
                this.cosmosench$effectiveCount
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
        this.cosmosench$pendingSpecial = special;
        this.cosmosench$pendingSpecialSlot = slot;
        cir.setReturnValue(result);
    }

    @Inject(method = "clickMenuButton", at = @At("HEAD"), cancellable = true)
    private void cosmosench$checkCrimsonCost(Player player, int slot, CallbackInfoReturnable<Boolean> cir) {
        this.cosmosench$clickHasSpecial = false;
        this.cosmosench$clickCrimsonCost = 0;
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
                this.cosmosench$specialCount,
                this.cosmosench$effectiveCount
        );
        if (plan == null) {
            return;
        }
        int crimsonCost = (int) Math.round(this.costs[slot] * ModConfig.crimsonCostMultiplier);
        if (crimsonCost > 0 && !serverPlayer.hasInfiniteMaterials()
                && !CrimsonXpManager.canAfford(serverPlayer, crimsonCost)) {
            serverPlayer.sendOverlayMessage(
                    Component.literal("需要 " + crimsonCost + " 级猩红经验才能使用特殊附魔")
            );
            cir.setReturnValue(false);
            cir.cancel();
            return;
        }
        this.cosmosench$clickHasSpecial = true;
        this.cosmosench$clickCrimsonCost = crimsonCost;
    }

    @Inject(method = "clickMenuButton", at = @At("RETURN"))
    private void cosmosench$deductCrimsonCost(Player player, int slot, CallbackInfoReturnable<Boolean> cir) {
        if (!this.cosmosench$clickHasSpecial) {
            return;
        }
        boolean applied = Boolean.TRUE.equals(cir.getReturnValue());
        if (applied && player instanceof ServerPlayer serverPlayer && !serverPlayer.hasInfiniteMaterials()) {
            CrimsonXpManager.spendLevels(serverPlayer, this.cosmosench$clickCrimsonCost);
        }
        this.cosmosench$clickHasSpecial = false;
        this.cosmosench$clickCrimsonCost = 0;
    }
}
