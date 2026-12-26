package mods.ohmworks.item;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * A piece of the protective suit: mask, jacket, trousers, boots. Each piece worn stops a quarter of electric shocks,
 * chemical poisoning and radiation; the whole suit stops them all. See {@link mods.ohmworks.world.Hazards}.
 */
public class ItemProtective extends ItemArmor {

    public ItemProtective(ArmorMaterial material, EntityEquipmentSlot slot) {
        super(material, slot == EntityEquipmentSlot.LEGS ? 2 : 1, slot);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format("item.ohmworks.protective.desc"));
    }
}
