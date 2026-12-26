package mods.ohmworks.line;

import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.energy.PowerClass;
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

/** Steel-cored aluminium wire. Right-click two pylons to string it between them; one coil per 8 blocks. */
public class ItemLineWire extends Item {

    public static final int REACH = 32;
    public static final int BLOCKS_PER_COIL = 8;

    /** A span over this many blocks earns the long-span advancement. */
    public static final int LONG_SPAN = 64;

    /** How far wire from this pylon reaches: {@link #REACH}, more on a tall mast. */
    public static int reach(World world, BlockPos pylon) {
        return REACH + BlockMast.REACH_PER_SECTION * BlockMast.sectionsUnder(world, pylon);
    }

    /** The longest span between these two pylons: the lower of them limits it. */
    public static int reach(World world, BlockPos a, BlockPos b) {
        return Math.min(reach(world, a), reach(world, b));
    }

    /** Coils of wire a span of this length takes. */
    public static int wiresFor(BlockPos a, BlockPos b) {
        return Math.max(1, (int) Math.ceil(Math.sqrt(a.distanceSq(b)) / BLOCKS_PER_COIL));
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing,
                                      float hitX, float hitY, float hitZ) {
        TileEntity tile = world.getTileEntity(pos);
        if (!(tile instanceof TilePylon)) {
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
            player.sendStatusMessage(new TextComponentTranslation("message.ohmworks.line_first"), true);
            return EnumActionResult.SUCCESS;
        }
        BlockPos first = BlockPos.fromLong(tag.getLong("First"));
        boolean sameWorld = tag.getInteger("Dim") == world.provider.getDimension();
        stack.setTagCompound(null);
        String problem = sameWorld ? check(world, first, pos) : "message.ohmworks.line_far";
        int needed = wiresFor(first, pos);
        if (problem == null && !player.capabilities.isCreativeMode && stack.getCount() < needed) {
            player.sendStatusMessage(new TextComponentTranslation("message.ohmworks.line_short", needed), true);
            return EnumActionResult.FAIL;
        }
        if (problem != null) {
            player.sendStatusMessage(new TextComponentTranslation(problem, reach(world, first, pos)), true);
            return EnumActionResult.FAIL;
        }
        link(world, first, pos);
        if (!player.capabilities.isCreativeMode) {
            stack.shrink(needed);
        }
        player.sendStatusMessage(new TextComponentTranslation("message.ohmworks.line_done", needed), true);
        if (first.distanceSq(pos) > LONG_SPAN * LONG_SPAN && player instanceof net.minecraft.entity.player.EntityPlayerMP) {
            mods.ohmworks.guide.FormedTrigger.INSTANCE.trigger((net.minecraft.entity.player.EntityPlayerMP) player,
                    new net.minecraft.util.ResourceLocation("ohmworks", "long_span"));
        }
        return EnumActionResult.SUCCESS;
    }

    /** Strings a wire between two pylons; for tests too. */
    public static void link(World world, BlockPos a, BlockPos b) {
        ((TilePylon) world.getTileEntity(a)).addLink(b);
        ((TilePylon) world.getTileEntity(b)).addLink(a);
    }

    /** @return why the wire cannot go between these pylons, or null */
    @Nullable
    public static String check(World world, BlockPos a, BlockPos b) {
        TileEntity first = world.getTileEntity(a);
        TileEntity second = world.getTileEntity(b);
        if (!(first instanceof TilePylon) || !(second instanceof TilePylon) || a.equals(b)) {
            return "message.ohmworks.line_pylons";
        }
        if (((TilePylon) first).isLinked(b)) {
            return "message.ohmworks.line_already";
        }
        if (((TilePylon) first).isFull() || ((TilePylon) second).isFull()) {
            return "message.ohmworks.line_full";
        }
        int reach = reach(world, a, b);
        if (a.distanceSq(b) > reach * reach) {
            return "message.ohmworks.line_far";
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
        tooltip.add(I18n.format(getTranslationKey() + ".desc", REACH, BLOCKS_PER_COIL));
        tooltip.add(I18n.format("tooltip.ohmworks.line_mast", BlockMast.REACH_PER_SECTION, REACH + BlockMast.REACH_PER_SECTION * BlockMast.MAX_SECTIONS));
        for (PowerClass c : new PowerClass[] {PowerClass.I, PowerClass.II, PowerClass.III, PowerClass.IV}) {
            tooltip.add(I18n.format("tooltip.ohmworks.line_loss", I18n.format(c.translationKey()),
                    EnergyNet.lineLoss(100, c) / 10.0));
        }
    }
}
