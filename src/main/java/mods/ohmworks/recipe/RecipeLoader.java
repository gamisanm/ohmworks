package mods.ohmworks.recipe;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import mods.ohmworks.Tags;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.OreIngredient;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Reads machine recipes. The mod's own come from assets/ohmworks/machine_recipes/&lt;machine&gt;.json (written by
 * tools/gen_assets.py); a pack can then change them in config/ohmworks/recipes/&lt;machine&gt;.json.
 *
 * <p>A recipe: {"id": "ore_copper", "in": ["oreCopper"], "out": ["2x crushedCopper", {"item": "dustGold",
 * "chance": 0.25}], "fluids_in": ["500x water"], "eut": 2, "ticks": 300, "tier": 1, "circuit": 0}. An item is an ore
 * dictionary name or modid:item, optionally with @meta. As an output an ore dictionary name gives this mod's item
 * when it has one. A config file holds {"remove": ["ids"], "remove_all": false, "add": [recipes]}.
 */
public final class RecipeLoader {

    private static final Logger LOG = LogManager.getLogger(Tags.MOD_ID);
    private static final Pattern AMOUNT = Pattern.compile("^(\\d+)\\s*x\\s+(.+)$");
    private static final String GUIDE = "Each file here is named after a machine (crusher.json, press.json, ...) and holds\n"
            + "{\"remove\": [\"recipe ids\"], \"remove_all\": false, \"add\": [recipes]}\n"
            + "A recipe: {\"id\": \"my_recipe\", \"in\": [\"2x ingotCopper\", \"minecraft:coal@1\"],\n"
            + "  \"out\": [\"plateCopper\", {\"item\": \"dustTin\", \"chance\": 0.25}], \"fluids_in\": [\"500x water\"],\n"
            + "  \"eut\": 2, \"ticks\": 200, \"circuit\": 0}\n"
            + "Items are ore dictionary names or modid:item[@meta]. An added recipe with an existing id replaces it.\n"
            + "The built-in recipes are in the mod jar under assets/ohmworks/machine_recipes.\n";

    /** What the last load skipped, for the log and for tests. */
    public static List<String> problems = new ArrayList<>();

    private RecipeLoader() {}

    /** @return problems found, one line each; the recipes that had them are skipped */
    public static List<String> loadAll(File configDir) {
        List<String> problems = new ArrayList<>();
        File overrides = new File(configDir, Tags.MOD_ID + "/recipes");
        if (!overrides.isDirectory() && overrides.mkdirs()) {
            try {
                Files.write(new File(overrides, "README.txt").toPath(), GUIDE.getBytes(StandardCharsets.UTF_8));
            } catch (Exception e) {
                LOG.warn("Could not write the recipe guide", e);
            }
        }
        for (RecipeMap map : RecipeMap.ALL.values()) {
            map.clear();
            String resource = "/assets/" + Tags.MOD_ID + "/machine_recipes/" + map.name + ".json";
            try (InputStream in = RecipeLoader.class.getResourceAsStream(resource)) {
                if (in != null) {
                    JsonObject root = parse(new InputStreamReader(in, StandardCharsets.UTF_8));
                    addAll(map, root.getAsJsonArray("recipes"), problems);
                }
            } catch (Exception e) {
                problems.add(map.name + ": " + e);
            }
            File file = new File(overrides, map.name + ".json");
            if (file.isFile()) {
                try (Reader in = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
                    JsonObject root = parse(in);
                    if (root.has("remove_all") && root.get("remove_all").getAsBoolean()) {
                        map.clear();
                    }
                    if (root.has("remove")) {
                        for (JsonElement id : root.getAsJsonArray("remove")) {
                            if (!map.remove(id.getAsString())) {
                                problems.add(file.getName() + ": no recipe " + id.getAsString() + " to remove");
                            }
                        }
                    }
                    if (root.has("add")) {
                        addAll(map, root.getAsJsonArray("add"), problems);
                    }
                    LOG.info("Applied recipe changes from {}", file);
                } catch (Exception e) {
                    problems.add(file.getName() + ": " + e);
                }
            }
        }
        RecipeLoader.problems = problems;
        for (String problem : problems) {
            LOG.warn("Machine recipe skipped: {}", problem);
        }
        return problems;
    }

    private static JsonObject parse(Reader in) {
        return new JsonParser().parse(in).getAsJsonObject();
    }

    private static void addAll(RecipeMap map, JsonArray recipes, List<String> problems) {
        for (JsonElement element : recipes) {
            JsonObject json = element.getAsJsonObject();
            String id = json.has("id") ? json.get("id").getAsString() : "?";
            if (json.has("mod") && !net.minecraftforge.fml.common.Loader.isModLoaded(json.get("mod").getAsString())) {
                continue; // a recipe for another mod's items, which is not installed
            }
            try {
                map.add(recipe(map, json));
            } catch (Exception e) {
                problems.add(map.name + "/" + id + ": " + e.getMessage());
            }
        }
    }

    static Recipe recipe(RecipeMap map, JsonObject json) {
        List<Recipe.Input> inputs = new ArrayList<>();
        for (JsonElement element : list(json, "in")) {
            Matcher m = amount(element.getAsString());
            inputs.add(new Recipe.Input(ingredient(m.group(2)), Integer.parseInt(m.group(1))));
        }
        List<Recipe.Output> outputs = new ArrayList<>();
        for (JsonElement element : list(json, "out")) {
            String text;
            float chance = 1F;
            if (element.isJsonObject()) {
                text = element.getAsJsonObject().get("item").getAsString();
                chance = element.getAsJsonObject().get("chance").getAsFloat();
            } else {
                text = element.getAsString();
            }
            Matcher m = amount(text);
            ItemStack stack = output(m.group(2));
            stack.setCount(Integer.parseInt(m.group(1)));
            outputs.add(new Recipe.Output(stack, chance));
        }
        List<FluidStack> fluidInputs = fluids(json, "fluids_in");
        List<FluidStack> fluidOutputs = fluids(json, "fluids_out");
        if (inputs.isEmpty() && fluidInputs.isEmpty() || outputs.isEmpty() && fluidOutputs.isEmpty()) {
            throw new IllegalArgumentException("needs inputs and outputs");
        }
        return new Recipe(json.get("id").getAsString(), inputs, fluidInputs, outputs, fluidOutputs, integer(json, "eut", map.defaultEut), integer(json, "ticks", 200),
                integer(json, "tier", 1), integer(json, "circuit", 0));
    }

    private static JsonArray list(JsonObject json, String key) {
        return json.has(key) ? json.getAsJsonArray(key) : new JsonArray();
    }

    private static int integer(JsonObject json, String key, int fallback) {
        return json.has(key) ? json.get(key).getAsInt() : fallback;
    }

    private static Matcher amount(String text) {
        Matcher m = AMOUNT.matcher(text.trim());
        if (!m.matches()) {
            m = AMOUNT.matcher("1x " + text.trim());
            m.matches();
        }
        return m;
    }

    private static List<FluidStack> fluids(JsonObject json, String key) {
        List<FluidStack> fluids = new ArrayList<>();
        for (JsonElement element : list(json, key)) {
            Matcher m = amount(element.getAsString());
            FluidStack fluid = FluidRegistry.getFluidStack(m.group(2), Integer.parseInt(m.group(1)));
            if (fluid == null) {
                throw new IllegalArgumentException("unknown fluid " + m.group(2));
            }
            fluids.add(fluid);
        }
        return fluids;
    }

    private static Ingredient ingredient(String name) {
        if (!name.contains(":")) {
            if (OreDictionary.getOres(name, false).isEmpty()) {
                throw new IllegalArgumentException("nothing in the ore dictionary as " + name);
            }
            return new OreIngredient(name);
        }
        ItemStack stack = item(name);
        return Ingredient.fromStacks(stack);
    }

    private static ItemStack output(String name) {
        if (name.contains(":")) {
            return item(name);
        }
        List<ItemStack> ores = OreDictionary.getOres(name, false);
        for (ItemStack stack : ores) {
            if (stack.getItem().getRegistryName().getNamespace().equals(Tags.MOD_ID)) {
                return fixed(stack);
            }
        }
        for (ItemStack stack : ores) {
            if (stack.getItem().getRegistryName().getNamespace().equals("minecraft")) {
                return fixed(stack);
            }
        }
        if (ores.isEmpty()) {
            throw new IllegalArgumentException("nothing in the ore dictionary as " + name);
        }
        return fixed(ores.get(0));
    }

    private static ItemStack fixed(ItemStack stack) {
        ItemStack copy = stack.copy();
        if (copy.getMetadata() == OreDictionary.WILDCARD_VALUE) {
            copy.setItemDamage(0);
        }
        return copy;
    }

    private static ItemStack item(String text) {
        String name = text;
        int meta = 0;
        int at = text.indexOf('@');
        if (at >= 0) {
            name = text.substring(0, at);
            String part = text.substring(at + 1);
            meta = part.equals("*") ? OreDictionary.WILDCARD_VALUE : Integer.parseInt(part);
        }
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(name));
        if (item == null || item == net.minecraft.init.Items.AIR) {
            throw new IllegalArgumentException("unknown item " + name);
        }
        return new ItemStack(item, 1, meta);
    }
}
