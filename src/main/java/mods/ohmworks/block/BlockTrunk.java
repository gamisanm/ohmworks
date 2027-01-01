package mods.ohmworks.block;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import mods.ohmworks.tile.TilePipeline;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * The trunk pipeline: a thick pipe with no block entity. It carries nothing by itself: a pumping station at one end
 * pushes through it into pipeline terminals, and the trunk only says which stations and terminals it joins.
 */
public class BlockTrunk extends BlockConduit {

    private static final int RADIUS = 6;
    public static final Map<Direction, BooleanProperty> SIDES = new EnumMap<>(Direction.class);

    static {
        for (Direction side : Direction.values()) {
            SIDES.put(side, BooleanProperty.create(side.getName()));
        }
    }

    public BlockTrunk(Properties properties) {
        super(properties, RADIUS);
        BlockState state = stateDefinition.any();
        for (BooleanProperty side : SIDES.values()) {
            state = state.setValue(side, false);
        }
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIDES.values().toArray(new BooleanProperty[0]));
    }

    @Override
    protected BlockState withLinks(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            state = state.setValue(SIDES.get(side), joins(level, pos, side));
        }
        return state;
    }

    /** Whether the trunk at pos joins what lies on that side: more trunk, or a station or terminal facing it. */
    public static boolean joins(BlockGetter level, BlockPos pos, Direction side) {
        BlockPos next = pos.relative(side);
        BlockState other = level.getBlockState(next);
        if (other.getBlock() instanceof BlockTrunk) {
            return true;
        }
        return level.getBlockEntity(next) instanceof TilePipeline && other.hasProperty(BlockMachine.FACING)
                && other.getValue(BlockMachine.FACING) == side.getOpposite();
    }

    @Override
    protected boolean linked(BlockState state, Direction side) {
        return state.getValue(SIDES.get(side));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc"));
    }
}
