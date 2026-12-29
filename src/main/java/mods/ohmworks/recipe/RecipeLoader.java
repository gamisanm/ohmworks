package mods.ohmworks.recipe;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import mods.ohmworks.Ohmworks;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraftforge.client.event.RecipesUpdatedEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Fills the {@link RecipeMap}s from the game's recipes ({@link MachineRecipe}): when a server has started, after every
 * /reload, and on a client when a server sends its recipes. Changes from CraftTweaker scripts
 * ({@link RecipeTweaks}) go on top each time.
 * <p>
 * The 1.12 config files (config/ohmworks/recipes) are gone: data packs, KubeJS and CraftTweaker do that now.
 */
@Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID)
public final class RecipeLoader {

    private static final Logger LOG = LogManager.getLogger(Ohmworks.MOD_ID);

    /** What the last load skipped, for the log and for tests. */
    public static List<String> problems = new ArrayList<>();

    /** The recipes and registries the maps were last filled from; the electric furnace smelts by them. */
    @Nullable
    static RecipeManager manager;
    @Nullable
    static RegistryAccess access;

    private RecipeLoader() {}

    /** Refills every machine's recipes from the game's. @return problems found, one line each */
    public static List<String> load(RecipeManager recipes, RegistryAccess registries) {
        manager = recipes;
        access = registries;
        List<String> found = new ArrayList<>();
        for (RecipeMap map : RecipeMap.ALL.values()) {
            map.clear();
            if (map.type == null) {
                continue;
            }
            for (MachineRecipe recipe : recipes.getAllRecipesFor(map.type)) {
                try {
                    map.add(recipe.recipe());
                } catch (RuntimeException e) {
                    found.add(recipe.getId() + ": " + e.getMessage());
                }
            }
        }
        RecipeMap.forgetSmelting();
        RecipeTweaks.apply();
        problems = found;
        for (String problem : found) {
            LOG.warn("Machine recipe skipped: {}", problem);
        }
        return found;
    }

    @SubscribeEvent
    public static void serverStarted(ServerStartedEvent event) {
        load(event.getServer().getRecipeManager(), event.getServer().registryAccess());
    }

    /** After /reload; also when one player joins, which changes nothing but costs little. */
    @SubscribeEvent
    public static void datapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            load(event.getPlayerList().getServer().getRecipeManager(), event.getPlayerList().getServer().registryAccess());
        }
    }

    /** On a client connected to another server, which has its own recipes. */
    @Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID, value = net.minecraftforge.api.distmarker.Dist.CLIENT)
    public static final class Client {
        private Client() {}

        @SubscribeEvent
        public static void recipesUpdated(RecipesUpdatedEvent event) {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.getSingleplayerServer() == null && mc.level != null) {
                load(event.getRecipeManager(), mc.level.registryAccess());
            }
        }
    }
}
