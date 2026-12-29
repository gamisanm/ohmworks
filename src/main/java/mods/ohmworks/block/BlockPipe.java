package mods.ohmworks.block;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import mods.ohmworks.ModContent;
import mods.ohmworks.pipe.PipeNet;
import mods.ohmworks.pipe.TilePipe;
import mods.ohmworks.pipe.TilePipe.Link;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public class BlockPipe extends BlockConduit implements EntityBlock {

    private static final int RADIUS = 4;
    /** Clicks on the core closer than this to its middle mean the clicked side itself. */
    private static final double CENTER = 2 / 16D;

    public static final Map<Direction, EnumProperty<Link>> SIDES = new EnumMap<>(Direction.class);

    static {
        for (Direction side : Direction.values()) {
            SIDES.put(side, EnumProperty.create(side.getName(), Link.class));
        }
    }

    /** @param kind the name of the pipe; its block entity type has the same */
    public BlockPipe(Properties properties, String kind) {
        super(properties, RADIUS);
        BlockState state = stateDefinition.any();
        for (EnumProperty<Link> side : SIDES.values()) {
            state = state.setValue(side, Link.NONE);
        }
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIDES.values().toArray(new EnumProperty[0]));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return ModContent.typeFor(state).create(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : BlockMachine.Ticks.ticker();
    }

    @Override
    protected BlockState withLinks(BlockState state, BlockGetter level, BlockPos pos) {
        BlockEntity te = level.getBlockEntity(pos);
        if (te instanceof TilePipe pipe) {
            for (Direction side : Direction.values()) {
                state = state.setValue(SIDES.get(side), pipe.getLink(level, side));
            }
        }
        return state;
    }

    @Override
    protected boolean linked(BlockState state, Direction side) {
        return state.getValue(SIDES.get(side)) != Link.NONE;
    }

    /**
     * The side a click was aimed at: the arm that was hit, or on the core the side towards the nearest edge.
     * This way a switched-off side can be reached even though its neighbour covers it.
     * The hit is relative to the block's corner.
     */
    public static Direction clickedSide(Direction face, double hitX, double hitY, double hitZ) {
        double x = hitX - 0.5;
        double y = hitY - 0.5;
        double z = hitZ - 0.5;
        if (largest(x, y, z) < RADIUS / 16D + 0.001) { // on the core: only the place on the face matters
            switch (face.getAxis()) {
                case X -> x = 0;
                case Y -> y = 0;
                default -> z = 0;
            }
            if (largest(x, y, z) < CENTER) {
                return face;
            }
        }
        return Direction.getNearest((float) x, (float) y, (float) z);
    }

    private static double largest(double x, double y, double z) {
        return Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!old.is(this)) {
            PipeNet.topologyChanged(level);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            PipeNet.topologyChanged(level);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc"));
        tooltip.add(Component.translatable("tooltip.ohmworks.pipe"));
    }
}
