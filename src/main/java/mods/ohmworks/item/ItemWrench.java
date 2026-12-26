package mods.ohmworks.item;

import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.block.BlockConduit;
import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.block.BlockPipe;
import mods.ohmworks.block.BlockPort;
import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.pipe.TilePipe;
import mods.ohmworks.tile.SideMode;
import mods.ohmworks.tile.TileEnergy;
import mods.ohmworks.tile.TilePort;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Sets up the sides of pipes and multiblock ports. Machines it either turns or sets up, sneak-right-click in
 * the air switches between the two. Sneak-right-click on any of these blocks picks it up.
 */
public class ItemWrench extends Item {

    private static final String SIDES_TAG = "Sides";

    public ItemWrench() {
        setMaxStackSize(1);
    }

    private static boolean setsSides(ItemStack stack) {
        return stack.hasTagCompound() && stack.getTagCompound().getBoolean(SIDES_TAG);
    }

    private static String modeKey(ItemStack stack) {
        return "wrench_mode.ohmworks." + (setsSides(stack) ? "sides" : "turn");
    }

    @Override
    public EnumActionResult onItemUseFirst(EntityPlayer player, World world, BlockPos pos, EnumFacing side,
                                           float hitX, float hitY, float hitZ, EnumHand hand) {
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        ItemStack wrench = player.getHeldItem(hand);
        boolean known = block instanceof BlockMachine || block instanceof BlockPort || block instanceof BlockConduit;
        if (!known || !player.canPlayerEdit(pos, side, wrench) || !world.isBlockModifiable(player, pos)) {
            return EnumActionResult.PASS;
        }
        if (world.isRemote) {
            return EnumActionResult.SUCCESS; // the click is sent to the server all the same
        }
        TileEntity tile = world.getTileEntity(pos);
        if (player.isSneaking()) {
            block.dropBlockAsItem(world, pos, state, 0);
            world.setBlockToAir(pos);
        } else if (block instanceof BlockPipe && tile instanceof TilePipe) {
            EnumFacing aimed = BlockPipe.clickedSide(side, hitX, hitY, hitZ);
            TilePipe.Mode mode = ((TilePipe) tile).cycle(aimed);
            String key = world.getTileEntity(pos.offset(aimed)) instanceof TilePipe && mode != TilePipe.Mode.OFF
                    ? "pipe_mode.ohmworks.joined" : mode.translationKey();
            tell(player, "message.ohmworks.side", "side.ohmworks." + aimed.getName(), key);
        } else if (tile instanceof TilePort) {
            TileEnergy machine = ((TilePort) tile).getController();
            if (machine == null) {
                tell(player, "message.ohmworks.port_idle");
            } else {
                setUp(player, machine, side);
            }
        } else if (tile instanceof TileEnergy) {
            if (setsSides(wrench)) {
                setUp(player, (TileEnergy) tile, side);
            } else {
                EnumFacing facing =
                        side.getAxis().isHorizontal() ? side : state.getValue(BlockMachine.FACING).rotateY();
                world.setBlockState(pos, state.withProperty(BlockMachine.FACING, facing));
                EnergyNet.topologyChanged(world);
            }
        }
        return EnumActionResult.SUCCESS;
    }

    private static void setUp(EntityPlayer player, TileEnergy machine, EnumFacing side) {
        SideMode mode = machine.cycleSide(side);
        tell(player, "message.ohmworks.side_hint", machine.relative(side).translationKey(), mode.translationKey(),
                machine.sideHint(mode));
    }

    /** Shows a line above the hotbar. The arguments are translated on the client. */
    private static void tell(EntityPlayer player, String key, String... arguments) {
        Object[] texts = new Object[arguments.length];
        for (int i = 0; i < arguments.length; i++) {
            texts[i] = new TextComponentTranslation(arguments[i]);
        }
        player.sendStatusMessage(new TextComponentTranslation(key, texts), true);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (!player.isSneaking()) {
            return new ActionResult<>(EnumActionResult.PASS, stack);
        }
        if (!world.isRemote) {
            boolean sides = !setsSides(stack);
            if (!stack.hasTagCompound()) {
                stack.setTagCompound(new NBTTagCompound());
            }
            stack.getTagCompound().setBoolean(SIDES_TAG, sides);
            tell(player, "message.ohmworks.wrench", modeKey(stack));
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format("message.ohmworks.wrench", I18n.format(modeKey(stack))));
        for (int line = 1; line <= 3; line++) {
            tooltip.add(I18n.format(getTranslationKey() + ".desc" + line));
        }
    }
}
