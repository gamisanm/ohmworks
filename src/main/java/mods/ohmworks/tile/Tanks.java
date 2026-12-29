package mods.ohmworks.tile;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;

/**
 * The fluid tanks of a machine: input tanks are filled from outside and emptied by the machine, output tanks the
 * other way round. As a fluid handler it fills inputs and drains outputs; {@link #view} limits that per side.
 */
public final class Tanks implements IFluidHandler {

    public static final int SIZE = 8000;

    public final int inputs;
    public final int outputs;
    private final FluidTank[] tanks;
    /** Which fluids the input tanks take. */
    private final Predicate<Fluid> accepts;
    private Runnable listener = () -> {};
    private final IFluidHandler fillOnly = new View(true, false);
    private final IFluidHandler drainOnly = new View(false, true);

    /** A store: its one tank is filled and drained alike. */
    private boolean storage;

    public Tanks(int inputs, int outputs, Predicate<Fluid> accepts) {
        this(inputs, outputs, accepts, SIZE);
    }

    public Tanks(int inputs, int outputs, Predicate<Fluid> accepts, int size) {
        this.inputs = inputs;
        this.outputs = outputs;
        this.accepts = accepts;
        tanks = new FluidTank[inputs + outputs];
        for (int i = 0; i < tanks.length; i++) {
            tanks[i] = new FluidTank(size) {
                @Override
                protected void onContentsChanged() {
                    listener.run();
                }
            };
        }
    }

    /** One tank of that size which pipes and cells both fill and drain. */
    public static Tanks store(int size, Predicate<Fluid> accepts) {
        Tanks store = new Tanks(1, 0, accepts, size);
        store.storage = true;
        return store;
    }

    public boolean isStore() {
        return storage;
    }

    public static Tanks none() {
        return new Tanks(0, 0, fluid -> false);
    }

    /** One input tank for exactly this fluid. */
    public static Tanks of(@Nullable Fluid fluid) {
        return fluid == null ? none() : new Tanks(1, 0, f -> f.isSame(fluid));
    }

    /** The number the game uses for a fluid; the client knows the same numbers. */
    public static int fluidId(Fluid fluid) {
        return BuiltInRegistries.FLUID.getId(fluid);
    }

    @Nullable
    public static Fluid fluidById(int id) {
        Fluid fluid = BuiltInRegistries.FLUID.byId(id);
        return fluid == Fluids.EMPTY ? null : fluid;
    }

    void setListener(Runnable listener) {
        this.listener = listener;
    }

    public int size() {
        return tanks.length;
    }

    public FluidTank get(int index) {
        return tanks[index];
    }

    public boolean isInput(int index) {
        return index < inputs;
    }

    public boolean accepts(Fluid fluid) {
        return accepts.test(fluid);
    }

    /** What the input tanks hold, in tank order, skipping empty ones. */
    public List<FluidStack> inputContents() {
        List<FluidStack> list = new ArrayList<>();
        for (int i = 0; i < inputs; i++) {
            if (!tanks[i].getFluid().isEmpty()) {
                list.add(tanks[i].getFluid());
            }
        }
        return list;
    }

    public int amountOf(FluidStack fluid) {
        int total = 0;
        for (int i = 0; i < inputs; i++) {
            if (fluid.isFluidEqual(tanks[i].getFluid())) {
                total += tanks[i].getFluidAmount();
            }
        }
        return total;
    }

    /** Takes fluid from the input tanks, for the machine's own use. */
    public void use(FluidStack fluid) {
        int left = fluid.getAmount();
        for (int i = 0; i < inputs && left > 0; i++) {
            if (fluid.isFluidEqual(tanks[i].getFluid())) {
                left -= tanks[i].drain(left, FluidAction.EXECUTE).getAmount();
            }
        }
    }

    /** Whether the output tanks have room for {@code times} of each of these fluids. */
    public boolean fitsOutputs(List<FluidStack> fluids, int times) {
        FluidStack[] contents = new FluidStack[outputs];
        for (int i = 0; i < outputs; i++) {
            contents[i] = tanks[inputs + i].getFluid().copy();
        }
        for (FluidStack fluid : fluids) {
            int left = fluid.getAmount() * times;
            for (int pass = 0; pass < 2 && left > 0; pass++) { // first tanks with this fluid, then empty ones
                for (int i = 0; i < outputs && left > 0; i++) {
                    boolean same = fluid.isFluidEqual(contents[i]);
                    if (pass == 0 ? !same : !contents[i].isEmpty()) {
                        continue;
                    }
                    int present = contents[i].getAmount();
                    int put = Math.min(left, tanks[inputs + i].getCapacity() - present);
                    if (put > 0) {
                        contents[i] = new FluidStack(fluid, present + put);
                        left -= put;
                    }
                }
            }
            if (left > 0) {
                return false;
            }
        }
        return true;
    }

    /** Puts a machine's product into the output tanks. */
    public void produce(FluidStack fluid) {
        int left = fluid.getAmount();
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (int i = inputs; i < tanks.length && left > 0; i++) {
                boolean same = fluid.isFluidEqual(tanks[i].getFluid());
                if (pass == 0 ? same : tanks[i].getFluid().isEmpty()) {
                    left -= tanks[i].fill(new FluidStack(fluid, left), FluidAction.EXECUTE);
                }
            }
        }
    }

    /** Fluid handler for a side: {@code fill} lets fluid into inputs, {@code drain} out of outputs. */
    @Nullable
    public IFluidHandler view(boolean fill, boolean drain) {
        boolean drains = outputs > 0 || storage;
        if (fill && inputs > 0 && drain && drains) {
            return this;
        }
        if (fill && inputs > 0) {
            return fillOnly;
        }
        return drain && drains ? drainOnly : null;
    }

    @Override
    public int getTanks() {
        return tanks.length;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return tanks[tank].getFluid();
    }

    @Override
    public int getTankCapacity(int tank) {
        return tanks[tank].getCapacity();
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return tank < inputs && accepts.test(stack.getFluid());
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || !accepts.test(resource.getFluid())) {
            return 0;
        }
        // Into a tank that holds this fluid already, else into an empty one; one fluid never takes two tanks.
        for (int i = 0; i < inputs; i++) {
            if (resource.isFluidEqual(tanks[i].getFluid())) {
                return tanks[i].fill(resource, action);
            }
        }
        for (int i = 0; i < inputs; i++) {
            if (tanks[i].getFluid().isEmpty()) {
                return tanks[i].fill(resource, action);
            }
        }
        return 0;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.isEmpty()) {
            return FluidStack.EMPTY;
        }
        for (int i = storage ? 0 : inputs; i < tanks.length; i++) {
            if (resource.isFluidEqual(tanks[i].getFluid())) {
                return tanks[i].drain(resource.getAmount(), action);
            }
        }
        return FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        for (int i = storage ? 0 : inputs; i < tanks.length; i++) {
            if (tanks[i].getFluidAmount() > 0) {
                return tanks[i].drain(maxDrain, action);
            }
        }
        return FluidStack.EMPTY;
    }

    public ListTag write() {
        ListTag list = new ListTag();
        for (FluidTank tank : tanks) {
            list.add(tank.writeToNBT(new CompoundTag()));
        }
        return list;
    }

    public void read(CompoundTag tag) {
        for (FluidTank tank : tanks) {
            tank.setFluid(FluidStack.EMPTY);
        }
        ListTag list = tag.getList("Tanks", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(), tanks.length); i++) {
            tanks[i].readFromNBT(list.getCompound(i));
        }
    }

    private final class View implements IFluidHandler {
        private final boolean fill;
        private final boolean drain;

        View(boolean fill, boolean drain) {
            this.fill = fill;
            this.drain = drain;
        }

        @Override
        public int getTanks() {
            return Tanks.this.getTanks();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return Tanks.this.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return Tanks.this.getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return fill && Tanks.this.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return fill ? Tanks.this.fill(resource, action) : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return drain ? Tanks.this.drain(resource, action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return drain ? Tanks.this.drain(maxDrain, action) : FluidStack.EMPTY;
        }
    }
}
