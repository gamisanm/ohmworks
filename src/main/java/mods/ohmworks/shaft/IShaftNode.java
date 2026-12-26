package mods.ohmworks.shaft;

import net.minecraft.util.EnumFacing;

/** A block that rotation passes into or out of. */
public interface IShaftNode {

    /** Whether a shaft on this side is coupled to the block. */
    boolean shaftConnects(EnumFacing side);
}
