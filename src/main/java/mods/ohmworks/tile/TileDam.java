package mods.ohmworks.tile;

import mods.ohmworks.block.BlockMachine;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.BiomeDictionary;

/**
 * The river dam: a concrete wall across a river with three turbines in it. The front (the controller's side) faces
 * downstream; each turbine takes water through an intake in the back and lets it out through an outlet in the front.
 * The moving water of the reservoir behind the dam, {@link #DEPTH} blocks back, seven wide and three high, drives
 * them: {@link #PER_BLOCK} EU/t a block at full speed. In a river biome all the water moves; elsewhere only flowing
 * water. A turbine whose intake is dry or whose outlet is blocked stands still, and the water it would take is lost.
 */
public class TileDam extends TileTurbine {

    public static final int PER_BLOCK = 8, DEPTH = 6, WIDTH = 7, HIGH = 3, TURBINES = 3;
    private static final int SCAN = 100;

    private int water, working;

    public TileDam() {
        super(200000, WIDTH * HIGH * DEPTH * PER_BLOCK, new Slots(0, 0, 0, 0), Tanks.none(), new MultiblockFrame(Pattern.riverDam()));
    }

    public int getWater() {
        return water;
    }

    public int getWorking() {
        return working;
    }

    @Override
    protected boolean driven() {
        if (age() % SCAN == 0 || age() < 2) {
            measure();
        }
        return water > 0 && working > 0;
    }

    /** The controller is in the front row, one layer above the turbines; the back row is two blocks behind it. */
    private void measure() {
        EnumFacing front = world.getBlockState(pos).getValue(BlockMachine.FACING), back = front.getOpposite();
        EnumFacing right = front.rotateYCCW();
        boolean river = BiomeDictionary.hasType(world.getBiome(pos), BiomeDictionary.Type.RIVER);
        working = 0;
        for (int t = -1; t <= 1; t++) {
            BlockPos turbine = pos.down().offset(back).offset(right, 2 * t);
            if (moving(turbine.offset(back), river) > 0 && open(turbine.offset(front))) {
                working++;
            }
        }
        water = 0;
        for (int d = 0; d < DEPTH; d++) {
            for (int c = -WIDTH / 2; c <= WIDTH / 2; c++) {
                for (int h = -1; h < HIGH - 1; h++) {
                    water += moving(pos.up(h).offset(back, 3 + d).offset(right, c), river) > 0 ? 1 : 0;
                }
            }
        }
        water = water * working / TURBINES; // a stopped turbine's share of the water goes by
    }

    /** Whether the water here moves: 1 if so, else 0. */
    private int moving(BlockPos at, boolean river) {
        if (!world.isBlockLoaded(at)) {
            return 0;
        }
        IBlockState state = world.getBlockState(at);
        if (state.getMaterial() != Material.WATER || !(state.getBlock() instanceof BlockLiquid)) {
            return 0;
        }
        return river || state.getValue(BlockLiquid.LEVEL) > 0 ? 1 : 0;
    }

    /** An outlet lets the water out into air or water. */
    private boolean open(BlockPos at) {
        if (!world.isBlockLoaded(at)) {
            return false;
        }
        IBlockState state = world.getBlockState(at);
        return world.isAirBlock(at) || state.getMaterial() == Material.WATER;
    }

    @Override
    protected int drive(int eu) {
        int made = Math.min(eu, (int) (water * PER_BLOCK * speed));
        if (made > 0 && age() % 4 == 0 && world instanceof WorldServer) {
            EnumFacing front = world.getBlockState(pos).getValue(BlockMachine.FACING), right = front.rotateYCCW();
            for (int t = -1; t <= 1; t++) { // the water bursting out of the outlets
                BlockPos out = pos.down().offset(right, 2 * t).offset(front);
                ((WorldServer) world).spawnParticle(EnumParticleTypes.WATER_SPLASH, out.getX() + 0.5, out.getY() + 0.6,
                        out.getZ() + 0.5, 12, 0.3, 0.25, 0.3, 0.2);
                ((WorldServer) world).spawnParticle(EnumParticleTypes.WATER_WAKE, out.getX() + 0.5, out.getY() + 0.9,
                        out.getZ() + 0.5, 4, 0.4, 0.05, 0.4, 0.05);
            }
        }
        return made;
    }

    @Override
    public int[] guiExtra() {
        return new int[] {statusFlag(), water, working};
    }

    @Override
    public int guiExtraSize() {
        return 3;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        water = tag.getInteger("Water");
        working = tag.getInteger("Working");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setInteger("Water", water);
        tag.setInteger("Working", working);
        return super.writeToNBT(tag);
    }
}
