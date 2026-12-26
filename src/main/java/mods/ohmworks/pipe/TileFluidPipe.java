package mods.ohmworks.pipe;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.IFluidBlock;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.FluidTankProperties;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidTankProperties;

/** Besides tanks, an extracting side also takes source blocks of water, lava and other liquids. */
public class TileFluidPipe extends TilePipe {

    /** mB one extracting side takes per {@link #INTERVAL}. Also exactly one source block. */
    private static final int AMOUNT = Fluid.BUCKET_VOLUME;

    private final IFluidHandler[] entrances = new IFluidHandler[6];

    public TileFluidPipe() {
        for (EnumFacing side : EnumFacing.VALUES) {
            entrances[side.getIndex()] = new Entrance(side);
        }
    }

    @Override
    protected boolean canServe(IBlockAccess world, BlockPos pos, EnumFacing side, Mode mode) {
        Block block = world.getBlockState(pos).getBlock();
        return mode == Mode.EXTRACT && (block instanceof BlockLiquid || block instanceof IFluidBlock)
                || handler(world, pos, side, CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY) != null;
    }

    /** Liquids only: gases need the sealed {@link TileGasPipe}. */
    public boolean carries(FluidStack fluid) {
        return !fluid.getFluid().isGaseous(fluid);
    }

    /** @return how much was delivered */
    private int deliver(BlockPos origin, FluidStack fluid, boolean simulate) {
        FluidStack left = fluid.copy();
        route(origin, simulate, target -> {
            IFluidHandler tank =
                    handler(world, target.pos, target.side, CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY);
            if (tank != null) {
                left.amount -= tank.fill(left.copy(), !simulate);
            }
            return left.amount <= 0;
        });
        return fluid.amount - left.amount;
    }

    @Override
    protected void pull(BlockPos from, EnumFacing side) {
        if (world.getTileEntity(from) instanceof TilePipe) {
            return;
        }
        IFluidHandler source = FluidUtil.getFluidHandler(world, from, side);
        if (source == null) {
            return;
        }
        // A machine may hold liquids and gases in different tanks: take the first this pipe carries.
        FluidStack offered = null;
        for (IFluidTankProperties tank : source.getTankProperties()) {
            FluidStack contents = tank.getContents();
            if (contents != null && contents.amount > 0 && tank.canDrain() && carries(contents)) {
                offered = source.drain(new FluidStack(contents, Math.min(AMOUNT, contents.amount)), false);
                if (offered != null && offered.amount > 0) {
                    break;
                }
            }
        }
        if (offered == null) {
            offered = source.drain(AMOUNT, false);
        }
        if (offered == null || offered.amount <= 0 || !carries(offered)) {
            return;
        }
        int fits = deliver(from, offered, true);
        if (fits <= 0) {
            return;
        }
        // A source block gives all or nothing, so it stays in place until all of it fits.
        FluidStack taken = source.drain(new FluidStack(offered, fits), true);
        if (taken != null && taken.amount > 0) {
            deliver(from, taken, false);
        }
    }

    @Nullable
    @Override
    public <T> T getCapability(Capability<T> capability, @Nullable EnumFacing side) {
        if (capability == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY && side != null
                && getMode(side) != Mode.OFF) {
            return CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY.cast(entrances[side.getIndex()]);
        }
        return super.getCapability(capability, side);
    }

    /** Lets other mods' machines push into the pipe. */
    private class Entrance implements IFluidHandler {
        private final EnumFacing side;

        Entrance(EnumFacing side) {
            this.side = side;
        }

        @Override
        public IFluidTankProperties[] getTankProperties() {
            return new IFluidTankProperties[] {new FluidTankProperties(null, AMOUNT, true, false)};
        }

        @Override
        public int fill(FluidStack resource, boolean doFill) {
            return resource == null || resource.amount <= 0 || world.isRemote || !carries(resource) ? 0
                    : deliver(pos.offset(side), resource, !doFill);
        }

        @Nullable
        @Override
        public FluidStack drain(FluidStack resource, boolean doDrain) {
            return null;
        }

        @Nullable
        @Override
        public FluidStack drain(int maxDrain, boolean doDrain) {
            return null;
        }
    }
}
