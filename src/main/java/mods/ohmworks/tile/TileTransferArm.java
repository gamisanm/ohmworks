package mods.ohmworks.tile;

import java.util.List;

import mods.ohmworks.block.BlockConveyor;
import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.item.ItemUpgrade;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.items.CapabilityItemHandler;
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

    private final ItemFilter filter = new ItemFilter(GRID[0], GRID[1], this::markDirty);
    private int wait;
    private boolean swinging;
    private int moved;

    /** On the client: when the last swing began, and how long it takes. */
    private long swingStart = -1000;
    private int swingLength = PERIOD;

    public TileTransferArm() {
        super(4000, new Slots(0, 0, Slots.UPGRADES, 0), Tanks.none(), null);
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

    public EnumFacing facing() {
        IBlockState state = world.getBlockState(pos);
        return state.getBlock() instanceof BlockMachine ? state.getValue(BlockMachine.FACING) : EnumFacing.NORTH;
    }

    private int period() {
        return Math.max(4, (int) Math.round(PERIOD * Math.pow(ItemUpgrade.SPEED, upgrades(ItemUpgrade.Type.SPEED))));
    }

    private int cost() {
        return (int) Math.round(COST * Math.pow(ItemUpgrade.SPEED_COST, upgrades(ItemUpgrade.Type.SPEED))
                * Math.pow(ItemUpgrade.EFFICIENCY, upgrades(ItemUpgrade.Type.EFFICIENCY)));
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
        EnumFacing facing = facing();
        if (swing(pos.offset(facing.getOpposite()), facing, pos.offset(facing))) {
            energy -= cost();
            moved++;
            swinging = true;
            wait = period() - 1;
            world.addBlockEvent(pos, getBlockType(), 1, period());
            markDirty();
            return true;
        }
        wait = 9; // nothing to move: look again in a while
        return false;
    }

    /** One swing from {@code back} to {@code front}. @return whether anything moved */
    private boolean swing(BlockPos back, EnumFacing facing, BlockPos front) {
        if (!world.isBlockLoaded(back) || !world.isBlockLoaded(front)) {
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
                        BlockConveyor.drop(world, pos.up(), left);
                    }
                }
                return true;
            }
            return false;
        }
        // Nothing to open behind: pick items off the belt or the ground there.
        List<EntityItem> lying = world.getEntitiesWithinAABB(EntityItem.class,
                new AxisAlignedBB(back).contract(0, 0.4, 0), e -> e.isEntityAlive() && filter.passes(e.getItem()));
        for (EntityItem item : lying) {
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
                item.setDead();
            } else {
                item.setItem(stack);
            }
            return true;
        }
        return false;
    }

    private IItemHandler handler(BlockPos at, EnumFacing towards) {
        TileEntity tile = world.getTileEntity(at);
        return tile == null || tile == this ? null
                : tile.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, towards);
    }

    /** Puts items in front: into an inventory, or onto a belt or open ground. @return what did not fit */
    private ItemStack put(BlockPos front, EnumFacing facing, ItemStack stack, boolean simulate) {
        IItemHandler to = handler(front, facing.getOpposite());
        if (to != null) {
            return ItemHandlerHelper.insertItemStacked(to, stack.copy(), simulate);
        }
        IBlockState there = world.getBlockState(front);
        boolean open = there.getBlock() instanceof BlockConveyor || there.getBlock().isReplaceable(world, front);
        if (!open) {
            return stack;
        }
        if (!simulate) {
            BlockConveyor.drop(world, front, stack.copy());
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean receiveClientEvent(int id, int type) {
        if (id == 1) {
            if (world.isRemote) {
                swingStart = world.getTotalWorldTime();
                swingLength = Math.max(4, Math.min(PERIOD, type));
                mods.ohmworks.client.MachineSounds.once(pos, "servo"); // client only: world.isRemote
            }
            return true;
        }
        return super.receiveClientEvent(id, type);
    }

    /** For the renderer: 0 with the arm over the back, 1 over the front. */
    public double swing(float partialTicks) {
        double t = (world.getTotalWorldTime() - swingStart + partialTicks) / swingLength;
        return t < 0 || t > 1 ? 0 : Math.sin(Math.PI * t);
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
        return new int[] {statusFlag(), filter.excludes() ? 1 : 0, moved};
    }

    @Override
    public int guiExtraSize() {
        return 3;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        filter.read(tag.getCompoundTag("Filter"));
        moved = tag.getInteger("Moved");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setTag("Filter", filter.write());
        tag.setInteger("Moved", moved);
        return super.writeToNBT(tag);
    }
}
