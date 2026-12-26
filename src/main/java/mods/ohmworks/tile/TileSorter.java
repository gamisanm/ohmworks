package mods.ohmworks.tile;

import javax.annotation.Nullable;

import mods.ohmworks.block.BlockConveyor;
import mods.ohmworks.block.BlockMachine;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * The sorter: holds nothing. What comes in through any side but the front goes straight on: out of the front when
 * the filter passes it, else out of a side, left or right, then down or up, whichever has room. It puts items into
 * an inventory, a pipe or another sorter, or lays them on a belt. {@link #COST} EU an item. Class I.
 */
public class TileSorter extends TileEnergy {

    public static final int COST = 1;
    public static final int MODE_BUTTON = FIRST_BUTTON;
    /** Sorters passing items to sorters: no deeper than this, so a ring of them cannot loop for ever. */
    private static final int DEPTH = 8;
    private static final int[][] GRID = ItemFilter.grid(80, 27, 5, 2);
    private static int depth;

    private final ItemFilter filter = new ItemFilter(GRID[0], GRID[1], this::markDirty);
    private final IItemHandler[] inputs = new IItemHandler[EnumFacing.VALUES.length];
    private int sorted;
    private long lastClick;

    @Override
    public boolean receiveClientEvent(int id, int type) {
        if (id == 2) {
            if (world.isRemote) {
                mods.ohmworks.client.MachineSounds.once(pos, "click"); // client only: world.isRemote
            }
            return true;
        }
        return super.receiveClientEvent(id, type);
    }

    public TileSorter() {
        super(2000, new Slots(0, 0, 0, 0), Tanks.none(), null);
        for (EnumFacing side : EnumFacing.VALUES) {
            inputs[side.ordinal()] = new Input(side);
        }
    }

    @Override
    public ItemFilter filter() {
        return filter;
    }

    public int getSorted() {
        return sorted;
    }

    public EnumFacing facing() {
        IBlockState state = world.getBlockState(pos);
        return state.getBlock() instanceof BlockMachine ? state.getValue(BlockMachine.FACING) : EnumFacing.NORTH;
    }

    @Override
    protected boolean work() {
        return false; // it works when items come, not on its own
    }

    @Nullable
    @Override
    public <T> T getCapability(Capability<T> capability, @Nullable EnumFacing side) {
        if (capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) {
            return side == null || world == null || side == facing() || getMode(side) == SideMode.OFF ? null
                    : CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(inputs[side.ordinal()]);
        }
        return super.getCapability(capability, side);
    }

    /** Sends items on. @return what found no way out */
    ItemStack route(ItemStack stack, EnumFacing from, boolean simulate) {
        if (stack.isEmpty() || isBroken() || depth >= DEPTH) {
            return stack;
        }
        int affordable = Math.min(stack.getCount(), energy / COST);
        if (affordable <= 0) {
            return stack;
        }
        ItemStack going = stack.copy();
        going.setCount(affordable);
        EnumFacing facing = facing();
        EnumFacing[] ways = filter.passes(stack) ? new EnumFacing[] {facing}
                : new EnumFacing[] {facing.rotateYCCW(), facing.rotateY(), EnumFacing.DOWN, EnumFacing.UP};
        depth++;
        try {
            for (EnumFacing way : ways) {
                if (way == from || going.isEmpty()) {
                    continue;
                }
                going = send(way, going, simulate);
            }
        } finally {
            depth--;
        }
        int done = affordable - going.getCount();
        if (done > 0 && !simulate) {
            energy -= done * COST;
            sorted += done;
            markDirty();
            long now = world.getTotalWorldTime();
            if (now - lastClick >= 4) { // the flap clicks, but not for every item of a stream
                lastClick = now;
                world.addBlockEvent(pos, getBlockType(), 2, 0);
            }
        }
        ItemStack left = stack.copy();
        left.shrink(done);
        return left;
    }

    private ItemStack send(EnumFacing way, ItemStack stack, boolean simulate) {
        BlockPos at = pos.offset(way);
        if (!world.isBlockLoaded(at)) {
            return stack;
        }
        TileEntity tile = world.getTileEntity(at);
        IItemHandler items = tile == null ? null
                : tile.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, way.getOpposite());
        if (items != null) {
            return ItemHandlerHelper.insertItemStacked(items, stack, simulate);
        }
        if (way.getAxis() != EnumFacing.Axis.Y && world.getBlockState(at).getBlock() instanceof BlockConveyor) {
            if (!simulate) {
                BlockConveyor.drop(world, at, stack.copy());
            }
            return ItemStack.EMPTY;
        }
        return stack;
    }

    /** What a side shows to pipes, belts and arms: one slot that is never full and always empty. */
    private final class Input implements IItemHandler {
        private final EnumFacing side;

        Input(EnumFacing side) {
            this.side = side;
        }

        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return route(stack, side, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }
    }

    @Override
    public boolean guiButton(net.minecraft.entity.player.EntityPlayer player, int id) {
        if (id == MODE_BUTTON) {
            filter.setExclude(!filter.excludes());
            return true;
        }
        return false;
    }

    @Override
    public int[] guiExtra() {
        return new int[] {statusFlag(), filter.excludes() ? 1 : 0, sorted};
    }

    @Override
    public int guiExtraSize() {
        return 3;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        filter.read(tag.getCompoundTag("Filter"));
        sorted = tag.getInteger("Sorted");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setTag("Filter", filter.write());
        tag.setInteger("Sorted", sorted);
        return super.writeToNBT(tag);
    }
}
