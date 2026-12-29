package mods.ohmworks.tile;

import mods.ohmworks.Caps;

import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

import mods.ohmworks.fluid.ModFluids;
import mods.ohmworks.recipe.RecipeMap;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.capability.IFluidHandler;

/**
 * The distillation column: heats crude oil at its foot and lets it boil up through five trays. Each tray gives its own
 * fraction through an output hatch in its wall, heavy at the bottom and light at the top: tar, fuel oil, diesel,
 * naphtha, gas. A hatch on a tray offers only that tray's fraction, and pushes it into what touches it.
 */
public class TileColumn extends TileProcessor {

    public TileColumn(BlockPos pos, BlockState state) {
        super(pos, state, RecipeMap.DISTILLATION, Part.HEATER, 1, new MultiblockFrame(Pattern.distillationColumn()));
    }

    /** The fractions by tray, from the bottom tray up. */
    public static Fluid[] fractions() {
        return new Fluid[] {ModFluids.tar, ModFluids.fuelOil, ModFluids.diesel, ModFluids.naphtha, ModFluids.refineryGas};
    }

    /** The fraction a hatch at this spot gives, or null if it is not on a tray. */
    @Nullable
    public Fluid fractionAt(BlockPos at) {
        int tray = at.getY() - worldPosition.getY();
        Fluid[] fractions = fractions();
        return tray >= 1 && tray <= fractions.length ? fractions[tray - 1] : null;
    }

    @Override
    protected boolean work() {
        boolean worked = super.work();
        if (frame != null && frame.isFormed()) {
            for (BlockPos port : frame.getPorts()) {
                Fluid fraction = fractionAt(port);
                BlockEntity tile = level.getBlockEntity(port);
                if (fraction != null && tile instanceof TilePort && ((TilePort) tile).hatch() == Hatch.FLUID_OUT) {
                    push(port, fraction);
                }
            }
        }
        return worked;
    }

    private void push(BlockPos port, Fluid fraction) {
        for (Direction side : Direction.values()) {
            FluidStack held = tanks.drain(new FluidStack(fraction, Integer.MAX_VALUE), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE);
            if (held == null || held.getAmount() <= 0) {
                return;
            }
            BlockPos target = port.relative(side);
            if (frame.getPorts().contains(target) || target.equals(worldPosition) || !level.isLoaded(target)) {
                continue;
            }
            BlockEntity tile = level.getBlockEntity(target);
            IFluidHandler handler = tile == null ? null
                    : Caps.get(tile, ForgeCapabilities.FLUID_HANDLER, side.getOpposite());
            if (handler != null) {
                int filled = handler.fill(held, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                if (filled > 0) {
                    tanks.drain(new FluidStack(fraction, filled), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                }
            }
        }
    }

    @Nullable
    @Override
    public <T> T hatchCapability(Capability<T> capability, Hatch hatch, BlockPos at) {
        Fluid fraction = hatch == Hatch.FLUID_OUT ? fractionAt(at) : null;
        if (fraction == null || capability != ForgeCapabilities.FLUID_HANDLER) {
            return hatchCapability(capability, hatch);
        }
        return (T) (new Tray(fraction));
    }

    /** One tray's outlet: only its own fraction comes out, nothing goes in. */
    private final class Tray implements IFluidHandler {
        private final Fluid fraction;

        Tray(Fluid fraction) {
            this.fraction = fraction;
        }

        @Nullable
        private FluidTank own() {
            for (int i = 0; i < tanks.size(); i++) {
                FluidTank tank = tanks.get(i);
                if (!tanks.isInput(i) && !tank.getFluid().isEmpty() && tank.getFluid().getFluid() == fraction) {
                    return tank;
                }
            }
            return null;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            FluidTank own = own();
            return own == null ? FluidStack.EMPTY : own.getFluid();
        }

        @Override
        public int getTankCapacity(int tank) {
            FluidTank own = own();
            return own == null ? Tanks.SIZE : own.getCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return false;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return resource.isEmpty() || resource.getFluid() != fraction ? FluidStack.EMPTY : tanks.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return tanks.drain(new FluidStack(fraction, maxDrain), action);
        }
    }
}
