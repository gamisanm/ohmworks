package mods.ohmworks.tile;

import mods.ohmworks.block.BlockMachine;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * The river dam: a concrete wall across a river with three turbines in it. The front (the controller's side) faces
 * downstream; each turbine takes water through an intake in the back and lets it out through an outlet in the front.
 * The moving water of the reservoir behind the dam, {@link #DEPTH} blocks back, seven wide and three high, drives
 * them: {@link #PER_BLOCK} EU/t a block at full speed. In a river biome all the water moves; elsewhere only flowing
 * water. A turbine whose intake is dry or whose outlet is blocked stands still, and the water it would take is lost.
 */
public class TileDam extends TileTurbine {

    public static final int PER_BLOCK = 8, DEPTH = 6, WIDTH = 7, HIGH = 3, TURBINES = 3;
    private static final int SCAN = 100;

    private int water, working;

    public TileDam(BlockPos pos, BlockState state) {
        super(pos, state, 200000, WIDTH * HIGH * DEPTH * PER_BLOCK, new Slots(0, 0, 0, 0), Tanks.none(), new MultiblockFrame(Pattern.riverDam()));
    }

    public int getWater() {
        return water;
    }

    public int getWorking() {
        return working;
    }

    @Override
    protected boolean driven() {
        if (age() % SCAN == 0 || age() < 2) {
            measure();
        }
        return water > 0 && working > 0;
    }

    /** The controller is in the front row, one layer above the turbines; the back row is two blocks behind it. */
    private void measure() {
        Direction front = level.getBlockState(worldPosition).getValue(BlockMachine.FACING), back = front.getOpposite();
        Direction right = front.getCounterClockWise();
        boolean river = level.getBiome(worldPosition).is(net.minecraft.tags.BiomeTags.IS_RIVER);
        working = 0;
        for (int t = -1; t <= 1; t++) {
            BlockPos turbine = worldPosition.below().relative(back).relative(right, 2 * t);
            if (moving(turbine.relative(back), river) > 0 && open(turbine.relative(front))) {
                working++;
            }
        }
        water = 0;
        for (int d = 0; d < DEPTH; d++) {
            for (int c = -WIDTH / 2; c <= WIDTH / 2; c++) {
                for (int h = -1; h < HIGH - 1; h++) {
                    water += moving(worldPosition.above(h).relative(back, 3 + d).relative(right, c), river) > 0 ? 1 : 0;
                }
            }
        }
        water = water * working / TURBINES; // a stopped turbine's share of the water goes by
    }

    /** Whether the water here moves: 1 if so, else 0. */
    private int moving(BlockPos at, boolean river) {
        if (!level.isLoaded(at)) {
            return 0;
        }
        BlockState state = level.getBlockState(at);
        if (!state.getFluidState().is(net.minecraft.tags.FluidTags.WATER) || !(state.getBlock() instanceof LiquidBlock)) {
            return 0;
        }
        return river || state.getValue(LiquidBlock.LEVEL) > 0 ? 1 : 0;
    }

    /** An outlet lets the water out into air or water. */
    private boolean open(BlockPos at) {
        if (!level.isLoaded(at)) {
            return false;
        }
        BlockState state = level.getBlockState(at);
        return level.isEmptyBlock(at) || state.getFluidState().is(net.minecraft.tags.FluidTags.WATER);
    }

    @Override
    protected int drive(int eu) {
        int made = Math.min(eu, (int) (water * PER_BLOCK * speed));
        if (made > 0 && age() % 4 == 0 && level instanceof ServerLevel) {
            Direction front = level.getBlockState(worldPosition).getValue(BlockMachine.FACING), right = front.getCounterClockWise();
            for (int t = -1; t <= 1; t++) { // the water bursting out of the outlets
                BlockPos out = worldPosition.below().relative(right, 2 * t).relative(front);
                ((ServerLevel) level).sendParticles(ParticleTypes.SPLASH, out.getX() + 0.5, out.getY() + 0.6,
                        out.getZ() + 0.5, 12, 0.3, 0.25, 0.3, 0.2);
                ((ServerLevel) level).sendParticles(ParticleTypes.FISHING, out.getX() + 0.5, out.getY() + 0.9,
                        out.getZ() + 0.5, 4, 0.4, 0.05, 0.4, 0.05);
            }
        }
        return made;
    }

    @Override
    public int[] guiExtra() {
        return new int[] {statusFlag(), water, working};
    }

    @Override
    public int guiExtraSize() {
        return 3;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        water = tag.getInt("Water");
        working = tag.getInt("Working");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putInt("Water", water);
        tag.putInt("Working", working);
        super.saveAdditional(tag);
    }
}
