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
 * KubeJS scripts reach our machine recipes: run/kubejs/server_scripts/ohmworks_test.js adds a crusher recipe and
 * removes the gravel one. Development only, with KubeJS in the dev run.
 */
@GameTestHolder(Ohmworks.MOD_ID)
@PrefixGameTestTemplate(false)
public final class KubeJsTests {

    private KubeJsTests() {}

    private static Recipe find(RecipeMap map, String id) {
        for (Recipe r : map.list()) {
            if (r.id.equals(id)) {
                return r;
            }
        }
        return null;
    }

    @GameTest(template = "test/empty")
    public static void kubejsRecipes(GameTestHelper helper) {
        if (!ModList.get().isLoaded("kubejs")) {
            helper.succeed();
            return;
        }
        Recipe added = find(RecipeMap.CRUSHER, "kubejs:diamond_test");
        helper.assertTrue(added != null, "the KubeJS crusher recipe is missing");
        helper.assertTrue(added.outputs.get(0).stack.getCount() == 2, "the KubeJS recipe makes " + added.outputs.get(0).stack);
        helper.assertTrue(find(RecipeMap.CRUSHER, "gravel") == null, "KubeJS did not remove the gravel recipe");
        helper.succeed();
    }
}
