package me.stellarletter.enchants.anvil;

import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.config.ModConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * 伊莱斯砧的多方块结构：2×2×2，下层 4 块底座（默认任意铁砧）+ 上层 4 块顶部。
 *
 * <p>顶部在世界存储里是岩浆块（无 mod 客户端看到的就是岩浆块）；只有由「伊莱斯砧块」
 * 物品放置、记录在 {@link EilesAnvilData} 里的顶部位置才算数。模组客户端会看到
 * 模组客户端上的 {@link EilesAnvilBlocks} 显示模型（该方块仅在客户端注册）。</p>
 */
public final class EilesAnvilStructure {
    private static final List<Block> BASE_BLOCKS = new ArrayList<>();
    private static final List<TagKey<Block>> BASE_TAGS = new ArrayList<>();

    private EilesAnvilStructure() {
    }

    /** 重新解析配置里的底座方块列表（启动与 /roadtoloop reload 时调用）。 */
    public static void refresh() {
        BASE_BLOCKS.clear();
        BASE_TAGS.clear();
        parse(ModConfig.eilesAnvilBaseBlocks, BASE_BLOCKS, BASE_TAGS);
    }

    private static void parse(String spec, List<Block> blocks, List<TagKey<Block>> tags) {
        if (spec == null) {
            return;
        }
        for (String raw : spec.split(",")) {
            String token = raw.trim();
            if (token.isEmpty()) {
                continue;
            }
            try {
                if (token.startsWith("#")) {
                    tags.add(TagKey.create(Registries.BLOCK, Identifier.parse(token.substring(1))));
                } else {
                    Block block = BuiltInRegistries.BLOCK.getValue(Identifier.parse(token));
                    if (block == null) {
                        ModInfo.LOGGER.warn("Unknown block id '{}' in Eiles anvil structure config", token);
                    } else {
                        blocks.add(block);
                    }
                }
            } catch (RuntimeException e) {
                ModInfo.LOGGER.warn("Invalid block entry '{}' in Eiles anvil structure config", token, e);
            }
        }
    }

    private static boolean matchesBase(BlockState state) {
        for (Block block : BASE_BLOCKS) {
            if (state.is(block)) {
                return true;
            }
        }
        for (TagKey<Block> tag : BASE_TAGS) {
            if (state.is(tag)) {
                return true;
            }
        }
        return false;
    }

    /** 顶部回退方块固定为岩浆块（新方块在无 mod 客户端的回退）。 */
    public static boolean isTop(BlockState state) {
        return state.is(Blocks.MAGMA_BLOCK);
    }

    public static boolean isStructure(Level level, BlockPos anchor) {
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                if (!matchesBase(level.getBlockState(anchor.offset(x, 0, z)))) {
                    return false;
                }
                if (!isTop(level.getBlockState(anchor.offset(x, 1, z)))) {
                    return false;
                }
            }
        }
        return true;
    }
}
