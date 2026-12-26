package mods.ohmworks.block;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Shape shared by cables and pipes: a core with an arm towards every connected side. */
@SuppressWarnings("deprecation")
public abstract class BlockConduit extends Block {

    private final AxisAlignedBB core;
    /** Indexed by {@link EnumFacing#getIndex()}. */
    private final AxisAlignedBB[] arms = new AxisAlignedBB[6];

    /** @param radius half the thickness, in 1/16 of a block */
    protected BlockConduit(Material material, int radius) {
        super(material);
        double min = (8 - radius) / 16D;
        double max = (8 + radius) / 16D;
        core = new AxisAlignedBB(min, min, min, max, max, max);
        for (EnumFacing side : EnumFacing.VALUES) {
            arms[side.getIndex()] =
                    core.expand(side.getXOffset() * min, side.getYOffset() * min, side.getZOffset() * min);
        }
    }

    protected abstract boolean connects(IBlockAccess world, BlockPos pos, EnumFacing side);

    @Override
    public int getMetaFromState(IBlockState state) {
        return 0;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        AxisAlignedBB box = core;
        for (EnumFacing side : EnumFacing.VALUES) {
            if (connects(world, pos, side)) {
                box = box.union(arms[side.getIndex()]);
            }
        }
        return box;
    }

    @Override
    public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos, AxisAlignedBB entityBox,
                                      List<AxisAlignedBB> boxes, @Nullable Entity entity, boolean isActualState) {
        addCollisionBoxToList(pos, entityBox, boxes, core);
        for (EnumFacing side : EnumFacing.VALUES) {
            if (connects(world, pos, side)) {
                addCollisionBoxToList(pos, entityBox, boxes, arms[side.getIndex()]);
            }
        }
    }

    /** Hits the visible parts only, so the wrench knows which arm was meant. */
    @Nullable
    @Override
    public RayTraceResult collisionRayTrace(IBlockState state, World world, BlockPos pos, Vec3d start, Vec3d end) {
        RayTraceResult nearest = rayTrace(pos, start, end, core);
        for (EnumFacing side : EnumFacing.VALUES) {
            if (connects(world, pos, side)) {
                RayTraceResult hit = rayTrace(pos, start, end, arms[side.getIndex()]);
                if (hit != null && (nearest == null
                        || hit.hitVec.squareDistanceTo(start) < nearest.hitVec.squareDistanceTo(start))) {
                    nearest = hit;
                }
            }
        }
        return nearest;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }
}
