package mods.ohmworks.line;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.ModContent;
import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.energy.PowerClass;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * A power-line pylon head: a steel post with a porcelain insulator. Cables join it from the sides and below; line
 * wire joins it to other pylons up to {@link ItemLineWire#REACH} blocks away.
 */
@SuppressWarnings("deprecation")
public class BlockPylon extends Block {

    /** EU per tick a line carries: it never limits a substation. */
    public static final int LIMIT = 8192;
    /** The highest class the porcelain holds. */
    public static final PowerClass CLASS = PowerClass.IV;

    private static final AxisAlignedBB BOX = new AxisAlignedBB(3.5 / 16D, 0, 3.5 / 16D, 12.5 / 16D, 1, 12.5 / 16D);

    public BlockPylon() {
        super(Material.IRON);
        setSoundType(SoundType.METAL);
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return BOX;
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
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Nullable
    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TilePylon();
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        EnergyNet.topologyChanged(world);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TilePylon && !world.isRemote) {
            TilePylon pylon = (TilePylon) tile;
            for (BlockPos far : new ArrayList<>(pylon.getLinks())) {
                cut(world, pylon, far, true);
            }
        }
        EnergyNet.topologyChanged(world);
        super.breakBlock(world, pos, state);
    }

    /** Takes the wire between two pylons down; {@code drop} gives the wire back at the first one. */
    static void cut(World world, TilePylon pylon, BlockPos far, boolean drop) {
        pylon.removeLink(far);
        if (world.isBlockLoaded(far)) {
            TileEntity other = world.getTileEntity(far);
            if (other instanceof TilePylon) {
                ((TilePylon) other).removeLink(pylon.getPos());
            }
        }
        if (drop) {
            BlockPos pos = pylon.getPos();
            world.spawnEntity(new EntityItem(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    ModContent.stack("line_wire", ItemLineWire.wiresFor(pos, far))));
        }
    }

    /** Right-click with an empty hand: the lines from here and what they lose. */
    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing side, float hitX, float hitY, float hitZ) {
        if (!player.getHeldItem(hand).isEmpty() || hand != EnumHand.MAIN_HAND) {
            return false;
        }
        if (!world.isRemote) {
            TileEntity tile = world.getTileEntity(pos);
            if (tile instanceof TilePylon) {
                List<BlockPos> links = ((TilePylon) tile).getLinks();
                double length = 0;
                for (BlockPos link : links) {
                    length += Math.sqrt(pos.distanceSq(link));
                }
                PowerClass live = EnergyNet.liveClass(world, pos);
                player.sendStatusMessage(new TextComponentTranslation("message.ohmworks.pylon", links.size(),
                        TilePylon.MAX_LINKS, Math.round(length), ItemLineWire.reach(world, pos),
                        live == null ? new TextComponentTranslation("message.ohmworks.pylon_dead")
                                : new TextComponentTranslation(live.translationKey())), true);
            }
        }
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format(getTranslationKey() + ".desc"));
        tooltip.add(I18n.format("tooltip.ohmworks.pylon_class", I18n.format(CLASS.translationKey())));
    }
}
