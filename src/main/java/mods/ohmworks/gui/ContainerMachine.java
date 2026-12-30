package mods.ohmworks.gui;

import mods.ohmworks.tile.MachineSide;
import mods.ohmworks.tile.Part;
import mods.ohmworks.tile.Slots;
import mods.ohmworks.tile.Tanks;
import mods.ohmworks.tile.TileEnergy;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.items.SlotItemHandler;

/** One container for all machines: the slot layout follows from the machine's {@link Slots}. */
public class ContainerMachine extends AbstractContainerMenu {

    public static final int ENERGY = 0;
    public static final int CAPACITY = 1;
    public static final int PROGRESS = 2;
    public static final int PROGRESS_MAX = 3;
    public static final int FLUID = 4;
    /** In tenths of a unit per tick. */
    public static final int RATE = 5;
    /** See {@link TileEnergy#packSides}. */
    public static final int SIDES = 6;
    /** Condition of each part in {@link TileEnergy#parts()} order, ten bits each, out of {@link TileEnergy#INTEGRITY}. */
    public static final int PARTS = 7;
    /** Oil in the machine's lubricant reserve, in mB. */
    public static final int LUBE = 8;
    /** Why it stands still: see {@link TileEnergy#idleCode}. */
    public static final int IDLE = 9;
    /** Then two values per tank: the amount and the fluid's id (-1 when empty). */
    public static final int TANKS = 10;

    public final TileEnergy tile;
    public final Slots slotSet;
    public final int machineSlots;
    /** The first ghost slot of the machine's filter, after the player's slots; the end of the player's slots. */
    public final int filterStart;
    /** Where the slots, tanks and progress mark go. */
    public final MachineLayout layout;
    /** On the client these are the values received from the server. */
    public final int[] data;

    /** On the client, from the position the server sent. */
    public ContainerMachine(int id, Inventory player, FriendlyByteBuf buffer) {
        this(id, player, (TileEnergy) player.player.level().getBlockEntity(buffer.readBlockPos()));
    }

    public ContainerMachine(int id, Inventory player, TileEnergy tile) {
        super(Menus.MACHINE.get(), id);
        this.tile = tile;
        this.slotSet = tile.slots;
        this.machineSlots = slotSet.total();
        this.data = new int[TANKS + 2 * tile.tanks.size() + tile.guiExtraSize()];
        mods.ohmworks.tile.ItemFilter filter = tile.filter();
        this.layout = filter == null ? MachineLayout.of(slotSet, tile.tanks)
                : MachineLayout.of(slotSet, tile.tanks).withFilter(filter.x, filter.y);
        for (int slot = 0; slot < machineSlots; slot++) {
            int x = layout.slotX[slot], y = layout.slotY[slot];
            if (slotSet.isOutput(slot)) {
                addSlot(new SlotItemHandler(tile.getInventory(), slot, x, y) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
            } else {
                addSlot(new SlotItemHandler(tile.getInventory(), slot, x, y));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(player, 9 + row * 9 + column, 8 + column * 18, 84 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(player, column, 8 + column * 18, 142));
        }
        filterStart = slots.size();
        if (filter != null) {
            for (int i = 0; i < filter.size(); i++) {
                addSlot(new SlotItemHandler(filter.patterns, i, filter.x[i], filter.y[i]) {
                    @Override
                    public boolean mayPickup(Player player) {
                        return false;
                    }
                });
            }
        }
        // Window values travel as 16-bit numbers, so each value goes in two halves.
        for (int i = 0; i < data.length; i++) {
            int index = i;
            addDataSlot(new DataSlot() {
                @Override
                public int get() {
                    return data[index] & 0xFFFF;
                }

                @Override
                public void set(int value) {
                    data[index] = data[index] & 0xFFFF0000 | value & 0xFFFF;
                }
            });
            addDataSlot(new DataSlot() {
                @Override
                public int get() {
                    return data[index] >>> 16;
                }

                @Override
                public void set(int value) {
                    data[index] = data[index] & 0xFFFF | value << 16;
                }
            });
        }
        if (!tile.getLevel().isClientSide) {
            refresh();
        }
    }

    /** A click on a ghost slot sets it to what the player holds, or clears it; nothing is taken or given. */
    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        mods.ohmworks.tile.ItemFilter filter = tile.filter();
        if (filter != null && slotId >= filterStart && slotId < filterStart + filter.size()) {
            if (clickType == ClickType.PICKUP || clickType == ClickType.QUICK_MOVE) {
                filter.set(slotId - filterStart, clickType == ClickType.PICKUP ? getCarried() : ItemStack.EMPTY);
            }
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.index < filterStart && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return slot.index < filterStart;
    }

    @Override
    public boolean stillValid(Player player) {
        return !tile.isRemoved() && player.distanceToSqr(Vec3.atCenterOf(tile.getBlockPos())) <= 64;
    }

    /** Number of the button that switches a side, for {@link #clickMenuButton}. */
    static int button(MachineSide side, boolean back) {
        return side.ordinal() * 2 + (back ? 1 : 0);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id >= TileEnergy.FIRST_BUTTON) {
            return stillValid(player) && tile.guiButton(player, id);
        }
        if (id < 0 || id >= MachineSide.values().length * 2 || !stillValid(player)) {
            return false;
        }
        tile.cycleSide(MachineSide.values()[id / 2], id % 2 == 0 ? 1 : -1);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || index >= filterStart) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem().copy();
        ItemStack original = stack.copy();
        int end = filterStart;
        boolean moved;
        if (index < machineSlots) {
            moved = moveItemStackTo(stack, machineSlots, end, true);
        } else {
            // Upgrades and batteries before inputs, so they are not burnt or crushed by accident.
            moved = slotSet.firstUpgrade() < machineSlots && moveItemStackTo(stack, slotSet.firstUpgrade(), machineSlots, false)
                    || slotSet.inputs > 0 && moveItemStackTo(stack, 0, slotSet.inputs, false);
            if (!moved) {
                int hotbar = end - 9;
                moved = index < hotbar ? moveItemStackTo(stack, hotbar, end, false)
                        : moveItemStackTo(stack, machineSlots, hotbar, false);
            }
        }
        if (!moved) {
            return ItemStack.EMPTY;
        }
        slot.set(stack);
        return original;
    }

    @Override
    public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    /** Server side: what the window shows now. */
    private void refresh() {
        data[ENERGY] = tile.barValue();
        data[CAPACITY] = tile.barMax();
        data[LUBE] = tile.getLubricant();
        data[IDLE] = tile.idleCode();
        data[PROGRESS] = tile.getProgress();
        data[PROGRESS_MAX] = tile.getProgressMax();
        data[FLUID] = tile.tanks.size() > 0 ? tile.tanks.get(0).getFluidAmount() : 0;
        data[RATE] = (int) Math.round(tile.getRate() * 10);
        data[SIDES] = tile.packSides();
        data[PARTS] = packParts(tile);
        for (int i = 0; i < tile.tanks.size(); i++) {
            FluidStack fluid = tile.tanks.get(i).getFluid();
            data[TANKS + 2 * i] = fluid.getAmount();
            data[TANKS + 2 * i + 1] = fluid.isEmpty() ? -1 : Tanks.fluidId(fluid.getFluid());
        }
        int[] extra = tile.guiExtra();
        System.arraycopy(extra, 0, data, extra(), Math.min(extra.length, tile.guiExtraSize()));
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
}
