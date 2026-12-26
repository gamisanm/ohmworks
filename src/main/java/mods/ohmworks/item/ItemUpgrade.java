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

/** Goes into one of the four upgrade slots of a machine. Effects of the same kind multiply. */
public class ItemUpgrade extends Item {

    public enum Type {
        SPEED, EFFICIENCY, CAPACITY, EJECTOR
    }

    /** Duration multiplier of one speed upgrade. */
    public static final double SPEED = 0.7;
    /** Energy per tick multiplier of one speed upgrade. */
    public static final double SPEED_COST = 1.6;
    /** Energy per tick multiplier of one efficiency upgrade. */
    public static final double EFFICIENCY = 0.8;
    public static final int EXTRA_CAPACITY = 10000;

    public final Type type;

    public ItemUpgrade(Type type) {
        this.type = type;
        setMaxStackSize(16);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format(getTranslationKey() + ".desc"));
    }
}
