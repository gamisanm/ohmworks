package mods.ohmworks.item;

import net.minecraft.network.chat.Component;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * A wire-drawing die: lies in the wire mill's circuit slot like a programmed circuit. Its number picks the recipe: more
 * wire from an ingot, and the diamond die draws the hard metals at all. Each ingot drawn wears it a little.
 */
public class ItemDie extends Item {

    public static final int STEEL = 21;
    public static final int DIAMOND = 22;

    public final int number;

    public ItemDie(int number, int uses) {
        super(new Item.Properties().stacksTo(1).durability(uses));
        this.number = number;
    }

    public static String name(int number) {
        return number == DIAMOND ? "diamond_die" : "steel_die";
    }

    /** Wears the die by this many ingots. @return what is left of it, empty once worn through */
    public static ItemStack wear(ItemStack die, int ingots) {
        ItemStack left = die.copy();
        left.setDamageValue(left.getDamageValue() + ingots);
        return left.getDamageValue() >= left.getMaxDamage() ? ItemStack.EMPTY : left;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc"));
        tooltip.add(Component.translatable("item.ohmworks.die.uses", stack.getMaxDamage() - stack.getDamageValue(), stack.getMaxDamage()));
    }
}
