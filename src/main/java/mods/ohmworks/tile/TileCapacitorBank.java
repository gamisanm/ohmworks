package mods.ohmworks.tile;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The capacitor bank: a compensator for a grid with restless loads such as the arc furnace. It charges from the grid
 * like any machine, and while it holds charge a sag that would reach this grid is caught: it pays
 * {@link #COST} EU for each tick of sag instead, and the machines on the grid run on. Once it is flat the grid sags
 * as before. It does not give its charge back: it steadies, it does not store.
 */
public class TileCapacitorBank extends TileEnergy {

    public static final int CAPACITY = 100000, COST = 64;

    private int caught, caughtLast;

    public TileCapacitorBank(BlockPos pos, BlockState state) {
        super(pos, state, CAPACITY, new Slots(0, 0, 0, 0), (net.minecraft.world.level.material.Fluid) null,
                new MultiblockFrame(Pattern.capacitorBank()));
    }

    /** Catches one tick of sag if it can: @return whether it did */
    public boolean steady() {
        if (!frame.isFormed() || energy < COST || isBroken()) {
            return false;
        }
        energy -= COST;
        caught++;
        if (caught == 1 && caughtLast == 0) { // the first sag caught after a quiet second
            TileTower.grant(level, new net.minecraft.resources.ResourceLocation(mods.ohmworks.Ohmworks.MOD_ID, "clean_grid"), worldPosition, 16);
        }
        return true;
    }

    /** Ticks of sag caught in the last second, for the screen and tests. */
    public int getCaught() {
        return caughtLast;
    }

    @Override
    protected boolean work() {
        if (age() % 20 == 0) {
            caughtLast = caught;
            caught = 0;
        }
        return caughtLast > 0;
    }

    @Override
    public double getRate() {
        return caughtLast * COST / 20.0;
    }

    @Override
    protected void wearFromWork() {}

    /** It never sags itself: holding the voltage is what it is for. */
    @Override
    public void sag(long until) {}
}
