package mods.ohmworks.item;

import net.minecraft.network.chat.Component;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A zirconium tube of uranium pellets. Burns in a reactor for {@link #LIFE} ticks, then comes out depleted. */
public class ItemFuelRod extends Item {

    /** Twenty minutes of heat. */
    public static final int LIFE = 24000;

    public ItemFuelRod() {
        super(new Item.Properties().stacksTo(1));
    }

    public static int burnt(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getInt("Burnt") : 0;
    }

    /** One tick in the reactor. @return whether the rod is now spent */
    public static boolean burn(ItemStack stack) {
        int burnt = burnt(stack) + 1;
        stack.getOrCreateTag().putInt("Burnt", burnt);
        return burnt >= LIFE;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return burnt(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13F * (LIFE - burnt(stack)) / LIFE);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc", (LIFE - burnt(stack)) / 1200));
    }
}
