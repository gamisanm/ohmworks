package mods.ohmworks.block;

import mods.ohmworks.ModContent;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * A full block one sees through: polycarbonate glass (holds against explosions and comes off whole) or a plastic grating
 * to walk on. Faces between two blocks of the same kind are not drawn.
 */
public class BlockSeeThrough extends Block {

    public BlockSeeThrough(boolean glass) {
        super(glass ? Material.GLASS : Material.IRON);
        setSoundType(glass ? SoundType.GLASS : SoundType.METAL);
        setLightOpacity(0);
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public BlockRenderLayer getRenderLayer() {
        return isGlass() ? BlockRenderLayer.TRANSLUCENT : BlockRenderLayer.CUTOUT;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        IBlockState other = world.getBlockState(pos.offset(side));
        return other.getBlock() != this && super.shouldSideBeRendered(state, world, pos, side);
    }

    /** For the self test and the handbook: whether this is the blast-proof glass. */
    public boolean isGlass() {
        return this == ModContent.POLYCARBONATE_GLASS;
    }
}
