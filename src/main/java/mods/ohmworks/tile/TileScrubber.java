package mods.ohmworks.tile;

import mods.ohmworks.ModContent;
import mods.ohmworks.energy.PowerClass;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

/**
 * The flue scrubber: set on top of a chimney, it washes the smoke of the machine under it with a water spray and an
 * electric field. What it catches falls into its slots as soot and sulfur, more soot from coal and more sulfur from
 * oil; it pushes them into a chest or pipe beside it. Without energy or water the smoke goes through as before. Its
 * fan has a winding, and its electrodes wear: worn, they catch half.
 */
public class TileScrubber extends TileEnergy {

    /** EU a tick while it washes smoke, and water for each tick of smoke. */
    public static final int EU_PER_TICK = 24, WATER_PER_TICK = 1;
    private static final Part[] PARTS = {Part.WINDING, Part.ELECTRODES};
    private static final int SOOT = 0, SULFUR = 1;

    /** What a fire sends up its chimney: how much soot and sulfur a tick of its smoke holds. */
    public enum Smoke {
        /** Coal, charcoal, wood and other furnace fuel. */
        SOLID(1 / 80D, 1 / 240D),
        /** Crude oil and fuel oil. */
        OIL(1 / 200D, 1 / 80D),
        /** An electric furnace's charge: little sulfur, some soot from the carbon in it. */
        CHARGE(1 / 160D, 1 / 480D);

        public final double soot, sulfur;

        Smoke(double soot, double sulfur) {
            this.soot = soot;
            this.sulfur = sulfur;
        }
    }

    private double soot, sulfur;
    private long washedUntil;
    private int caught;

    public TileScrubber() {
        super(8000, new Slots(0, 2, 0, 0), new Tanks(1, 0, f -> f == FluidRegistry.WATER), null);
        ownClass = PowerClass.II;
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    @Override
    protected boolean alwaysEjects() {
        return true;
    }

    /** The scrubber on top of this chimney, if there is one. */
    public static TileScrubber on(World world, BlockPos chimney) {
        net.minecraft.tileentity.TileEntity tile = world.getTileEntity(chimney.up());
        return tile instanceof TileScrubber ? (TileScrubber) tile : null;
    }

    /**
     * {@code ticks} of smoke come up the chimney. @return whether it washed them; if not, the smoke goes out as it is
     */
    public boolean wash(Smoke smoke, int ticks) {
        int eu = EU_PER_TICK * ticks, water = WATER_PER_TICK * ticks;
        if (isBroken() || energy < eu || tanks.amountOf(new FluidStack(FluidRegistry.WATER, 1)) < water || full()) {
            return false;
        }
        energy -= eu;
        tanks.use(new FluidStack(FluidRegistry.WATER, water));
        double clogged = isWorn(Part.ELECTRODES) ? 0.5 : 1; // worn electrodes let half through
        soot += smoke.soot * ticks * clogged;
        sulfur += smoke.sulfur * ticks * clogged;
        soot = put(SOOT, soot, "soot");
        sulfur = put(SULFUR, sulfur, "dust_sulfur");
        washedUntil = world.getTotalWorldTime() + ticks + 2;
        if (world instanceof WorldServer) { // washed smoke goes out as white vapour
            ((WorldServer) world).spawnParticle(EnumParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.1,
                    pos.getZ() + 0.5, 1, 0.15, 0.05, 0.15, 0.01);
        }
        markDirty();
        return true;
    }

    /** Whole pieces of what it caught into the slot; @return what is left over */
    private double put(int index, double amount, String item) {
        int slot = slots.inputs + index;
        while (amount >= 1 - 1e-9) { // sums of fractions fall a hair short of whole
            ItemStack present = inventory.getStackInSlot(slot);
            if (!present.isEmpty() && present.getCount() >= present.getMaxStackSize()) {
                return Math.min(amount, 1); // the slot is full: keep what was caught, no more
            }
            inventory.setStackInSlot(slot, ModContent.stack(item, present.getCount() + 1));
            amount -= 1;
            caught++;
        }
        return amount;
    }

    private boolean full() {
        for (int i = 0; i < 2; i++) {
            ItemStack present = inventory.getStackInSlot(slots.inputs + i);
            if (present.isEmpty() || present.getCount() < present.getMaxStackSize()) {
                return false;
            }
        }
        return true;
    }

    public boolean isWashing() {
        return world != null && world.getTotalWorldTime() < washedUntil;
    }

    /** Pieces caught since it was placed; for the self test. */
    public int getCaught() {
        return caught;
    }

    @Override
    protected boolean work() {
        return isWashing(); // the work itself comes from the chimney under it
    }

    @Override
    public double getRate() {
        return isWashing() ? EU_PER_TICK : 0;
    }

    @Override
    public int[] guiExtra() {
        return new int[] {statusFlag(), isWashing() ? 1 : 0, caught};
    }

    @Override
    public int guiExtraSize() {
        return 3;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        soot = tag.getDouble("Soot");
        sulfur = tag.getDouble("Sulfur");
        caught = tag.getInteger("Caught");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setDouble("Soot", soot);
        tag.setDouble("Sulfur", sulfur);
        tag.setInteger("Caught", caught);
        return super.writeToNBT(tag);
    }
}
