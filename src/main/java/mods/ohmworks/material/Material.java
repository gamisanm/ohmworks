package mods.ohmworks.material;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import mods.ohmworks.Ohmworks;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/** A substance with its forms, as described in materials.json. */
public final class Material {

    public final String name;
    public final int color;
    /** Melting point in kelvin, 0 when it does not matter yet. */
    public final int melting;
    /** Forms this mod adds. */
    public final Set<Form> forms;
    /** Forms the game already has, such as iron ingots, by registry name. */
    public final Map<Form, String> vanilla;

    Material(String name, int color, int melting, Set<Form> forms, Map<Form, String> vanilla) {
        this.name = name;
        this.color = color;
        this.melting = melting;
        this.forms = forms.isEmpty() ? EnumSet.noneOf(Form.class) : EnumSet.copyOf(forms);
        this.vanilla = vanilla.isEmpty() ? new EnumMap<>(Form.class) : new EnumMap<>(vanilla);
    }

    public boolean has(Form form) {
        return forms.contains(form) || vanilla.containsKey(form);
    }

    /** forge:ingots/copper, forge:purified_ores/tin, forge:storage_blocks/steel. */
    public TagKey<Item> tag(Form form) {
        return TagKey.create(Registries.ITEM, new ResourceLocation("forge", form.tagFolder + "/" + name));
    }

    /** Registry name of the item with this form, ours or the game's; null when there is none. */
    public ResourceLocation id(Form form) {
        if (forms.contains(form)) {
            return new ResourceLocation(Ohmworks.MOD_ID, form.registryName(name));
        }
        String id = vanilla.get(form);
        return id == null ? null : new ResourceLocation(id);
    }

    /** Whichever item has this form, ours or the game's. */
    public ItemStack stack(Form form, int count) {
        ResourceLocation id = id(form);
        Item item = id == null ? null : ForgeRegistries.ITEMS.getValue(id);
        return item == null ? ItemStack.EMPTY : new ItemStack(item, count);
    }
}
