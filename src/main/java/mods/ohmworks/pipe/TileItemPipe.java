package mods.ohmworks.pipe;

import javax.annotation.Nullable;

import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

public class TileItemPipe extends TilePipe {

    /** Items one extracting side takes per {@link #INTERVAL}. */
    private static final int AMOUNT = 16;

    private final IItemHandler[] entrances = new IItemHandler[6];

    public TileItemPipe() {
        for (EnumFacing side : EnumFacing.VALUES) {
            entrances[side.getIndex()] = new Entrance(side);
        }
    }

    @Override
    protected boolean canServe(IBlockAccess world, BlockPos pos, EnumFacing side, Mode mode) {
        return handler(world, pos, side, CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) != null;
    }

    /** @return what could not be delivered */
    private ItemStack deliver(BlockPos origin, ItemStack stack, boolean simulate) {
        ItemStack[] left = {stack.copy()};
        route(origin, simulate, target -> {
            IItemHandler items =
                    handler(world, target.pos, target.side, CapabilityItemHandler.ITEM_HANDLER_CAPABILITY);
            if (items != null) {
                left[0] = ItemHandlerHelper.insertItemStacked(items, left[0], simulate);
            }
            return left[0].isEmpty();
        });
        return left[0];
    }

    @Override
    protected void pull(BlockPos from, EnumFacing side) {
        IItemHandler source = handler(world, from, side, CapabilityItemHandler.ITEM_HANDLER_CAPABILITY);
        if (source == null) {
            return;
        }
        int budget = AMOUNT;
        for (int slot = 0; slot < source.getSlots() && budget > 0; slot++) {
            ItemStack offered = source.extractItem(slot, budget, true);
            if (offered.isEmpty()) {
                continue;
            }
            int fits = offered.getCount() - deliver(from, offered, true).getCount();
            if (fits <= 0) {
                continue;
            }
            ItemStack taken = source.extractItem(slot, fits, false);
            budget -= taken.getCount();
            ItemStack left = deliver(from, taken, false);
            if (!left.isEmpty()) { // a target promised more room than it had
                left = ItemHandlerHelper.insertItemStacked(source, left, false);
                InventoryHelper.spawnItemStack(world, pos.getX(), pos.getY(), pos.getZ(), left);
            }
        }
    }

    @Nullable
    @Override
    public <T> T getCapability(Capability<T> capability, @Nullable EnumFacing side) {
        if (capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY && side != null && getMode(side) != Mode.OFF) {
            return CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(entrances[side.getIndex()]);
        }
        return super.getCapability(capability, side);
    }

    /** Lets hoppers and ejecting machines push into the pipe. */
    private class Entrance implements IItemHandler {
        private final EnumFacing side;

        Entrance(EnumFacing side) {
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
            return stack.isEmpty() || world.isRemote ? stack : deliver(pos.offset(side), stack, simulate);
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
}
