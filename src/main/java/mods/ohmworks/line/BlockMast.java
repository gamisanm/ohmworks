package mods.ohmworks.line;

import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.energy.EnergyNet;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * A section of a tall lattice mast. Stacked under a pylon it lifts the wire: each section lets the pylon's wires
 * reach {@link #REACH_PER_SECTION} blocks further, up to {@link #MAX_SECTIONS} sections. The steel carries the
 * current down to the cables at its foot, like a cable of the pylon's class. Climbable.
 */
@SuppressWarnings("deprecation")
public class BlockMast extends Block {

    public static final int REACH_PER_SECTION = 8, MAX_SECTIONS = 8;
    /** The lowest section, standing on its footings. */
    public static final PropertyBool BASE = PropertyBool.create("base");
    private static final AxisAlignedBB BOX = new AxisAlignedBB(3.5 / 16D, 0, 3.5 / 16D, 12.5 / 16D, 1, 12.5 / 16D);

    public BlockMast() {
        super(Material.IRON);
        setSoundType(SoundType.METAL);
        setDefaultState(blockState.getBaseState().withProperty(BASE, true));
    }

    /** Mast sections right under this pylon, counted up to {@link #MAX_SECTIONS}. */
    public static int sectionsUnder(IBlockAccess world, BlockPos pylon) {
        int n = 0;
        while (n < MAX_SECTIONS && world.getBlockState(pylon.down(n + 1)).getBlock() instanceof BlockMast) {
            n++;
        }
        return n;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, BASE);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return 0;
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state.withProperty(BASE, !(world.getBlockState(pos.down()).getBlock() instanceof BlockMast));
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return BOX;
    }

    @Override
    public boolean isLadder(IBlockState state, IBlockAccess world, BlockPos pos, EntityLivingBase entity) {
        return true;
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
    @SideOnly(Side.CLIENT)
    public BlockRenderLayer getRenderLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return face.getAxis() == EnumFacing.Axis.Y ? BlockFaceShape.CENTER : BlockFaceShape.UNDEFINED;
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        EnergyNet.topologyChanged(world);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        EnergyNet.topologyChanged(world);
        super.breakBlock(world, pos, state);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format(getTranslationKey() + ".desc", REACH_PER_SECTION, ItemLineWire.REACH + REACH_PER_SECTION * MAX_SECTIONS));
    }
}
