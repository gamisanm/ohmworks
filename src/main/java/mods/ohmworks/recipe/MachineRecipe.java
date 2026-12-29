package mods.ohmworks.recipe;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import mods.ohmworks.ModSettings;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * A machine recipe as the game keeps it: read from data/&lt;namespace&gt;/recipes/... with the type
 * {@code ohmworks:<machine>}, so data packs, KubeJS and CraftTweaker change machine recipes like any other. The mod
 * itself works from {@link RecipeMap}, which {@link RecipeLoader} fills from these.
 * <p>
 * JSON: {"type": "ohmworks:crusher", "ingredients": [{"tag": "forge:ores/tin", "count": 1}], "results": [{"item":
 * "ohmworks:crushed_tin", "count": 2, "chance": 0.5}], "fluid_ingredients": [{"fluid": "minecraft:water", "amount":
 * 500}], "fluid_results": [...], "time": 300, "energy": 8, "tier": 1, "circuit": 0}. Energy is FE a tick (RU or heat a tick for shaft and heat machines).
 */
public final class MachineRecipe implements net.minecraft.world.item.crafting.Recipe<Container> {

    private final ResourceLocation id;
    private final RecipeMap map;
    private final Recipe recipe;

    public MachineRecipe(ResourceLocation id, RecipeMap map, Recipe recipe) {
        this.id = id;
        this.map = map;
        this.recipe = recipe;
    }

    public RecipeMap map() {
        return map;
    }

    public Recipe recipe() {
        return recipe;
    }

    /** The recipe's id within its machine: the last part of the file's path, as the 1.12 ids were. */
    public static String shortId(ResourceLocation id) {
        String path = id.getPath();
        String name = path.substring(path.lastIndexOf('/') + 1);
        return id.getNamespace().equals(mods.ohmworks.Ohmworks.MOD_ID) ? name : id.getNamespace() + ":" + name;
    }

    // ------------------------------------------------------------------ what the game asks of a recipe

    /** Machines match by their own rules ({@link RecipeMap#find}), never through the game's lookup. */
    @Override
    public boolean matches(Container container, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(Container container, RegistryAccess access) {
        return recipe.primary().copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess access) {
        return recipe.primary();
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        for (Recipe.Input input : recipe.inputs) {
            list.add(input.ingredient);
        }
        return list;
    }

    @Override
    public boolean isSpecial() {
        return true; // keeps it out of the recipe book
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return map.serializer;
    }

    @Override
    public RecipeType<?> getType() {
        return map.type;
    }

    // ------------------------------------------------------------------ reading and sending

    public static final class Serializer implements RecipeSerializer<MachineRecipe> {

        private final RecipeMap map;

        Serializer(RecipeMap map) {
            this.map = map;
        }

        @Override
        public MachineRecipe fromJson(ResourceLocation id, JsonObject json) {
            List<Recipe.Input> inputs = new ArrayList<>();
            for (JsonElement element : array(json, "ingredients")) {
                JsonObject entry = element.getAsJsonObject();
                inputs.add(new Recipe.Input(Ingredient.fromJson(entry), GsonHelper.getAsInt(entry, "count", 1)));
            }
            List<Recipe.Output> outputs = new ArrayList<>();
            for (JsonElement element : array(json, "results")) {
                JsonObject entry = element.getAsJsonObject();
                outputs.add(new Recipe.Output(ShapedRecipe.itemStackFromJson(entry),
                        GsonHelper.getAsFloat(entry, "chance", 1F)));
            }
            List<FluidStack> fluidInputs = fluids(json, "fluid_ingredients");
            List<FluidStack> fluidOutputs = fluids(json, "fluid_results");
            if (inputs.isEmpty() && fluidInputs.isEmpty() || outputs.isEmpty() && fluidOutputs.isEmpty()) {
                throw new IllegalArgumentException(id + ": a machine recipe needs inputs and outputs");
            }
            // Electric machines take FE a tick; shaft and heat machines take RU or heat a tick as they are.
            int units;
            if (map.unit == RecipeMap.Unit.EU) {
                int fe = GsonHelper.getAsInt(json, "energy", (int) ModSettings.fe(map.defaultEut));
                units = Math.max(1, (int) Math.round(fe / (double) ModSettings.FE_PER_UNIT));
            } else {
                units = Math.max(1, GsonHelper.getAsInt(json, "energy", map.defaultEut));
            }
            Recipe recipe = new Recipe(shortId(id), inputs, fluidInputs, outputs, fluidOutputs, units,
                    GsonHelper.getAsInt(json, "time", 200), GsonHelper.getAsInt(json, "tier", 1),
                    GsonHelper.getAsInt(json, "circuit", 0));
            map.check(recipe);
            return new MachineRecipe(id, map, recipe);
        }

        private static JsonArray array(JsonObject json, String key) {
            return json.has(key) ? GsonHelper.getAsJsonArray(json, key) : new JsonArray();
        }

        private static List<FluidStack> fluids(JsonObject json, String key) {
            List<FluidStack> fluids = new ArrayList<>();
            for (JsonElement element : array(json, key)) {
                JsonObject entry = element.getAsJsonObject();
                ResourceLocation name = new ResourceLocation(GsonHelper.getAsString(entry, "fluid"));
                Fluid fluid = ForgeRegistries.FLUIDS.getValue(name);
                if (fluid == null || fluid == net.minecraft.world.level.material.Fluids.EMPTY) {
                    throw new IllegalArgumentException("unknown fluid " + name);
                }
                fluids.add(new FluidStack(fluid, GsonHelper.getAsInt(entry, "amount")));
            }
            return fluids;
        }

        @Override
        public MachineRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            List<Recipe.Input> inputs = new ArrayList<>();
            for (int i = buf.readVarInt(); i > 0; i--) {
                inputs.add(new Recipe.Input(Ingredient.fromNetwork(buf), buf.readVarInt()));
            }
            List<Recipe.Output> outputs = new ArrayList<>();
            for (int i = buf.readVarInt(); i > 0; i--) {
                outputs.add(new Recipe.Output(buf.readItem(), buf.readFloat()));
            }
            List<FluidStack> fluidInputs = new ArrayList<>();
            for (int i = buf.readVarInt(); i > 0; i--) {
                fluidInputs.add(buf.readFluidStack());
            }
            List<FluidStack> fluidOutputs = new ArrayList<>();
            for (int i = buf.readVarInt(); i > 0; i--) {
                fluidOutputs.add(buf.readFluidStack());
            }
            Recipe recipe = new Recipe(shortId(id), inputs, fluidInputs, outputs, fluidOutputs, buf.readVarInt(),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
            return new MachineRecipe(id, map, recipe);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, MachineRecipe machine) {
            Recipe recipe = machine.recipe;
            buf.writeVarInt(recipe.inputs.size());
            for (Recipe.Input input : recipe.inputs) {
                input.ingredient.toNetwork(buf);
                buf.writeVarInt(input.count);
            }
            buf.writeVarInt(recipe.outputs.size());
            for (Recipe.Output output : recipe.outputs) {
                buf.writeItem(output.stack);
                buf.writeFloat(output.chance);
            }
            buf.writeVarInt(recipe.fluidInputs.size());
            recipe.fluidInputs.forEach(buf::writeFluidStack);
            buf.writeVarInt(recipe.fluidOutputs.size());
            recipe.fluidOutputs.forEach(buf::writeFluidStack);
            buf.writeVarInt(recipe.eut);
            buf.writeVarInt(recipe.ticks);
            buf.writeVarInt(recipe.tier);
            buf.writeVarInt(recipe.circuit);
        }
    }
}
