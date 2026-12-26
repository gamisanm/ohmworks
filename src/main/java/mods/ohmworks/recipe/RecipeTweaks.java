package mods.ohmworks.recipe;

import java.util.ArrayList;
import java.util.List;

import mods.ohmworks.Tags;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Changes to machine recipes asked for by other mods (CraftTweaker scripts). Scripts run before the mod reads its
 * recipe files, so the changes wait here and are applied right after, on top of the files.
 */
public final class RecipeTweaks {

    private static final Logger LOG = LogManager.getLogger(Tags.MOD_ID);
    private static final List<Runnable> QUEUE = new ArrayList<>();

    private RecipeTweaks() {}

    public static void queue(Runnable change) {
        QUEUE.add(change);
    }

    /** Called once the recipe files are loaded. */
    public static void apply() {
        for (Runnable change : QUEUE) {
            try {
                change.run();
            } catch (RuntimeException ex) {
                LOG.warn("Machine recipe change failed: {}", ex.getMessage());
            }
        }
        QUEUE.clear();
    }
}
