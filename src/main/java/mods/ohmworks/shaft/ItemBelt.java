package mods.ohmworks.shaft;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * A leather belt between two parallel shafts up to {@link #REACH} blocks apart. Click the first shaft, then the
 * second; the belt is used up when it is put on. Breaking either shaft drops it again.
 */
public class ItemBelt extends Item {

    public static final int REACH = 8;

    public ItemBelt() {
        setMaxStackSize(16);
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing,
                                      float hitX, float hitY, float hitZ) {
        TileEntity tile = world.getTileEntity(pos);
        if (!(tile instanceof TileShaft)) {
            return EnumActionResult.PASS;
        }
        if (world.isRemote) {
            return EnumActionResult.SUCCESS;
        }
        ItemStack stack = player.getHeldItem(hand);
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.hasKey("First")) {
            NBTTagCompound first = new NBTTagCompound();
            first.setLong("First", pos.toLong());
            first.setInteger("Dim", world.provider.getDimension());
            stack.setTagCompound(first);
            player.sendStatusMessage(new TextComponentTranslation("message.ohmworks.belt_first"), true);
            return EnumActionResult.SUCCESS;
        }
        BlockPos first = BlockPos.fromLong(tag.getLong("First"));
        boolean sameWorld = tag.getInteger("Dim") == world.provider.getDimension();
        stack.setTagCompound(null);
        String problem = sameWorld ? check(world, first, pos) : "message.ohmworks.belt_far";
        if (problem != null) {
            player.sendStatusMessage(new TextComponentTranslation(problem), true);
            return EnumActionResult.FAIL;
        }
        TileShaft a = (TileShaft) world.getTileEntity(first);
        TileShaft b = (TileShaft) tile;
        a.setLink(pos);
        b.setLink(first);
        if (!player.capabilities.isCreativeMode) {
            stack.shrink(1);
        }
        player.sendStatusMessage(new TextComponentTranslation("message.ohmworks.belt_done"), true);
        return EnumActionResult.SUCCESS;
    }

    /** @return why the belt cannot go between these shafts, or null */
    @Nullable
    public static String check(World world, BlockPos a, BlockPos b) {
        TileEntity first = world.getTileEntity(a);
        TileEntity second = world.getTileEntity(b);
        if (!(first instanceof TileShaft) || !(second instanceof TileShaft) || a.equals(b)) {
            return "message.ohmworks.belt_shafts";
        }
        if (((TileShaft) first).getLink() != null || ((TileShaft) second).getLink() != null) {
            return "message.ohmworks.belt_taken";
        }
        EnumFacing.Axis axis = world.getBlockState(a).getValue(BlockShaft.AXIS);
        if (world.getBlockState(b).getValue(BlockShaft.AXIS) != axis) {
            return "message.ohmworks.belt_parallel";
        }
        BlockPos d = b.subtract(a);
        int along = axis == EnumFacing.Axis.X ? d.getX() : axis == EnumFacing.Axis.Y ? d.getY() : d.getZ();
        if (along != 0) {
            return "message.ohmworks.belt_parallel";
        }
        if (Math.abs(d.getX()) + Math.abs(d.getY()) + Math.abs(d.getZ()) > REACH * 2
                || Math.max(Math.abs(d.getX()), Math.max(Math.abs(d.getY()), Math.abs(d.getZ()))) > REACH) {
            return "message.ohmworks.belt_far";
        }
        return null;
    }

    @Override
    public boolean hasEffect(ItemStack stack) {
        return stack.hasTagCompound() && stack.getTagCompound().hasKey("First");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format(getTranslationKey() + ".desc", REACH));
    }
}
