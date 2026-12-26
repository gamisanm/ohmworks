package mods.ohmworks.tile;

import mods.ohmworks.block.BlockMachine;
import net.minecraft.block.material.Material;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

/**
 * The hydro turbine: the water standing over its roof drives it. Each still water block (a source) in the 3x3 columns
 * above it, up to {@link #HEAD} high, is worth {@link #PER_BLOCK} EU/t at full speed: build a dam and fill it. Falling
 * water does not count, so a waterfall from a few sources is no dam.
 */
public class TileHydro extends TileTurbine {

    public static final int HEAD = 16;
    public static final int PER_BLOCK = 16;
    private static final int SCAN = 100;

    private int water;

    public TileHydro() {
        super(100000, 9 * HEAD * PER_BLOCK, new Slots(0, 0, 0, 0), Tanks.none(), new MultiblockFrame(Pattern.hydroTurbine()));
    }

    public int getWater() {
        return water;
    }

    @Override
    protected boolean driven() {
        if (age() % SCAN == 0 || age() < 2) {
            water = count();
        }
        return water > 0;
    }

    /** Water above the roof: the structure is three high, its middle one block behind the controller. */
    private int count() {
        EnumFacing front = world.getBlockState(pos).getValue(BlockMachine.FACING);
        BlockPos middle = pos.offset(front.getOpposite());
        int found = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = 3; dy < 3 + HEAD; dy++) {
                    BlockPos at = middle.add(dx, dy, dz);
                    net.minecraft.block.state.IBlockState state = world.isBlockLoaded(at) ? world.getBlockState(at) : null;
                    if (state == null || state.getMaterial() != Material.WATER
                            || !(state.getBlock() instanceof net.minecraft.block.BlockLiquid)
                            || state.getValue(net.minecraft.block.BlockLiquid.LEVEL) != 0) {
                        break; // the column ends at the first block that is not water
                    }
                    found++;
                }
            }
        }
        return found;
    }

    @Override
    protected int drive(int eu) {
        return Math.min(eu, (int) (water * PER_BLOCK * speed));
    }

    @Override
    public void readFromNBT(net.minecraft.nbt.NBTTagCompound tag) {
        super.readFromNBT(tag);
        water = tag.getInteger("Water");
    }

    @Override
    public net.minecraft.nbt.NBTTagCompound writeToNBT(net.minecraft.nbt.NBTTagCompound tag) {
        tag.setInteger("Water", water);
        return super.writeToNBT(tag);
    }
}
