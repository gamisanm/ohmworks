package mods.ohmworks.tile;

import mods.ohmworks.Caps;

import java.util.List;

import mods.ohmworks.block.BlockConveyor;
import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.item.ItemUpgrade;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.BlockPos;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * The transfer arm: takes items from behind it, from an inventory or off a belt, and puts them in front, into an
 * inventory or onto a belt. Up to {@link #BATCH} of one kind each swing, every {@link #PERIOD} ticks; speed upgrades
 * make it swing faster. The filter picks what it takes. Class I.
 */
public class TileTransferArm extends TileEnergy {

    public static final int COST = 20;
    public static final int PERIOD = 20;
    public static final int BATCH = 8;
    /** Button: the filter takes only the items set, or all but them. */
    public static final int MODE_BUTTON = FIRST_BUTTON;
    private static final Part[] PARTS = {Part.WINDING, Part.DRIVE};
    private static final int[][] GRID = ItemFilter.grid(96, 18, 3, 3);

    private final ItemFilter filter = new ItemFilter(GRID[0], GRID[1], this::setChanged);
    private int wait;
    private boolean swinging;
    private int moved;

    /** On the client: when the last swing began, and how long it takes. */
    private long swingStart = -1000;
    private int swingLength = PERIOD;

    public TileTransferArm(BlockPos pos, BlockState state) {
        super(pos, state, 4000, new Slots(0, 0, Slots.UPGRADES, 0), Tanks.none(), null);
    }

    @Override
    public ItemFilter filter() {
        return filter;
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    public int getMoved() {
        return moved;
    }

    public Direction facing() {
        BlockState state = level.getBlockState(worldPosition);
        return state.getBlock() instanceof BlockMachine ? state.getValue(BlockMachine.FACING) : Direction.NORTH;
    }

    private int period() {
        return Math.max(4, (int) Math.round(PERIOD * Math.pow(ItemUpgrade.SPEED, upgrades(ItemUpgrade.Type.SPEED))));
    }

    private int cost() {
        return (int) Math.round(COST * Math.pow(ItemUpgrade.SPEED_COST, upgrades(ItemUpgrade.Type.SPEED))
                * Math.pow(ItemUpgrade.EFFICIENCY, upgrades(ItemUpgrade.Type.EFFICIENCY)));
    }

    /** Powered, it waits for something to move. */
    @Override
    public Idle idle() {
        return energy >= cost() ? Idle.NOTHING_TO_MOVE : super.idle();
    }

    @Override
    protected boolean work() {
        if (wait > 0) {
            wait--;
            return swinging;
        }
        swinging = false;
        if (energy < cost()) {
            return false;
        }
        Direction facing = facing();
        if (swing(worldPosition.relative(facing.getOpposite()), facing, worldPosition.relative(facing))) {
            energy -= cost();
            moved++;
            swinging = true;
            wait = period() - 1;
            level.blockEvent(worldPosition, getBlockState().getBlock(), 1, period());
            setChanged();
            return true;
        }
        wait = 9; // nothing to move: look again in a while
        return false;
    }

    /** One swing from {@code back} to {@code front}. @return whether anything moved */
    private boolean swing(BlockPos back, Direction facing, BlockPos front) {
        if (!level.isLoaded(back) || !level.isLoaded(front)) {
            return false;
        }
        IItemHandler from = handler(back, facing);
        if (from != null) {
            for (int slot = 0; slot < from.getSlots(); slot++) {
                ItemStack offered = from.extractItem(slot, BATCH, true);
                if (offered.isEmpty() || !filter.passes(offered)) {
                    continue;
                }
                int fits = offered.getCount() - put(front, facing, offered, true).getCount();
                if (fits <= 0) {
                    continue;
                }
                ItemStack taken = from.extractItem(slot, fits, false);
                ItemStack left = put(front, facing, taken, false);
                if (!left.isEmpty()) { // should not happen; give it back rather than lose it
                    left = ItemHandlerHelper.insertItemStacked(from, left, false);
                    if (!left.isEmpty()) {
                        BlockConveyor.drop(level, worldPosition.above(), left);
                    }
                }
                return true;
            }
            return false;
        }
        // Nothing to open behind: pick items off the belt or the ground there.
        List<ItemEntity> lying = level.getEntitiesOfClass(ItemEntity.class,
                new AABB(back).contract(0, 0.4, 0), e -> e.isAlive() && filter.passes(e.getItem()));
        for (ItemEntity item : lying) {
            ItemStack stack = item.getItem();
            ItemStack offered = stack.copy();
            offered.setCount(Math.min(BATCH, stack.getCount()));
            int fits = offered.getCount() - put(front, facing, offered, true).getCount();
            if (fits <= 0) {
                continue;
            }
            offered.setCount(fits);
            put(front, facing, offered, false);
            stack.shrink(fits);
            if (stack.isEmpty()) {
                item.discard();
            } else {
                item.setItem(stack);
            }
            return true;
        }
        return false;
    }

    private IItemHandler handler(BlockPos at, Direction towards) {
        BlockEntity tile = level.getBlockEntity(at);
        return tile == null || tile == this ? null
                : Caps.get(tile, ForgeCapabilities.ITEM_HANDLER, towards);
    }

    /** Puts items in front: into an inventory, or onto a belt or open ground. @return what did not fit */
    private ItemStack put(BlockPos front, Direction facing, ItemStack stack, boolean simulate) {
        IItemHandler to = handler(front, facing.getOpposite());
        if (to != null) {
            return ItemHandlerHelper.insertItemStacked(to, stack.copy(), simulate);
        }
        BlockState there = level.getBlockState(front);
        boolean open = there.getBlock() instanceof BlockConveyor || there.canBeReplaced();
        if (!open) {
            return stack;
        }
        if (!simulate) {
            BlockConveyor.drop(level, front, stack.copy());
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean triggerEvent(int id, int type) {
        if (id == 1) {
            if (level.isClientSide) {
                swingStart = level.getGameTime();
                swingLength = Math.max(4, Math.min(PERIOD, type));
                mods.ohmworks.client.MachineSounds.once(worldPosition, "servo"); // client only: level.isClientSide
            }
            return true;
        }
        return super.triggerEvent(id, type);
    }

    /** For the renderer: 0 with the arm over the back, 1 over the front. */
    public double swing(float partialTicks) {
        double t = (level.getGameTime() - swingStart + partialTicks) / swingLength;
        return t < 0 || t > 1 ? 0 : Math.sin(Math.PI * t);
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
        return new int[] {statusFlag(), filter.excludes() ? 1 : 0, moved};
    }

    @Override
    public int guiExtraSize() {
        return 3;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        filter.read(tag.getCompound("Filter"));
        moved = tag.getInt("Moved");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.put("Filter", filter.write());
        tag.putInt("Moved", moved);
        super.saveAdditional(tag);
    }
}
