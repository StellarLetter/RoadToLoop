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
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 伊莱斯砧的多方块结构：2×2×2，下层 4 块底座 + 上层 4 块顶部。
 *
 * <p>为了不注册新方块（无 mod 客户端必须能进服），结构由原版方块组成；
 * 默认下层为任意铁砧（{@code #minecraft:anvil}），上层为岩浆块（熔岩纹理）。
 * 两侧都可以在配置里用逗号分隔的方块 ID / {@code #标签} 改掉。</p>
 */
public final class EilesAnvilStructure {
    private static final List<Block> BASE_BLOCKS = new ArrayList<>();
    private static final List<TagKey<Block>> BASE_TAGS = new ArrayList<>();
    private static final List<Block> TOP_BLOCKS = new ArrayList<>();
    private static final List<TagKey<Block>> TOP_TAGS = new ArrayList<>();

    private EilesAnvilStructure() {
    }

    /** 重新解析配置里的方块列表（启动与 /roadtoloop reload 时调用）。 */
    public static void refresh() {
        BASE_BLOCKS.clear();
        BASE_TAGS.clear();
        TOP_BLOCKS.clear();
        TOP_TAGS.clear();
        parse(ModConfig.eilesAnvilBaseBlocks, BASE_BLOCKS, BASE_TAGS);
        parse(ModConfig.eilesAnvilTopBlocks, TOP_BLOCKS, TOP_TAGS);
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

    private static boolean matches(BlockState state, List<Block> blocks, List<TagKey<Block>> tags) {
        for (Block block : blocks) {
            if (state.is(block)) {
                return true;
            }
        }
        for (TagKey<Block> tag : tags) {
            if (state.is(tag)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isStructure(Level level, BlockPos anchor) {
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                if (!matches(level.getBlockState(anchor.offset(x, 0, z)), BASE_BLOCKS, BASE_TAGS)) {
                    return false;
                }
                if (!matches(level.getBlockState(anchor.offset(x, 1, z)), TOP_BLOCKS, TOP_TAGS)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** 点击了结构中的任意一块时，反推 2×2×2 的锚点（最小角）。 */
    public static Optional<BlockPos> find(Level level, BlockPos clicked) {
        for (int dx = 0; dx < 2; dx++) {
            for (int dy = 0; dy < 2; dy++) {
                for (int dz = 0; dz < 2; dz++) {
                    BlockPos anchor = clicked.offset(-dx, -dy, -dz);
                    if (isStructure(level, anchor)) {
                        return Optional.of(anchor);
                    }
                }
            }
        }
        return Optional.empty();
    }
}
