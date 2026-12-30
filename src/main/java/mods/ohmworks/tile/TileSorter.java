package mods.ohmworks.tile;

import mods.ohmworks.Caps;

import javax.annotation.Nullable;

import mods.ohmworks.block.BlockConveyor;
import mods.ohmworks.block.BlockMachine;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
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

    private final ItemFilter filter = new ItemFilter(GRID[0], GRID[1], this::setChanged);
    private final IItemHandler[] inputs = new IItemHandler[Direction.values().length];
    private int sorted;
    private long lastClick;

    @Override
    public boolean triggerEvent(int id, int type) {
        if (id == 2) {
            if (level.isClientSide) {
                mods.ohmworks.client.MachineSounds.once(worldPosition, "click"); // client only: level.isClientSide
            }
            return true;
        }
        return super.triggerEvent(id, type);
    }

    public TileSorter(BlockPos pos, BlockState state) {
        super(pos, state, 2000, new Slots(0, 0, 0, 0), Tanks.none(), null);
        for (Direction side : Direction.values()) {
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

    public Direction facing() {
        BlockState state = level.getBlockState(worldPosition);
        return state.getBlock() instanceof BlockMachine ? state.getValue(BlockMachine.FACING) : Direction.NORTH;
    }

    /** It works when items come in. */
    @Override
    public Idle idle() {
        return energy > 0 ? Idle.WAITS_FOR_ITEMS : super.idle();
    }

    @Override
    protected boolean work() {
        return false; // it works when items come, not on its own
    }

    @Nullable
    public <T> T capability(Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return side == null || level == null || side == facing() || getMode(side) == SideMode.OFF ? null
                    : (T) (inputs[side.ordinal()]);
        }
        return super.capability(capability, side);
    }

    /** Sends items on. @return what found no way out */
    ItemStack route(ItemStack stack, Direction from, boolean simulate) {
        if (stack.isEmpty() || isBroken() || depth >= DEPTH) {
            return stack;
        }
        int affordable = Math.min(stack.getCount(), energy / COST);
        if (affordable <= 0) {
            return stack;
        }
        ItemStack going = stack.copy();
        going.setCount(affordable);
        Direction facing = facing();
        Direction[] ways = filter.passes(stack) ? new Direction[] {facing}
                : new Direction[] {facing.getCounterClockWise(), facing.getClockWise(), Direction.DOWN, Direction.UP};
        depth++;
        try {
            for (Direction way : ways) {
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
            setChanged();
            long now = level.getGameTime();
            if (now - lastClick >= 4) { // the flap clicks, but not for every item of a stream
                lastClick = now;
                level.blockEvent(worldPosition, getBlockState().getBlock(), 2, 0);
            }
        }
        ItemStack left = stack.copy();
        left.shrink(done);
        return left;
    }

    private ItemStack send(Direction way, ItemStack stack, boolean simulate) {
        BlockPos at = worldPosition.relative(way);
        if (!level.isLoaded(at)) {
            return stack;
        }
        BlockEntity tile = level.getBlockEntity(at);
        IItemHandler items = tile == null ? null
                : Caps.get(tile, ForgeCapabilities.ITEM_HANDLER, way.getOpposite());
        if (items != null) {
            return ItemHandlerHelper.insertItemStacked(items, stack, simulate);
        }
        if (way.getAxis() != Direction.Axis.Y && level.getBlockState(at).getBlock() instanceof BlockConveyor) {
            if (!simulate) {
                BlockConveyor.drop(level, at, stack.copy());
            }
            return ItemStack.EMPTY;
        }
        return stack;
    }

    /** What a side shows to pipes, belts and arms: one slot that is never full and always empty. */
    private final class Input implements IItemHandler {
        private final Direction side;

        Input(Direction side) {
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
        public boolean isItemValid(int slot, ItemStack stack) {
            return true;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }
    }

    @Override
    public boolean guiButton(net.minecraft.world.entity.player.Player player, int id) {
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
    public void load(CompoundTag tag) {
        super.load(tag);
        filter.read(tag.getCompound("Filter"));
        sorted = tag.getInt("Sorted");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.put("Filter", filter.write());
        tag.putInt("Sorted", sorted);
        super.saveAdditional(tag);
    }
}
