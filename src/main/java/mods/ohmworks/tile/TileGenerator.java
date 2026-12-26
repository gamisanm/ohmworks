package mods.ohmworks.tile;

import javax.annotation.Nullable;

import mods.ohmworks.ModContent;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraftforge.items.ItemHandlerHelper;

/** Burns furnace fuel: one piece of coal gives 400 ticks * 10 EU = 4000 EU. */
public class TileGenerator extends TileSource {

    private final int output;
    /** Furnace burn time is divided by this. */
    private final int fuelDivider;

    private int burnLeft;

    private static final Part[] PARTS = {Part.WINDING, Part.DRIVE};

    @Override
    public Part[] parts() {
        return PARTS;
    }
    private int burnTotal;
    private boolean burning;

    public TileGenerator() {
        this(8000, LOW_VOLTAGE, 10, 4, null);
    }

    protected TileGenerator(int capacity, int limit, int output, int fuelDivider, @Nullable MultiblockFrame frame) {
        super(capacity, limit, new Slots(1, 0, 0, 0), null, frame);
        this.output = output;
        this.fuelDivider = fuelDivider;
    }

    @Override
    public TileScrubber.Smoke smoke() {
        return TileScrubber.Smoke.SOLID;
    }

    /** Ten times the power and twice the energy from the same fuel: coal gives 8000 EU. */
    public static class Large extends TileGenerator {
        public Large() {
            super(80000, MEDIUM_VOLTAGE, 100, 20, new MultiblockFrame(Pattern.largeGenerator()));
        }
    }

    @Override
    protected boolean isValidInput(ItemStack stack) {
        // Lava buckets are left out: the slot would have to give the empty bucket back.
        return TileEntityFurnace.getItemBurnTime(stack) >= fuelDivider && !stack.getItem().hasContainerItem(stack);
    }

    @Override
    protected boolean work() {
        burning = false;
        // With a full buffer the fire is paused, so fuel is never wasted.
        if (energy + output <= getCapacity()) {
            if (burnLeft <= 0) {
                ItemStack fuel = inventory.getStackInSlot(0);
                if (!fuel.isEmpty() && isValidInput(fuel)) {
                    burnLeft = burnTotal = TileEntityFurnace.getItemBurnTime(fuel) / fuelDivider;
                    inventory.setStackInSlot(0, ItemHandlerHelper.copyStackWithSize(fuel, fuel.getCount() - 1));
                }
            }
            if (burnLeft > 0) {
                burnLeft--;
                energy += output;
                burning = true;
            }
        }
        push();
        return burning;
    }

    @Override
    public double getRate() {
        return burning ? output : 0;
    }

    @Override
    public int getProgress() {
        return burnLeft;
    }

    @Override
    public int getProgressMax() {
        return burnTotal;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        burnLeft = tag.getInteger("BurnLeft");
        burnTotal = tag.getInteger("BurnTotal");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setInteger("BurnLeft", burnLeft);
        tag.setInteger("BurnTotal", burnTotal);
        return super.writeToNBT(tag);
    }
}
