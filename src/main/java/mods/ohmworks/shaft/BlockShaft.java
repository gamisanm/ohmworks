package mods.ohmworks.shaft;

import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.ModContent;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** An iron shaft. Turns along its axis; drawn by {@link mods.ohmworks.client.ShaftRenderer} so it can spin. */
@SuppressWarnings("deprecation")
public class BlockShaft extends Block {

    public static final PropertyEnum<EnumFacing.Axis> AXIS = PropertyEnum.create("axis", EnumFacing.Axis.class);
    private static final double MIN = 5 / 16D, MAX = 11 / 16D;
    private static final AxisAlignedBB[] BOXES = {
            new AxisAlignedBB(0, MIN, MIN, 1, MAX, MAX),
            new AxisAlignedBB(MIN, 0, MIN, MAX, 1, MAX),
            new AxisAlignedBB(MIN, MIN, 0, MAX, MAX, 1)};

    public BlockShaft() {
        super(Material.IRON);
        setSoundType(SoundType.METAL);
        setDefaultState(blockState.getBaseState().withProperty(AXIS, EnumFacing.Axis.Y));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, AXIS);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(AXIS).ordinal();
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(AXIS, EnumFacing.Axis.values()[meta % 3]);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY,
                                            float hitZ, int meta, EntityLivingBase placer) {
        // Placed against a shaft it continues that shaft's line; otherwise it points away from the clicked face.
        IBlockState against = world.getBlockState(pos.offset(facing.getOpposite()));
        EnumFacing.Axis axis = against.getBlock() == this ? against.getValue(AXIS) : facing.getAxis();
        return getDefaultState().withProperty(AXIS, axis);
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return BOXES[state.getValue(AXIS).ordinal()];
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

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Nullable
    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileShaft();
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        ShaftNet.changed(world);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileShaft && ((TileShaft) tile).getLink() != null) {
            unlink(world, (TileShaft) tile);
        }
        ShaftNet.changed(world);
        super.breakBlock(world, pos, state);
    }

    /** Takes the belt off both shafts and drops it. */
    public static void unlink(World world, TileShaft shaft) {
        BlockPos partner = shaft.getLink();
        shaft.setLink(null);
        if (partner != null) {
            TileEntity other = world.getTileEntity(partner);
            if (other instanceof TileShaft && shaft.getPos().equals(((TileShaft) other).getLink())) {
                ((TileShaft) other).setLink(null);
            }
        }
        if (!world.isRemote) {
            BlockPos pos = shaft.getPos();
            world.spawnEntity(new EntityItem(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    ModContent.stack("belt", 1)));
        }
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing side, float hitX, float hitY, float hitZ) {
        if (!player.getHeldItem(hand).isEmpty() || hand != EnumHand.MAIN_HAND) {
            return false;
        }
        if (!world.isRemote) {
            report(world, pos, player);
        }
        return true;
    }

    /** Tells the player what goes through the network at this block. */
    public static void report(World world, BlockPos pos, EntityPlayer player) {
        ShaftNet.Network network = ShaftNet.find(world, pos);
        if (network == null) {
            player.sendStatusMessage(new TextComponentTranslation("message.ohmworks.shaft_idle"), true);
        } else {
            player.sendStatusMessage(new TextComponentTranslation(network.supply < network.demand
                    ? "message.ohmworks.shaft_short" : "message.ohmworks.shaft",
                    network.supply, network.demand), true);
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format(getTranslationKey() + ".desc"));
    }
}
