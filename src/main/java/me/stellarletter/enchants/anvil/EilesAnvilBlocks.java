package me.stellarletter.enchants.anvil;

import me.stellarletter.enchants.ModInfo;
import net.fabricmc.fabric.api.event.registry.RegistryAttribute;
import net.fabricmc.fabric.api.event.registry.RegistryAttributeHolder;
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

/** 注册伊莱斯砧的显示方块（没有物品形态；无 mod 客户端永远不会收到它的方块状态）。 */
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
        // 让没有 Fabric API / 没有装本模组的客户端仍然可以进服：
        // Fabric 的 registry sync 只对支持同步的客户端发送方块注册表；把方块注册表标成
        // OPTIONAL 后，不支持同步的客户端不会因为“缺少注册表项”被拒绝。
        // 新方块本身永远不会出现在发给无 mod 客户端的区块/方块更新里（见 EilesAnvilManager）。
        RegistryAttributeHolder.get(BuiltInRegistries.BLOCK).addAttribute(RegistryAttribute.OPTIONAL);
    }
}
