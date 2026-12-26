package mods.ohmworks.material;

import java.util.Locale;

/** A shape a material can take. Each one becomes an item (or block) per material that has it. */
public enum Form {
    INGOT("ingot"),
    NUGGET("nugget"),
    DUST("dust"),
    DUST_SMALL("dustSmall"),
    PLATE("plate"),
    PLATE_DENSE("plateDense"),
    ROD("stick"),
    BOLT("bolt"),
    SCREW("screw"),
    RING("ring"),
    GEAR("gear"),
    GEAR_SMALL("gearSmall"),
    FOIL("foil"),
    WIRE("wire"),
    CRUSHED("crushed"),
    PURIFIED("crushedPurified"),
    BLOCK("block");

    /** Ore dictionary prefix, as other mods use it. */
    public final String oreName;
    /** As written in materials.json and in registry names. */
    public final String key;

    Form(String oreName) {
        this.oreName = oreName;
        this.key = name().toLowerCase(Locale.ROOT);
    }

    /** Registry name of this form of a material: ingot_copper, dust_small_tin, copper_block. */
    public String registryName(String material) {
        return this == BLOCK ? material + "_block" : key + "_" + material;
    }

    public static Form byKey(String key) {
        return valueOf(key.toUpperCase(Locale.ROOT));
    }
}
