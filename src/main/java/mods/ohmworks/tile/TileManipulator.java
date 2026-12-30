package mods.ohmworks.tile;

import mods.ohmworks.Caps;

import net.minecraft.world.level.block.state.BlockState;

import mods.ohmworks.item.ItemSparePart;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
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

    public TileManipulator(BlockPos pos, BlockState state) {
        super(pos, state, 4000, new Slots(0, 0, 0, 0), Tanks.none(), null);
    }

    public int getSwaps() {
        return swaps;
    }

    /** Powered, it waits for a worn part next to it. */
    @Override
    public Idle idle() {
        return energy >= COST ? Idle.NOTHING_TO_REPAIR : super.idle();
    }

    @Override
    protected boolean work() {
        if (age() % INTERVAL != 0 || energy < COST) {
            return false;
        }
        for (Direction side : Direction.values()) {
            TileEnergy machine = machineAt(worldPosition.relative(side));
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
        if (!level.isLoaded(at)) {
            return null;
        }
        BlockEntity tile = level.getBlockEntity(at);
        if (tile instanceof TilePort) {
            tile = ((TilePort) tile).getController();
        }
        return tile instanceof TileEnergy && !(tile instanceof TileManipulator) ? (TileEnergy) tile : null;
    }

    private IItemHandler chestAt(Direction side) {
        BlockPos at = worldPosition.relative(side);
        if (!level.isLoaded(at)) {
            return null;
        }
        BlockEntity tile = level.getBlockEntity(at);
        if (tile == null || tile instanceof TileEnergy || tile instanceof TilePort) {
            return null; // a machine's own slots are not a store of spares
        }
        return Caps.get(tile, ForgeCapabilities.ITEM_HANDLER, side.getOpposite());
    }

    private boolean swap(TileEnergy machine, Part part) {
        // The best spare at hand, of any grade.
        IItemHandler from = null;
        int slot = -1, grade = -1;
        for (Direction side : Direction.values()) {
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
        for (Direction side : Direction.values()) {
            IItemHandler chest = chestAt(side);
            if (chest != null && !old.isEmpty()) {
                old = ItemHandlerHelper.insertItemStacked(chest, old, false);
            }
        }
        if (!old.isEmpty()) {
            level.addFreshEntity(new ItemEntity(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1.2, worldPosition.getZ() + 0.5, old));
        }
        setChanged();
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
    public void load(net.minecraft.nbt.CompoundTag tag) {
        super.load(tag);
        swaps = tag.getInt("Swaps");
    }

    @Override
    protected void saveAdditional(net.minecraft.nbt.CompoundTag tag) {
        tag.putInt("Swaps", swaps);
        super.saveAdditional(tag);
    }
}
