package me.stellarletter.enchants.table;

import me.stellarletter.enchants.ModInfo;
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

    private record Candidate(Holder<Enchantment> enchantment, Integer ascensionMax) {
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
            HolderGetter<Enchantment> lookup = registries.lookupOrThrow(Registries.ENCHANTMENT);
            lookup.get(key).ifPresent(holder -> {
                if (entry.getValue() > holder.value().getMaxLevel()
                        && AscensionTable.supportsAscension(holder, stack)) {
                    candidates.add(new Candidate(holder, entry.getValue()));
                }
            });
        }
        for (String path : AscensionTable.CUSTOM_ENCHANTMENTS) {
            ResourceKey<Enchantment> key = ModInfo.enchantment(path);
            enchantments.get(key).ifPresent(holder -> {
                if (holder.value().canEnchant(stack)) {
                    candidates.add(new Candidate(holder, null));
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
            totalWeight += Math.max(1, candidate.enchantment().value().getWeight());
        }
        int pick = random.nextInt(totalWeight);
        Candidate chosen = candidates.get(candidates.size() - 1);
        for (Candidate candidate : candidates) {
            pick -= Math.max(1, candidate.enchantment().value().getWeight());
            if (pick < 0) {
                chosen = candidate;
                break;
            }
        }

        int level;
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
        return new OfferPlan(chosen.enchantment(), level);
    }

    private static long planSeed(int enchantmentSeed, int slot, int k) {
        return (long) enchantmentSeed * 341873128712L
                + (long) slot * 132897987541L
                + (long) k * 42317861L
                + 0x5EEDC0DEL;
    }
}
