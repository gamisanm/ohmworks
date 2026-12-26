package mods.ohmworks.item;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * A programmed circuit: lies in a machine's circuit slot and is never used up. Its number, kept as metadata, picks
 * between recipes that take the same items. Right-click sets the next number, sneak-right-click the previous.
 */
public class ItemCircuit extends Item {

    public static final int MAX = 24;

    public ItemCircuit() {
        setHasSubtypes(true);
        setMaxDamage(0);
    }

    public static int number(ItemStack stack) {
        if (stack.getItem() instanceof ItemMold) {
            return ((ItemMold) stack.getItem()).number;
        }
        if (stack.getItem() instanceof ItemDie) {
            return ((ItemDie) stack.getItem()).number;
        }
        return stack.getItem() instanceof ItemCircuit ? Math.min(MAX, Math.max(1, stack.getMetadata())) : 0;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        int next = Math.floorMod(number(stack) - 1 + (player.isSneaking() ? -1 : 1), MAX) + 1;
        stack.setItemDamage(next);
        if (!world.isRemote) {
            player.sendStatusMessage(new TextComponentTranslation("message.ohmworks.circuit", next), true);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    public String getItemStackDisplayName(ItemStack stack) {
        return super.getItemStackDisplayName(stack) + " #" + number(stack);
    }

    @Override
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (isInCreativeTab(tab)) {
            items.add(new ItemStack(this, 1, 1));
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format(getTranslationKey() + ".desc1"));
        tooltip.add(I18n.format(getTranslationKey() + ".desc2"));
    }
}
