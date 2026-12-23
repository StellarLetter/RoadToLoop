package me.stellarletter.enchants.damage;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 把服务端实体、伤害来源和世界转换成脚本可读取的纯数据快照（全部数字为 Double）。 */
public final class DamageScriptBindings {
    private static final List<EquipmentSlot> ARMOR_SLOTS = List.of(
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    private DamageScriptBindings() {
    }

    public static Map<String, Object> build(
            LivingEntity target, ServerLevel level, DamageSource source, float rawDamage) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("raw_damage", (double) rawDamage);
        root.put("target", entity(target));
        root.put("source", damageSource(source));
        root.put("world", world(level));
        return root;
    }

    /** 伤害产生阶段的快照：在共同字段外增加本次攻击的武器与公式输入（attack 字典）。 */
    public static Map<String, Object> buildProduction(
            Entity target,
            ServerLevel level,
            DamageSource source,
            float rawDamage,
            @Nullable ItemStack weapon,
            Map<String, Object> attack) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("raw_damage", (double) rawDamage);
        root.put("target", entity(target));
        root.put("source", damageSource(source));
        root.put("world", world(level));
        root.put("weapon", weapon == null || weapon.isEmpty() ? null : item(weapon));
        root.put("attack", new LinkedHashMap<>(attack));
        return root;
    }

    private static Map<String, Object> entity(Entity entity) {
        Map<String, Object> result = new LinkedHashMap<>();
        boolean livingEntity = entity instanceof LivingEntity;
        result.put("kind", livingEntity ? "living_entity" : "entity");
        result.put("type", EntityType.getKey(entity.getType()).toString());
        result.put("name", entity.getName().getString());
        result.put("uuid", entity.getUUID().toString());
        result.put("is_player", entity instanceof Player);
        result.put("is_living", livingEntity);
        result.put("x", entity.getX());
        result.put("y", entity.getY());
        result.put("z", entity.getZ());
        result.put("on_ground", entity.onGround());
        result.put("in_water", entity.isInWater());
        result.put("on_fire", entity.isOnFire());
        result.put("sneaking", entity.isShiftKeyDown());
        result.put("sprinting", entity.isSprinting());
        result.put("fall_distance", (double) entity.fallDistance);
        result.put("fall_flying", entity instanceof LivingEntity living && living.isFallFlying());
        result.put("type_tags", entity.getType().builtInRegistryHolder().tags()
                .map(tag -> tag.location().toString())
                .sorted()
                .toList());

        if (livingEntity) {
            LivingEntity living = (LivingEntity) entity;
            result.put("health", (double) living.getHealth());
            result.put("max_health", (double) living.getMaxHealth());
            result.put("absorption", (double) living.getAbsorptionAmount());
            result.put("max_absorption", (double) living.getMaxAbsorption());
            result.put("armor", living.getAttributeValue(Attributes.ARMOR));
            result.put("toughness", living.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
            // 原版 CombatRules 实际使用的输入：护甲取 floor(属性值)（int），韧性先转 float。
            result.put("armor_value", (double) living.getArmorValue());
            result.put("toughness_value", (double) (float) living.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
            result.put("attributes", attributes(living, false));
            result.put("attribute_bases", attributes(living, true));
            result.put("effects", effects(living));
            result.put("equipment", equipment(living));
            result.put("armor_enchantments", armorEnchantments(living));
        }
        return result;
    }

    private static @Nullable Map<String, Object> entityOrNull(@Nullable Entity entity) {
        return entity == null ? null : entity(entity);
    }

    private static Map<String, Object> damageSource(DamageSource source) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("type", source.typeHolder().unwrapKey()
                .map(key -> key.identifier().toString())
                .orElse("unknown"));
        result.put("message_id", source.type().msgId());
        result.put("tags", source.typeHolder().tags()
                .map(tag -> tag.location().toString())
                .sorted()
                .toList());
        result.put("bypasses_armor", source.is(DamageTypeTags.BYPASSES_ARMOR));
        result.put("bypasses_shield", source.is(DamageTypeTags.BYPASSES_SHIELD));
        result.put("bypasses_invulnerability", source.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
        result.put("bypasses_cooldown", source.is(DamageTypeTags.BYPASSES_COOLDOWN));
        result.put("bypasses_effects", source.is(DamageTypeTags.BYPASSES_EFFECTS));
        result.put("bypasses_resistance", source.is(DamageTypeTags.BYPASSES_RESISTANCE));
        result.put("bypasses_enchantments", source.is(DamageTypeTags.BYPASSES_ENCHANTMENTS));
        result.put("damages_helmet", source.is(DamageTypeTags.DAMAGES_HELMET));
        result.put("is_fire", source.is(DamageTypeTags.IS_FIRE));
        result.put("is_projectile", source.is(DamageTypeTags.IS_PROJECTILE));
        result.put("is_explosion", source.is(DamageTypeTags.IS_EXPLOSION));
        result.put("is_fall", source.is(DamageTypeTags.IS_FALL));
        result.put("is_drowning", source.is(DamageTypeTags.IS_DROWNING));
        result.put("is_freezing", source.is(DamageTypeTags.IS_FREEZING));
        result.put("is_lightning", source.is(DamageTypeTags.IS_LIGHTNING));
        result.put("no_impact", source.is(DamageTypeTags.NO_IMPACT));
        result.put("no_knockback", source.is(DamageTypeTags.NO_KNOCKBACK));
        result.put("entity", entityOrNull(source.getEntity()));
        result.put("direct_entity", entityOrNull(source.getDirectEntity()));
        ItemStack weapon = source.getWeaponItem();
        result.put("weapon", weapon == null || weapon.isEmpty() ? null : item(weapon));
        Vec3 position = source.getSourcePosition();
        result.put("position", position == null ? null : vec(position));
        return result;
    }

    private static Map<String, Object> world(ServerLevel level) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("dimension", level.dimension().identifier().toString());
        result.put("clock_time", (double) level.getOverworldClockTime());
        result.put("raining", level.isRaining());
        result.put("thundering", level.isThundering());
        return result;
    }

    private static Map<String, Object> equipment(LivingEntity entity) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            result.put(slot.getName(), item(entity.getItemBySlot(slot)));
        }
        return result;
    }

    private static List<Map<String, Object>> effects(LivingEntity entity) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (MobEffectInstance effect : entity.getActiveEffects()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", effect.getEffect().unwrapKey()
                    .map(key -> key.identifier().toString())
                    .orElse("unknown"));
            entry.put("amplifier", (double) effect.getAmplifier());
            entry.put("duration", (double) effect.getDuration());
            entry.put("infinite", effect.isInfiniteDuration());
            entry.put("ambient", effect.isAmbient());
            entry.put("visible", effect.isVisible());
            result.add(entry);
        }
        return result;
    }

    private static Map<String, Object> attributes(LivingEntity entity, boolean baseValues) {
        Map<String, Object> result = new LinkedHashMap<>();
        AttributeMap attributeMap = entity.getAttributes();
        for (Holder.Reference<Attribute> holder : BuiltInRegistries.ATTRIBUTE.listElements().toList()) {
            if (attributeMap.hasAttribute(holder)) {
                result.put(holder.key().identifier().toString(),
                        baseValues ? attributeMap.getBaseValue(holder) : attributeMap.getValue(holder));
            }
        }
        return result;
    }

    private static Map<String, Object> item(ItemStack stack) {
        Map<String, Object> result = new LinkedHashMap<>();
        boolean empty = stack == null || stack.isEmpty();
        result.put("empty", empty);
        result.put("id", empty ? null : itemId(stack));
        result.put("name", empty ? null : stack.getHoverName().getString());
        result.put("count", empty ? 0.0D : (double) stack.getCount());
        result.put("damage", empty ? 0.0D : (double) stack.getDamageValue());
        result.put("max_damage", empty ? 0.0D : (double) stack.getMaxDamage());
        result.put("enchantments", empty ? List.of() : enchantments(stack));
        return result;
    }

    private static List<Map<String, Object>> enchantments(ItemStack stack) {
        ItemEnchantments itemEnchantments = EnchantmentHelper.getEnchantmentsForCrafting(stack);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Holder<Enchantment> holder : itemEnchantments.keySet()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", holder.unwrapKey()
                    .map(key -> key.identifier().toString())
                    .orElse("unknown"));
            entry.put("level", (double) itemEnchantments.getLevel(holder));
            entry.put("max_level", (double) holder.value().getMaxLevel());
            result.add(entry);
        }
        result.sort(Comparator.comparing(entry -> (String) entry.get("id")));
        return result;
    }

    private static List<Map<String, Object>> armorEnchantments(LivingEntity entity) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            String item = itemId(stack);
            for (Map<String, Object> enchantment : enchantments(stack)) {
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("slot", slot.getName());
                entry.put("item", item);
                entry.putAll(enchantment);
                result.add(entry);
            }
        }
        return result;
    }

    private static String itemId(ItemStack stack) {
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id == null ? "unknown" : id.toString();
    }

    private static Map<String, Object> vec(Vec3 vec) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("x", vec.x);
        result.put("y", vec.y);
        result.put("z", vec.z);
        return result;
    }
}
