package mods.ohmworks.item;

import java.util.function.BiConsumer;

import net.minecraft.item.Item;
import net.minecraft.item.Item.ToolMaterial;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraftforge.common.util.EnumHelper;

/** Ordinary bronze and steel tools. */
public final class MetalTools {

    /** Like iron, but lasts longer. */
    public static final ToolMaterial BRONZE = EnumHelper.addToolMaterial("OHMWORKS_BRONZE", 2, 400, 6F, 2F, 14);
    /** Between iron and diamond. */
    public static final ToolMaterial STEEL = EnumHelper.addToolMaterial("OHMWORKS_STEEL", 2, 1000, 7F, 2.5F, 10);

    private MetalTools() {}

    /** The vanilla constructors are protected. */
    private static class Pickaxe extends ItemPickaxe {
        Pickaxe(ToolMaterial material) {
            super(material);
        }
    }

    private static class Axe extends ItemAxe {
        Axe(ToolMaterial material) {
            super(material, 8F, -3.1F);
        }
    }

    public static void create(String metal, ToolMaterial material, BiConsumer<String, Item> register) {
        register.accept(metal + "_pickaxe", new Pickaxe(material));
        register.accept(metal + "_axe", new Axe(material));
        register.accept(metal + "_shovel", new ItemSpade(material));
        register.accept(metal + "_sword", new ItemSword(material));
        register.accept(metal + "_hoe", new ItemHoe(material));
    }

    /** Lets the tools be repaired on an anvil. */
    public static void setRepairItems(ItemStack bronze, ItemStack steel) {
        BRONZE.setRepairItem(bronze);
        STEEL.setRepairItem(steel);
    }
}
