package mods.ohmworks.item;

import java.util.function.BiConsumer;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;

/** Ordinary bronze and steel tools. */
public final class MetalTools {

    /** Like iron, but lasts longer. */
    public static final Tier BRONZE = new Metal(400, 6F, 2F, 14, "ingots/bronze");
    /** Between iron and diamond. */
    public static final Tier STEEL = new Metal(1000, 7F, 2.5F, 10, "ingots/steel");

    private MetalTools() {}

    private record Metal(int uses, float speed, float damage, int enchantment, String repair) implements Tier {
        @Override
        public int getUses() {
            return uses;
        }

        @Override
        public float getSpeed() {
            return speed;
        }

        @Override
        public float getAttackDamageBonus() {
            return damage;
        }

        @Override
        public int getLevel() {
            return 2;
        }

        @Override
        public int getEnchantmentValue() {
            return enchantment;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(TagKey.create(Registries.ITEM, new ResourceLocation("forge", repair)));
        }
    }

    public static void create(String metal, Tier tier, BiConsumer<String, Item> register) {
        register.accept(metal + "_pickaxe", new PickaxeItem(tier, 1, -2.8F, new Item.Properties()));
        register.accept(metal + "_axe", new AxeItem(tier, 6F, -3.1F, new Item.Properties()));
        register.accept(metal + "_shovel", new ShovelItem(tier, 1.5F, -3F, new Item.Properties()));
        register.accept(metal + "_sword", new SwordItem(tier, 3, -2.4F, new Item.Properties()));
        register.accept(metal + "_hoe", new HoeItem(tier, -2, -1F, new Item.Properties()));
    }
}
