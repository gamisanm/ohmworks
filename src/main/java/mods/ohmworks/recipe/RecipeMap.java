package mods.ohmworks.recipe;

import mods.ohmworks.ModContent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.items.IItemHandler;

/** The recipes of one machine type and the shape of its inventory and tanks. */
public class RecipeMap {

    public static final Map<String, RecipeMap> ALL = new LinkedHashMap<>();

    public static final RecipeMap CRUSHER = new RecipeMap("crusher", 1, 1, 2);
    public static final RecipeMap PRESS = new RecipeMap("press", 1, 1, 2);
    public static final RecipeMap WIRE_MILL = new RecipeMap("wire_mill", 1, 1, 2).dies();
    public static final RecipeMap ORE_WASHER = new RecipeMap("ore_washer", 1, 2, 3).fluids(1, 0);
    public static final RecipeMap CENTRIFUGE = new RecipeMap("centrifuge", 1, 2, 5);
    public static final RecipeMap ALLOY_SMELTER = new RecipeMap("alloy_smelter", 2, 1, 4);
    public static final RecipeMap ELECTROLYZER = new RecipeMap("electrolyzer", 1, 1, 30).fluids(1, 2);
    public static final RecipeMap BLAST_FURNACE = new RecipeMap("blast_furnace", 2, 1, 16).fluids(1, 0);

    // The workshop: machines on the shaft, in RU, and the crucible on fuel, in heat.
    public static final RecipeMap MILLSTONE = new RecipeMap("millstone", 1, 2, 4).unit(Unit.RU);
    public static final RecipeMap CRANK_PRESS = new RecipeMap("crank_press", 1, 1, 4).unit(Unit.RU).fluids(0, 1).circuits();
    public static final RecipeMap LATHE = new RecipeMap("lathe", 1, 2, 3).unit(Unit.RU);
    public static final RecipeMap POWER_HAMMER = new RecipeMap("power_hammer", 1, 1, 6).unit(Unit.RU);
    public static final RecipeMap CRUCIBLE = new RecipeMap("crucible", 2, 1, 8).unit(Unit.HEAT).fuel();

    // The shop: electric machines of classes I and II.
    public static final RecipeMap CUTTER = new RecipeMap("cutter", 1, 2, 8);
    public static final RecipeMap BENDER = new RecipeMap("bender", 1, 1, 8);
    public static final RecipeMap MIXER = new RecipeMap("mixer", 4, 1, 6).fluids(1, 0);
    public static final RecipeMap CASTER = new RecipeMap("caster", 1, 1, 12).molds();
    /** Pumps the air out of a vacuum tube and seals it. */
    public static final RecipeMap VACUUM_PUMP = new RecipeMap("vacuum_pump", 1, 1, 16);
    public static final RecipeMap ASSEMBLER = new RecipeMap("assembler", 6, 1, 16);
    public static final RecipeMap INDUCTION_FURNACE = new RecipeMap("induction_furnace", 2, 1, 48);

    // The substation era: oil, chemistry and electrolysis.
    public static final RecipeMap REFINERY = new RecipeMap("refinery", 1, 2, 24).fluids(1, 1).circuits();
    public static final RecipeMap DISTILLATION = new RecipeMap("distillation_column", 0, 0, 64).fluids(1, 5);
    public static final RecipeMap CRACKER = new RecipeMap("cracker", 0, 0, 48).fluids(2, 2);
    /** 1.11: monomers into polymers, with what is left as waste. */
    public static final RecipeMap POLYMERIZER = new RecipeMap("polymerizer", 2, 2, 48).fluids(2, 2);
    /** 1.13: pellets into shapes, by the die or mold in the slot. */
    public static final RecipeMap EXTRUDER = new RecipeMap("extruder", 2, 1, 32).molds();
    public static final RecipeMap INJECTION_MOLDER = new RecipeMap("injection_molder", 2, 1, 48).molds();
    public static final RecipeMap CHEMICAL_REACTOR = new RecipeMap("chemical_reactor", 2, 2, 30).fluids(2, 2);
    // 3.0 refining
    /** Crude and water in, the same crude and brine out. */
    public static final RecipeMap DESALTER = new RecipeMap("desalter", 0, 0, 24).fluids(2, 2);
    /** Brine boiled down into salt and lithium carbonate. */
    public static final RecipeMap EVAPORATOR = new RecipeMap("evaporator", 0, 2, 32).fluids(1, 0);
    /** Sulfur out of sour crude with hydrogen: plain crude and hydrogen sulfide. */
    public static final RecipeMap HYDROTREATER = new RecipeMap("hydrotreater", 0, 0, 96).fluids(2, 2);
    /** Refinery gas split into methane and propane-butane. */
    public static final RecipeMap GAS_SEPARATOR = new RecipeMap("gas_separator", 0, 0, 48).fluids(1, 2);
    /** Tar baked into petroleum coke, giving off gas. */
    public static final RecipeMap COKER = new RecipeMap("coker", 0, 1, 48).fluids(1, 1);
    /** Fuel oil distilled under vacuum: lube oil, paraffin and the heaviest residue. */
    public static final RecipeMap VACUUM_DISTILLER = new RecipeMap("vacuum_distiller", 0, 1, 96).fluids(1, 2);
    // 3.0 heavy industry
    /** Coal baked into coke, giving off tar and coke oven gas. */
    public static final RecipeMap COKE_OVEN = new RecipeMap("coke_oven", 1, 1, 32).fluids(0, 2);
    /** Ore, coke and flux into pig iron and slag; hot air saves coke; the top gas comes out. */
    public static final RecipeMap LARGE_BLAST_FURNACE = new RecipeMap("large_blast_furnace", 3, 2, 64).fluids(1, 1);
    /** Fuel gas burnt to heat air for the blast. */
    public static final RecipeMap HOT_STOVE = new RecipeMap("hot_stove", 0, 0, 8).fluids(1, 1);
    /** Oxygen blown through pig iron: steel in a few seconds. */
    public static final RecipeMap OXYGEN_CONVERTER = new RecipeMap("oxygen_converter", 2, 1, 128).fluids(1, 1);
    /** Scrap and pig iron melted by an arc into steel. */
    public static final RecipeMap ARC_FURNACE = new RecipeMap("arc_furnace", 2, 1, 512).fluids(0, 1);
    /** Liquid steel cast into slabs, blooms, billets or ingots, by the circuit. */
    public static final RecipeMap CONTINUOUS_CASTER = new RecipeMap("continuous_caster", 0, 1, 96).fluids(1, 0).circuits();
    /** Slabs into plates or coils, blooms into beams or rails, billets into wire rod, by the circuit. */
    public static final RecipeMap ROLLING_MILL = new RecipeMap("rolling_mill", 1, 1, 128).circuits();
    /** Billets pierced and rolled into pipe. */
    public static final RecipeMap PIPE_MILL = new RecipeMap("pipe_mill", 1, 1, 64).circuits();
    /** 3.0 fusion: helium cooled and expanded until it is liquid, for the tokamak's magnets. */
    public static final RecipeMap HELIUM_LIQUEFIER = new RecipeMap("helium_liquefier", 0, 0, 1024).fluids(1, 1);
    /** 1.18: crops on water and fertilizer, the seed given back. */
    public static final RecipeMap HYDROPONICS = new RecipeMap("hydroponics", 2, 3, 8).fluids(1, 0);
    public static final RecipeMap ELECTROLYTIC_BATH = new RecipeMap("electrolytic_bath", 2, 1, 64).fluids(1, 0);
    // The power plant era: chips are printed in a clean room.
    public static final RecipeMap PHOTOLITHOGRAPH = new RecipeMap("photolithograph", 2, 1, 512).fluids(1, 0);
    /** Smelts by the game's furnace recipes, so other mods' work too. It has no recipes of its own. */
    public static final RecipeMap ELECTRIC_FURNACE = new RecipeMap("electric_furnace", 1, 1, 3, false) {
        @Override
        public boolean isInput(ItemStack stack) {
            return !smelted(stack).isEmpty();
        }

        @Nullable
        @Override
        public Recipe find(IItemHandler items, List<FluidStack> fluids, int circuit, int tier) {
            ItemStack input = items.getStackInSlot(0);
            ItemStack result = smelted(input);
            if (result.isEmpty()) {
                return null;
            }
            List<Recipe.Output> out = new ArrayList<>();
            out.add(new Recipe.Output(result.copy(), 1F));
            return new Recipe("smelting", Collections.singletonList(new Recipe.Input(Ingredient.of(input), 1)),
                    Collections.emptyList(), out, Collections.emptyList(), defaultEut, 130, 1, 0);
        }
    };

    /** Furnace results already looked up, by item; forgotten when the recipes change. */
    private static final Map<net.minecraft.world.item.Item, ItemStack> SMELTED = new java.util.concurrent.ConcurrentHashMap<>();

    static void forgetSmelting() {
        SMELTED.clear();
    }

    /** What the furnace makes of this, or nothing. */
    public static ItemStack smelted(ItemStack stack) {
        if (stack.isEmpty() || RecipeLoader.manager == null || RecipeLoader.access == null) {
            return ItemStack.EMPTY;
        }
        if (stack.hasTag()) { // a recipe may look at the tag: no caching
            return lookUp(stack);
        }
        return SMELTED.computeIfAbsent(stack.getItem(), item -> lookUp(new ItemStack(item)));
    }

    private static ItemStack lookUp(ItemStack stack) {
        for (net.minecraft.world.item.crafting.SmeltingRecipe recipe
                : RecipeLoader.manager.getAllRecipesFor(RecipeType.SMELTING)) {
            if (!recipe.getIngredients().isEmpty() && recipe.getIngredients().get(0).test(stack)) {
                return recipe.getResultItem(RecipeLoader.access);
            }
        }
        return ItemStack.EMPTY;
    }

    public final String name;
    public final int itemInputs;
    public final int itemOutputs;
    /** Energy per tick of recipes that do not name their own, and the base of the machine's buffer. */
    public final int defaultEut;
    /** Whether the machine has a slot for a programmed circuit. */
    public boolean usesCircuits;
    public int fluidInputs;
    public int fluidOutputs;
    /** What the machine runs on. */
    public Unit unit = Unit.EU;
    /** Whether the machine burns fuel from a slot of its own, the first one. */
    public boolean fuel;

    public enum Unit {
        EU, RU, HEAT;

        public String key() {
            return "unit.ohmworks." + name().toLowerCase(java.util.Locale.ROOT);
        }

        /** An amount as players see it: energy in FE, rotation and heat as they are. */
        public long shown(long amount) {
            return this == EU ? mods.ohmworks.ModSettings.fe(amount) : amount;
        }
    }
    /** The game's recipe type and serializer for this machine, {@code ohmworks:<name>}; null for the furnace. */
    @Nullable
    public final RecipeType<MachineRecipe> type;
    @Nullable
    public final RecipeSerializer<MachineRecipe> serializer;
    private final Map<String, Recipe> recipes = new LinkedHashMap<>();
    /** The order recipes are tried in: those that take fluids first, as they are the better way when fluid is there,
     * and of those the ones with more kinds of items in. */
    @Nullable
    private List<Recipe> searchOrder;

    protected RecipeMap(String name, int itemInputs, int itemOutputs, int defaultEut) {
        this(name, itemInputs, itemOutputs, defaultEut, true);
    }

    protected RecipeMap(String name, int itemInputs, int itemOutputs, int defaultEut, boolean ownRecipes) {
        this.name = name;
        this.itemInputs = itemInputs;
        this.itemOutputs = itemOutputs;
        this.defaultEut = defaultEut;
        this.type = ownRecipes ? RecipeType.simple(new ResourceLocation(mods.ohmworks.Ohmworks.MOD_ID, name)) : null;
        this.serializer = ownRecipes ? new MachineRecipe.Serializer(this) : null;
        ALL.put(name, this);
    }

    private RecipeMap fluids(int inputs, int outputs) {
        fluidInputs = inputs;
        fluidOutputs = outputs;
        return this;
    }

    private RecipeMap unit(Unit unit) {
        this.unit = unit;
        return this;
    }

    private RecipeMap fuel() {
        fuel = true;
        return this;
    }

    private RecipeMap circuits() {
        usesCircuits = true;
        return this;
    }

    /** Whether the circuit slot takes casting molds instead of programmed circuits. */
    public boolean molds;

    private RecipeMap molds() {
        molds = true;
        return circuits();
    }

    /** Whether the circuit slot also takes wire-drawing dies. */
    public boolean dies;

    private RecipeMap dies() {
        dies = true;
        return circuits();
    }

    /** The item shown for a recipe's circuit number: a programmed circuit, a mold or a die. */
    public ItemStack circuitItem(int number) {
        if (dies && (number == mods.ohmworks.item.ItemDie.STEEL || number == mods.ohmworks.item.ItemDie.DIAMOND)) {
            net.minecraft.world.item.Item die = mods.ohmworks.ModContent.ITEMS.get(mods.ohmworks.item.ItemDie.name(number));
            return die == null ? ItemStack.EMPTY : new ItemStack(die);
        }
        if (molds) {
            net.minecraft.world.item.Item mold = mods.ohmworks.ModContent.ITEMS.get(mods.ohmworks.item.ItemMold.name(number));
            return mold == null ? ItemStack.EMPTY : new ItemStack(mold);
        }
        return mods.ohmworks.item.ItemCircuit.withNumber(mods.ohmworks.ModContent.ITEMS.get("programmed_circuit"), number);
    }

    public List<Recipe> list() {
        return new ArrayList<>(recipes.values());
    }

    public int size() {
        return recipes.size();
    }

    /** Adds a recipe, or replaces the one with the same id. */
    public void add(Recipe recipe) {
        check(recipe);
        recipes.put(recipe.id, recipe);
        searchOrder = null;
    }

    /** Throws if the machine has too few slots or tanks for the recipe. */
    public void check(Recipe recipe) {
        if (recipe.inputs.size() > itemInputs || recipe.outputs.size() > itemOutputs
                || recipe.fluidInputs.size() > fluidInputs || recipe.fluidOutputs.size() > fluidOutputs) {
            throw new IllegalArgumentException("the machine has " + itemInputs + " input and " + itemOutputs
                    + " output slots, " + fluidInputs + " input and " + fluidOutputs + " output tanks");
        }
    }

    public boolean remove(String id) {
        searchOrder = null;
        return recipes.remove(id) != null;
    }

    public void clear() {
        recipes.clear();
        searchOrder = null;
    }

    private List<Recipe> searchOrder() {
        if (searchOrder == null) {
            List<Recipe> order = new ArrayList<>(recipes.values());
            // Fluids first; then the recipe that asks for more, so water alone does not shadow salt water.
            order.sort((a, b) -> a.fluidInputs.size() != b.fluidInputs.size() ? b.fluidInputs.size() - a.fluidInputs.size()
                    : b.inputs.size() - a.inputs.size());
            searchOrder = order;
        }
        return searchOrder;
    }

    /** Whether some recipe takes this fluid, so the input tanks let it in. */
    public boolean isFluidInput(Fluid fluid) {
        for (Recipe recipe : recipes.values()) {
            for (FluidStack input : recipe.fluidInputs) {
                if (input.getFluid() == fluid) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean isInput(ItemStack stack) {
        for (Recipe recipe : recipes.values()) {
            for (Recipe.Input input : recipe.inputs) {
                if (input.ingredient.test(stack)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * The first recipe the machine can run with these items, fluids and circuit. A recipe for the inserted circuit
     * comes first; a recipe that needs no circuit runs with any.
     */
    @Nullable
    public Recipe find(IItemHandler items, List<FluidStack> fluids, int circuit, int tier) {
        if (circuit != 0) {
            Recipe exact = find(items, fluids, circuit, tier, true);
            if (exact != null) {
                return exact;
            }
        }
        return find(items, fluids, circuit, tier, false);
    }

    @Nullable
    private Recipe find(IItemHandler items, List<FluidStack> fluids, int circuit, int tier, boolean exact) {
        for (Recipe recipe : searchOrder()) {
            if (recipe.tier > tier || recipe.circuit != (exact ? circuit : 0) || !hasFluids(recipe, fluids)) {
                continue;
            }
            if (recipe.match(items, itemInputs) != null) {
                return recipe;
            }
        }
        return null;
    }

    private static boolean hasFluids(Recipe recipe, List<FluidStack> fluids) {
        for (FluidStack needed : recipe.fluidInputs) {
            int present = 0;
            for (FluidStack fluid : fluids) {
                present += needed.isFluidEqual(fluid) ? fluid.getAmount() : 0;
            }
            if (present < needed.getAmount()) {
                return false;
            }
        }
        return true;
    }
}
