package mods.ohmworks.compat;

import java.util.Set;

import javax.annotation.Nullable;

import mekanism.api.Action;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.gas.Gas;
import mekanism.api.chemical.gas.GasBuilder;
import mekanism.api.chemical.gas.GasStack;
import mekanism.api.chemical.gas.IGasHandler;
import mods.ohmworks.Ohmworks;
import mods.ohmworks.fluid.ModFluids;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.IForgeRegistry;

/**
 * Our gases are Forge fluids; Mekanism's tubes and tanks carry gases of their own. Each of our gases maps to the
 * Mekanism gas of that name (ethylene to its ethene), or to one of ours registered as a Mekanism gas. Machines then
 * take gas from pressurized tubes and give it to them, and an ejector pushes gas into tubes and gas tanks.
 * Loaded only with Mekanism.
 */
final class MekanismGases {

    private MekanismGases() {}

    static final Capability<IGasHandler> GAS_HANDLER = CapabilityManager.get(new CapabilityToken<>() {});

    /** Mekanism's own gases that are ours too, by our name. */
    private static final Set<String> MEKANISM_HAS = Set.of("hydrogen", "oxygen", "chlorine", "steam", "ethylene");

    private static String mekanismName(String ours) {
        return ours.equals("ethylene") ? "ethene" : ours;
    }

    private static String ourName(ResourceLocation gas) {
        if (gas.getNamespace().equals("mekanism")) {
            return gas.getPath().equals("ethene") ? "ethylene" : gas.getPath();
        }
        return gas.getNamespace().equals(Ohmworks.MOD_ID) ? gas.getPath() : null;
    }

    /** Registers the gases Mekanism lacks, on the mod bus. */
    static void register(IEventBus bus) {
        DeferredRegister<Gas> gases = DeferredRegister.create(MekanismAPI.GAS_REGISTRY_NAME, Ohmworks.MOD_ID);
        for (ModFluids.Def def : ModFluids.ALL.values()) {
            if (def.gas && !MEKANISM_HAS.contains(def.name)) {
                gases.register(def.name, () -> new Gas(GasBuilder.builder().tint(def.color & 0xFFFFFF)));
            }
        }
        gases.register(bus);
    }

    private static IForgeRegistry<Gas> registry() {
        return MekanismAPI.gasRegistry();
    }

    @Nullable
    static Gas gasOf(Fluid fluid) {
        if (!ModFluids.isGas(fluid)) {
            return null;
        }
        ResourceLocation id = ForgeRegistries.FLUIDS.getKey(fluid);
        if (id == null || !id.getNamespace().equals(Ohmworks.MOD_ID)) {
            return null;
        }
        String name = id.getPath();
        ResourceLocation gas = MEKANISM_HAS.contains(name) ? new ResourceLocation("mekanism", mekanismName(name))
                : new ResourceLocation(Ohmworks.MOD_ID, name);
        Gas found = registry().getValue(gas);
        return found == null || found.isEmptyType() ? null : found;
    }

    @Nullable
    static Fluid fluidOf(Gas gas) {
        ResourceLocation key = registry().getKey(gas);
        String name = key == null ? null : ourName(key);
        if (name == null) {
            return null;
        }
        Fluid fluid = ForgeRegistries.FLUIDS.getValue(new ResourceLocation(Ohmworks.MOD_ID, name));
        return fluid != null && ModFluids.isGas(fluid) ? fluid : null;
    }

    @Nullable
    @SuppressWarnings("unchecked")
    static <T> T capability(Capability<T> capability, IFluidHandler tanks, boolean fill, boolean drain) {
        return capability == GAS_HANDLER ? (T) new Handler(tanks, fill, drain) : null;
    }

    static int push(BlockEntity target, Direction side, FluidStack fluid) {
        Gas gas = gasOf(fluid.getFluid());
        if (gas == null) {
            return 0;
        }
        IGasHandler handler = target.getCapability(GAS_HANDLER, side).orElse(null);
        if (handler == null) {
            return 0;
        }
        GasStack left = handler.insertChemical(new GasStack(gas, fluid.getAmount()), Action.EXECUTE);
        return (int) (fluid.getAmount() - left.getAmount());
    }

    /** A machine's tanks seen as gas tanks from one side. */
    private static final class Handler implements IGasHandler {

        private final IFluidHandler tanks;
        private final boolean fill, drain;

        Handler(IFluidHandler tanks, boolean fill, boolean drain) {
            this.tanks = tanks;
            this.fill = fill;
            this.drain = drain;
        }

        @Override
        public int getTanks() {
            return tanks.getTanks();
        }

        @Override
        public GasStack getChemicalInTank(int tank) {
            FluidStack in = tanks.getFluidInTank(tank);
            Gas gas = in.isEmpty() ? null : gasOf(in.getFluid());
            return gas == null ? GasStack.EMPTY : new GasStack(gas, in.getAmount());
        }

        @Override
        public void setChemicalInTank(int tank, GasStack stack) {
            // tanks are changed only through insert and extract
        }

        @Override
        public long getTankCapacity(int tank) {
            return tanks.getTankCapacity(tank);
        }

        @Override
        public boolean isValid(int tank, GasStack stack) {
            Fluid fluid = fluidOf(stack.getType());
            return fluid != null && tanks.isFluidValid(tank, new FluidStack(fluid, 1));
        }

        @Override
        public GasStack insertChemical(int tank, GasStack stack, Action action) {
            Fluid fluid = !fill || stack.isEmpty() ? null : fluidOf(stack.getType());
            if (fluid == null) {
                return stack;
            }
            int amount = (int) Math.min(Integer.MAX_VALUE, stack.getAmount());
            int filled = tanks.fill(new FluidStack(fluid, amount), action.toFluidAction());
            return filled <= 0 ? stack : new GasStack(stack, stack.getAmount() - filled);
        }

        @Override
        public GasStack extractChemical(int tank, long amount, Action action) {
            if (!drain || amount <= 0) {
                return GasStack.EMPTY;
            }
            FluidStack in = tanks.getFluidInTank(tank);
            Gas gas = in.isEmpty() ? null : gasOf(in.getFluid());
            if (gas == null) {
                return GasStack.EMPTY;
            }
            FluidStack wanted = new FluidStack(in, (int) Math.min(amount, in.getAmount()));
            FluidStack out = tanks.drain(wanted, action.toFluidAction());
            return out.isEmpty() ? GasStack.EMPTY : new GasStack(gas, out.getAmount());
        }
    }
}
