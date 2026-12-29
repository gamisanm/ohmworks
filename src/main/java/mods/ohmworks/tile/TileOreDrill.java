package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import java.util.Random;

import javax.annotation.Nullable;

import mods.ohmworks.energy.PowerClass;
import mods.ohmworks.world.Deposits;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * The ore drill: a steel platform with a drill head in its middle and a lattice mast over it. Standing over a deposit
 * it bores down to the deposit's heart, a block of depth every {@link #DRILL_TICKS} ticks, then brings up its ore, one
 * every {@link #ORE_TICKS} ticks, out of its output hatches: mostly the main ore, some of the second. The deposit's deep
 * reserve runs out in time; after that the drill still scrapes up an ore now and then. It needs class III.
 */
public class TileOreDrill extends TileEnergy {

    public static final int EU_PER_TICK = 256;
    public static final int DRILL_TICKS = 10, ORE_TICKS = 16, SPENT_TICKS = 160;
    private static final Part[] PARTS = {Part.WINDING, Part.DRIVE};

    private final Random random = new Random();
    private int bore, progress, brought;
    private boolean drilling, working;

    public TileOreDrill(BlockPos pos, BlockState state) {
        super(pos, state, 80000, new Slots(0, 4, 0, 0), Tanks.none(), new MultiblockFrame(Pattern.oreDrill()));
        ownClass = PowerClass.III;
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    @Override
    protected boolean alwaysEjects() {
        return true;
    }

    /** The deposit under the drill; deposits lie only in the overworld. */
    @Nullable
    public Deposits.Deposit deposit() {
        return level.dimension() == net.minecraft.world.level.Level.OVERWORLD ? Deposits.at(((net.minecraft.server.level.ServerLevel) level).getSeed(), worldPosition.getX(), worldPosition.getZ()) : null;
    }

    public int depth() {
        Deposits.Deposit d = deposit();
        return d == null ? 0 : Math.max(1, worldPosition.getY() - d.center.getY());
    }

    public int getBore() {
        return bore;
    }

    public int getBrought() {
        return brought;
    }

    /** For tests. */
    public void setBore(int value) {
        bore = value;
    }

    @Override
    protected boolean work() {
        drilling = false;
        working = false;
        Deposits.Deposit d = deposit();
        int cost = isWorn(Part.DRIVE) ? EU_PER_TICK * 5 / 4 : EU_PER_TICK;
        if (d == null || !powerClass().above(PowerClass.II) || energy < cost) {
            return false;
        }
        if (bore < depth()) {
            energy -= cost;
            drilling = true;
            if (++progress >= DRILL_TICKS) {
                progress = 0;
                bore++;
            }
            return true;
        }
        boolean spent = Deposits.remaining(level, d) <= 0;
        int ticks = spent ? SPENT_TICKS : ORE_TICKS;
        if (isSagging()) {
            ticks = ticks * 4 / 3;
        }
        Block ore = d.secondaryShare() > 0 && random.nextDouble() < d.secondaryShare() ? d.type.secondary() : d.type.primary();
        ItemStack stack = new ItemStack(ore);
        if (!fits(stack)) {
            return false; // full: wait for the hatches to carry the ore away
        }
        energy -= cost;
        working = true;
        if (++progress < ticks) {
            return true;
        }
        progress = 0;
        if (!spent) {
            Deposits.take(level, d, 1);
        }
        store(stack);
        brought++;
        return true;
    }

    private boolean fits(ItemStack stack) {
        for (int slot = 0; slot < slots.outputs; slot++) {
            ItemStack in = inventory.getStackInSlot(slot);
            if (in.isEmpty() || ItemHandlerHelper.canItemStacksStack(in, stack) && in.getCount() < in.getMaxStackSize()) {
                return true;
            }
        }
        return false;
    }

    private void store(ItemStack stack) {
        for (int slot = 0; slot < slots.outputs; slot++) {
            ItemStack in = inventory.getStackInSlot(slot);
            if (ItemHandlerHelper.canItemStacksStack(in, stack) && in.getCount() < in.getMaxStackSize()) {
                inventory.setStackInSlot(slot, ItemHandlerHelper.copyStackWithSize(in, in.getCount() + 1));
                return;
            }
        }
        for (int slot = 0; slot < slots.outputs; slot++) {
            if (inventory.getStackInSlot(slot).isEmpty()) {
                inventory.setStackInSlot(slot, stack);
                return;
            }
        }
    }

    @Override
    public double getRate() {
        return working ? 1 : 0;
    }

    @Override
    public int guiExtraSize() {
        return 6;
    }

    /** Sag, bore, depth, ore left in the reserve (-1 without a deposit), drilling, ore brought up. */
    @Override
    public int[] guiExtra() {
        Deposits.Deposit d = deposit();
        return new int[] {statusFlag(), bore, depth(), d == null ? -1 : Deposits.remaining(level, d),
                drilling ? 1 : 0, brought};
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        bore = tag.getInt("Bore");
        progress = tag.getInt("BoreProgress");
        brought = tag.getInt("Brought");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putInt("Bore", bore);
        tag.putInt("BoreProgress", progress);
        tag.putInt("Brought", brought);
        super.saveAdditional(tag);
    }
}
