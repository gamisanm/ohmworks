package mods.ohmworks.pipe;

import net.minecraftforge.fluids.FluidStack;

/** A sealed pipe: carries gases, which leak out of an ordinary fluid pipe. Does not take liquids. */
public class TileGasPipe extends TileFluidPipe {

    @Override
    public boolean carries(FluidStack fluid) {
        return fluid.getFluid().isGaseous(fluid);
    }
}
