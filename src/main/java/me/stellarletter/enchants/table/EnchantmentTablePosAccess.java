package me.stellarletter.enchants.table;

import net.minecraft.core.BlockPos;

/** Implemented by the EnchantmentMenu mixin so server code can resolve the table being used. */
public interface EnchantmentTablePosAccess {
    BlockPos roadtoloop$getTablePos();
}
