package mods.ohmworks.tile;

/** How a machine's inventory is divided. The groups follow each other: inputs, outputs, upgrades, charging. */
public final class Slots {

    public static final int UPGRADES = 4;

    public final int inputs;
    public final int outputs;
    public final int upgrades;
    public final int charging;
    /** 1 if the machine has a slot for a programmed circuit, last so older saves keep their slots. */
    public final int circuit;

    public Slots(int inputs, int outputs, int upgrades, int charging) {
        this(inputs, outputs, upgrades, charging, 0);
    }

    public Slots(int inputs, int outputs, int upgrades, int charging, int circuit) {
        this.inputs = inputs;
        this.outputs = outputs;
        this.upgrades = upgrades;
        this.charging = charging;
        this.circuit = circuit;
    }

    public int firstUpgrade() {
        return inputs + outputs;
    }

    public int firstCharging() {
        return firstUpgrade() + upgrades;
    }

    public int circuitSlot() {
        return firstCharging() + charging;
    }

    public int total() {
        return circuitSlot() + circuit;
    }

    public boolean isCircuit(int slot) {
        return circuit > 0 && slot == circuitSlot();
    }

    public boolean isInput(int slot) {
        return slot < inputs;
    }

    public boolean isOutput(int slot) {
        return slot >= inputs && slot < firstUpgrade();
    }

    public boolean isUpgrade(int slot) {
        return slot >= firstUpgrade() && slot < firstCharging();
    }
}
