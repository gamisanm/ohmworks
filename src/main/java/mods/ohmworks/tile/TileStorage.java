package mods.ohmworks.tile;

import mods.ohmworks.ModSettings;
import mods.ohmworks.energy.PowerClass;
import mods.ohmworks.fluid.ModFluids;
import mods.ohmworks.item.ItemCircuit;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.WorldServer;

/**
 * A large energy store of the grid. Energy comes in through its energy inputs and goes out of its energy outputs at
 * the class its programmed circuit picks (1 to 5), up to twice that class per tick. It keeps count of what comes and
 * goes, for the dispatcher.
 */
public abstract class TileStorage extends TileSource {

    private static final double SMOOTH = 0.05;
    private final PowerClass defaultClass;
    private double averageIn, averageOut;
    private int inThisTick;

    protected TileStorage(Tanks tanks, int capacity, PowerClass defaultClass, MultiblockFrame frame) {
        super(tanks, capacity, defaultClass.limit, new Slots(0, 0, 0, 0, 1), frame);
        this.defaultClass = defaultClass;
    }

    @Override
    public PowerClass outputClass() {
        int number = ItemCircuit.number(inventory.getStackInSlot(slots.circuitSlot()));
        return number >= 1 && number <= 5 ? PowerClass.values()[number - 1] : defaultClass;
    }

    /** It takes what its energy inputs take. */
    @Override
    public PowerClass powerClass() {
        return frame.powerClass();
    }

    @Override
    public boolean takesHatchEnergy() {
        return true;
    }

    @Override
    protected int maxOutput() {
        return frame.isFormed() ? outputClass().limit * 2 : 0;
    }

    @Override
    public int receiveEu(int amount) {
        int accepted = super.receiveEu(amount);
        inThisTick += accepted;
        return accepted;
    }

    /** A store wears only when something goes wrong with it, not from use. */
    @Override
    protected void wearFromWork() {}

    @Override
    protected boolean work() {
        int before = energy;
        push();
        int out = before - energy;
        averageOut += (out - averageOut) * SMOOTH;
        averageIn += (inThisTick - averageIn) * SMOOTH;
        boolean busy = out > 0 || inThisTick > 0;
        inThisTick = 0;
        return busy;
    }

    public double getAverageIn() {
        return averageIn;
    }

    public double getAverageOut() {
        return averageOut;
    }

    @Override
    public double getRate() {
        return averageOut;
    }

    @Override
    public String rateKey() {
        return "gui.ohmworks.board_rate";
    }

    /** The battery array: battery modules between steel, 40 million EU, class IV out by default. */
    public static class Array extends TileStorage {
        public static final int CAPACITY = 40_000_000;

        public Array() {
            super(Tanks.none(), CAPACITY, PowerClass.IV, new MultiblockFrame(Pattern.batteryArray()));
        }
    }

    /**
     * The pumped storage station: pumps water up when the grid has energy to spare and lets it down through its
     * turbines when the grid needs it. Cheap and cold-free, but a fifth of the energy is lost on the round trip, and it
     * holds only as much as the water it was filled with: {@link #EU_PER_MB} EU per mB, 40 million with full tanks.
     */
    public static class Pumped extends TileStorage {
        public static final int CAPACITY = 40_000_000, EU_PER_MB = 5000;
        public static final double EFFICIENCY = 0.8;
        private double carry;

        public Pumped() {
            super(Tanks.of(net.minecraftforge.fluids.FluidRegistry.WATER), CAPACITY, PowerClass.IV,
                    new MultiblockFrame(Pattern.pumpedStorage()));
        }

        @Override
        public int getCapacity() {
            return (int) Math.min(CAPACITY, (long) tanks.get(0).getFluidAmount() * EU_PER_MB);
        }

        /** Takes the energy, stores four fifths of it. */
        @Override
        public int receiveEu(int amount) {
            int room = getCapacity() - energy;
            int take = (int) Math.min(amount, Math.ceil(room / EFFICIENCY));
            if (take <= 0) {
                return 0;
            }
            carry += take * EFFICIENCY;
            int add = (int) carry;
            carry -= add;
            super.receiveEu(add);
            return take;
        }

        /** The energy is read before the tanks, when the capacity is still 0: read it again once the water is in. */
        @Override
        public void readFromNBT(NBTTagCompound tag) {
            super.readFromNBT(tag);
            energy = Math.max(0, Math.min(tag.getInteger("Energy"), getCapacity()));
        }
    }

    /**
     * The superconducting store: a ring of superconducting coils in a cryostat, a billion EU, class V. The coils must
     * stay cold: it drinks {@link #NITROGEN_PER_TICK} mB of liquid nitrogen a tick. Warm, the coils quench: the
     * stored energy runs away as heat, a part in two thousand a tick, and the winding wears. Nothing explodes.
     */
    public static class Superconducting extends TileStorage {
        public static final int CAPACITY = 1_000_000_000;
        public static final int NITROGEN_PER_TICK = 1;
        private static final Part[] PARTS = {Part.WINDING};
        private boolean quenched;

        public Superconducting() {
            super(new Tanks(1, 0, f -> f == ModFluids.liquidNitrogen), CAPACITY, PowerClass.V,
                    new MultiblockFrame(Pattern.superconductingStore()));
        }

        @Override
        public Part[] parts() {
            return PARTS;
        }

        public boolean isQuenched() {
            return quenched;
        }

        @Override
        protected boolean work() {
            quenched = tanks.get(0).getFluidAmount() < NITROGEN_PER_TICK;
            if (quenched) {
                energy -= Math.max(energy > 0 ? 1 : 0, energy / 2000);
                if (ModSettings.machineWear) {
                    wear(Part.WINDING, 0.25); // a few minutes warm, and the coils are gone
                }
                if (age() % 20 == 0 && world instanceof WorldServer) {
                    world.playSound(null, pos, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, 0.6F, 0.6F);
                    ((WorldServer) world).spawnParticle(EnumParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.2,
                            pos.getZ() + 0.5, 6, 0.8, 0.2, 0.8, 0.01);
                }
            } else {
                tanks.get(0).drainInternal(NITROGEN_PER_TICK, true);
            }
            return super.work() || quenched;
        }

        @Override
        public void readFromNBT(NBTTagCompound tag) {
            super.readFromNBT(tag);
            quenched = tag.getBoolean("Quenched");
        }

        @Override
        public NBTTagCompound writeToNBT(NBTTagCompound tag) {
            tag.setBoolean("Quenched", quenched);
            return super.writeToNBT(tag);
        }
    }
}
