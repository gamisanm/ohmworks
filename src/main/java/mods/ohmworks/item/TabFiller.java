package mods.ohmworks.item;

import java.util.function.Consumer;

import net.minecraft.world.item.ItemStack;

/** An item that shows more than its plain stack in the creative tab (charged, filled, numbered). */
public interface TabFiller {

    void fillTab(Consumer<ItemStack> output);
}
