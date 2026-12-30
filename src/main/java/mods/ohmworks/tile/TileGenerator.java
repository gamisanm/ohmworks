package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

import mods.ohmworks.ModContent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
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

    public TileGenerator(BlockPos pos, BlockState state) {
        this(pos, state, 8000, LOW_VOLTAGE, 10, 4, null);
    }

    protected TileGenerator(BlockPos pos, BlockState state, int capacity, int limit, int output, int fuelDivider, @Nullable MultiblockFrame frame) {
        super(pos, state, capacity, limit, new Slots(1, 0, 0, 0), null, frame);
        this.output = output;
        this.fuelDivider = fuelDivider;
    }

    @Override
    public TileScrubber.Smoke smoke() {
        return TileScrubber.Smoke.SOLID;
    }

    /** Ten times the power and twice the energy from the same fuel: coal gives 8000 EU. */
    public static class Large extends TileGenerator {
        public Large(BlockPos pos, BlockState state) {
            super(pos, state, 80000, MEDIUM_VOLTAGE, 100, 20, new MultiblockFrame(Pattern.largeGenerator()));
        }
    }

    @Override
    protected boolean isValidInput(ItemStack stack) {
        // Lava buckets are left out: the slot would have to give the empty bucket back.
        return net.minecraftforge.common.ForgeHooks.getBurnTime(stack, null) >= fuelDivider && !stack.hasCraftingRemainingItem();
    }

    /** A full buffer pauses the fire; else it wants fuel. */
    @Override
    public Idle idle() {
        return energy + output > getCapacity() ? Idle.BUFFER_FULL : inventory.getStackInSlot(0).isEmpty() ? Idle.NO_FUEL : super.idle();
    }

    @Override
    protected boolean work() {
        burning = false;
        // With a full buffer the fire is paused, so fuel is never wasted.
        if (energy + output <= getCapacity()) {
            if (burnLeft <= 0) {
                ItemStack fuel = inventory.getStackInSlot(0);
                if (!fuel.isEmpty() && isValidInput(fuel)) {
                    burnLeft = burnTotal = net.minecraftforge.common.ForgeHooks.getBurnTime(fuel, null) / fuelDivider;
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
    public void load(CompoundTag tag) {
        super.load(tag);
        burnLeft = tag.getInt("BurnLeft");
        burnTotal = tag.getInt("BurnTotal");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putInt("BurnLeft", burnLeft);
        tag.putInt("BurnTotal", burnTotal);
        super.saveAdditional(tag);
    }
}
