package me.stellarletter.enchants.paper;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventManager;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.data.EnchantmentRegistryEntry;
import io.papermc.paper.registry.event.RegistryComposeEvent;
import io.papermc.paper.registry.event.RegistryEvents;
import io.papermc.paper.registry.set.RegistryKeySet;
import io.papermc.paper.registry.set.RegistrySet;
import io.papermc.paper.registry.tag.Tag;
import io.papermc.paper.registry.tag.TagKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.damage.DamageEffect;
import org.bukkit.damage.DamageScaling;
import org.bukkit.damage.DeathMessageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemType;

import java.util.List;

/** Registers roadtoloop's data-driven registry entries before worlds load. */
public final class RegistryBootstrap {
    /**
     * 代价的绝对伤害（灼烧、孤独诅咒）：绕过全部减免与无敌，并且不产生击退。
     *
     * <p>{@code no_knockback} 让 {@code LivingEntity#hurtServer} 跳过
     * {@code dealDefaultKnockback}：该伤害没有来源坐标，原版会把水平分量取 0 后仍执行
     * 一次默认击退（竖直上抛约 0.36、水平速度减半）。</p>
     */
    static final List<String> ABSOLUTE_DAMAGE_TAGS = List.of(
            "bypasses_armor", "bypasses_cooldown", "bypasses_effects",
            "bypasses_enchantments", "bypasses_invulnerability", "bypasses_resistance",
            "no_knockback");
    /** 升格火焰附加/火矢的持续燃烧：只绕过护甲与受伤冷却（创造模式仍免疫），不产生击退。 */
    static final List<String> FIRE_DAMAGE_TAGS = List.of("bypasses_armor", "bypasses_cooldown", "no_knockback");

    private RegistryBootstrap() {
    }

    public static void register(LifecycleEventManager<BootstrapContext> lifecycle) {
        lifecycle.registerEventHandler(RegistryEvents.ENCHANTMENT.compose().newHandler(RegistryBootstrap::enchantments));
        lifecycle.registerEventHandler(RegistryEvents.DAMAGE_TYPE.compose().newHandler(event -> {
            event.registry().register(damageTypeKey("absolute"), builder -> builder
                    .messageId("magic")
                    .exhaustion(0.0F)
                    .damageScaling(DamageScaling.NEVER)
                    .damageEffect(DamageEffect.HURT)
                    .deathMessageType(DeathMessageType.DEFAULT));
            event.registry().register(damageTypeKey("burning"), builder -> builder
                    .messageId("onFire")
                    .exhaustion(0.0F)
                    .damageScaling(DamageScaling.NEVER)
                    .damageEffect(DamageEffect.BURNING)
                    .deathMessageType(DeathMessageType.DEFAULT));
            event.registry().register(damageTypeKey("searing"), builder -> builder
                    .messageId("onFire")
                    .exhaustion(0.0F)
                    .damageScaling(DamageScaling.NEVER)
                    .damageEffect(DamageEffect.BURNING)
                    .deathMessageType(DeathMessageType.DEFAULT));
        }));
        lifecycle.registerEventHandler(LifecycleEvents.TAGS.postFlatten(RegistryKey.DAMAGE_TYPE).newHandler(event -> {
            TypedKey<org.bukkit.damage.DamageType> absolute = damageTypeKey("absolute");
            TypedKey<org.bukkit.damage.DamageType> burning = damageTypeKey("burning");
            TypedKey<org.bukkit.damage.DamageType> searing = damageTypeKey("searing");
            for (String tag : ABSOLUTE_DAMAGE_TAGS) {
                event.registrar().addToTag(
                        TagKey.create(RegistryKey.DAMAGE_TYPE, Key.key("minecraft", tag)),
                        List.of(absolute));
            }
            for (String tag : FIRE_DAMAGE_TAGS) {
                event.registrar().addToTag(
                        TagKey.create(RegistryKey.DAMAGE_TYPE, Key.key("minecraft", tag)),
                        List.of(burning, searing));
            }
            event.registrar().addToTag(
                    TagKey.create(RegistryKey.DAMAGE_TYPE, Key.key("minecraft", "is_fire")),
                    List.of(burning));
        }));
    }

    private static TypedKey<org.bukkit.damage.DamageType> damageTypeKey(String name) {
        return TypedKey.create(RegistryKey.DAMAGE_TYPE, Key.key("roadtoloop", name));
    }

    private static void enchantments(RegistryComposeEvent<Enchantment, EnchantmentRegistryEntry.Builder> event) {
        Tag<ItemType> chestArmor = event.getOrCreateTag(
                TagKey.create(RegistryKey.ITEM, Key.key("minecraft", "enchantable/chest_armor")));
        RegistryKeySet<ItemType> bowAndCrossbow = RegistrySet.keySet(RegistryKey.ITEM,
                TypedKey.create(RegistryKey.ITEM, Key.key("minecraft", "bow")),
                TypedKey.create(RegistryKey.ITEM, Key.key("minecraft", "crossbow")));
        RegistryKeySet<ItemType> shield = RegistrySet.keySet(RegistryKey.ITEM,
                TypedKey.create(RegistryKey.ITEM, Key.key("minecraft", "shield")));
        RegistryKeySet<Enchantment> none = RegistrySet.keySet(RegistryKey.ENCHANTMENT,
                List.<TypedKey<Enchantment>>of());

        event.registry().register(enchantmentKey("expansion"), builder -> builder
                .description(Component.translatable("enchantment.roadtoloop.expansion", "扩容"))
                .supportedItems(chestArmor)
                .primaryItems(chestArmor)
                .maxLevel(3)
                .weight(2)
                .minimumCost(EnchantmentRegistryEntry.EnchantmentCost.of(20, 10))
                .maximumCost(EnchantmentRegistryEntry.EnchantmentCost.of(50, 10))
                .anvilCost(4)
                .activeSlots(EquipmentSlotGroup.ARMOR)
                .exclusiveWith(none));
        event.registry().register(enchantmentKey("homing"), builder -> builder
                .description(Component.translatable("enchantment.roadtoloop.homing", "追踪"))
                .supportedItems(bowAndCrossbow)
                .primaryItems(bowAndCrossbow)
                .maxLevel(3)
                .weight(2)
                .minimumCost(EnchantmentRegistryEntry.EnchantmentCost.of(20, 10))
                .maximumCost(EnchantmentRegistryEntry.EnchantmentCost.of(50, 10))
                .anvilCost(4)
                .activeSlots(EquipmentSlotGroup.MAINHAND)
                .exclusiveWith(none));
        event.registry().register(enchantmentKey("rally"), builder -> builder
                .description(Component.translatable("enchantment.roadtoloop.rally", "重振"))
                .supportedItems(shield)
                .primaryItems(shield)
                .maxLevel(3)
                .weight(2)
                .minimumCost(EnchantmentRegistryEntry.EnchantmentCost.of(20, 10))
                .maximumCost(EnchantmentRegistryEntry.EnchantmentCost.of(50, 10))
                .anvilCost(4)
                .activeSlots(EquipmentSlotGroup.HAND)
                .exclusiveWith(none));
    }

    private static TypedKey<Enchantment> enchantmentKey(String name) {
        return TypedKey.create(RegistryKey.ENCHANTMENT, Key.key("roadtoloop", name));
    }
}
