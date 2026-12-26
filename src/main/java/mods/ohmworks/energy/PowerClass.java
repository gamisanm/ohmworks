package mods.ohmworks.energy;

import java.util.Locale;

/**
 * Voltage classes of the grid, each five times the one before. A machine fed by a higher class than its own wears
 * out and breaks; a cable carrying a higher class than its own burns out.
 */
public enum PowerClass {
    I(40), II(200), III(1000), IV(5000), V(25000);

    /** The most EU per tick one source of this class sends. */
    public final int limit;

    PowerClass(int limit) {
        this.limit = limit;
    }

    /** The lowest class that carries this much per tick. */
    public static PowerClass of(int euPerTick) {
        for (PowerClass c : values()) {
            if (euPerTick <= c.limit) {
                return c;
            }
        }
        return V;
    }

    public boolean above(PowerClass other) {
        return ordinal() > other.ordinal();
    }

    /** Recipes count tiers from 1, which is class I. */
    public int tier() {
        return ordinal() + 1;
    }

    public String translationKey() {
        return "power_class.ohmworks." + name().toLowerCase(Locale.ROOT);
    }
}
