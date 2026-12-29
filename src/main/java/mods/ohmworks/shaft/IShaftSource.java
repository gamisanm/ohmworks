package mods.ohmworks.shaft;

/** Turns the shaft network: the steam engine. */
public interface IShaftSource {

    /** How much rotation it can give this tick, in RU. */
    int shaftSupply();

    /** What the network actually took; a source spends fuel or steam only for this. */
    void shaftUse(int amount);
}
