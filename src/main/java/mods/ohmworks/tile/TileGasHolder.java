package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import net.minecraft.core.Direction;
import mods.ohmworks.fluid.ModFluids;

/**
 * The gas holder: a store of {@link #SIZE} mB of one gas. Gas pipes and cells fill and empty it from any side the
 * side panel allows. Takes no energy.
 */
public class TileGasHolder extends TileEnergy {

    public static final int SIZE = 64000;

    public TileGasHolder(BlockPos pos, BlockState state) {
        super(pos, state, 0, new Slots(0, 0, 0, 0), Tanks.store(SIZE, ModFluids::isGas), null);
    }

    /** A store or a link in the grid: standing still is no fault. (The solar panel tells its weather itself.) */
    @Override
    public Idle idle() {
        return frame != null && !frame.isFormed() ? Idle.NOT_FORMED : Idle.NONE;
    }

    @Override
    protected boolean work() {
        return false;
    }

    @Override
    public boolean usesEu() {
        return false;
    }

    @Override
    public boolean acceptsFrom(Direction side) {
        return false;
    }

    @Override
    public int barValue() {
        return tanks.get(0).getFluidAmount();
    }

    @Override
    public int barMax() {
        return SIZE;
    }

    @Override
    public String barKey() {
        return "gui.ohmworks.gas_holder_bar";
    }
}
