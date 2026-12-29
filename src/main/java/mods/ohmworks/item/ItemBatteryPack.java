package mods.ohmworks.item;

import java.util.List;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Worn on the back (chest slot), it charges the electric tools the player carries, {@link #RATE} units a tick in all.
 * It is charged like a battery, in a machine's charge slot. It does not protect.
 */
public class ItemBatteryPack extends ArmorItem implements Chargeable, TabFiller {

    public static final int CAPACITY = 400000;
    /** Units a tick it hands out, shared by all tools. */
    public static final int RATE = 256;
    private static final int EVERY = 10;

    public ItemBatteryPack() {
        super(Armor.BATTERY_PACK, ArmorItem.Type.CHESTPLATE, new Item.Properties().stacksTo(1).setNoRepair());
    }

    @Override
    public int capacity() {
        return CAPACITY;
    }

    @Override
    public void onArmorTick(ItemStack pack, Level level, Player player) {
        if (level.isClientSide || level.getGameTime() % EVERY != 0) {
            return;
        }
        int budget = Math.min(RATE * EVERY, ItemElectric.getEnergy(pack));
        for (int i = 0; i < player.getInventory().getContainerSize() && budget > 0; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack != pack && ItemElectric.isTool(stack)) {
                int given = ItemElectric.charge(stack, budget);
                budget -= given;
                ItemElectric.use(pack, given);
            }
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13F * ItemElectric.getEnergy(stack) / CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return ItemElectric.BAR_COLOR;
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public void fillTab(Consumer<ItemStack> output) {
        output.accept(new ItemStack(this));
        ItemStack full = new ItemStack(this);
        ItemElectric.charge(full, CAPACITY);
        output.accept(full);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(ItemElectric.energyLine(stack, CAPACITY));
        tooltip.add(Component.translatable(getDescriptionId() + ".desc"));
    }

    @Override
    public net.minecraftforge.common.capabilities.ICapabilityProvider initCapabilities(ItemStack stack,
            @javax.annotation.Nullable net.minecraft.nbt.CompoundTag nbt) {
        return new ItemEnergyCaps(stack, true);
    }
}
