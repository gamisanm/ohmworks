package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.energy.PowerClass;
import net.minecraft.core.Direction;
import net.minecraft.world.level.material.Fluid;

/** A machine that pushes energy into the network. */
public abstract class TileSource extends TileEnergy {

    public static final int LOW_VOLTAGE = 32;
    public static final int MEDIUM_VOLTAGE = 128;

    private final EnergyNet net = new EnergyNet();
    /** The most this source sends per tick. */
    protected final int outputLimit;

    protected TileSource(BlockPos pos, BlockState state, int capacity, int outputLimit, Slots slots, @Nullable Fluid fluid,
                         @Nullable MultiblockFrame frame) {
        super(pos, state, capacity, slots, fluid, frame);
        this.outputLimit = outputLimit;
    }

    /** For sources with several tanks. */
    protected TileSource(BlockPos pos, BlockState state, Tanks tanks, int capacity, int outputLimit, Slots slots, @Nullable MultiblockFrame frame) {
        super(pos, state, capacity, slots, tanks, frame);
        this.outputLimit = outputLimit;
    }

    /** The class this source sends at: the lowest that carries its output. */
    public PowerClass outputClass() {
        return PowerClass.of(outputLimit);
    }

    /** A source takes energy only as storage does, at its own class. */
    @Override
    public PowerClass powerClass() {
        return outputClass();
    }

    protected final void push() {
        energy -= net.distribute(level, this, Math.min(energy, maxOutput()));
    }

    /** The grid behind this source sags until then. */
    protected final void sagNet(long until) {
        net.sag(level, until);
    }

    /** The most it sends this tick. */
    protected int maxOutput() {
        return outputLimit;
    }

    @Override
    public boolean acceptsFrom(Direction side) {
        return false;
    }

    @Override
    public boolean emitsTo(Direction side) {
        return getMode(side).allowsOutput();
    }
}
