package mods.ohmworks.recipe;

import mods.ohmworks.Ohmworks;

import java.util.ArrayList;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Changes to machine recipes asked for by other mods (CraftTweaker scripts). They are kept and applied on top of
 * the recipes each time {@link RecipeLoader} fills the machines.
 */
public final class RecipeTweaks {

    private static final Logger LOG = LogManager.getLogger(Ohmworks.MOD_ID);
    private static final List<Runnable> QUEUE = new ArrayList<>();

    private RecipeTweaks() {}

    public static void queue(Runnable change) {
        QUEUE.add(change);
    }

    /** Called each time the machines' recipes are filled. */
    public static void apply() {
        for (Runnable change : QUEUE) {
            try {
                change.run();
            } catch (RuntimeException ex) {
                LOG.warn("Machine recipe change failed: {}", ex.getMessage());
            }
        }
    }
}
