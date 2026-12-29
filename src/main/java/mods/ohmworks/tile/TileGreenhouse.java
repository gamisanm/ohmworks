package mods.ohmworks.tile;

import java.util.ArrayList;
import java.util.List;

import mods.ohmworks.ModContent;
import net.minecraft.world.level.block.Block;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.GrassBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.BlockPos;
import net.minecraftforge.common.IPlantable;

/**
 * The greenhouse: glass walls and roof over a 5 by 5 bed on a frame of machine casings. Grow lamps and drip lines
 * tend every plant inside: each gets a growth step every {@link #ROUND} ticks, day and night, for {@link #EU_PER_STEP}
 * EU and {@link #WATER_PER_STEP} mB of water, and the farmland stays wet. Fertilizer doubles the steps, one for
 * {@link #STEPS_PER_FERTILIZER}. Ripe wheat, carrots, potatoes and beetroot are harvested and replanted; the crop
 * goes into the outputs and out of an item output hatch.
 */
public class TileGreenhouse extends TileEnergy {

    public static final int SIDE = 5, PERIOD = 20, PARTS_OF_ROUND = 4, ROUND = PERIOD * PARTS_OF_ROUND;
    public static final int EU_PER_STEP = 16, WATER_PER_STEP = 2, STEPS_PER_FERTILIZER = 32;
    /** One crop step in this many tries, like a crop on wet farmland. */
    public static final int CROP_CHANCE = 3;

    private int cursor;
    private int fertilizer;
    private int plants;
    private int harvested;
    private boolean tending;

    public TileGreenhouse(BlockPos pos, BlockState state) {
        super(pos, state, 20000, new Slots(1, 9, 0, 0), Tanks.of(net.minecraft.world.level.material.Fluids.WATER), new MultiblockFrame(Pattern.greenhouse()));
    }

    @Override
    protected boolean isValidInput(int slot, ItemStack stack) {
        return stack.getItem() == ModContent.ITEMS.get("fertilizer");
    }

    @Override
    protected boolean alwaysEjects() {
        return true;
    }

    public int getPlants() {
        return plants;
    }

    public int getHarvested() {
        return harvested;
    }

    public Direction facing() {
        BlockState state = level.getBlockState(worldPosition);
        return state.getBlock() instanceof mods.ohmworks.block.BlockMachine
                ? state.getValue(mods.ohmworks.block.BlockMachine.FACING) : Direction.NORTH;
    }

    /** The 25 spots of the bed, at the controller's level, row by row from the front. */
    public List<BlockPos> bed() {
        Direction front = facing(), back = front.getOpposite(), right = front.getCounterClockWise();
        List<BlockPos> bed = new ArrayList<>();
        for (int r = 1; r <= SIDE; r++) {
            for (int c = -SIDE / 2; c <= SIDE / 2; c++) {
                bed.add(worldPosition.relative(back, r).relative(right, c));
            }
        }
        return bed;
    }

    private static boolean isPlant(Block block) {
        return block instanceof IPlantable || block instanceof BonemealableBlock && !(block instanceof GrassBlock);
    }

    @Override
    protected boolean work() {
        if (age() % PERIOD != 0) {
            return tending;
        }
        tending = false;
        List<BlockPos> bed = bed();
        int count = 0;
        for (BlockPos floor : bed) {
            count += isPlant(level.getBlockState(floor.above()).getBlock()) ? 1 : 0;
        }
        plants = count;
        for (int i = cursor; i < bed.size(); i += PARTS_OF_ROUND) {
            tend(bed.get(i));
        }
        cursor = (cursor + 1) % PARTS_OF_ROUND;
        return tending;
    }

    /** One spot of the bed: wet the farmland, then grow and maybe harvest the plant on it. */
    private void tend(BlockPos floor) {
        BlockState soil = level.getBlockState(floor);
        BlockPos at = floor.above();
        BlockState state = level.getBlockState(at);
        if (!isPlant(state.getBlock())) {
            return;
        }
        if (soil.getBlock() == net.minecraft.world.level.block.Blocks.FARMLAND && soil.getValue(FarmBlock.MOISTURE) < 7
                && tanks.get(0).getFluidAmount() > 0) {
            level.setBlock(floor, soil.setValue(FarmBlock.MOISTURE, 7), 2);
        }
        int steps = 1;
        if (fertilizer <= 0 && !inventory.getStackInSlot(0).isEmpty()) {
            inventory.extractItem(0, 1, false);
            fertilizer = STEPS_PER_FERTILIZER;
        }
        if (fertilizer > 0) {
            steps = 2;
        }
        for (int s = 0; s < steps; s++) {
            if (energy < EU_PER_STEP || tanks.get(0).getFluidAmount() < WATER_PER_STEP) {
                return;
            }
            energy -= EU_PER_STEP;
            tanks.get(0).drain(WATER_PER_STEP, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            if (s > 0) {
                fertilizer--;
            }
            tending = true;
            grow(at);
        }
        harvest(at);
    }

    private void grow(BlockPos at) {
        BlockState state = level.getBlockState(at);
        Block block = state.getBlock();
        if (block instanceof CropBlock crops) {
            // The lamps stand in for the sun: crops grow at night too.
            if (!crops.isMaxAge(state) && level.random.nextInt(CROP_CHANCE) == 0) {
                level.setBlock(at, crops.getStateForAge(Math.min(crops.getMaxAge(), age(state) + 1)), 2);
            }
        } else if (isPlant(block) && level instanceof ServerLevel server) {
            state.randomTick(server, at, server.random);
        }
    }

    /** The age of a crop, whatever its age property is called in the block's class. */
    private static int age(BlockState state) {
        for (net.minecraft.world.level.block.state.properties.Property<?> property : state.getProperties()) {
            if (property instanceof net.minecraft.world.level.block.state.properties.IntegerProperty ints
                    && property.getName().equals("age")) {
                return state.getValue(ints);
            }
        }
        return 0;
    }

    /** A ripe crop: its harvest goes to the outputs, less one seed, and it starts again. */
    private void harvest(BlockPos at) {
        BlockState state = level.getBlockState(at);
        if (!(state.getBlock() instanceof CropBlock crops) || !crops.isMaxAge(state)
                || !(level instanceof ServerLevel server)) {
            return;
        }
        List<ItemStack> drops = new ArrayList<>(Block.getDrops(state, server, at, null));
        ItemStack seed = crops.getCloneItemStack(level, at, state);
        for (int i = 0; i < drops.size(); i++) {
            if (ItemStack.isSameItem(drops.get(i), seed)) {
                drops.get(i).shrink(1);
                break;
            }
        }
        for (ItemStack drop : drops) {
            if (!drop.isEmpty() && !fits(drop)) {
                return; // no room: the crop waits on the stalk
            }
        }
        for (ItemStack drop : drops) {
            ItemStack left = drop;
            for (int slot = slots.inputs; slot < slots.inputs + slots.outputs && !left.isEmpty(); slot++) {
                left = inventory.insertItem(slot, left, false);
            }
        }
        level.setBlock(at, crops.getStateForAge(0), 2);
        harvested++;
    }

    private boolean fits(ItemStack stack) {
        ItemStack left = stack.copy();
        for (int slot = slots.inputs; slot < slots.inputs + slots.outputs && !left.isEmpty(); slot++) {
            left = inventory.insertItem(slot, left, true);
        }
        return left.isEmpty();
    }

    /** {flag, plants, harvested, fertilizer steps left}. */
    @Override
    public int[] guiExtra() {
        return new int[] {statusFlag(), plants, harvested, fertilizer};
    }

    @Override
    public int guiExtraSize() {
        return 4;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        fertilizer = tag.getInt("Fertilizer");
        harvested = tag.getInt("Harvested");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putInt("Fertilizer", fertilizer);
        tag.putInt("Harvested", harvested);
        super.saveAdditional(tag);
    }
}
