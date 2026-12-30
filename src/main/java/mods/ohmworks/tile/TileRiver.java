package mods.ohmworks.tile;

import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;

/**
 * The river turbine: set in moving water, its runner turns with the current. It feels the water in the ring of eight
 * blocks around it and the nine under it. In a river biome all the water moves, still or not; elsewhere only flowing
 * water counts, and falling water (a waterfall) most. Turbines closer than {@link #SPACING} blocks share the current.
 * Class II, up to {@link #MAX} EU/t.
 */
public class TileRiver extends TileSource {

    public static final int MAX = 24, SPACING = 4;
    /** Tenths of EU/t for each block of river water, flowing water and falling water. */
    public static final int RIVER = 15, FLOWING = 10, FALLING = 20;
    private static final Part[] PARTS = {Part.WINDING, Part.DRIVE};

    private int output, moving, sharing;

    public TileRiver(BlockPos pos, BlockState state) {
        super(pos, state, 8000, MEDIUM_VOLTAGE, new Slots(0, 0, 0, 0), null, null);
    }


    @Override
    public Part[] parts() {
        return PARTS;
    }

    /** It needs moving water around it. */
    @Override
    public Idle idle() {
        return output == 0 ? Idle.NO_FLOWING_WATER : super.idle();
    }

    @Override
    protected boolean work() {
        if (level.getGameTime() % 20 == 0 || age() < 2) {
            measure();
        }
        boolean producing = output > 0 && energy < getCapacity();
        if (producing) {
            energy = Math.min(getCapacity(), energy + output);
        }
        push();
        return producing;
    }

    private void measure() {
        boolean river = level.getBiome(worldPosition).is(net.minecraft.tags.BiomeTags.IS_RIVER);
        int tenths = 0;
        moving = 0;
        for (int dy = -1; dy <= 0; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dy == 0 && dx == 0 && dz == 0) {
                        continue;
                    }
                    int worth = worth(worldPosition.offset(dx, dy, dz), river);
                    if (worth > 0) {
                        tenths += worth;
                        moving++;
                    }
                }
            }
        }
        if (level.isRaining() && river) {
            tenths = tenths * 5 / 4; // a river in rain runs faster
        }
        sharing = 1;
        for (BlockPos other : BlockPos.betweenClosed(worldPosition.offset(-SPACING, -1, -SPACING), worldPosition.offset(SPACING, 1, SPACING))) {
            if (!other.equals(worldPosition) && level.isLoaded(other) && level.getBlockEntity(other) instanceof TileRiver) {
                sharing++;
            }
        }
        output = Math.min(MAX, tenths / 10 / sharing);
    }

    /** Tenths of EU/t the water in this block is worth. */
    private int worth(BlockPos at, boolean river) {
        if (!level.isLoaded(at)) {
            return 0;
        }
        BlockState state = level.getBlockState(at);
        if (!state.getFluidState().is(net.minecraft.tags.FluidTags.WATER) || !(state.getBlock() instanceof LiquidBlock)) {
            return 0;
        }
        int level = state.getValue(LiquidBlock.LEVEL);
        if (level >= 8) {
            return FALLING;
        }
        if (level > 0) {
            return river ? Math.max(RIVER, FLOWING) : FLOWING;
        }
        return river ? RIVER : 0; // still water moves only in a river
    }

    public int getMoving() {
        return moving;
    }

    public int getSharing() {
        return sharing;
    }

    @Override
    public double getRate() {
        return output;
    }

    @Override
    public int[] guiExtra() {
        return new int[] {statusFlag(), moving, sharing};
    }

    @Override
    public int guiExtraSize() {
        return 3;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        output = tag.getInt("Output");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putInt("Output", output);
        super.saveAdditional(tag);
    }
}
