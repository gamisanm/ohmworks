package mods.ohmworks.tile;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.items.ItemStackHandler;

/**
 * Patterns set in a machine's window: ghost slots that hold a copy of an item, never the item itself. A filter with
 * nothing set passes everything; otherwise it passes the items set, or with {@link #exclude} everything else.
 */
public class ItemFilter {

    /** The ghost slots; one item each, and nothing ever comes out of them. */
    public final ItemStackHandler patterns;
    /** Where the slots go in the machine's window, in container coordinates. */
    public final int[] x, y;
    private boolean exclude;
    private final Runnable changed;

    public ItemFilter(int[] x, int[] y, Runnable changed) {
        this.x = x;
        this.y = y;
        this.changed = changed;
        this.patterns = new ItemStackHandler(x.length) {
            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            protected void onContentsChanged(int slot) {
                changed.run();
            }
        };
    }

    /** Slots in a grid, left to right and then down. */
    public static int[][] grid(int left, int top, int columns, int rows) {
        int[] x = new int[columns * rows], y = new int[columns * rows];
        for (int i = 0; i < x.length; i++) {
            x[i] = left + 18 * (i % columns);
            y[i] = top + 18 * (i / columns);
        }
        return new int[][] {x, y};
    }

    public int size() {
        return x.length;
    }

    public boolean isEmpty() {
        for (int i = 0; i < size(); i++) {
            if (!patterns.getStackInSlot(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public boolean excludes() {
        return exclude;
    }

    public void setExclude(boolean exclude) {
        this.exclude = exclude;
        changed.run();
    }

    /** Whether one of the set patterns is this item; tools match whatever their wear. */
    public boolean lists(ItemStack stack) {
        for (int i = 0; i < size(); i++) {
            ItemStack pattern = patterns.getStackInSlot(i);
            if (!pattern.isEmpty() && ItemStack.areItemsEqualIgnoreDurability(pattern, stack)) {
                return true;
            }
        }
        return false;
    }

    /** Whether the filter lets this item through. */
    public boolean passes(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (isEmpty()) {
            return true;
        }
        return lists(stack) != exclude;
    }

    /** Sets a ghost slot to a copy of one of these items, or clears it. */
    public void set(int slot, ItemStack held) {
        patterns.setStackInSlot(slot, held.isEmpty() ? ItemStack.EMPTY : one(held));
    }

    public NBTTagCompound write() {
        NBTTagCompound tag = patterns.serializeNBT();
        tag.setBoolean("Exclude", exclude);
        return tag;
    }

    public void read(NBTTagCompound tag) {
        if (tag.hasKey("Items")) {
            int size = patterns.getSlots();
            patterns.deserializeNBT(tag);
            if (patterns.getSlots() != size) { // a filter of another size was saved: keep this one's
                ItemStackHandler old = new ItemStackHandler(patterns.getSlots());
                for (int i = 0; i < old.getSlots(); i++) {
                    old.setStackInSlot(i, patterns.getStackInSlot(i));
                }
                patterns.setSize(size);
                for (int i = 0; i < Math.min(size, old.getSlots()); i++) {
                    patterns.setStackInSlot(i, old.getStackInSlot(i));
                }
            }
        }
        exclude = tag.getBoolean("Exclude");
    }

    private static ItemStack one(ItemStack stack) {
        ItemStack copy = stack.copy();
        copy.setCount(1);
        return copy;
    }
}
