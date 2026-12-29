package mods.ohmworks.material;

import java.util.Locale;

/** A shape a material can take. Each one becomes an item (or block) per material that has it. */
public enum Form {
    INGOT("ingots"),
    NUGGET("nuggets"),
    DUST("dusts"),
    DUST_SMALL("small_dusts"),
    PLATE("plates"),
    PLATE_DENSE("dense_plates"),
    ROD("rods"),
    BOLT("bolts"),
    SCREW("screws"),
    RING("rings"),
    GEAR("gears"),
    GEAR_SMALL("small_gears"),
    FOIL("foils"),
    WIRE("wires"),
    CRUSHED("crushed_ores"),
    PURIFIED("purified_ores"),
    BLOCK("storage_blocks");

    /** Forge tag folder, as other mods use it: forge:ingots/copper. */
    public final String tagFolder;
    /** As written in materials.json and in registry names. */
    public final String key;

    Form(String tagFolder) {
        this.tagFolder = tagFolder;
        this.key = name().toLowerCase(Locale.ROOT);
    }

    /** Registry name of this form of a material: ingot_tin, dust_small_tin, tin_block. */
    public String registryName(String material) {
        return this == BLOCK ? material + "_block" : key + "_" + material;
    }

    public static Form byKey(String key) {
        return valueOf(key.toUpperCase(Locale.ROOT));
    }
}
