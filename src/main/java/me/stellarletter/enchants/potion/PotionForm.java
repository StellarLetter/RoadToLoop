package me.stellarletter.enchants.potion;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * 药水形态：饮用 / 喷溅 / 滞留。使用原版物品，不注册任何新物品，
 * 这样没有装模组的客户端也能加入并正常使用这些药水。
 */
public enum PotionForm {
    POTION(Items.POTION, "", ""),
    SPLASH(Items.SPLASH_POTION, ".splash", "喷溅型"),
    LINGERING(Items.LINGERING_POTION, ".lingering", "滞留型");

    private final Item item;
    private final String nameSuffix;
    private final String zhPrefix;

    PotionForm(Item item, String nameSuffix, String zhPrefix) {
        this.item = item;
        this.nameSuffix = nameSuffix;
        this.zhPrefix = zhPrefix;
    }

    public Item item() {
        return item;
    }

    /** 物品名翻译键的后缀，例如 {@code item.roadtoloop.potion.reach.splash}。 */
    public String nameSuffix() {
        return nameSuffix;
    }

    public String zhPrefix() {
        return zhPrefix;
    }
}
