package me.stellarletter.enchants.anvil;

import it.unimi.dsi.fastutil.objects.Object2IntMap.Entry;
import me.stellarletter.enchants.config.ModConfig;
import me.stellarletter.enchants.cost.ItemCosts;
import me.stellarletter.enchants.table.EfficiencyAscensionBonus;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.lang.reflect.Field;

/**
 * 伊莱斯砧：在原版铁砧逻辑上，允许把“非满级（或本身只有 1 级）”的不兼容附魔敲在一起
 * （附魔之间互斥、附魔与物品不适用都算不兼容）。
 *
 * <p>附魔来源限制：写入的附魔只能是原版附魔（{@code minecraft} 命名空间）。本模组自定义附魔
 * （expansion / homing / rally / special_protection 等，{@code roadtoloop} 命名空间）以及其它 mod
 * 新增的附魔不能经伊莱斯砧写入或合并；超原版的升格等级也不写入（见 {@link #resolveLevel}）。
 * 产出物品会带上配置等级的“烙印”与“灼热”（见 {@link ItemCosts}）。</p>
 *
 * <p>不注册新菜单类型：仍然使用原版 {@code MenuType.ANVIL}，客户端看到的是原版铁砧界面，
 * 所有判定与产出只在服务端进行。</p>
 *
 * <p>Paper 版：原版 {@code AnvilMenu} 的 {@code cost}、{@code repairItemCountCost}、{@code itemName}
 * 字段在 Paper 26.4 NMS 中是 public，直接访问；仅私有字段 {@code onlyRenaming} 通过反射读写
 * （替代 Fabric 版混入的 {@code AnvilMenuAccessor}）。</p>
 */
public final class EilesAnvilMenu extends AnvilMenu {
    private static final Field ONLY_RENAMING = field("onlyRenaming");

    public EilesAnvilMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(containerId, inventory, access);
    }

    private static Field field(String name) {
        try {
            Field field = AnvilMenu.class.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private boolean roadtoloop$isOnlyRenaming() {
        try {
            return ONLY_RENAMING.getBoolean(this);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private void roadtoloop$setOnlyRenaming(boolean value) {
        try {
            ONLY_RENAMING.setBoolean(this, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return this.access.evaluate((level, pos) -> level instanceof ServerLevel serverLevel
                && EilesAnvilManager.isActive(serverLevel, pos)
                && player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D, true);
    }

    @Override
    public void createResult() {
        ItemStack input = this.inputSlots.getItem(0);
        roadtoloop$setOnlyRenaming(false);
        this.cost.set(1);
        int price = 0;
        long tax = 0L;
        int namingCost = 0;
        if (!input.isEmpty() && EnchantmentHelper.canStoreEnchantments(input)) {
            ItemStack result = input.copy();
            ItemStack addition = this.inputSlots.getItem(1);
            ItemEnchantments.Mutable enchantments =
                    new ItemEnchantments.Mutable(EnchantmentHelper.getEnchantmentsForCrafting(result));
            tax += (long) input.getOrDefault(DataComponents.REPAIR_COST, 0).intValue()
                    + addition.getOrDefault(DataComponents.REPAIR_COST, 0).intValue();
            this.repairItemCountCost = 0;
            if (!addition.isEmpty()) {
                boolean usingBook = addition.has(DataComponents.STORED_ENCHANTMENTS);
                if (result.isDamageableItem() && input.isValidRepairItem(addition)) {
                    int repairAmount = Math.min(result.getDamageValue(), result.getMaxDamage() / 4);
                    if (repairAmount <= 0) {
                        this.resultSlots.setItem(0, ItemStack.EMPTY);
                        this.cost.set(0);
                        return;
                    }
                    int count;
                    for (count = 0; repairAmount > 0 && count < addition.getCount(); count++) {
                        result.setDamageValue(result.getDamageValue() - repairAmount);
                        price++;
                        repairAmount = Math.min(result.getDamageValue(), result.getMaxDamage() / 4);
                    }
                    this.repairItemCountCost = count;
                } else {
                    if (!usingBook && (!result.is(addition.getItem()) || !result.isDamageableItem())) {
                        this.resultSlots.setItem(0, ItemStack.EMPTY);
                        this.cost.set(0);
                        return;
                    }
                    if (result.isDamageableItem() && !usingBook) {
                        int remainingInput = input.getMaxDamage() - input.getDamageValue();
                        int remainingAddition = addition.getMaxDamage() - addition.getDamageValue();
                        int bonus = remainingAddition + result.getMaxDamage() * 12 / 100;
                        int remaining = remainingInput + bonus;
                        int resultDamage = Math.max(0, result.getMaxDamage() - remaining);
                        if (resultDamage < result.getDamageValue()) {
                            result.setDamageValue(resultDamage);
                            price += 2;
                        }
                    }
                    ItemEnchantments additionalEnchantments = EnchantmentHelper.getEnchantmentsForCrafting(addition);
                    boolean anyNotCompatible = false;
                    boolean anyCompatible = false;
                    for (Entry<Holder<Enchantment>> entry : additionalEnchantments.entrySet()) {
                        Holder<Enchantment> holder = entry.getKey();
                        int current = enchantments.getLevel(holder);
                        int level = entry.getIntValue();
                        level = current == level ? level + 1 : Math.max(level, current);
                        Enchantment enchantment = holder.value();
                        boolean itemCompatible = enchantment.canEnchant(input);
                        if (this.player.hasInfiniteMaterials() || input.is(Items.ENCHANTED_BOOK)) {
                            itemCompatible = true;
                        }
                        int conflicts = 0;
                        boolean conflictingEnchantmentsEligible = true;
                        for (Holder<Enchantment> other : enchantments.keySet()) {
                            if (other.equals(holder) || Enchantment.areCompatible(holder, other)) {
                                continue;
                            }
                            conflicts++;
                            int otherLevel = enchantments.getLevel(other);
                            int otherMax = other.value().getMaxLevel();
                            if (!isEligible(otherLevel, otherMax)) {
                                conflictingEnchantmentsEligible = false;
                            }
                        }
                        boolean incompatible = !itemCompatible || conflicts > 0;
                        int maxLevel = enchantment.getMaxLevel();
                        // 只有原版附魔才能经伊莱斯砧写入/合并；mod 新增的附魔（roadtoloop 等命名空间）一律跳过
                        if (!isVanilla(holder)) {
                            anyNotCompatible = true;
                            continue;
                        }
                        if (incompatible) {
                            price += conflicts;
                            if (!isEligible(level, maxLevel) || !conflictingEnchantmentsEligible) {
                                anyNotCompatible = true;
                                continue;
                            }
                        }
                        // 升格等级（超过原版 max_level）不写入；原版里普通附魔满级再合也照原版跳过
                        int resolved = resolveLevel(level, maxLevel);
                        if (resolved <= 0) {
                            continue;
                        }
                        anyCompatible = true;
                        level = resolved;
                        enchantments.set(holder, level);
                        int fee = enchantment.getAnvilCost();
                        if (usingBook) {
                            fee = Math.max(1, fee / 2);
                        }
                        price += fee * level;
                        if (input.getCount() > 1) {
                            price = 40;
                        }
                    }
                    if (anyNotCompatible && !anyCompatible) {
                        this.resultSlots.setItem(0, ItemStack.EMPTY);
                        this.cost.set(0);
                        return;
                    }
                }
            }

            String itemName = this.itemName;
            if (itemName != null && !StringUtil.isBlank(itemName)) {
                if (!itemName.equals(input.getHoverName().getString())) {
                    namingCost = 1;
                    price += namingCost;
                    result.set(DataComponents.CUSTOM_NAME, Component.literal(itemName));
                }
            } else if (input.has(DataComponents.CUSTOM_NAME)) {
                namingCost = 1;
                price += namingCost;
                result.remove(DataComponents.CUSTOM_NAME);
            }

            int finalPrice = price <= 0 ? 0 : Math.clamp(tax + price, 0, Integer.MAX_VALUE);
            this.cost.set(finalPrice);
            if (price <= 0) {
                result = ItemStack.EMPTY;
            }

            if (namingCost == price && namingCost > 0) {
                if (this.cost.get() >= 40) {
                    this.cost.set(39);
                }
                roadtoloop$setOnlyRenaming(true);
            }

            if (this.cost.get() >= 40 && !this.player.hasInfiniteMaterials()) {
                result = ItemStack.EMPTY;
            }

            if (!result.isEmpty()) {
                int baseCost = result.getOrDefault(DataComponents.REPAIR_COST, 0);
                if (baseCost < addition.getOrDefault(DataComponents.REPAIR_COST, 0)) {
                    baseCost = addition.getOrDefault(DataComponents.REPAIR_COST, 0);
                }
                if (namingCost != price || namingCost == 0) {
                    baseCost = calculateIncreasedRepairCost(baseCost);
                }
                result.set(DataComponents.REPAIR_COST, baseCost);
                EnchantmentHelper.setEnchantments(result, enchantments.toImmutable());
                EfficiencyAscensionBonus.apply(result);
                ItemCosts.applyAnvilCosts(result, ModConfig.eilesAnvilBrandLevel, ModConfig.eilesAnvilScorchLevel);
            }
            this.resultSlots.setItem(0, result);
            this.broadcastChanges();
        } else {
            this.resultSlots.setItem(0, ItemStack.EMPTY);
            this.cost.set(0);
        }
    }

    /** 原版铁砧只认满级；伊莱斯砧额外认“满级只有 1 级”的附魔。 */
    public static boolean isEligible(int level, int maxLevel) {
        return level < maxLevel || maxLevel == 1;
    }

    /** 是否为原版（{@code minecraft} 命名空间）附魔；mod 新增的附魔一律不是。 */
    public static boolean isVanilla(Holder<Enchantment> holder) {
        return holder.unwrapKey().map(EilesAnvilMenu::isVanilla).orElse(false);
    }

    public static boolean isVanilla(ResourceKey<Enchantment> key) {
        return Identifier.withDefaultNamespace(key.identifier().getPath()).getNamespace()
                .equals(key.identifier().getNamespace());
    }

    /**
     * 伊莱斯砧实际写入的等级：原版附魔的升格等级（超过原版 {@code max_level}）不写入，
     * 返回 {@code 0} 表示不应写入。{@code max_level == 1} 的附魔可到 1 级。
     */
    public static int resolveLevel(int level, int maxLevel) {
        if (level <= 0 || level > maxLevel) {
            return 0;
        }
        return level;
    }

    @Override
    protected void onTake(Player player, ItemStack carried) {
        if (!player.hasInfiniteMaterials()) {
            player.giveExperienceLevels(-this.cost.get());
        }
        int repairItemCountCost = this.repairItemCountCost;
        if (repairItemCountCost > 0) {
            ItemStack addition = this.inputSlots.getItem(1);
            if (!addition.isEmpty() && addition.getCount() > repairItemCountCost) {
                addition.shrink(repairItemCountCost);
                this.inputSlots.setItem(1, addition);
            } else {
                this.inputSlots.setItem(1, ItemStack.EMPTY);
            }
        } else if (!roadtoloop$isOnlyRenaming()) {
            this.inputSlots.setItem(1, ItemStack.EMPTY);
        }
        this.cost.set(0);
        String itemName = this.itemName;
        if (player instanceof ServerPlayer serverPlayer
                && itemName != null
                && !StringUtil.isBlank(itemName)
                && !this.inputSlots.getItem(0).getHoverName().getString().equals(itemName)) {
            serverPlayer.getTextFilter().processStreamMessage(itemName);
        }
        this.inputSlots.setItem(0, ItemStack.EMPTY);
        // 伊莱斯砧由多方块组成，不能像原版铁砧那样在使用后损坏/消失。
        this.access.execute((level, pos) -> level.levelEvent(1030, pos, 0));
    }
}
