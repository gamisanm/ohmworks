package mods.ohmworks.tile;

/**
 * A replaceable part of a machine. Every machine has a winding, which burns under a too high voltage class and under
 * speed upgrades; most also have a working part that wears out simply by working. A part at zero stops the machine
 * until it is replaced with the matching spare.
 */
public enum Part {
    /** Every machine. Burns from overloads and speed upgrades; when worn the machine draws more energy. */
    WINDING("winding"),
    /** Crushers, presses, mills, washers, centrifuges, generators. When worn the machine works slower. */
    DRIVE("drive"),
    /** Furnaces, the alloy smelter and the blast furnace. When worn the machine works slower. */
    HEATER("heater"),
    /** The electrolyzer. When worn it works slower. */
    ELECTRODES("electrodes"),
    /** Boilers. Wear with work, and fast when heated without water. When worn the boiler makes less steam. */
    TUBES("tubes"),
    /** Turbines. Wear with work; worn, the rotor turns only to three quarters. */
    BLADES("blades"),
    /** The reactor vessel. Wears only from overheating; when gone the reactor stops until it is replaced. */
    VESSEL("vessel"),
    /** The clean room's air filters. Clog with work and with the dust they catch; the dirtier, the more dust stays in. */
    FILTERS("filters"),
    /** The tokamak's divertor, the floor the plasma's exhaust strikes. Wears with the burn and fast at each disruption. */
    DIVERTOR("divertor");

    public final String name;

    Part(String name) {
        this.name = name;
    }

    public String translationKey() {
        return "part.ohmworks." + name;
    }

    /** Registry name of the spare that replaces this part. */
    public String spare() {
        return "spare_" + name;
    }
}
