package mods.ohmworks.compat;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import mekanism.api.gas.Gas;
import mekanism.api.gas.GasRegistry;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.GasTankInfo;
import mekanism.api.gas.IGasHandler;
import mekanism.api.gas.ITubeConnection;
import mekanism.common.capabilities.Capabilities;
import mods.ohmworks.fluid.ModFluids;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidTankProperties;

/**
 * Our gases are Forge fluids; Mekanism's tubes and tanks carry gases of their own. Each of our gases maps to the
 * Mekanism gas of that name (ethylene to its ethene), or is registered as a new one. Machines then take gas from
 * pressurized tubes and give it to them, and an ejector upgrade pushes gas into tubes and gas tanks.
 */
final class MekanismGases {

    private MekanismGases() {}

    /** Our name, Mekanism's name, where they differ. */
    private static final String[][] ALIASES = {{"ethylene", "ethene"}};

    private static String mekanismName(String ours) {
        for (String[] alias : ALIASES) {
            if (alias[0].equals(ours)) {
                return alias[1];
            }
        }
        return ours;
    }

    static void register() {
        for (Fluid fluid : ModFluids.OWN) {
            if (GasRegistry.getGas(mekanismName(fluid.getName())) == null) {
                GasRegistry.register(new Gas(fluid));
            }
        }
    }

    @Nullable
    static Gas gasOf(Fluid fluid) {
        return fluid.isGaseous() ? GasRegistry.getGas(mekanismName(fluid.getName())) : null;
    }

    @Nullable
    static Fluid fluidOf(Gas gas) {
        String name = gas.getName();
        for (String[] alias : ALIASES) {
            if (alias[1].equals(name)) {
                name = alias[0];
            }
        }
        Fluid fluid = FluidRegistry.getFluid(name);
        return fluid != null && fluid.isGaseous() ? fluid : null;
    }

    @Nullable
    @SuppressWarnings("unchecked")
    static <T> T capability(Capability<T> capability, IFluidHandler tanks, boolean fill, boolean drain) {
        if (capability == Capabilities.GAS_HANDLER_CAPABILITY || capability == Capabilities.TUBE_CONNECTION_CAPABILITY) {
            return (T) new Handler(tanks, fill, drain);
        }
        return null;
    }

    static int push(TileEntity target, EnumFacing side, FluidStack fluid) {
        Gas gas = gasOf(fluid.getFluid());
        if (gas == null || !target.hasCapability(Capabilities.GAS_HANDLER_CAPABILITY, side)) {
            return 0;
        }
        IGasHandler handler = target.getCapability(Capabilities.GAS_HANDLER_CAPABILITY, side);
        if (handler == null || !handler.canReceiveGas(side, gas)) {
            return 0;
        }
        return handler.receiveGas(side, new GasStack(gas, fluid.amount), true);
    }

    /** A machine's tanks seen as gas tanks from one side. */
    private static final class Handler implements IGasHandler, ITubeConnection {
        private final IFluidHandler tanks;
        private final boolean fill, drain;

        Handler(IFluidHandler tanks, boolean fill, boolean drain) {
            this.tanks = tanks;
            this.fill = fill;
            this.drain = drain;
        }

        @Override
        public int receiveGas(EnumFacing side, GasStack stack, boolean doTransfer) {
            Fluid fluid = stack == null || !fill ? null : fluidOf(stack.getGas());
            return fluid == null ? 0 : tanks.fill(new FluidStack(fluid, stack.amount), doTransfer);
        }

        @Override
        public GasStack drawGas(EnumFacing side, int amount, boolean doTransfer) {
            if (!drain) {
                return null;
            }
            for (IFluidTankProperties tank : tanks.getTankProperties()) {
                FluidStack in = tank.getContents();
                Gas gas = in == null || !tank.canDrain() ? null : gasOf(in.getFluid());
                if (gas != null && in.amount > 0) {
                    FluidStack out = tanks.drain(new FluidStack(in, Math.min(amount, in.amount)), doTransfer);
                    if (out != null && out.amount > 0) {
                        return new GasStack(gas, out.amount);
                    }
                }
            }
            return null;
        }

        @Override
        public boolean canReceiveGas(EnumFacing side, Gas gas) {
            Fluid fluid = fill ? fluidOf(gas) : null;
            return fluid != null && tanks.fill(new FluidStack(fluid, 1), false) > 0;
        }

        @Override
        public boolean canDrawGas(EnumFacing side, Gas gas) {
            if (!drain) {
                return false;
            }
            for (IFluidTankProperties tank : tanks.getTankProperties()) {
                FluidStack in = tank.getContents();
                if (in != null && in.amount > 0 && tank.canDrain() && gas == gasOf(in.getFluid())) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public GasTankInfo[] getTankInfo() {
            List<GasTankInfo> info = new ArrayList<>();
            for (IFluidTankProperties tank : tanks.getTankProperties()) {
                FluidStack in = tank.getContents();
                Gas gas = in == null ? null : gasOf(in.getFluid());
                if (gas != null) {
                    GasStack stack = new GasStack(gas, in.amount);
                    int max = tank.getCapacity();
                    info.add(new GasTankInfo() {
                        @Override
                        public GasStack getGas() {
                            return stack;
                        }

                        @Override
                        public int getStored() {
                            return stack.amount;
                        }

                        @Override
                        public int getMaxGas() {
                            return max;
                        }
                    });
                }
            }
            return info.toArray(new GasTankInfo[0]);
        }

        @Override
        public boolean canTubeConnect(EnumFacing side) {
            return true;
        }
    }
}
