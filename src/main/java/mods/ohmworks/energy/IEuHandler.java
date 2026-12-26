package mods.ohmworks.energy;

import net.minecraft.util.EnumFacing;

/** A tile entity that takes part in the EU network. */
public interface IEuHandler {

    boolean acceptsFrom(EnumFacing side);

    boolean emitsTo(EnumFacing side);

    /** @return how much of {@code amount} was actually stored */
    int receiveEu(int amount);

    /**
     * Energy from the network, sent by a source of the given class. A handler that cannot take that class may
     * refuse it, and wear out from it.
     */
    default int receiveEu(int amount, PowerClass sent) {
        return receiveEu(amount);
    }

    /** Whether a cable is drawn as connected. Also called on the client. */
    default boolean connectsTo(EnumFacing side) {
        return acceptsFrom(side) || emitsTo(side);
    }
}
