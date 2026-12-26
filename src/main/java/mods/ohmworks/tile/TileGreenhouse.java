package mods.ohmworks.tile;

import java.util.ArrayList;
import java.util.List;

import mods.ohmworks.ModContent;
import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockFarmland;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.IPlantable;
import net.minecraftforge.fluids.FluidRegistry;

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

    public TileGreenhouse() {
        super(20000, new Slots(1, 9, 0, 0), Tanks.of(FluidRegistry.WATER), new MultiblockFrame(Pattern.greenhouse()));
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

    public EnumFacing facing() {
        IBlockState state = world.getBlockState(pos);
        return state.getBlock() instanceof mods.ohmworks.block.BlockMachine
                ? state.getValue(mods.ohmworks.block.BlockMachine.FACING) : EnumFacing.NORTH;
    }

    /** The 25 spots of the bed, at the controller's level, row by row from the front. */
    public List<BlockPos> bed() {
        EnumFacing front = facing(), back = front.getOpposite(), right = front.rotateYCCW();
        List<BlockPos> bed = new ArrayList<>();
        for (int r = 1; r <= SIDE; r++) {
            for (int c = -SIDE / 2; c <= SIDE / 2; c++) {
                bed.add(pos.offset(back, r).offset(right, c));
            }
        }
        return bed;
    }

    private static boolean isPlant(Block block) {
        return block instanceof IPlantable || block instanceof net.minecraft.block.IGrowable && !(block instanceof net.minecraft.block.BlockGrass);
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
            count += isPlant(world.getBlockState(floor.up()).getBlock()) ? 1 : 0;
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
        IBlockState soil = world.getBlockState(floor);
        BlockPos at = floor.up();
        IBlockState state = world.getBlockState(at);
        if (!isPlant(state.getBlock())) {
            return;
        }
        if (soil.getBlock() == net.minecraft.init.Blocks.FARMLAND && soil.getValue(BlockFarmland.MOISTURE) < 7
                && tanks.get(0).getFluidAmount() > 0) {
            world.setBlockState(floor, soil.withProperty(BlockFarmland.MOISTURE, 7), 2);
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
            tanks.get(0).drainInternal(WATER_PER_STEP, true);
            if (s > 0) {
                fertilizer--;
            }
            tending = true;
            grow(at);
        }
        harvest(at);
    }

    private void grow(BlockPos at) {
        IBlockState state = world.getBlockState(at);
        Block block = state.getBlock();
        if (block instanceof BlockCrops) {
            // The lamps stand in for the sun: crops grow at night too.
            BlockCrops crops = (BlockCrops) block;
            if (!crops.isMaxAge(state) && world.rand.nextInt(CROP_CHANCE) == 0) {
                world.setBlockState(at, crops.withAge(Math.min(crops.getMaxAge(), state.getValue(cropAge(crops)) + 1)), 2);
            }
        } else if (isPlant(block)) {
            block.updateTick(world, at, state, world.rand);
        }
    }

    @SuppressWarnings("unchecked")
    private static net.minecraft.block.properties.PropertyInteger cropAge(BlockCrops crops) {
        for (net.minecraft.block.properties.IProperty<?> property : crops.getBlockState().getProperties()) {
            if (property instanceof net.minecraft.block.properties.PropertyInteger && property.getName().equals("age")) {
                return (net.minecraft.block.properties.PropertyInteger) property;
            }
        }
        return BlockCrops.AGE;
    }

    /** A ripe crop: its harvest goes to the outputs, less one seed, and it starts again. */
    private void harvest(BlockPos at) {
        IBlockState state = world.getBlockState(at);
        if (!(state.getBlock() instanceof BlockCrops) || !((BlockCrops) state.getBlock()).isMaxAge(state)) {
            return;
        }
        BlockCrops crops = (BlockCrops) state.getBlock();
        NonNullList<ItemStack> drops = NonNullList.create();
        crops.getDrops(drops, world, at, state, 0);
        ItemStack seed = crops.getItem(world, at, state);
        for (int i = 0; i < drops.size(); i++) {
            if (ItemStack.areItemsEqual(drops.get(i), seed)) {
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
        world.setBlockState(at, crops.withAge(0), 2);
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
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        fertilizer = tag.getInteger("Fertilizer");
        harvested = tag.getInteger("Harvested");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setInteger("Fertilizer", fertilizer);
        tag.setInteger("Harvested", harvested);
        return super.writeToNBT(tag);
    }
}
