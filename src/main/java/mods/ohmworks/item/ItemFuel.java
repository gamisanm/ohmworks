package mods.ohmworks.item;

import javax.annotation.Nullable;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** An item that burns in furnaces and boilers. */
public class ItemFuel extends Item {

    private final int burnTime;

    public ItemFuel(int burnTime) {
        super(new Item.Properties());
        this.burnTime = burnTime;
    }

    @Override
    public int getBurnTime(ItemStack stack, @Nullable net.minecraft.world.item.crafting.RecipeType<?> type) {
        return burnTime;
    }
}
