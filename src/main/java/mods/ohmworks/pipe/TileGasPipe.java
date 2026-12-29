package mods.ohmworks.pipe;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import net.minecraftforge.fluids.FluidStack;

/** A sealed pipe: carries gases, which leak out of an ordinary fluid pipe. Does not take liquids. */
public class TileGasPipe extends TileFluidPipe {

    public TileGasPipe(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    @Override
    public boolean carries(FluidStack fluid) {
        return mods.ohmworks.fluid.ModFluids.isGas(fluid.getFluid());
    }
}
