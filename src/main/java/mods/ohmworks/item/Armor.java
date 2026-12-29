package mods.ohmworks.item;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

/** The armor materials: the protective suit and the battery pack. */
public record Armor(String name, int durability, int[] defense, int enchantment, SoundEvent sound) implements ArmorMaterial {

    /** Durability of each piece per point of the multiplier: boots, trousers, jacket, mask. */
    private static final int[] BASE = {13, 15, 16, 11};

    public static final Armor PROTECTIVE = new Armor("ohmworks:protective", 12, new int[] {1, 2, 3, 1}, 8,
            SoundEvents.ARMOR_EQUIP_LEATHER);
    public static final Armor BATTERY_PACK = new Armor("ohmworks:battery_pack", 0, new int[] {0, 0, 0, 0}, 0,
            SoundEvents.ARMOR_EQUIP_IRON);

    private static int index(ArmorItem.Type type) {
        switch (type) {
            case BOOTS: return 0;
            case LEGGINGS: return 1;
            case CHESTPLATE: return 2;
            default: return 3;
        }
    }

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        return BASE[index(type)] * durability;
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return defense[index(type)];
    }

    @Override
    public int getEnchantmentValue() {
        return enchantment;
    }

    @Override
    public SoundEvent getEquipSound() {
        return sound;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.EMPTY;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public float getToughness() {
        return 0;
    }

    @Override
    public float getKnockbackResistance() {
        return 0;
    }
}
