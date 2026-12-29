package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;


/** Turns lava into energy: 1 mB gives 20 EU, so a bucket gives 20000 EU. */
public class TileGeothermal extends TileSource {

    private static final int OUTPUT = 20;

    private boolean running;

    public TileGeothermal(BlockPos pos, BlockState state) {
        super(pos, state, 16000, LOW_VOLTAGE, new Slots(0, 0, 0, 0), net.minecraft.world.level.material.Fluids.LAVA, null);
    }

    @Override
    protected boolean work() {
        running = tanks.get(0).getFluidAmount() > 0 && energy + OUTPUT <= getCapacity();
        if (running) {
            tanks.get(0).drain(1, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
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
