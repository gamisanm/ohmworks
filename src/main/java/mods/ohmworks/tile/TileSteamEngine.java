package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import mods.ohmworks.fluid.ModFluids;
import mods.ohmworks.shaft.IShaftSource;
import net.minecraft.core.Direction;

/**
 * The steam engine: a multiblock of bronze casings that turns steam into rotation, 2 mB for each RU, up to
 * {@link #MAX} RU a tick. The rotation leaves through a shaft output hatch; it spends steam only for what the
 * machines on the shaft take.
 */
public class TileSteamEngine extends TileEnergy implements IShaftSource {

    public static final int MAX = 20;
    public static final int STEAM_PER_RU = 2;
    private static final Part[] PARTS = {Part.DRIVE};

    private int lastOutput;
    private long lastTick = -10;

    public TileSteamEngine(BlockPos pos, BlockState state) {
        super(pos, state, 0, new Slots(0, 0, 0, 0), new Tanks(1, 0, f -> f == ModFluids.steam), new MultiblockFrame(Pattern.steamEngine()));
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    @Override
    public int shaftSupply() {
        if (isBroken() || !frame.isFormed()) {
            return 0;
        }
        int max = isWorn(Part.DRIVE) ? MAX * 3 / 4 : MAX;
        return Math.min(max, tanks.get(0).getFluidAmount() / STEAM_PER_RU);
    }

    @Override
    public void shaftUse(int amount) {
        if (amount > 0) {
            tanks.get(0).drain(amount * STEAM_PER_RU, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            lastTick = level.getGameTime();
        }
        lastOutput = amount;
    }

    @Override
    protected boolean work() {
        return lastOutput > 0 && level.getGameTime() - lastTick <= 1;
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
    public int receiveEu(int amount) {
        return 0;
    }

    @Override
    public int receiveEu(int amount, mods.ohmworks.energy.PowerClass sent) {
        return 0;
    }

    @Override
    public int barValue() {
        return work() ? lastOutput : 0;
    }

    @Override
    public int barMax() {
        return MAX;
    }

    @Override
    public String barKey() {
        return "gui.ohmworks.shaft_out";
    }

    @Override
    public String rateKey() {
        return "gui.ohmworks.rate_steam_use";
    }

    @Override
    public double getRate() {
        return work() ? lastOutput * STEAM_PER_RU : 0;
    }
}
