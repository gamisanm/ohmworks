package mods.ohmworks.tile;

import java.util.Locale;

/** What may pass through one side of a machine. The order is used in saves and in the GUI texture. */
public enum SideMode {
    BOTH, INPUT, OUTPUT, OFF;

    public boolean allowsInput() {
        return this == BOTH || this == INPUT;
    }

    public boolean allowsOutput() {
        return this == BOTH || this == OUTPUT;
    }

    public String translationKey() {
        return "side_mode.ohmworks." + name().toLowerCase(Locale.ROOT);
    }
}
