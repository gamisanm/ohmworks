package mods.ohmworks.block;

import java.util.List;
import java.util.function.Supplier;

import javax.annotation.Nullable;

import mods.ohmworks.pipe.PipeNet;
import mods.ohmworks.pipe.TilePipe;
import mods.ohmworks.pipe.TilePipe.Link;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public class BlockPipe extends BlockConduit {

    private static final int RADIUS = 4;
    /** Clicks on the core closer than this to its middle mean the clicked side itself. */
    private static final double CENTER = 2 / 16D;

    /** Indexed by {@link EnumFacing#getIndex()}. */
    @SuppressWarnings("unchecked")
    private static final PropertyEnum<Link>[] SIDES = new PropertyEnum[6];

    static {
        for (EnumFacing side : EnumFacing.VALUES) {
            SIDES[side.getIndex()] = PropertyEnum.create(side.getName(), Link.class);
        }
    }

    private final Supplier<TilePipe> tile;

    public BlockPipe(Supplier<TilePipe> tile) {
        super(Material.IRON, RADIUS);
        this.tile = tile;
        setSoundType(SoundType.METAL);
        IBlockState state = blockState.getBaseState();
        for (PropertyEnum<Link> side : SIDES) {
            state = state.withProperty(side, Link.NONE);
        }
        setDefaultState(state);
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, SIDES);
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Nullable
    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return tile.get();
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TilePipe) {
            for (EnumFacing side : EnumFacing.VALUES) {
                state = state.withProperty(SIDES[side.getIndex()], ((TilePipe) te).getLink(world, side));
            }
        }
        return state;
    }

    @Override
    protected boolean connects(IBlockAccess world, BlockPos pos, EnumFacing side) {
        TileEntity te = world.getTileEntity(pos);
        return te instanceof TilePipe && ((TilePipe) te).getLink(world, side) != Link.NONE;
    }

    /**
     * The side a click was aimed at: the arm that was hit, or on the core the side towards the nearest edge.
     * This way a switched-off side can be reached even though its neighbour covers it.
     */
    public static EnumFacing clickedSide(EnumFacing face, float hitX, float hitY, float hitZ) {
        double x = hitX - 0.5;
        double y = hitY - 0.5;
        double z = hitZ - 0.5;
        if (largest(x, y, z) < RADIUS / 16D + 0.001) { // on the core: only the place on the face matters
            switch (face.getAxis()) {
                case X:
                    x = 0;
                    break;
                case Y:
                    y = 0;
                    break;
                default:
                    z = 0;
                    break;
            }
            if (largest(x, y, z) < CENTER) {
                return face;
            }
        }
        return EnumFacing.getFacingFromVector((float) x, (float) y, (float) z);
    }

    private static double largest(double x, double y, double z) {
        return Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z)));
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        PipeNet.topologyChanged(world);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        PipeNet.topologyChanged(world);
        super.breakBlock(world, pos, state);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format(getTranslationKey() + ".desc"));
        tooltip.add(I18n.format("tooltip.ohmworks.pipe"));
    }
}
