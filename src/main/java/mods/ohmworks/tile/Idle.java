package mods.ohmworks.tile;

import java.util.Locale;

/**
 * Why a machine stands still, for the line at the bottom of its window. {@link #NONE} when it works or has nothing to
 * tell. The text is {@code gui.ohmworks.idle.<name>}; {@link #NEEDS_FLUID} names the fluid.
 */
public enum Idle {
    NONE, NOT_FORMED, NO_POWER, NO_INPUT, NO_RECIPE, LOW_CLASS, OUTPUT_FULL, NO_FUEL, NEEDS_FLUID, NO_ROTATION,
    BUFFER_FULL, NO_WIND, NO_SKY, NO_FLOWING_WATER, NO_BELTS, NOTHING_TO_MOVE, WAITS_FOR_ITEMS, NO_MARKERS,
    QUARRY_DONE, NOTHING_TO_REPAIR, NO_CHIMNEY, NOTHING_TO_CLEAN, NO_TARGETS, NO_TOWER, CHARGING, DISRUPTED;

    public String translationKey() {
        return "gui.ohmworks.idle." + name().toLowerCase(Locale.ROOT);
    }
}
