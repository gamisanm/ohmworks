package mods.ohmworks.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * A casing of a multiblock. While the multiblock is formed its casings join into one panel: the client's
 * connected model asks {@link #joins} which edges of each face run on into a neighbour.
 */
public class BlockCasing extends Block {

    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public BlockCasing(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED);
    }

    /** The texture's up and right on a face, as seen from outside. */
    public static Direction[] axes(Direction face) {
        return switch (face) {
            case UP -> new Direction[] {Direction.NORTH, Direction.EAST};
            case DOWN -> new Direction[] {Direction.SOUTH, Direction.EAST};
            default -> new Direction[] {Direction.UP, face.getCounterClockWise()};
        };
    }

    /** Four bits a face, in {@link Direction#get3DDataValue()} order: 1 up, 2 right, 4 down, 8 left as seen from outside. */
    public int joins(BlockGetter level, BlockPos pos, BlockState state) {
        if (!state.getValue(FORMED)) {
            return 0;
        }
        int joins = 0;
        for (Direction face : Direction.values()) {
            Direction[] axes = axes(face);
            Direction[] sides = {axes[0], axes[1], axes[0].getOpposite(), axes[1].getOpposite()};
            for (int bit = 0; bit < 4; bit++) {
                if (joins(level, pos, face, sides[bit])) {
                    joins |= 1 << (face.get3DDataValue() * 4 + bit);
                }
            }
        }
        return joins;
    }

    /** Whether the face goes on into the neighbour that way, without a step. */
    private boolean joins(BlockGetter level, BlockPos pos, Direction face, Direction side) {
        BlockPos next = pos.relative(side);
        if (!partOf(level.getBlockState(next))) {
            return false;
        }
        BlockPos over = next.relative(face); // a block over the neighbour's face hides it
        BlockState cover = level.getBlockState(over);
        return !partOf(cover) && !cover.isSolidRender(level, over);
    }

    private boolean partOf(BlockState state) {
        Block block = state.getBlock();
        return block == this && state.getValue(FORMED) || block instanceof BlockPort || block instanceof BlockMachine;
    }
}
