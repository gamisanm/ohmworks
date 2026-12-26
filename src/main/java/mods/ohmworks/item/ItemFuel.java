package mods.ohmworks.item;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/** An item that burns in furnaces and boilers. */
public class ItemFuel extends Item {

    private final int burnTime;

    public ItemFuel(int burnTime) {
        this.burnTime = burnTime;
    }

    @Override
    public int getItemBurnTime(ItemStack stack) {
        return burnTime;
    }
}
