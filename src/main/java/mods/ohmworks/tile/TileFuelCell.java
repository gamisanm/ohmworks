package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import mods.ohmworks.fluid.ModFluids;

/**
 * The fuel cell: hydrogen into electricity without moving parts. {@link #HYDROGEN} mB a tick give {@link #OUTPUT}
 * EU/t; with {@link #OXYGEN} mB of oxygen as well, {@link #OUTPUT_OXYGEN}. Electrolysis takes 12 EU for each mB of
 * hydrogen, so the round trip keeps half of the energy, or five eighths with the oxygen. Class I.
 */
public class TileFuelCell extends TileSource {

    public static final int HYDROGEN = 4, OXYGEN = 2, OUTPUT = 24, OUTPUT_OXYGEN = 30;

    private int making;

    public TileFuelCell(BlockPos pos, BlockState state) {
        // Two input tanks: hydrogen and oxygen, each in its own.
        super(pos, state, new Tanks(2, 0, f -> f == ModFluids.hydrogen || f == ModFluids.oxygen), 20000, LOW_VOLTAGE,
                new Slots(0, 0, 0, 0), null);
    }

    private int tankOf(net.minecraft.world.level.material.Fluid fluid) {
        for (int i = 0; i < tanks.size(); i++) {
            net.minecraftforge.fluids.FluidStack in = tanks.get(i).getFluid();
            if (in != null && in.getFluid() == fluid) {
                return i;
            }
        }
        return -1;
    }

    /** It burns hydrogen. */
    @Override
    public Idle idle() {
        return super.idle();
    }

    /** Hydrogen is what it must have; oxygen only helps. */
    @Override
    @javax.annotation.Nullable
    public net.minecraft.world.level.material.Fluid neededFluid() {
        return tanks.inputContents().isEmpty() ? mods.ohmworks.fluid.ModFluids.hydrogen : null;
    }

    @Override
    protected boolean work() {
        making = 0;
        int h = tankOf(ModFluids.hydrogen), o = tankOf(ModFluids.oxygen);
        if (h >= 0 && tanks.get(h).getFluidAmount() >= HYDROGEN) {
            boolean withOxygen = o >= 0 && tanks.get(o).getFluidAmount() >= OXYGEN;
            int out = withOxygen ? OUTPUT_OXYGEN : OUTPUT;
            if (energy + out <= getCapacity()) {
                tanks.get(h).drain(HYDROGEN, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                if (withOxygen) {
                    tanks.get(o).drain(OXYGEN, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                }
                energy += out;
                making = out;
            }
        }
        push();
        return making > 0;
    }

    @Override
    public double getRate() {
        return making;
    }
}
