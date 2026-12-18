package me.stellarletter.enchants.mixin;

import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.DataSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 读取/写入原版 AnvilMenu 的私有字段，供伊莱斯砧子类使用。 */
@Mixin(AnvilMenu.class)
public interface AnvilMenuAccessor {
    @Accessor("cost")
    DataSlot roadtoloop$getCost();

    @Accessor("repairItemCountCost")
    int roadtoloop$getRepairItemCountCost();

    @Accessor("repairItemCountCost")
    void roadtoloop$setRepairItemCountCost(int value);

    @Accessor("onlyRenaming")
    boolean roadtoloop$isOnlyRenaming();

    @Accessor("onlyRenaming")
    void roadtoloop$setOnlyRenaming(boolean value);

    @Accessor("itemName")
    String roadtoloop$getItemName();
}
