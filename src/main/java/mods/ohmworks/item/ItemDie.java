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

/**
 * A wire-drawing die: lies in the wire mill's circuit slot like a programmed circuit. Its number picks the recipe: more
 * wire from an ingot, and the diamond die draws the hard metals at all. Each ingot drawn wears it a little.
 */
public class ItemDie extends Item {

    public static final int STEEL = 21;
    public static final int DIAMOND = 22;

    public final int number;

    public ItemDie(int number, int uses) {
        this.number = number;
        setMaxStackSize(1);
        setMaxDamage(uses);
    }

    public static String name(int number) {
        return number == DIAMOND ? "diamond_die" : "steel_die";
    }

    /** Wears the die by this many ingots. @return what is left of it, empty once worn through */
    public static ItemStack wear(ItemStack die, int ingots) {
        ItemStack left = die.copy();
        left.setItemDamage(left.getItemDamage() + ingots);
        return left.getItemDamage() >= left.getMaxDamage() ? ItemStack.EMPTY : left;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format(getTranslationKey() + ".desc"));
        tooltip.add(I18n.format("item.ohmworks.die.uses", stack.getMaxDamage() - stack.getItemDamage(), stack.getMaxDamage()));
    }
}
