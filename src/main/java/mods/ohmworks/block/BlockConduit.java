package mods.ohmworks.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A cable or pipe: a core with an arm towards each side it links to. The links are kept in the block state and
 * renewed when a neighbour changes, or when a machine beside it switches a side.
 */
public abstract class BlockConduit extends Block {

    private final VoxelShape core;
    /** Indexed by {@link Direction#get3DDataValue()}. */
    private final VoxelShape[] arms = new VoxelShape[6];
    /** By the six links as bits. */
    private final VoxelShape[] shapes = new VoxelShape[64];

    /** @param radius half the thickness, in 1/16 of a block */
    protected BlockConduit(Properties properties, int radius) {
        super(properties);
        double min = 8 - radius;
        double max = 8 + radius;
        core = Block.box(min, min, min, max, max, max);
        for (Direction side : Direction.values()) {
            arms[side.get3DDataValue()] = Block.box(
                    side.getStepX() < 0 ? 0 : min, side.getStepY() < 0 ? 0 : min, side.getStepZ() < 0 ? 0 : min,
                    side.getStepX() > 0 ? 16 : max, side.getStepY() > 0 ? 16 : max, side.getStepZ() > 0 ? 16 : max);
        }
    }

    /** The state with every side's link as the world around stands now. */
    protected abstract BlockState withLinks(BlockState state, BlockGetter level, BlockPos pos);

    protected abstract boolean linked(BlockState state, Direction side);

    /** Whether an arm reaches out on this side, by the state in the world. */
    public final boolean connects(BlockGetter level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() == this && linked(state, side);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = 0;
        for (Direction side : Direction.values()) {
            if (linked(state, side)) {
                mask |= 1 << side.get3DDataValue();
            }
        }
        VoxelShape shape = shapes[mask];
        if (shape == null) {
            shape = core;
            for (Direction side : Direction.values()) {
                if ((mask & 1 << side.get3DDataValue()) != 0) {
                    shape = Shapes.or(shape, arms[side.get3DDataValue()]);
                }
            }
            shapes[mask] = shape.optimize();
            shape = shapes[mask];
        }
        return shape;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return withLinks(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level,
                                  BlockPos pos, BlockPos otherPos) {
        return withLinks(state, level, pos);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        refresh(level, pos);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        refresh(level, pos);
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    /** Renews the links of the conduit at pos, if there is one. */
    public static void refresh(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof BlockConduit conduit) {
            BlockState linked = conduit.withLinks(state, level, pos);
            if (linked != state) {
                level.setBlock(pos, linked, 3);
            }
        }
    }
}
