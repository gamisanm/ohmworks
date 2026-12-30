package mods.ohmworks.tile;

import net.minecraft.core.BlockPos;

import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.energy.PowerClass;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;

/**
 * Joins two voltage classes. The front is the high side. Stepping down (the default) it takes the high class at the
 * front and sends the low class out of the other five sides; stepping up it works the other way round.
 * Sneak-right-click with an empty hand switches the direction.
 */
public class TileTransformer extends TileSource {

    private final PowerClass high;
    private final PowerClass low;
    private boolean stepUp;

    protected TileTransformer(BlockPos pos, BlockState state, PowerClass high, PowerClass low) {
        super(pos, state, high.limit * 20, high.limit, new Slots(0, 0, 0, 0), null, null);
        this.high = high;
        this.low = low;
    }

    public static class Small extends TileTransformer {
        public Small(BlockPos pos, BlockState state) {
            super(pos, state, PowerClass.II, PowerClass.I);
        }
    }

    public static class Medium extends TileTransformer {
        public Medium(BlockPos pos, BlockState state) {
            super(pos, state, PowerClass.III, PowerClass.II);
        }
    }

    public boolean isStepUp() {
        return stepUp;
    }

    /** @return whether it now steps up */
    public boolean toggle() {
        stepUp = !stepUp;
        setChanged();
        EnergyNet.topologyChanged(level);
        BlockState state = level.getBlockState(worldPosition);
        level.sendBlockUpdated(worldPosition, state, state, 3);
        return stepUp;
    }

    @Override
    public PowerClass outputClass() {
        return stepUp ? high : low;
    }

    @Override
    public PowerClass powerClass() {
        return stepUp ? low : high;
    }

    private boolean isFront(Direction side) {
        return relative(side) == MachineSide.FRONT;
    }

    @Override
    public boolean acceptsFrom(Direction side) {
        return getMode(side) != SideMode.OFF && isFront(side) != stepUp;
    }

    @Override
    public boolean emitsTo(Direction side) {
        return getMode(side) != SideMode.OFF && isFront(side) == stepUp;
    }

    @Override
    protected SideMode[] modes() {
        return new SideMode[] {SideMode.BOTH, SideMode.OFF};
    }

    /** A store or a link in the grid: standing still is no fault. (The solar panel tells its weather itself.) */
    @Override
    public Idle idle() {
        return frame != null && !frame.isFormed() ? Idle.NOT_FORMED : Idle.NONE;
    }

    @Override
    protected boolean work() {
        int before = energy;
        push();
        return energy != before;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        stepUp = tag.getBoolean("StepUp");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putBoolean("StepUp", stepUp);
        super.saveAdditional(tag);
    }
}
