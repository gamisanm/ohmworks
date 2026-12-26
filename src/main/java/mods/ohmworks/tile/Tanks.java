package mods.ohmworks.tile;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTank;
import net.minecraftforge.fluids.capability.FluidTankProperties;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidTankProperties;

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
        return fluid == null ? none() : new Tanks(1, 0, f -> f == fluid);
    }

    /** The number the game uses for a fluid in this world; the client knows the same numbers. */
    @SuppressWarnings("deprecation")
    public static int fluidId(Fluid fluid) {
        Integer id = FluidRegistry.getRegisteredFluidIDs().get(fluid);
        return id == null ? -1 : id;
    }

    @Nullable
    @SuppressWarnings("deprecation")
    public static Fluid fluidById(int id) {
        for (java.util.Map.Entry<Fluid, Integer> entry : FluidRegistry.getRegisteredFluidIDs().entrySet()) {
            if (entry.getValue() == id) {
                return entry.getKey();
            }
        }
        return null;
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
            if (tanks[i].getFluid() != null) {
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
        int left = fluid.amount;
        for (int i = 0; i < inputs && left > 0; i++) {
            if (fluid.isFluidEqual(tanks[i].getFluid())) {
                FluidStack taken = tanks[i].drainInternal(left, true);
                left -= taken == null ? 0 : taken.amount;
            }
        }
    }

    /** Whether the output tanks have room for {@code times} of each of these fluids. */
    public boolean fitsOutputs(List<FluidStack> fluids, int times) {
        FluidStack[] contents = new FluidStack[outputs];
        for (int i = 0; i < outputs; i++) {
            FluidStack present = tanks[inputs + i].getFluid();
            contents[i] = present == null ? null : present.copy();
        }
        for (FluidStack fluid : fluids) {
            int left = fluid.amount * times;
            for (int pass = 0; pass < 2 && left > 0; pass++) { // first tanks with this fluid, then empty ones
                for (int i = 0; i < outputs && left > 0; i++) {
                    boolean same = fluid.isFluidEqual(contents[i]);
                    if (pass == 0 ? !same : contents[i] != null) {
                        continue;
                    }
                    int present = contents[i] == null ? 0 : contents[i].amount;
                    int put = Math.min(left, SIZE - present);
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
        int left = fluid.amount;
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (int i = inputs; i < tanks.length && left > 0; i++) {
                boolean same = fluid.isFluidEqual(tanks[i].getFluid());
                if (pass == 0 ? same : tanks[i].getFluid() == null) {
                    left -= tanks[i].fillInternal(new FluidStack(fluid, left), true);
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
    public IFluidTankProperties[] getTankProperties() {
        IFluidTankProperties[] properties = new IFluidTankProperties[tanks.length];
        for (int i = 0; i < tanks.length; i++) {
            properties[i] = new FluidTankProperties(tanks[i].getFluid(), tanks[i].getCapacity(), i < inputs, i >= inputs || storage);
        }
        return properties;
    }

    @Override
    public int fill(FluidStack resource, boolean doFill) {
        if (resource == null || resource.amount <= 0 || !accepts.test(resource.getFluid())) {
            return 0;
        }
        // Into a tank that holds this fluid already, else into an empty one; one fluid never takes two tanks.
        for (int i = 0; i < inputs; i++) {
            if (resource.isFluidEqual(tanks[i].getFluid())) {
                return tanks[i].fillInternal(resource, doFill);
            }
        }
        for (int i = 0; i < inputs; i++) {
            if (tanks[i].getFluid() == null) {
                return tanks[i].fillInternal(resource, doFill);
            }
        }
        return 0;
    }

    @Nullable
    @Override
    public FluidStack drain(FluidStack resource, boolean doDrain) {
        if (resource == null) {
            return null;
        }
        for (int i = storage ? 0 : inputs; i < tanks.length; i++) {
            if (resource.isFluidEqual(tanks[i].getFluid())) {
                return tanks[i].drainInternal(resource.amount, doDrain);
            }
        }
        return null;
    }

    @Nullable
    @Override
    public FluidStack drain(int maxDrain, boolean doDrain) {
        for (int i = storage ? 0 : inputs; i < tanks.length; i++) {
            if (tanks[i].getFluidAmount() > 0) {
                return tanks[i].drainInternal(maxDrain, doDrain);
            }
        }
        return null;
    }

    public NBTTagList write() {
        NBTTagList list = new NBTTagList();
        for (FluidTank tank : tanks) {
            list.appendTag(tank.writeToNBT(new NBTTagCompound()));
        }
        return list;
    }

    /** Reads "Tanks"; a world saved before 0.4 has one input tank as "Tank". */
    public void read(NBTTagCompound tag) {
        for (FluidTank tank : tanks) {
            tank.setFluid(null);
        }
        if (tag.hasKey("Tanks")) {
            NBTTagList list = tag.getTagList("Tanks", Constants.NBT.TAG_COMPOUND);
            for (int i = 0; i < Math.min(list.tagCount(), tanks.length); i++) {
                tanks[i].readFromNBT(list.getCompoundTagAt(i));
            }
        } else if (tag.hasKey("Tank") && inputs > 0) {
            tanks[0].readFromNBT(tag.getCompoundTag("Tank"));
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
        public IFluidTankProperties[] getTankProperties() {
            return Tanks.this.getTankProperties();
        }

        @Override
        public int fill(FluidStack resource, boolean doFill) {
            return fill ? Tanks.this.fill(resource, doFill) : 0;
        }

        @Nullable
        @Override
        public FluidStack drain(FluidStack resource, boolean doDrain) {
            return drain ? Tanks.this.drain(resource, doDrain) : null;
        }

        @Nullable
        @Override
        public FluidStack drain(int maxDrain, boolean doDrain) {
            return drain ? Tanks.this.drain(maxDrain, doDrain) : null;
        }
    }
}
