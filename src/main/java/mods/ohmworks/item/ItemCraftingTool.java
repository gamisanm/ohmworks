package mods.ohmworks.item;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** A hand tool used in the crafting grid, the forge hammer or the mortar: it stays, a little more worn each time. */
public class ItemCraftingTool extends Item {

    public ItemCraftingTool(int uses) {
        setMaxStackSize(1);
        setMaxDamage(uses - 1);
        setNoRepair();
    }

    @Override
    public boolean hasContainerItem(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack getContainerItem(ItemStack stack) {
        ItemStack left = stack.copy();
        left.setCount(1);
        left.setItemDamage(stack.getItemDamage() + 1);
        return left.getItemDamage() > left.getMaxDamage() ? ItemStack.EMPTY : left;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format(getTranslationKey() + ".desc"));
    }
}
