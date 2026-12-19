package me.stellarletter.enchants.anvil;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * 伊莱斯砧的「新方块」。它只以假方块状态的形式发给装了模组的客户端：
 * <ul>
 *   <li>{@code part=0}: 2×2×2 合并后的整体模型（放在锚点）；</li>
 *   <li>{@code part=1}: 不可见占位（放在其余 7 格，挡住下面的原版回退方块）；</li>
 *   <li>{@code part=2}: 未组成完整结构时的单个伊莱斯块。</li>
 * </ul>
 * 服务端的世界存储始终是原版回退方块（铁砧 + 岩浆块），所以无 mod 客户端不会收到这个方块。
 */
public final class EilesAnvilBlock extends Block {
    public static final int BIG_MODEL = 0;
    public static final int INVISIBLE_PART = 1;
    public static final int SINGLE = 2;

    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 2);

    public EilesAnvilBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(PART, BIG_MODEL));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }
}
