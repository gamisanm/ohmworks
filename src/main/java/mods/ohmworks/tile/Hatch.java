package mods.ohmworks.tile;

import javax.annotation.Nullable;

import mods.ohmworks.energy.PowerClass;

/** What a block in the wall of a multiblock does for its controller. */
public enum Hatch {
    /** The old universal port: everything, following the controller's side settings. */
    PORT("machine_port", null),
    ITEM_IN("input_bus", null),
    ITEM_OUT("output_bus", null),
    FLUID_IN("input_hatch", null),
    FLUID_OUT("output_hatch", null),
    /** Energy in, up to its class. The best one sets the class of the whole multiblock. */
    ENERGY_II("energy_input_ii", PowerClass.II),
    ENERGY_III("energy_input_iii", PowerClass.III),
    ENERGY_IV("energy_input_iv", PowerClass.IV),
    ENERGY_V("energy_input_v", PowerClass.V),
    /** Energy out of a generator. */
    ENERGY_OUT("energy_output", null),
    /** Rotation out of a steam engine onto a shaft. */
    SHAFT("shaft_output", null);

    public final String block;
    /** For energy inputs: the highest class it takes. */
    @Nullable
    public final PowerClass powerClass;

    Hatch(String block, @Nullable PowerClass powerClass) {
        this.block = block;
        this.powerClass = powerClass;
    }

    public boolean energyIn() {
        return powerClass != null;
    }
}
