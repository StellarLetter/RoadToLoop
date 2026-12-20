package me.stellarletter.enchants.table;

import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EfficiencyAscensionBonusTest {
    private static Holder<Enchantment> efficiency;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // 单元测试里 Item 的组件原型没有被绑定（"Components not bound yet"），手动绑定一次，
        // 让 ItemStack 构造与 set(ATTRIBUTE_MODIFIERS) 能正常工作。
        Items.DIAMOND_PICKAXE.builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY);
        efficiency = VanillaRegistries.createWorldLookup()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(ResourceKey.create(Registries.ENCHANTMENT,
                        Identifier.withDefaultNamespace("efficiency")));
    }

    private static ItemStack pickaxeWithEfficiency(int level) {
        ItemStack stack = new ItemStack(Items.DIAMOND_PICKAXE);
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchantments.set(efficiency, level);
        EnchantmentHelper.setEnchantments(stack, enchantments.toImmutable());
        return stack;
    }

    private static ItemAttributeModifiers.Display bonusDisplay(ItemStack stack) {
        return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                .modifiers().stream()
                .filter(entry -> entry.attribute().equals(Attributes.MINING_EFFICIENCY))
                .filter(entry -> entry.modifier().is(EfficiencyAscensionBonus.modifierId()))
                .map(ItemAttributeModifiers.Entry::display)
                .findFirst()
                .orElse(null);
    }

    @Test
    void bonusMatchesVanillaSevenAndNineValues() {
        assertEquals(13, EfficiencyAscensionBonus.bonusForLevel(6));
        assertEquals(32, EfficiencyAscensionBonus.bonusForLevel(7));
        assertEquals(0, EfficiencyAscensionBonus.bonusForLevel(5));
        assertEquals(0, EfficiencyAscensionBonus.bonusForLevel(8));
    }

    @Test
    void levelSixGetsThirteenLevelSevenGetsThirtyTwo() {
        ItemStack six = pickaxeWithEfficiency(6);
        EfficiencyAscensionBonus.apply(six);
        assertEquals(13, bonusAmount(six));
        assertEquals(ItemAttributeModifiers.Display.hidden(), bonusDisplay(six));

        ItemStack seven = pickaxeWithEfficiency(7);
        EfficiencyAscensionBonus.apply(seven);
        assertEquals(32, bonusAmount(seven));
        assertEquals(ItemAttributeModifiers.Display.hidden(), bonusDisplay(seven));
    }

    @Test
    void ordinaryEfficiencyHasNoBonusEntry() {
        ItemStack five = pickaxeWithEfficiency(5);
        EfficiencyAscensionBonus.apply(five);
        assertFalse(hasBonus(five));
        ItemAttributeModifiers modifiers = five.getOrDefault(
                DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        assertEquals(0, modifiers.modifiers().stream()
                .filter(entry -> entry.modifier().is(EfficiencyAscensionBonus.modifierId()))
                .count());
    }

    @Test
    void applyIsIdempotent() {
        ItemStack six = pickaxeWithEfficiency(6);
        EfficiencyAscensionBonus.apply(six);
        ItemAttributeModifiers once = six.get(DataComponents.ATTRIBUTE_MODIFIERS);
        EfficiencyAscensionBonus.apply(six);
        assertEquals(once, six.get(DataComponents.ATTRIBUTE_MODIFIERS));
        assertEquals(13, bonusAmount(six));
    }

    @Test
    void droppingLevelRemovesBonus() {
        ItemStack six = pickaxeWithEfficiency(6);
        EfficiencyAscensionBonus.apply(six);
        assertTrue(hasBonus(six));

        ItemEnchantments.Mutable enchantments =
                new ItemEnchantments.Mutable(six.getEnchantments());
        enchantments.set(efficiency, 5);
        EnchantmentHelper.setEnchantments(six, enchantments.toImmutable());
        EfficiencyAscensionBonus.apply(six);
        assertFalse(hasBonus(six));
    }

    @Test
    void unrelatedAttributeModifiersArePreserved() {
        ItemStack six = pickaxeWithEfficiency(6);
        AttributeModifier attack = new AttributeModifier(
                Identifier.fromNamespaceAndPath("roadtoloop", "test_marker"),
                1.5D, AttributeModifier.Operation.ADD_VALUE);
        six.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, attack, EquipmentSlotGroup.MAINHAND)
                .build());
        EfficiencyAscensionBonus.apply(six);
        ItemAttributeModifiers modifiers = six.get(DataComponents.ATTRIBUTE_MODIFIERS);
        assertTrue(modifiers.modifiers().stream()
                .anyMatch(entry -> entry.modifier().is(attack.id())));
        assertEquals(13, bonusAmount(six));
    }

    private static boolean hasBonus(ItemStack stack) {
        return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                .modifiers().stream()
                .anyMatch(entry -> entry.modifier().is(EfficiencyAscensionBonus.modifierId()));
    }

    private static int bonusAmount(ItemStack stack) {
        return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                .modifiers().stream()
                .filter(entry -> entry.modifier().is(EfficiencyAscensionBonus.modifierId()))
                .mapToInt(entry -> (int) entry.modifier().amount())
                .findFirst()
                .orElse(0);
    }
}
