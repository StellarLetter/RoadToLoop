package me.stellarletter.enchants.table;

import me.stellarletter.enchants.config.EnchDef;
import me.stellarletter.enchants.config.ModConfig;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic special-offer planning. The same seed, slot, k and item produce the same plan
 * for clue generation, clicking and the crimson-experience pre-check.
 */
public final class SpecialOfferService {
    public record OfferPlan(Holder<Enchantment> enchantment, int level) {
    }

    private record Candidate(Holder<Enchantment> enchantment, Integer ascensionMax, EnchDef.Def customDef) {
    }

    private SpecialOfferService() {
    }

    public static OfferPlan plan(
            HolderGetter.Provider registries,
            ItemStack stack,
            int enchantmentSeed,
            int slot,
            int k,
            int effectiveCount
    ) {
        if (slot != ModConfig.specialSlot || effectiveCount < 15 || k <= 0 || stack.isEmpty()) {
            return null;
        }
        HolderGetter<Enchantment> enchantments = registries.lookupOrThrow(Registries.ENCHANTMENT);
        List<Candidate> candidates = new ArrayList<>();

        for (var entry : AscensionTable.targets().entrySet()) {
            ResourceKey<Enchantment> key = entry.getKey();
            enchantments.get(key).ifPresent(holder -> {
                if (entry.getValue() > holder.value().getMaxLevel() && holder.value().canEnchant(stack)) {
                    candidates.add(new Candidate(holder, entry.getValue(), null));
                }
            });
        }
        // 本 mod 自定义特殊附魔完全由 ench_def.json 定义：不在文件里的不再进入候选池。
        for (EnchDef.Def def : EnchDef.custom().values()) {
            if (def.weight() <= 0) {
                continue;
            }
            if (def.hasLevels() && !def.hasSelectableLevel()) {
                continue;
            }
            ResourceKey<Enchantment> key = ResourceKey.create(Registries.ENCHANTMENT, def.id());
            enchantments.get(key).ifPresent(holder -> {
                if (holder.value().canEnchant(stack)) {
                    candidates.add(new Candidate(holder, null, def));
                }
            });
        }
        if (candidates.isEmpty()) {
            return null;
        }

        RandomSource random = RandomSource.create(planSeed(enchantmentSeed, slot, k));
        double chance = Math.min(1.0D, (k / 15.0D) * ModConfig.maxSpecialChance);
        if (random.nextDouble() >= chance) {
            return null;
        }

        int totalWeight = 0;
        for (Candidate candidate : candidates) {
            totalWeight += weight(candidate);
        }
        int pick = random.nextInt(totalWeight);
        Candidate chosen = candidates.get(candidates.size() - 1);
        for (Candidate candidate : candidates) {
            pick -= weight(candidate);
            if (pick < 0) {
                chosen = candidate;
                break;
            }
        }

        int level;
        if (chosen.customDef() != null && chosen.customDef().hasLevels()) {
            // 配置了逐级概率的自定义附魔（如特殊保护）按 chance 归一化选等级。
            level = chooseConfiguredLevel(chosen.customDef(), random);
            if (level <= 0) {
                return null;
            }
        } else {
            int currentMax = chosen.enchantment().value().getMaxLevel();
            if (chosen.ascensionMax() != null) {
                int targetMax = chosen.ascensionMax();
                int allowedMax;
                if (ModConfig.specialLevelByK) {
                    allowedMax = currentMax + Math.max(
                            1,
                            (int) Math.ceil((targetMax - currentMax) * (k / 15.0D))
                    );
                    allowedMax = Math.min(targetMax, allowedMax);
                } else {
                    allowedMax = targetMax;
                }
                level = currentMax + 1 + random.nextInt(allowedMax - currentMax);
            } else {
                if (ModConfig.specialLevelByK) {
                    level = Math.min(currentMax, 1 + (k - 1) / 5);
                } else {
                    level = 1 + random.nextInt(currentMax);
                }
            }
        }
        return new OfferPlan(chosen.enchantment(), level);
    }

    private static int weight(Candidate candidate) {
        if (candidate.customDef() != null) {
            return Math.max(1, candidate.customDef().weight());
        }
        return Math.max(1, candidate.enchantment().value().getWeight());
    }

    /**
     * 按配置的 chance 权重选择等级（归一化）；没有可抽取的等级时返回 -1。
     * 只影响等级抽取，不影响该等级在减伤时的 value。
     */
    static int chooseConfiguredLevel(EnchDef.Def def, RandomSource random) {
        double total = 0.0D;
        for (EnchDef.LevelDef level : def.levels()) {
            if (level.chance() > 0.0D) {
                total += level.chance();
            }
        }
        if (total <= 0.0D) {
            return -1;
        }
        double roll = random.nextDouble() * total;
        int fallback = -1;
        for (EnchDef.LevelDef level : def.levels()) {
            if (level.chance() <= 0.0D) {
                continue;
            }
            fallback = level.level();
            roll -= level.chance();
            if (roll < 0.0D) {
                return level.level();
            }
        }
        return fallback;
    }

    private static long planSeed(int enchantmentSeed, int slot, int k) {
        return (long) enchantmentSeed * 341873128712L
                + (long) slot * 132897987541L
                + (long) k * 42317861L
                + 0x5EEDC0DEL;
    }
}
