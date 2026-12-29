package mods.ohmworks.pipe;

import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

public class TileItemPipe extends TilePipe {

    /** Items one extracting side takes per {@link #INTERVAL}. */
    private static final int AMOUNT = 16;

    private final IItemHandler[] entrances = new IItemHandler[6];

    public TileItemPipe(BlockPos pos, BlockState state) {
        super(pos, state);
        for (Direction side : Direction.values()) {
            entrances[side.get3DDataValue()] = new Entrance(side);
        }
    }

    @Override
    protected boolean canServe(BlockGetter level, BlockPos worldPosition, Direction side, Mode mode) {
        return handler(level, worldPosition, side, ForgeCapabilities.ITEM_HANDLER) != null;
    }

    /** @return what could not be delivered */
    private ItemStack deliver(BlockPos origin, ItemStack stack, boolean simulate) {
        ItemStack[] left = {stack.copy()};
        route(origin, simulate, target -> {
            IItemHandler items =
                    handler(level, target.pos, target.side, ForgeCapabilities.ITEM_HANDLER);
            if (items != null) {
                left[0] = ItemHandlerHelper.insertItemStacked(items, left[0], simulate);
            }
            return left[0].isEmpty();
        });
        return left[0];
    }

    @Override
    protected void pull(BlockPos from, Direction side) {
        IItemHandler source = handler(level, from, side, ForgeCapabilities.ITEM_HANDLER);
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
                net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), left);
            }
        }
    }

    @Nullable
    public <T> T capability(Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER && side != null && getMode(side) != Mode.OFF) {
            return (T) (entrances[side.get3DDataValue()]);
        }
        return super.capability(capability, side);
    }

    /** Lets hoppers and ejecting machines push into the pipe. */
    private class Entrance implements IItemHandler {
        private final Direction side;

        Entrance(Direction side) {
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
            return stack.isEmpty() || level.isClientSide ? stack : deliver(worldPosition.relative(side), stack, simulate);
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
}
