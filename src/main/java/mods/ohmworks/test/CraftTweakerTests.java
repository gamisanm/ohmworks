package mods.ohmworks.test;

import mods.ohmworks.Ohmworks;
import mods.ohmworks.recipe.Recipe;
import mods.ohmworks.recipe.RecipeMap;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * CraftTweaker scripts reach our machine recipes: run/scripts/ohmworks_test.zs adds a crusher recipe and removes the
 * cobblestone one. Development only, with CraftTweaker in the dev run.
 */
@GameTestHolder(Ohmworks.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CraftTweakerTests {

    private CraftTweakerTests() {}

    private static Recipe find(RecipeMap map, String id) {
        for (Recipe r : map.list()) {
            if (r.id.equals(id)) {
                return r;
            }
        }
        return null;
    }

    @GameTest(template = "test/empty")
    public static void crafttweakerRecipes(GameTestHelper helper) {
        if (!ModList.get().isLoaded("crafttweaker")) {
            helper.succeed();
            return;
        }
        Recipe added = find(RecipeMap.CRUSHER, "crafttweaker:emerald_test");
        helper.assertTrue(added != null, "the CraftTweaker crusher recipe is missing; crusher ids: " + RecipeMap.CRUSHER.list().size());
        helper.assertTrue(added.outputs.get(0).stack.getCount() == 3, "the CraftTweaker recipe makes " + added.outputs.get(0).stack);
        helper.assertTrue(find(RecipeMap.CRUSHER, "cobblestone") == null, "CraftTweaker did not remove the cobblestone recipe");
        helper.succeed();
    }
}
