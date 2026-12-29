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
        super(new Item.Properties().stacksTo(16));
        this.type = type;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc"));
    }
}
