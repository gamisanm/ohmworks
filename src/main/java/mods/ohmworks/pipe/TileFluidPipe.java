package mods.ohmworks.pipe;

import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.IFluidBlock;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.capability.IFluidHandler;

/** Besides tanks, an extracting side also takes source blocks of water, lava and other liquids. */
public class TileFluidPipe extends TilePipe {

    /** mB one extracting side takes per {@link #INTERVAL}. Also exactly one source block. */
    private static final int AMOUNT = net.minecraftforge.fluids.FluidType.BUCKET_VOLUME;

    private final IFluidHandler[] entrances = new IFluidHandler[6];

    public TileFluidPipe(BlockPos pos, BlockState state) {
        super(pos, state);
        for (Direction side : Direction.values()) {
            entrances[side.get3DDataValue()] = new Entrance(side);
        }
    }

    @Override
    protected boolean canServe(BlockGetter level, BlockPos worldPosition, Direction side, Mode mode) {
        Block block = level.getBlockState(worldPosition).getBlock();
        return mode == Mode.EXTRACT && (block instanceof LiquidBlock || block instanceof IFluidBlock)
                || handler(level, worldPosition, side, ForgeCapabilities.FLUID_HANDLER) != null;
    }

    /** Liquids only: gases need the sealed {@link TileGasPipe}. */
    public boolean carries(FluidStack fluid) {
        return !mods.ohmworks.fluid.ModFluids.isGas(fluid.getFluid());
    }

    /** A source block of liquid as a tank of one bucket: Forge no longer wraps liquid blocks by itself. */
    @Nullable
    private IFluidHandler blockSource(BlockPos from) {
        Block block = level.getBlockState(from).getBlock();
        if (block instanceof IFluidBlock fluidBlock) {
            return new net.minecraftforge.fluids.capability.wrappers.FluidBlockWrapper(fluidBlock, level, from);
        }
        if (block instanceof LiquidBlock liquid) {
            return new net.minecraftforge.fluids.capability.wrappers.BucketPickupHandlerWrapper(liquid, level, from);
        }
        return null;
    }

    /** @return how much was delivered */
    private int deliver(BlockPos origin, FluidStack fluid, boolean simulate) {
        FluidStack left = fluid.copy();
        route(origin, simulate, target -> {
            IFluidHandler tank =
                    handler(level, target.pos, target.side, ForgeCapabilities.FLUID_HANDLER);
            if (tank != null) {
                left.shrink(tank.fill(left.copy(), simulate ? IFluidHandler.FluidAction.SIMULATE : IFluidHandler.FluidAction.EXECUTE));
            }
            return left.getAmount() <= 0;
        });
        return fluid.getAmount() - left.getAmount();
    }

    @Override
    protected void pull(BlockPos from, Direction side) {
        if (level.getBlockEntity(from) instanceof TilePipe) {
            return;
        }
        IFluidHandler source = FluidUtil.getFluidHandler(level, from, side).orElse(null);
        if (source == null) {
            source = blockSource(from);
        }
        if (source == null) {
            return;
        }
        // A machine may hold liquids and gases in different tanks: take the first this pipe carries.
        FluidStack offered = null;
        for (int t = 0; t < source.getTanks(); t++) {
            FluidStack contents = source.getFluidInTank(t);
            if (!contents.isEmpty() && carries(contents)) {
                offered = source.drain(new FluidStack(contents, Math.min(AMOUNT, contents.getAmount())), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE);
                if (offered != null && offered.getAmount() > 0) {
                    break;
                }
            }
        }
        if (offered == null) {
            offered = source.drain(AMOUNT, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE);
        }
        if (offered == null || offered.getAmount() <= 0 || !carries(offered)) {
            return;
        }
        int fits = deliver(from, offered, true);
        if (fits <= 0) {
            return;
        }
        // A source block gives all or nothing, so it stays in place until all of it fits.
        FluidStack taken = source.drain(new FluidStack(offered, fits), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        if (taken != null && taken.getAmount() > 0) {
            deliver(from, taken, false);
        }
    }

    @Nullable
    public <T> T capability(Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.FLUID_HANDLER && side != null
                && getMode(side) != Mode.OFF) {
            return (T) (entrances[side.get3DDataValue()]);
        }
        return super.capability(capability, side);
    }

    /** Lets other mods' machines push into the pipe. */
    private class Entrance implements IFluidHandler {
        private final Direction side;

        Entrance(Direction side) {
            this.side = side;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return AMOUNT;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return carries(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return resource.isEmpty() || level.isClientSide || !carries(resource) ? 0
                    : deliver(worldPosition.relative(side), resource, action.simulate());
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }
}
