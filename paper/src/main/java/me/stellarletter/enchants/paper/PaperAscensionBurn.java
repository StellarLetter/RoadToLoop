package me.stellarletter.enchants.paper;

import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.ascension.AscensionRules;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * 火矢 / 火焰附加的持续燃烧。普通目标用 {@code roadtoloop:burning}（带 is_fire 标签），
 * 火焰免疫或抗火效果目标用 {@code roadtoloop:searing}（不带 is_fire 标签）。
 */
public final class PaperAscensionBurn {
    private static final ResourceKey<DamageType> BURNING = damageType("burning");
    private static final ResourceKey<DamageType> SEARING = damageType("searing");

    private final Map<LivingEntity, State> states = new IdentityHashMap<>();

    public void start(LivingEntity target, @Nullable Entity attacker, AscensionRules.Burn burn) {
        if (target == null || burn == null || !target.isAlive() || target.isRemoved()) {
            return;
        }
        states.put(target, new State(target, attacker, burn));
        target.setRemainingFireTicks(burn.durationTicks());
    }

    public boolean isBurning(LivingEntity target) {
        return states.containsKey(target);
    }

    public void tick() {
        if (states.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<LivingEntity, State>> iterator = states.entrySet().iterator();
        while (iterator.hasNext()) {
            State state = iterator.next().getValue();
            LivingEntity target = state.target;
            if (target.isRemoved() || !target.isAlive() || !(target.level() instanceof ServerLevel level)) {
                iterator.remove();
                continue;
            }
            state.elapsed++;
            if (state.elapsed % 20 == 0) {
                boolean protectedFromFire = target.fireImmune() || target.hasEffect(MobEffects.FIRE_RESISTANCE);
                float damage = (float) (protectedFromFire ? state.burn.bypassDps() : state.burn.dps());
                if (damage > 0.0F) {
                    ResourceKey<DamageType> key = protectedFromFire ? SEARING : BURNING;
                    var holder = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(key);
                    DamageSource source = state.attacker == null
                            ? new DamageSource(holder)
                            : new DamageSource(holder, state.attacker);
                    target.hurtServer(level, source, damage);
                }
            }
            int remaining = state.burn.durationTicks() - state.elapsed;
            if (remaining <= 0) {
                target.setRemainingFireTicks(0);
                iterator.remove();
            } else {
                target.setRemainingFireTicks(remaining);
            }
        }
    }

    public void clear() {
        states.clear();
    }

    private static ResourceKey<DamageType> damageType(String path) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, ModInfo.id(path));
    }

    private static final class State {
        final LivingEntity target;
        final @Nullable Entity attacker;
        final AscensionRules.Burn burn;
        int elapsed;

        State(LivingEntity target, @Nullable Entity attacker, AscensionRules.Burn burn) {
            this.target = target;
            this.attacker = attacker;
            this.burn = burn;
        }
    }
}
