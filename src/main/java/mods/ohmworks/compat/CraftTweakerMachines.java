package mods.ohmworks.compat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import crafttweaker.CraftTweakerAPI;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.item.IIngredient;
import crafttweaker.api.item.IItemStack;
import crafttweaker.api.liquid.ILiquidStack;
import crafttweaker.api.oredict.IOreDictEntry;
import mods.ohmworks.recipe.Recipe;
import mods.ohmworks.recipe.RecipeMap;
import mods.ohmworks.recipe.RecipeTweaks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;
import net.minecraftforge.oredict.OreIngredient;
import net.minecraftforge.fluids.FluidStack;
import stanhebben.zenscript.annotations.Optional;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

/**
 * CraftTweaker scripts change machine recipes through this class. The machine is named as in the recipe files
 * (crusher, press, ore_washer, ...), the id is the recipe's id within that machine.
 *
 * <pre>
 * mods.ohmworks.Machines.add("crusher", "gravel_to_sand", [&lt;minecraft:gravel&gt;], [&lt;minecraft:sand&gt;]);
 * mods.ohmworks.Machines.add("press", "my_plate", [&lt;ore:ingotIron&gt; * 2], [&lt;minecraft:iron_bars&gt; * 3], 16, 400);
 * mods.ohmworks.Machines.addAdvanced("ore_washer", "washed", [&lt;minecraft:gravel&gt;], [&lt;minecraft:flint&gt;, &lt;minecraft:clay_ball&gt;],
 *         [1.0, 0.25], [&lt;liquid:water&gt; * 1000], [], 4, 200, 1, 0);
 * mods.ohmworks.Machines.remove("crusher", "ore_copper");
 * mods.ohmworks.Machines.removeByOutput("crusher", &lt;minecraft:sand&gt;);
 * mods.ohmworks.Machines.removeAll("lathe");
 * </pre>
 */
@ZenRegister
@ZenClass("mods.ohmworks.Machines")
public final class CraftTweakerMachines {

    private CraftTweakerMachines() {}

    /** Energy per tick 0 means the machine's usual; ticks 0 means 200. */
    @ZenMethod
    public static void add(String machine, String id, IIngredient[] inputs, IItemStack[] outputs,
                           @Optional int eut, @Optional int ticks) {
        addAdvanced(machine, id, inputs, outputs, null, null, null, eut, ticks, 1, 0);
    }

    /** Chances go with the outputs one by one (missing ones are 1); tier 1 is class I; circuit 0 means none. */
    @ZenMethod
    public static void addAdvanced(String machine, String id, IIngredient[] inputs, IItemStack[] outputs,
                                   @Optional float[] chances, @Optional ILiquidStack[] fluidsIn,
                                   @Optional ILiquidStack[] fluidsOut, @Optional int eut, @Optional int ticks,
                                   @Optional(valueLong = 1) int tier, @Optional int circuit) {
        RecipeMap map = map(machine);
        if (map == null) {
            return;
        }
        List<Recipe.Input> in = new ArrayList<>();
        for (IIngredient input : inputs) {
            in.add(new Recipe.Input(ingredient(input), Math.max(1, input.getAmount())));
        }
        List<Recipe.Output> out = new ArrayList<>();
        for (int i = 0; i < outputs.length; i++) {
            float chance = chances != null && i < chances.length ? chances[i] : 1F;
            out.add(new Recipe.Output(stack(outputs[i]), chance));
        }
        Recipe recipe = new Recipe(id, in, fluids(fluidsIn), out, fluids(fluidsOut), eut > 0 ? eut : map.defaultEut,
                ticks > 0 ? ticks : 200, Math.max(1, tier), circuit);
        if (in.size() > map.itemInputs || out.size() > map.itemOutputs || recipe.fluidInputs.size() > map.fluidInputs
                || recipe.fluidOutputs.size() > map.fluidOutputs) {
            CraftTweakerAPI.logError("Ohmworks: " + machine + " takes " + map.itemInputs + " items and " + map.fluidInputs
                    + " fluids in, " + map.itemOutputs + " items and " + map.fluidOutputs + " fluids out; recipe " + id + " skipped");
            return;
        }
        RecipeTweaks.queue(() -> map.add(recipe));
        CraftTweakerAPI.logInfo("Ohmworks: " + machine + " recipe " + id + " will be added");
    }

    @ZenMethod
    public static void remove(String machine, String id) {
        RecipeMap map = map(machine);
        if (map != null) {
            RecipeTweaks.queue(() -> {
                if (!map.remove(id)) {
                    CraftTweakerAPI.logWarning("Ohmworks: " + machine + " has no recipe " + id);
                }
            });
        }
    }

    /** Removes every recipe of the machine that gives this item among its outputs. */
    @ZenMethod
    public static void removeByOutput(String machine, IItemStack output) {
        RecipeMap map = map(machine);
        if (map == null) {
            return;
        }
        ItemStack wanted = stack(output);
        RecipeTweaks.queue(() -> {
            for (Recipe recipe : map.list()) {
                for (Recipe.Output o : recipe.outputs) {
                    if (ItemStack.areItemsEqual(o.stack, wanted)) {
                        map.remove(recipe.id);
                        break;
                    }
                }
            }
        });
    }

    @ZenMethod
    public static void removeAll(String machine) {
        RecipeMap map = map(machine);
        if (map != null) {
            RecipeTweaks.queue(map::clear);
        }
    }

    private static RecipeMap map(String machine) {
        RecipeMap map = RecipeMap.ALL.get(machine);
        if (map == null) {
            CraftTweakerAPI.logError("Ohmworks: no machine named " + machine + ", known: " + RecipeMap.ALL.keySet());
        }
        return map;
    }

    // Only CraftTweaker's API is on the compile classpath (see dependencies.gradle), so its own converters are not used.

    private static ItemStack stack(IItemStack item) {
        ItemStack stack = ((ItemStack) item.getInternal()).copy();
        stack.setCount(Math.max(1, item.getAmount()));
        return stack;
    }

    private static Ingredient ingredient(IIngredient input) {
        if (input instanceof IOreDictEntry) {
            return new OreIngredient(((IOreDictEntry) input).getName());
        }
        List<ItemStack> stacks = new ArrayList<>();
        for (IItemStack item : input.getItems()) {
            ItemStack stack = ((ItemStack) item.getInternal()).copy();
            stack.setCount(1);
            stacks.add(stack);
        }
        return Ingredient.fromStacks(stacks.toArray(new ItemStack[0]));
    }

    private static List<FluidStack> fluids(ILiquidStack[] liquids) {
        if (liquids == null) {
            return Collections.emptyList();
        }
        List<FluidStack> list = new ArrayList<>();
        for (ILiquidStack liquid : liquids) {
            list.add(((FluidStack) liquid.getInternal()).copy());
        }
        return list;
    }
}
