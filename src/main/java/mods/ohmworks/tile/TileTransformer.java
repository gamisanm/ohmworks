package mods.ohmworks.tile;

import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.energy.PowerClass;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;

/**
 * Joins two voltage classes. The front is the high side. Stepping down (the default) it takes the high class at the
 * front and sends the low class out of the other five sides; stepping up it works the other way round.
 * Sneak-right-click with an empty hand switches the direction.
 */
public class TileTransformer extends TileSource {

    private final PowerClass high;
    private final PowerClass low;
    private boolean stepUp;

    protected TileTransformer(PowerClass high, PowerClass low) {
        super(high.limit * 20, high.limit, new Slots(0, 0, 0, 0), null, null);
        this.high = high;
        this.low = low;
    }

    public static class Small extends TileTransformer {
        public Small() {
            super(PowerClass.II, PowerClass.I);
        }
    }

    public static class Medium extends TileTransformer {
        public Medium() {
            super(PowerClass.III, PowerClass.II);
        }
    }

    public boolean isStepUp() {
        return stepUp;
    }

    /** @return whether it now steps up */
    public boolean toggle() {
        stepUp = !stepUp;
        markDirty();
        EnergyNet.topologyChanged(world);
        IBlockState state = world.getBlockState(pos);
        world.notifyBlockUpdate(pos, state, state, 3);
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

    private boolean isFront(EnumFacing side) {
        return relative(side) == MachineSide.FRONT;
    }

    @Override
    public boolean acceptsFrom(EnumFacing side) {
        return getMode(side) != SideMode.OFF && isFront(side) != stepUp;
    }

    @Override
    public boolean emitsTo(EnumFacing side) {
        return getMode(side) != SideMode.OFF && isFront(side) == stepUp;
    }

    @Override
    protected SideMode[] modes() {
        return new SideMode[] {SideMode.BOTH, SideMode.OFF};
    }

    @Override
    protected boolean work() {
        int before = energy;
        push();
        return energy != before;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        stepUp = tag.getBoolean("StepUp");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setBoolean("StepUp", stepUp);
        return super.writeToNBT(tag);
    }
}
