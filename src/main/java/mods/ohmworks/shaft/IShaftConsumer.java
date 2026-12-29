package mods.ohmworks.shaft;

/** Takes rotation from the shaft network: machines of the workshop and the dynamo. */
public interface IShaftConsumer extends IShaftNode {

    /** How much rotation it would take this tick, in RU. */
    int shaftDemand();

    /** Its share of what the network had. */
    void shaftReceive(int amount);
}
