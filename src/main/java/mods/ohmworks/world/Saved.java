package mods.ohmworks.world;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.DimensionDataStorage;

/** Where the mod keeps its data about the world: with the overworld, whichever dimension asks. */
final class Saved {

    private Saved() {}

    static DimensionDataStorage overworld(Level level) {
        MinecraftServer server = level.getServer();
        if (server == null) {
            throw new IllegalStateException("world data asked for on the client");
        }
        return server.overworld().getDataStorage();
    }
}
