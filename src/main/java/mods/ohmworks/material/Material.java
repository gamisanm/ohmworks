package mods.ohmworks.material;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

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

    /** ingotCopper, crushedPurifiedTin, blockSteel. */
    public String oreName(Form form) {
        return form.oreName + camel(name);
    }

    /** wrought_iron -> WroughtIron. */
    public static String camel(String name) {
        StringBuilder out = new StringBuilder();
        for (String word : name.split("_")) {
            if (!word.isEmpty()) {
                out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
        }
        return out.toString();
    }

    /** Whichever item has this form, ours or the game's. */
    public ItemStack stack(Form form, int count) {
        for (ItemStack stack : OreDictionary.getOres(oreName(form), false)) {
            ItemStack copy = stack.copy();
            copy.setCount(count);
            if (copy.getItemDamage() == OreDictionary.WILDCARD_VALUE) {
                copy.setItemDamage(0);
            }
            return copy;
        }
        return ItemStack.EMPTY;
    }
}
