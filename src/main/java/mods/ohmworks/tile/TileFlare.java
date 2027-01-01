package mods.ohmworks.tile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.capability.IFluidHandler;

import mods.ohmworks.fluid.ModFluids;

/**
 * The flare stack: burns any gas piped into it, up to {@link #RATE} mB/t, with no power and nothing in return. It
 * is the way out for gas nobody wants: a column whose gas tray is full stops, and a flare keeps it going.
 */
public class TileFlare extends TileEnergy {

    public static final int RATE = 250;
    /** Blocks from the controller up to the chimney. */
    private static final int HEIGHT = 4;

    private int burnt;

    public TileFlare(BlockPos pos, BlockState state) {
        super(pos, state, 0, new Slots(0, 0, 0, 0), new Tanks(1, 0, ModFluids::isGas), new MultiblockFrame(Pattern.flareStack()));
    }

    /** mB burnt in the last tick, for tests and the screen. */
    public int getBurnt() {
        return burnt;
    }

    @Override
    protected boolean work() {
        burnt = tanks.get(0).drain(RATE, IFluidHandler.FluidAction.EXECUTE).getAmount();
        if (burnt > 0 && age() % 4 == 0 && level instanceof ServerLevel server) {
            BlockPos top = worldPosition.above(HEIGHT);
            double x = top.getX() + 0.5, y = top.getY() + 1.1, z = top.getZ() + 0.5;
            int flames = 2 + burnt / 50;
            server.sendParticles(ParticleTypes.FLAME, x, y, z, flames, 0.15, 0.25, 0.15, 0.02);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 0.6, z, 1, 0.1, 0.1, 0.1, 0.01);
        }
        return burnt > 0;
    }

    @Override
    public double getRate() {
        return burnt;
    }

    @Override
    protected void wearFromWork() {}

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
}
