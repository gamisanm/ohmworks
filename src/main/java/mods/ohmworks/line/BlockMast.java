package mods.ohmworks.line;

import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.energy.EnergyNet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A section of a tall lattice mast. Stacked under a pylon it lifts the wire: each section lets the pylon's wires
 * reach {@link #REACH_PER_SECTION} blocks further, up to {@link #MAX_SECTIONS} sections. The steel carries the
 * current down to the cables at its foot, like a cable of the pylon's class. Climbable.
 */
public class BlockMast extends Block {

    public static final int REACH_PER_SECTION = 8, MAX_SECTIONS = 8;
    /** The lowest section, standing on its footings. */
    public static final BooleanProperty BASE = BooleanProperty.create("base");
    static final VoxelShape SHAPE = Block.box(3.5, 0, 3.5, 12.5, 16, 12.5);

    public BlockMast(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BASE, true));
    }

    /** Mast sections right under this pylon, counted up to {@link #MAX_SECTIONS}. */
    public static int sectionsUnder(BlockGetter level, BlockPos pylon) {
        int n = 0;
        while (n < MAX_SECTIONS && level.getBlockState(pylon.below(n + 1)).getBlock() instanceof BlockMast) {
            n++;
        }
        return n;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BASE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BASE,
                !(context.getLevel().getBlockState(context.getClickedPos().below()).getBlock() instanceof BlockMast));
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                  BlockPos pos, BlockPos neighborPos) {
        return side == Direction.DOWN ? state.setValue(BASE, !(neighbor.getBlock() instanceof BlockMast)) : state;
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, LivingEntity entity) {
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!old.is(state.getBlock())) {
            EnergyNet.topologyChanged(level);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            EnergyNet.topologyChanged(level);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc", REACH_PER_SECTION,
                ItemLineWire.REACH + REACH_PER_SECTION * MAX_SECTIONS));
    }
}
