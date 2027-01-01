package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;

import net.minecraft.core.BlockPos;

import mods.ohmworks.fluid.FluidFuels;
import mods.ohmworks.fluid.ModFluids;

/**
 * The diesel generator: burns diesel, {@link #EU_PER_MB} EU for each mB, {@link #OUTPUT} EU/t at class II. Its
 * engine wears like the generator's.
 */
public class TileDiesel extends TileSource {

    public static final int OUTPUT = 96, MB_PER_TICK = 1;
    public static final int EU_PER_MB = OUTPUT / MB_PER_TICK;
    private static final Part[] PARTS = {Part.WINDING, Part.DRIVE};

    private final int output;
    private boolean running;

    public TileDiesel(BlockPos pos, BlockState state) {
        this(pos, state, ModFluids.diesel, OUTPUT);
    }

    protected TileDiesel(BlockPos pos, BlockState state, Fluid fuel, int output) {
        super(pos, state, 40000, MEDIUM_VOLTAGE, new Slots(0, 0, 0, 0), fuel, null);
        this.output = output;
    }

    /** The petrol generator: gasoline, {@link FluidFuels#euPerMb} EU for each mB, one mB a tick: 128 EU/t. */
    public static class Petrol extends TileDiesel {
        public Petrol(BlockPos pos, BlockState state) {
            super(pos, state, ModFluids.gasoline, FluidFuels.euPerMb(ModFluids.gasoline) * MB_PER_TICK);
        }
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    @Override
    protected boolean work() {
        running = !isBroken() && tanks.get(0).getFluidAmount() >= MB_PER_TICK && energy + output <= getCapacity();
        if (running) {
            tanks.get(0).drain(MB_PER_TICK, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            energy += output;
        }
        push();
        return running;
    }

    @Override
    public double getRate() {
        return running ? output : 0;
    }
}
