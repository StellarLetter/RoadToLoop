package me.stellarletter.enchants.paper;

import com.mojang.serialization.MapCodec;
import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.ascension.AscensionRules;
import me.stellarletter.enchants.enchant.EnchantmentUtil;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.AllOfCondition;
import net.minecraft.world.level.storage.loot.predicates.CompositeLootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.InvertedLootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceWithEnchantedBonusCondition;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.event.entity.EntityDeathEvent;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 抢夺 IV/V 的掉落修正：
 * <ul>
 *   <li>稀有掉落：把实体战利品表中的 {@code random_chance_with_enchanted_bonus} 条件
 *       替换成 {@link RareChanceCondition}，使概率至少达到 8%/15%，并在首次失败后以
 *       85%/90% 再试一次；低于 IV 或高于 V 的等级仍按原版公式。</li>
 *   <li>装备掉落：原版在 {@code Mob#dropCustomDeathLoot} 中先按原版概率掷一次；本类在
 *       {@code EntityDeathEvent} 中对仍未掉落的装备按条件概率补掷，使最终概率至少达到
 *       16%/24%。</li>
 * </ul>
 * 稀有掉落的替换会在服务端资源重载后重新应用（由监听器调用）。
 */
public final class PaperAscensionLoot {
    private static final Field LOOT_TABLE_POOLS = findField(LootTable.class, "pools");
    private static final Field LOOT_POOL_CONDITION = findField(LootPool.class, "condition");
    private static final Field COMPOSITE_TERMS = findField(CompositeLootItemCondition.class, "terms");

    private static final List<PoolOverride> OVERRIDES = new ArrayList<>();

    private PaperAscensionLoot() {
    }

    /** 在插件启用时安装实体战利品表的稀有掉落概率修正。 */
    public static void install(MinecraftServer server) {
        if (LOOT_TABLE_POOLS == null || LOOT_POOL_CONDITION == null || COMPOSITE_TERMS == null) {
            return;
        }
        OVERRIDES.clear();
        Set<ResourceKey<LootTable>> keys = new HashSet<>();
        BuiltInRegistries.ENTITY_TYPE.listElements()
                .forEach(holder -> holder.value().getDefaultLootTable().ifPresent(keys::add));
        for (ResourceKey<LootTable> key : keys) {
            try {
                overrideTable(server.reloadableRegistries().getLootTable(key));
            } catch (RuntimeException ignored) {
                // 单个战利品表读取失败不影响其它表。
            }
        }
        if (!OVERRIDES.isEmpty()) {
            ModInfo.LOGGER.info("Applied looting IV/V rare-drop overrides to {} loot pools", OVERRIDES.size());
        }
    }

    /** 数据包重载后旧表对象失效，直接在新表上重新安装。 */
    public static void reapply(MinecraftServer server) {
        OVERRIDES.clear();
        install(server);
    }

    /** 插件停用时恢复被替换的池条件，避免卸载插件后留下自定义条件对象。 */
    public static void uninstall() {
        if (LOOT_POOL_CONDITION == null) {
            OVERRIDES.clear();
            return;
        }
        for (PoolOverride override : OVERRIDES) {
            try {
                LOOT_POOL_CONDITION.set(override.pool(), override.original());
            } catch (IllegalAccessException ignored) {
                // 保持其它修改也优于让停用失败。
            }
        }
        OVERRIDES.clear();
    }

    private static void overrideTable(LootTable table) {
        List<LootPool> pools = pools(table);
        if (pools == null) {
            return;
        }
        for (LootPool pool : pools) {
            Optional<Holder<LootItemCondition>> original = condition(pool);
            if (original == null || original.isEmpty()) {
                continue;
            }
            Replacement replacement = replace(original.get());
            if (!replacement.changed()) {
                continue;
            }
            try {
                LOOT_POOL_CONDITION.set(pool, Optional.of(replacement.holder()));
                OVERRIDES.add(new PoolOverride(pool, original));
            } catch (IllegalAccessException ignored) {
                // 字段不可写时跳过该池。
            }
        }
    }

    private static Replacement replace(Holder<LootItemCondition> holder) {
        LootItemCondition condition = holder.value();
        if (condition instanceof LootItemRandomChanceWithEnchantedBonusCondition rare
                && rare.enchantment().is(Enchantments.LOOTING)) {
            return new Replacement(Holder.direct(new RareChanceCondition(
                    rare.unenchantedChance(), rare.enchantedChance(), rare.enchantment())), true);
        }
        if (condition instanceof CompositeLootItemCondition composite) {
            if (!(condition instanceof AllOfCondition)) {
                return new Replacement(holder, false);
            }
            HolderSet<LootItemCondition> terms = terms(composite);
            if (terms == null) {
                return new Replacement(holder, false);
            }
            List<Holder<LootItemCondition>> replacedTerms = new ArrayList<>();
            boolean changed = false;
            for (Holder<LootItemCondition> term : terms) {
                Replacement replacement = replace(term);
                replacedTerms.add(replacement.holder());
                changed |= replacement.changed();
            }
            if (!changed) {
                return new Replacement(holder, false);
            }
            return new Replacement(Holder.direct(AllOfCondition.allOf(HolderSet.direct(replacedTerms))), true);
        }
        if (condition instanceof InvertedLootItemCondition inverted) {
            Replacement replacement = replace(inverted.term());
            if (!replacement.changed()) {
                return new Replacement(holder, false);
            }
            return new Replacement(Holder.direct(new InvertedLootItemCondition(replacement.holder())), true);
        }
        return new Replacement(holder, false);
    }

    @SuppressWarnings("unchecked")
    private static List<LootPool> pools(LootTable table) {
        try {
            return (List<LootPool>) LOOT_TABLE_POOLS.get(table);
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static Optional<Holder<LootItemCondition>> condition(LootPool pool) {
        try {
            return (Optional<Holder<LootItemCondition>>) LOOT_POOL_CONDITION.get(pool);
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static HolderSet<LootItemCondition> terms(CompositeLootItemCondition condition) {
        try {
            return (HolderSet<LootItemCondition>) COMPOSITE_TERMS.get(condition);
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    private static Field findField(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /**
     * 抢夺 IV/V 的装备掉落补掷。原版已经掷过一次；这里只处理仍留在实体装备槽中的物品，
     * 并根据“原版已失败”的条件概率补掷到目标总概率。
     */
    public static void adjustEquipment(
            EntityDeathEvent event, LivingEntity killed, DamageSource source, ServerLevel level) {
        if (!(killed instanceof Mob mob) || !(source.getEntity() instanceof Player player)) {
            return;
        }
        if (killed.getLastHurtByPlayer() == null || killed.getLastHurtByPlayerMemoryTime() <= 0) {
            return;
        }
        int looting = EnchantmentUtil.level(level, player.getWeaponItem(), Enchantments.LOOTING);
        if (looting != 4 && looting != 5) {
            return;
        }
        double targetBonus = AscensionRules.equipmentChanceTarget(looting);
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            float baseChance = mob.getDropChances().byEquipment(slot);
            if (baseChance <= 0.0F) {
                continue;
            }
            ItemStack item = mob.getItemBySlot(slot);
            if (item.isEmpty()
                    || EnchantmentHelper.has(item, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                continue;
            }
            boolean preserve = mob.getDropChances().isPreserved(slot);
            float vanillaChance = Math.min(1.0F,
                    EnchantmentHelper.processEquipmentDropChance(level, mob, source, baseChance));
            float targetChance = (float) Math.max(vanillaChance, Math.max(baseChance, targetBonus));
            if (targetChance <= vanillaChance) {
                continue;
            }
            float conditionalChance = (targetChance - vanillaChance) / (1.0F - vanillaChance);
            if (mob.getRandom().nextFloat() >= conditionalChance) {
                continue;
            }
            if (!preserve && item.isDamageableItem()) {
                item.setDamageValue(item.getMaxDamage() - mob.getRandom().nextInt(
                        1 + mob.getRandom().nextInt(Math.max(item.getMaxDamage() - 3, 1))));
            }
            event.getDrops().add(CraftItemStack.asBukkitCopy(item));
            mob.setItemSlot(slot, ItemStack.EMPTY);
        }
    }

    private static final class PoolOverride {
        private final LootPool pool;
        private final Optional<Holder<LootItemCondition>> original;

        private PoolOverride(LootPool pool, Optional<Holder<LootItemCondition>> original) {
            this.pool = pool;
            this.original = original;
        }

        private LootPool pool() {
            return pool;
        }

        private Optional<Holder<LootItemCondition>> original() {
            return original;
        }
    }

    private record Replacement(Holder<LootItemCondition> holder, boolean changed) {
    }

    /**
     * 替换原版 {@code random_chance_with_enchanted_bonus} 的条件实现。
     * 4/5 级时首次概率至少为 8%/15%（且不低于原版/无附魔基础概率），失败后再以 85%/90% 掷一次。
     */
    private record RareChanceCondition(
            float unenchantedChance,
            LevelBasedValue enchantedChance,
            Holder<Enchantment> enchantment) implements LootItemCondition {
        @Override
        public boolean test(LootContext context) {
            Entity killerEntity = context.getOptional(LootContextParams.ATTACKING_ENTITY);
            int level = killerEntity instanceof LivingEntity livingKiller
                    ? EnchantmentHelper.getEnchantmentLevel(this.enchantment, livingKiller)
                    : 0;
            float vanilla = level > 0 ? this.enchantedChance.calculate(level) : this.unenchantedChance;
            if (level != 4 && level != 5) {
                return context.getRandom().nextFloat() < vanilla;
            }
            float target = (float) AscensionRules.rareChanceTarget(level);
            float first = Math.max(vanilla, Math.max(this.unenchantedChance, target));
            if (context.getRandom().nextFloat() < first) {
                return true;
            }
            return context.getRandom().nextFloat() < (float) AscensionRules.rareSecondChance(level);
        }

        @Override
        public MapCodec<? extends LootItemCondition> codec() {
            return MapCodec.unit(this);
        }

        @Override
        public @Nullable Boolean constantValue(LootItemCondition.ConstantConditionEvaluationContext context) {
            return null;
        }

        @Override
        public void validate(ValidationContext context) {
        }
    }
}
