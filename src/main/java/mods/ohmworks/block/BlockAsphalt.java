package mods.ohmworks.block;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Asphalt: a road surface of bitumen, gravel and sand. Whoever walks or rides on it goes about two fifths faster,
 * see {@link RoadEvents}.
 * The marked kind has a dashed white line along the way it was laid.
 */
public class BlockAsphalt extends Block {

    public static final PropertyEnum<EnumFacing.Axis> AXIS =
            PropertyEnum.create("axis", EnumFacing.Axis.class, EnumFacing.Axis.X, EnumFacing.Axis.Z);

    private final boolean marked;

    public BlockAsphalt(boolean marked) {
        super(Material.ROCK, MapColor.BLACK);
        this.marked = marked;
        setSoundType(SoundType.STONE);
        if (marked) {
            setDefaultState(blockState.getBaseState().withProperty(AXIS, EnumFacing.Axis.Z));
        }
    }

    @Override
    protected BlockStateContainer createBlockState() {
        // The constructor's field is not set yet here: every asphalt block has the property, the plain one ignores it.
        return new BlockStateContainer(this, AXIS);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(AXIS, (meta & 1) == 1 ? EnumFacing.Axis.X : EnumFacing.Axis.Z);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return marked && state.getValue(AXIS) == EnumFacing.Axis.X ? 1 : 0;
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ,
                                            int meta, EntityLivingBase placer) {
        if (!marked) {
            return getDefaultState();
        }
        return getDefaultState().withProperty(AXIS, placer.getHorizontalFacing().getAxis());
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format("tile.ohmworks.asphalt.desc"));
    }
}
