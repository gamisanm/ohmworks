package mods.ohmworks.tile;

import net.minecraftforge.fluids.FluidRegistry;

/** Turns lava into energy: 1 mB gives 20 EU, so a bucket gives 20000 EU. */
public class TileGeothermal extends TileSource {

    private static final int OUTPUT = 20;

    private boolean running;

    public TileGeothermal() {
        super(16000, LOW_VOLTAGE, new Slots(0, 0, 0, 0), FluidRegistry.LAVA, null);
    }

    @Override
    protected boolean work() {
        running = tanks.get(0).getFluidAmount() > 0 && energy + OUTPUT <= getCapacity();
        if (running) {
            tanks.get(0).drainInternal(1, true);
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
