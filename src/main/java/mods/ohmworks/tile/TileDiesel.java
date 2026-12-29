package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import mods.ohmworks.fluid.ModFluids;

/**
 * The diesel generator: burns diesel, {@link #EU_PER_MB} EU for each mB, {@link #OUTPUT} EU/t at class II. Its
 * engine wears like the generator's.
 */
public class TileDiesel extends TileSource {

    public static final int OUTPUT = 96, MB_PER_TICK = 1;
    public static final int EU_PER_MB = OUTPUT / MB_PER_TICK;
    private static final Part[] PARTS = {Part.WINDING, Part.DRIVE};

    private boolean running;

    public TileDiesel(BlockPos pos, BlockState state) {
        super(pos, state, 40000, MEDIUM_VOLTAGE, new Slots(0, 0, 0, 0), ModFluids.diesel, null);
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    @Override
    protected boolean work() {
        running = !isBroken() && tanks.get(0).getFluidAmount() >= MB_PER_TICK && energy + OUTPUT <= getCapacity();
        if (running) {
            tanks.get(0).drain(MB_PER_TICK, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            energy += OUTPUT;
        }
        push();
        return running;
    }

    @Override
    public double getRate() {
        return running ? OUTPUT : 0;
    }
}
