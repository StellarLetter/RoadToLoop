package me.stellarletter.enchants.anvil;

import me.stellarletter.enchants.ModInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** 仅在客户端注册伊莱斯砧的显示方块（没有物品形态；服务端不注册它，因此无 mod 客户端不会遇到未知注册表项）。 */
public final class EilesAnvilBlocks {
    public static final Block EILES_ANVIL = Registry.register(
            BuiltInRegistries.BLOCK,
            ModInfo.id("eiles_anvil"),
            new EilesAnvilBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, ModInfo.id("eiles_anvil")))
                    .mapColor(MapColor.METAL)
                    .requiresCorrectToolForDrops()
                    .strength(5.0F, 1200.0F)
                    .sound(BlockSoundSets.ANVIL)
                    .pushReaction(PushReaction.IMMOVEABLE)
                    .noOcclusion())
    );

    private EilesAnvilBlocks() {
    }

    public static BlockState state(int part) {
        return EILES_ANVIL.defaultBlockState().setValue(EilesAnvilBlock.PART, part);
    }

    public static void init() {
        // 类加载即注册。只从客户端入口调用；服务端不能加载这个类，否则它的方块会在
        // registry sync 中变成服务端多出来的注册表项，导致只装了 Fabric API 的客户端被踢。
    }
}
