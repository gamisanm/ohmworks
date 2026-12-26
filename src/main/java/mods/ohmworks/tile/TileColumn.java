package mods.ohmworks.tile;

import javax.annotation.Nullable;

import mods.ohmworks.fluid.ModFluids;
import mods.ohmworks.recipe.RecipeMap;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTank;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.FluidTankProperties;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidTankProperties;

/**
 * The distillation column: heats crude oil at its foot and lets it boil up through five trays. Each tray gives its own
 * fraction through an output hatch in its wall, heavy at the bottom and light at the top: tar, fuel oil, diesel,
 * naphtha, gas. A hatch on a tray offers only that tray's fraction, and pushes it into what touches it.
 */
public class TileColumn extends TileProcessor {

    public TileColumn() {
        super(RecipeMap.DISTILLATION, Part.HEATER, 1, new MultiblockFrame(Pattern.distillationColumn()));
    }

    /** The fractions by tray, from the bottom tray up. */
    public static Fluid[] fractions() {
        return new Fluid[] {ModFluids.tar, ModFluids.fuelOil, ModFluids.diesel, ModFluids.naphtha, ModFluids.refineryGas};
    }

    /** The fraction a hatch at this spot gives, or null if it is not on a tray. */
    @Nullable
    public Fluid fractionAt(BlockPos at) {
        int tray = at.getY() - pos.getY();
        Fluid[] fractions = fractions();
        return tray >= 1 && tray <= fractions.length ? fractions[tray - 1] : null;
    }

    @Override
    protected boolean work() {
        boolean worked = super.work();
        if (frame != null && frame.isFormed()) {
            for (BlockPos port : frame.getPorts()) {
                Fluid fraction = fractionAt(port);
                TileEntity tile = world.getTileEntity(port);
                if (fraction != null && tile instanceof TilePort && ((TilePort) tile).hatch() == Hatch.FLUID_OUT) {
                    push(port, fraction);
                }
            }
        }
        return worked;
    }

    private void push(BlockPos port, Fluid fraction) {
        for (EnumFacing side : EnumFacing.VALUES) {
            FluidStack held = tanks.drain(new FluidStack(fraction, Integer.MAX_VALUE), false);
            if (held == null || held.amount <= 0) {
                return;
            }
            BlockPos target = port.offset(side);
            if (frame.getPorts().contains(target) || target.equals(pos) || !world.isBlockLoaded(target)) {
                continue;
            }
            TileEntity tile = world.getTileEntity(target);
            IFluidHandler handler = tile == null ? null
                    : tile.getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, side.getOpposite());
            if (handler != null) {
                int filled = handler.fill(held, true);
                if (filled > 0) {
                    tanks.drain(new FluidStack(fraction, filled), true);
                }
            }
        }
    }

    @Nullable
    @Override
    public <T> T hatchCapability(Capability<T> capability, Hatch hatch, BlockPos at) {
        Fluid fraction = hatch == Hatch.FLUID_OUT ? fractionAt(at) : null;
        if (fraction == null || capability != CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY) {
            return hatchCapability(capability, hatch);
        }
        return CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY.cast(new Tray(fraction));
    }

    /** One tray's outlet: only its own fraction comes out, nothing goes in. */
    private final class Tray implements IFluidHandler {
        private final Fluid fraction;

        Tray(Fluid fraction) {
            this.fraction = fraction;
        }

        @Override
        public IFluidTankProperties[] getTankProperties() {
            for (int i = 0; i < tanks.size(); i++) {
                FluidTank tank = tanks.get(i);
                if (!tanks.isInput(i) && tank.getFluid() != null && tank.getFluid().getFluid() == fraction) {
                    return new IFluidTankProperties[] {new FluidTankProperties(tank.getFluid(), tank.getCapacity(), false, true)};
                }
            }
            return new IFluidTankProperties[] {new FluidTankProperties(null, Tanks.SIZE, false, true)};
        }

        @Override
        public int fill(FluidStack resource, boolean doFill) {
            return 0;
        }

        @Nullable
        @Override
        public FluidStack drain(FluidStack resource, boolean doDrain) {
            return resource == null || resource.getFluid() != fraction ? null : tanks.drain(resource, doDrain);
        }

        @Nullable
        @Override
        public FluidStack drain(int maxDrain, boolean doDrain) {
            return tanks.drain(new FluidStack(fraction, maxDrain), doDrain);
        }
    }
}
