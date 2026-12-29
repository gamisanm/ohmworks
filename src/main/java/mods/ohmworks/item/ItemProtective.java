package mods.ohmworks.item;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * A piece of the protective suit: mask, jacket, trousers, boots. Each piece worn stops a quarter of electric shocks,
 * chemical poisoning and radiation; the whole suit stops them all. See {@link mods.ohmworks.world.Hazards}.
 */
public class ItemProtective extends ArmorItem {

    public ItemProtective(ArmorItem.Type type) {
        super(Armor.PROTECTIVE, type, new Item.Properties());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.ohmworks.protective.desc"));
    }
}
