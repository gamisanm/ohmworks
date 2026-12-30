package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import mods.ohmworks.item.ItemElectric;
import net.minecraft.core.Direction;

/** Stores energy and charges items. At first the front is the output and the other five sides are inputs. */
public class TileBattery extends TileSource {

    public TileBattery(BlockPos pos, BlockState state) {
        this(pos, state, 40000, LOW_VOLTAGE);
    }

    protected TileBattery(BlockPos pos, BlockState state, int capacity, int limit) {
        super(pos, state, capacity, limit, new Slots(0, 0, 0, 1), null, null);
    }

    public static class EnergyCell extends TileBattery {
        public EnergyCell(BlockPos pos, BlockState state) {
            super(pos, state, 400000, MEDIUM_VOLTAGE);
        }
    }

    /** A store or a link in the grid: standing still is no fault. (The solar panel tells its weather itself.) */
    @Override
    public Idle idle() {
        return frame != null && !frame.isFormed() ? Idle.NOT_FORMED : Idle.NONE;
    }

    @Override
    protected boolean work() {
        energy -= ItemElectric.charge(inventory.getStackInSlot(slots.firstCharging()), Math.min(energy, outputLimit));
        push();
        return false;
    }

    @Override
    protected SideMode[] modes() {
        return new SideMode[] {SideMode.INPUT, SideMode.OUTPUT, SideMode.OFF};
    }

    @Override
    protected SideMode defaultMode(MachineSide side) {
        return side == MachineSide.FRONT ? SideMode.OUTPUT : SideMode.INPUT;
    }

    @Override
    public boolean acceptsFrom(Direction side) {
        return getMode(side).allowsInput();
    }
}
