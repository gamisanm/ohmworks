package mods.ohmworks.gui;

import mods.ohmworks.tile.Part;

import mods.ohmworks.tile.MachineSide;
import mods.ohmworks.tile.Slots;
import mods.ohmworks.tile.Tanks;
import mods.ohmworks.tile.TileEnergy;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.SlotItemHandler;

/** One container for all machines: the slot layout follows from the machine's {@link Slots}. */
public class ContainerMachine extends Container {

    public static final int ENERGY = 0;
    public static final int CAPACITY = 1;
    public static final int PROGRESS = 2;
    public static final int PROGRESS_MAX = 3;
    public static final int FLUID = 4;
    /** In tenths of an EU per tick. */
    public static final int RATE = 5;
    /** See {@link TileEnergy#packSides}. */
    public static final int SIDES = 6;
    /** Condition of each part in {@link TileEnergy#parts()} order, ten bits each, out of {@link TileEnergy#INTEGRITY}. */
    public static final int PARTS = 7;
    /** Oil in the machine's lubricant reserve, in mB. */
    public static final int LUBE = 8;
    /** Then two values per tank: the amount and the fluid's id (-1 when empty). */
    public static final int TANKS = 9;

    public final TileEnergy tile;
    public final Slots slots;
    public final int machineSlots;
    /** The first ghost slot of the machine's filter, after the player's slots; the end of the player's slots. */
    public final int filterStart;
    /** Where the slots, tanks and progress mark go. */
    public final MachineLayout layout;
    /** On the client these are the values received from the server. */
    public final int[] data;

    public ContainerMachine(InventoryPlayer player, TileEnergy tile) {
        this.tile = tile;
        this.slots = tile.slots;
        this.machineSlots = slots.total();
        this.data = new int[TANKS + 2 * tile.tanks.size() + tile.guiExtraSize()];
        mods.ohmworks.tile.ItemFilter filter = tile.filter();
        this.layout = filter == null ? MachineLayout.of(slots, tile.tanks)
                : MachineLayout.of(slots, tile.tanks).withFilter(filter.x, filter.y);
        for (int slot = 0; slot < machineSlots; slot++) {
            int x = layout.slotX[slot], y = layout.slotY[slot];
            if (slots.isOutput(slot)) {
                addSlotToContainer(new SlotItemHandler(tile.getInventory(), slot, x, y) {
                    @Override
                    public boolean isItemValid(ItemStack stack) {
                        return false;
                    }
                });
            } else {
                addSlotToContainer(new SlotItemHandler(tile.getInventory(), slot, x, y));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlotToContainer(new Slot(player, 9 + row * 9 + column, 8 + column * 18, 84 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlotToContainer(new Slot(player, column, 8 + column * 18, 142));
        }
        filterStart = inventorySlots.size();
        if (filter != null) {
            for (int i = 0; i < filter.size(); i++) {
                addSlotToContainer(new SlotItemHandler(filter.patterns, i, filter.x[i], filter.y[i]) {
                    @Override
                    public boolean canTakeStack(EntityPlayer player) {
                        return false;
                    }
                });
            }
        }
    }

    /** A click on a ghost slot sets it to what the player holds, or clears it; nothing is taken or given. */
    @Override
    public ItemStack slotClick(int slotId, int dragType, net.minecraft.inventory.ClickType clickType, EntityPlayer player) {
        mods.ohmworks.tile.ItemFilter filter = tile.filter();
        if (filter != null && slotId >= filterStart && slotId < filterStart + filter.size()) {
            if (clickType == net.minecraft.inventory.ClickType.PICKUP || clickType == net.minecraft.inventory.ClickType.QUICK_MOVE) {
                filter.set(slotId - filterStart, clickType == net.minecraft.inventory.ClickType.PICKUP
                        ? player.inventory.getItemStack() : ItemStack.EMPTY);
            }
            return ItemStack.EMPTY;
        }
        return super.slotClick(slotId, dragType, clickType, player);
    }

    @Override
    public boolean canMergeSlot(ItemStack stack, Slot slot) {
        return slot.slotNumber < filterStart && super.canMergeSlot(stack, slot);
    }

    @Override
    public boolean canDragIntoSlot(Slot slot) {
        return slot.slotNumber < filterStart;
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return !tile.isInvalid() && player.getDistanceSqToCenter(tile.getPos()) <= 64;
    }

    /** Number of the button that switches a side, for {@link #enchantItem}. */
    static int button(MachineSide side, boolean back) {
        return side.ordinal() * 2 + (back ? 1 : 0);
    }

    /** The game's message for a button pressed in a container, despite the name. */
    @Override
    public boolean enchantItem(EntityPlayer player, int id) {
        if (id >= TileEnergy.FIRST_BUTTON) {
            return canInteractWith(player) && tile.guiButton(player, id);
        }
        if (id < 0 || id >= MachineSide.values().length * 2 || !canInteractWith(player)) {
            return false;
        }
        tile.cycleSide(MachineSide.values()[id / 2], id % 2 == 0 ? 1 : -1);
        return true;
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        Slot slot = inventorySlots.get(index);
        if (slot == null || !slot.getHasStack() || index >= filterStart) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getStack().copy();
        ItemStack original = stack.copy();
        int end = filterStart;
        boolean moved;
        if (index < machineSlots) {
            moved = mergeItemStack(stack, machineSlots, end, true);
        } else {
            // Upgrades and batteries before inputs, so they are not burnt or crushed by accident.
            moved = slots.firstUpgrade() < machineSlots && mergeItemStack(stack, slots.firstUpgrade(), machineSlots, false)
                    || slots.inputs > 0 && mergeItemStack(stack, 0, slots.inputs, false);
            if (!moved) {
                int hotbar = end - 9;
                moved = index < hotbar ? mergeItemStack(stack, hotbar, end, false)
                        : mergeItemStack(stack, machineSlots, hotbar, false);
            }
        }
        if (!moved) {
            return ItemStack.EMPTY;
        }
        slot.putStack(stack);
        return original;
    }

    @Override
    public void addListener(IContainerListener listener) {
        super.addListener(listener);
        for (int i = 0; i < data.length; i++) {
            send(listener, i, data[i]);
        }
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        int[] now = new int[data.length];
        now[ENERGY] = tile.barValue();
        now[CAPACITY] = tile.barMax();
        now[LUBE] = tile.getLubricant();
        now[PROGRESS] = tile.getProgress();
        now[PROGRESS_MAX] = tile.getProgressMax();
        now[FLUID] = tile.tanks.size() > 0 ? tile.tanks.get(0).getFluidAmount() : 0;
        now[RATE] = (int) Math.round(tile.getRate() * 10);
        now[SIDES] = tile.packSides();
        now[PARTS] = packParts(tile);
        for (int i = 0; i < tile.tanks.size(); i++) {
            FluidStack fluid = tile.tanks.get(i).getFluid();
            now[TANKS + 2 * i] = fluid == null ? 0 : fluid.amount;
            now[TANKS + 2 * i + 1] = fluid == null ? -1 : Tanks.fluidId(fluid.getFluid());
        }
        int[] extra = tile.guiExtra();
        System.arraycopy(extra, 0, now, extra(), Math.min(extra.length, tile.guiExtraSize()));
        for (int i = 0; i < data.length; i++) {
            if (data[i] != now[i]) {
                data[i] = now[i];
                for (IContainerListener listener : listeners) {
                    send(listener, i, now[i]);
                }
            }
        }
    }

    /** Where {@link TileEnergy#guiExtra} starts in {@link #data}. */
    public int extra() {
        return TANKS + 2 * tile.tanks.size();
    }

    public static int packParts(TileEnergy tile) {
        int packed = 0;
        Part[] parts = tile.parts();
        for (int i = 0; i < Math.min(3, parts.length); i++) {
            packed |= tile.condition(parts[i]) << 10 * i;
        }
        return packed;
    }

    public static int unpackPart(int packed, int index) {
        return packed >> 10 * index & 1023;
    }

    /** Window properties travel as 16-bit numbers, so each value is sent in two halves. */
    private void send(IContainerListener listener, int index, int value) {
        listener.sendWindowProperty(this, index * 2, value & 0xFFFF);
        listener.sendWindowProperty(this, index * 2 + 1, value >>> 16);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void updateProgressBar(int id, int value) {
        int index = id / 2;
        if (index < data.length) {
            data[index] = id % 2 == 0 ? data[index] & 0xFFFF0000 | value & 0xFFFF
                    : data[index] & 0xFFFF | value << 16;
        }
    }
}
