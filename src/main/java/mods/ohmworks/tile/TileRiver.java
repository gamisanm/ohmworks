package mods.ohmworks.tile;

import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.BiomeDictionary;

/**
 * The river turbine: set in moving water, its runner turns with the current. It feels the water in the ring of eight
 * blocks around it and the nine under it. In a river biome all the water moves, still or not; elsewhere only flowing
 * water counts, and falling water (a waterfall) most. Turbines closer than {@link #SPACING} blocks share the current.
 * Class II, up to {@link #MAX} EU/t.
 */
public class TileRiver extends TileSource {

    public static final int MAX = 24, SPACING = 4;
    /** Tenths of EU/t for each block of river water, flowing water and falling water. */
    public static final int RIVER = 15, FLOWING = 10, FALLING = 20;
    private static final Part[] PARTS = {Part.WINDING, Part.DRIVE};

    private int output, moving, sharing;

    public TileRiver() {
        super(8000, MEDIUM_VOLTAGE, new Slots(0, 0, 0, 0), null, null);
    }

    /** Also drawn in the translucent pass: the water through its frame (client/WheelRenderer). */
    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 0 || pass == 1;
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    @Override
    protected boolean work() {
        if (world.getTotalWorldTime() % 20 == 0 || age() < 2) {
            measure();
        }
        boolean producing = output > 0 && energy < getCapacity();
        if (producing) {
            energy = Math.min(getCapacity(), energy + output);
        }
        push();
        return producing;
    }

    private void measure() {
        boolean river = BiomeDictionary.hasType(world.getBiome(pos), BiomeDictionary.Type.RIVER);
        int tenths = 0;
        moving = 0;
        for (int dy = -1; dy <= 0; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dy == 0 && dx == 0 && dz == 0) {
                        continue;
                    }
                    int worth = worth(pos.add(dx, dy, dz), river);
                    if (worth > 0) {
                        tenths += worth;
                        moving++;
                    }
                }
            }
        }
        if (world.isRaining() && river) {
            tenths = tenths * 5 / 4; // a river in rain runs faster
        }
        sharing = 1;
        for (BlockPos other : BlockPos.getAllInBoxMutable(pos.add(-SPACING, -1, -SPACING), pos.add(SPACING, 1, SPACING))) {
            if (!other.equals(pos) && world.isBlockLoaded(other) && world.getTileEntity(other) instanceof TileRiver) {
                sharing++;
            }
        }
        output = Math.min(MAX, tenths / 10 / sharing);
    }

    /** Tenths of EU/t the water in this block is worth. */
    private int worth(BlockPos at, boolean river) {
        if (!world.isBlockLoaded(at)) {
            return 0;
        }
        IBlockState state = world.getBlockState(at);
        if (state.getMaterial() != Material.WATER || !(state.getBlock() instanceof BlockLiquid)) {
            return 0;
        }
        int level = state.getValue(BlockLiquid.LEVEL);
        if (level >= 8) {
            return FALLING;
        }
        if (level > 0) {
            return river ? Math.max(RIVER, FLOWING) : FLOWING;
        }
        return river ? RIVER : 0; // still water moves only in a river
    }

    public int getMoving() {
        return moving;
    }

    public int getSharing() {
        return sharing;
    }

    @Override
    public double getRate() {
        return output;
    }

    @Override
    public int[] guiExtra() {
        return new int[] {statusFlag(), moving, sharing};
    }

    @Override
    public int guiExtraSize() {
        return 3;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        output = tag.getInteger("Output");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setInteger("Output", output);
        return super.writeToNBT(tag);
    }
}
