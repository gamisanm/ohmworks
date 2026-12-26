package mods.ohmworks.item;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** A zirconium tube of uranium pellets. Burns in a reactor for {@link #LIFE} ticks, then comes out depleted. */
public class ItemFuelRod extends Item {

    /** Twenty minutes of heat. */
    public static final int LIFE = 24000;

    public ItemFuelRod() {
        setMaxStackSize(1);
    }

    public static int burnt(ItemStack stack) {
        return stack.hasTagCompound() ? stack.getTagCompound().getInteger("Burnt") : 0;
    }

    /** One tick in the reactor. @return whether the rod is now spent */
    public static boolean burn(ItemStack stack) {
        if (!stack.hasTagCompound()) {
            stack.setTagCompound(new NBTTagCompound());
        }
        int burnt = burnt(stack) + 1;
        stack.getTagCompound().setInteger("Burnt", burnt);
        return burnt >= LIFE;
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return burnt(stack) > 0;
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        return burnt(stack) / (double) LIFE;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format(getTranslationKey() + ".desc", (LIFE - burnt(stack)) / 1200));
    }
}
