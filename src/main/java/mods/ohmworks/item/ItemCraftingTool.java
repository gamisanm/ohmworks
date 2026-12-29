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

/** A hand tool used in the crafting grid, the forge hammer or the mortar: it stays, a little more worn each time. */
public class ItemCraftingTool extends Item {

    public ItemCraftingTool(int uses) {
        super(new Item.Properties().stacksTo(1).durability(uses - 1).setNoRepair());
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        ItemStack left = stack.copy();
        left.setCount(1);
        left.setDamageValue(stack.getDamageValue() + 1);
        return left.getDamageValue() > left.getMaxDamage() ? ItemStack.EMPTY : left;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc"));
    }
}
