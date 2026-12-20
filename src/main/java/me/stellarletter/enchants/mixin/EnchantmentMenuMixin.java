package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.config.ModConfig;
import me.stellarletter.enchants.table.EfficiencyAscensionBonus;
import me.stellarletter.enchants.table.EnchantmentTablePosAccess;
import me.stellarletter.enchants.table.ShelfScanner;
import me.stellarletter.enchants.table.SpecialOfferService;
import me.stellarletter.enchants.xp.CrimsonXpManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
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

    @Unique
    private boolean roadtoloop$canOfferShieldSpecial(ItemStack stack) {
        if (!stack.is(Items.SHIELD)) {
            return false;
        }
        BlockPos tablePos = this.roadtoloop$getTablePos();
        if (tablePos == null) {
            return false;
        }
        Level level = this.access.evaluate((lvl, pos) -> lvl).orElse(null);
        if (level == null) {
            return false;
        }
        ShelfScanner.ScanResult scan = ShelfScanner.scan(level, tablePos);
        return scan.specialCount() > 0
                && scan.effectiveCount() >= 15
                && SpecialOfferService.plan(
                        level.registryAccess(),
                        stack,
                        this.getEnchantmentSeed(),
                        ModConfig.specialSlot,
                        scan.specialCount(),
                        scan.effectiveCount()
                ) != null;
    }

    @Redirect(
            method = "slotsChanged",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;isEnchantable()Z",
                    ordinal = 0
            )
    )
    private boolean roadtoloop$allowShieldSpecialOffer(ItemStack stack) {
        // 26.4 的盾牌没有 ENCHANTABLE 组件，原版 slotsChanged 会直接清空三档报价。
        // 仅当盾牌确实能产生特殊报价时，才把 isEnchantable() 的 false 改为 true，
        // 让原版后续逻辑照常计算 costs 并走到 getEnchantmentList 的特殊报价注入。
        return this.roadtoloop$canOfferShieldSpecial(stack) || stack.isEnchantable();
    }

    @Redirect(
            method = "lambda$slotsChanged$0",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getEnchantmentCost(Lnet/minecraft/util/RandomSource;IILnet/minecraft/world/item/ItemStack;)I"
            )
    )
    private int roadtoloop$shieldEnchantmentCost(
            RandomSource random,
            int slot,
            int bookshelves,
            ItemStack stack
    ) {
        // 盾牌没有 ENCHANTABLE 组件，原版 getEnchantmentCost 会直接返回 0，导致三档 costs 全是 0，
        // 后续 getEnchantmentList（以及特殊报价注入）根本不会执行。26.4 的费用公式只检查
        // ENCHANTABLE 是否存在、不读数值；这里仅在“盾牌能产生特殊报价”时改用可附魔物品计费，
        // 从而得到与原版相同的费用曲线，随机数消耗也与普通物品一致。
        if (this.roadtoloop$canOfferShieldSpecial(stack)) {
            return EnchantmentHelper.getEnchantmentCost(
                    random, slot, bookshelves, new ItemStack(Items.IRON_SWORD)
            );
        }
        return EnchantmentHelper.getEnchantmentCost(random, slot, bookshelves, stack);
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
        if (stack.is(Items.SHIELD)) {
            // 盾牌经上面的重定向拿到了原版费用，但原版附魔池对它为空：只保留真正的特殊报价行，
            // 其余档位清零，避免没有附魔线索却显示可点的等级费用。
            int keep = -1;
            if (this.roadtoloop$pendingSpecial != null
                    && this.roadtoloop$pendingSpecialSlot == ModConfig.specialSlot) {
                keep = this.roadtoloop$pendingSpecialSlot;
            }
            for (int i = 0; i < this.costs.length; i++) {
                if (i != keep) {
                    this.costs[i] = 0;
                    this.enchantClue[i] = -1;
                    this.levelClue[i] = -1;
                }
            }
            if (keep < 0) {
                return;
            }
        }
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

    @Redirect(
            method = "getEnchantmentList",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;selectEnchantment(Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/item/ItemStack;ILjava/util/stream/Stream;)Ljava/util/List;"
            )
    )
    private List<EnchantmentInstance> roadtoloop$skipVanillaPoolForShield(
            RandomSource random,
            ItemStack stack,
            int cost,
            java.util.stream.Stream<Holder<Enchantment>> candidates
    ) {
        // 盾牌没有原版附魔池；特殊报价由下方 RETURN 注入负责。
        if (stack.is(Items.SHIELD)) {
            return List.of();
        }
        return EnchantmentHelper.selectEnchantment(random, stack, cost, candidates);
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
        if (applied) {
            EfficiencyAscensionBonus.apply(this.enchantSlots.getItem(0));
        }
        if (applied && player instanceof ServerPlayer serverPlayer && !serverPlayer.hasInfiniteMaterials()) {
            CrimsonXpManager.spendLevels(serverPlayer, this.roadtoloop$clickCrimsonCost);
        }
        this.roadtoloop$clickHasSpecial = false;
        this.roadtoloop$clickCrimsonCost = 0;
    }
}
