package mods.ohmworks.tile;

import mods.ohmworks.item.ItemSparePart;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * The repair manipulator: watches the machines beside it and, when a part is worn down to a quarter, swaps it for a
 * spare from a chest beside it. The old part goes back into the chest, worn, for the fitter's bench. Class I.
 */
public class TileManipulator extends TileEnergy {

    /** Energy per swap. */
    public static final int COST = 400;
    private static final int INTERVAL = 20;

    private int swaps;

    public TileManipulator() {
        super(4000, new Slots(0, 0, 0, 0), Tanks.none(), null);
    }

    public int getSwaps() {
        return swaps;
    }

    @Override
    protected boolean work() {
        if (age() % INTERVAL != 0 || energy < COST) {
            return false;
        }
        for (EnumFacing side : EnumFacing.VALUES) {
            TileEnergy machine = machineAt(pos.offset(side));
            if (machine == null) {
                continue;
            }
            for (Part part : machine.parts()) {
                if (machine.condition(part) <= WORN && swap(machine, part)) {
                    return true; // one swap per round
                }
            }
        }
        return false;
    }

    private TileEnergy machineAt(BlockPos at) {
        if (!world.isBlockLoaded(at)) {
            return null;
        }
        TileEntity tile = world.getTileEntity(at);
        if (tile instanceof TilePort) {
            tile = ((TilePort) tile).getController();
        }
        return tile instanceof TileEnergy && !(tile instanceof TileManipulator) ? (TileEnergy) tile : null;
    }

    private IItemHandler chestAt(EnumFacing side) {
        BlockPos at = pos.offset(side);
        if (!world.isBlockLoaded(at)) {
            return null;
        }
        TileEntity tile = world.getTileEntity(at);
        if (tile == null || tile instanceof TileEnergy || tile instanceof TilePort) {
            return null; // a machine's own slots are not a store of spares
        }
        return tile.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, side.getOpposite());
    }

    private boolean swap(TileEnergy machine, Part part) {
        // The best spare at hand, of any grade.
        IItemHandler from = null;
        int slot = -1, grade = -1;
        for (EnumFacing side : EnumFacing.VALUES) {
            IItemHandler chest = chestAt(side);
            if (chest == null) {
                continue;
            }
            for (int i = 0; i < chest.getSlots(); i++) {
                ItemStack stack = chest.getStackInSlot(i);
                if (stack.getItem() instanceof ItemSparePart && !ItemSparePart.isWorn(stack)
                        && ((ItemSparePart) stack.getItem()).part == part
                        && ((ItemSparePart) stack.getItem()).grade > grade
                        && !chest.extractItem(i, 1, true).isEmpty()) {
                    from = chest;
                    slot = i;
                    grade = ((ItemSparePart) stack.getItem()).grade;
                }
            }
        }
        if (from == null) {
            return false;
        }
        int oldCondition = machine.condition(part);
        int oldGrade = machine.grade(part);
        if (machine.replace(part, grade) != Replace.REPLACED) {
            return false;
        }
        from.extractItem(slot, 1, false);
        energy -= COST;
        swaps++;
        ItemStack old = ItemSparePart.worn(part, oldGrade, oldCondition);
        for (EnumFacing side : EnumFacing.VALUES) {
            IItemHandler chest = chestAt(side);
            if (chest != null && !old.isEmpty()) {
                old = ItemHandlerHelper.insertItemStacked(chest, old, false);
            }
        }
        if (!old.isEmpty()) {
            world.spawnEntity(new EntityItem(world, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, old));
        }
        markDirty();
        return true;
    }

    @Override
    public double getRate() {
        return swaps;
    }

    @Override
    public String rateKey() {
        return "gui.ohmworks.manipulator_swaps";
    }

    @Override
    public void readFromNBT(net.minecraft.nbt.NBTTagCompound tag) {
        super.readFromNBT(tag);
        swaps = tag.getInteger("Swaps");
    }

    @Override
    public net.minecraft.nbt.NBTTagCompound writeToNBT(net.minecraft.nbt.NBTTagCompound tag) {
        tag.setInteger("Swaps", swaps);
        return super.writeToNBT(tag);
    }
}
