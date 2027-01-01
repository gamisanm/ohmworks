package mods.ohmworks.fluid;

import net.minecraft.world.level.material.Fluid;

/**
 * Liquid and gas fuels: how much energy a mB gives in an engine or turbine. A refined fuel gives more than the raw
 * stream it came from, so each refining step pays: refinery gas split into methane and liquefied gas gives more than
 * twice as much as burnt whole.
 */
public final class FluidFuels {

    private FluidFuels() {}

    /** EU for each mB burnt; 0 for what is no fuel. */
    public static int euPerMb(Fluid fluid) {
        if (fluid == null) {
            return 0;
        }
        if (fluid == ModFluids.kerosene) {
            return 160;
        }
        if (fluid == ModFluids.gasoline) {
            return 128;
        }
        if (fluid == ModFluids.diesel) {
            return 96;
        }
        if (fluid == ModFluids.lpg) {
            return 64;
        }
        if (fluid == ModFluids.methane) {
            return 48;
        }
        if (fluid == ModFluids.cokeOvenGas) {
            return 40;
        }
        if (fluid == ModFluids.refineryGas) {
            return 24;
        }
        if (fluid == ModFluids.blastFurnaceGas) {
            return 8;
        }
        return 0;
    }

    /** What the gas turbine burns: fuel gases and kerosene. */
    public static boolean turbineFuel(Fluid fluid) {
        return fluid == ModFluids.methane || fluid == ModFluids.lpg || fluid == ModFluids.refineryGas
                || fluid == ModFluids.kerosene || fluid == ModFluids.cokeOvenGas || fluid == ModFluids.blastFurnaceGas;
    }
}
