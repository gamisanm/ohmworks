package mods.ohmworks.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * Client calls made from code both sides load. The JVM loads this class only when one of them runs,
 * which happens only on the client.
 */
public final class ClientHooks {

    private ClientHooks() {}

    /** Redraws the blocks around a position: cables and pipes there connect anew. */
    public static void redraw(BlockPos pos, int range) {
        Minecraft.getInstance().levelRenderer.setBlocksDirty(pos.getX() - range, pos.getY() - range, pos.getZ() - range,
                pos.getX() + range, pos.getY() + range, pos.getZ() + range);
    }
}
