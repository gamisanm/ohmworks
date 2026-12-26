package mods.ohmworks.item;

import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.energy.PowerClass;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Goes into a distribution board and lets energy through up to its class; a higher class burns it instead. */
public class ItemFuse extends Item {

    public final PowerClass rating;

    public ItemFuse(PowerClass rating) {
        this.rating = rating;
        setMaxStackSize(16);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format("item.ohmworks.fuse.desc", I18n.format(rating.translationKey()), rating.limit));
    }
}
