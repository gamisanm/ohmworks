package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

import mods.ohmworks.ModContent;
import mods.ohmworks.item.ItemCircuit;
import mods.ohmworks.item.ItemUpgrade;
import mods.ohmworks.recipe.Recipe;
import mods.ohmworks.recipe.RecipeMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.items.ItemHandlerHelper;

/** A machine that spends energy to turn input items (and fluid) into output items. */
public abstract class TileProcessor extends TileEnergy {


    public final RecipeMap map;
    /** How many operations may run at once. */
    private final int parallel;

    private int progress;
    /** Operations in the current run, fixed when it starts. */
    private int batch;
    /** Fraction of an EU carried over to the next tick, so small savings are not lost to rounding. */
    private double unpaid;
    private boolean recipeStale = true;
    @Nullable
    private Recipe recipe;

    /** Worn parts cost this much more: a quarter more time, or a quarter more energy. */
    public static final double WORN_PENALTY = 1.25;

    /** The winding and the part that does the work. */
    private Part[] parts;
    private Part workingPart;
    /** Fuel burning in a machine that runs on heat. */
    private int burnLeft;

    protected TileProcessor(BlockPos pos, BlockState state, RecipeMap map, Part working) {
        this(pos, state, map, working, 1, null);
    }

    protected TileProcessor(BlockPos pos, BlockState state, RecipeMap map, Part working, int parallel, @Nullable MultiblockFrame frame) {
        super(pos, state, map.defaultEut * parallel * 400,
                new Slots(map.itemInputs + (map.fuel ? 1 : 0), map.itemOutputs, Slots.UPGRADES, 0, map.usesCircuits ? 1 : 0),
                new Tanks(map.fluidInputs, map.fluidOutputs, map::isFluidInput), frame);
        this.map = map;
        this.parallel = parallel;
        this.parts = new Part[] {Part.WINDING, working};
        this.workingPart = working;
    }

    /** Adds a part to the winding and the working part, such as a clean room's filters. */
    protected final void addPart(Part extra) {
        parts = java.util.Arrays.copyOf(parts, parts.length + 1);
        parts[parts.length - 1] = extra;
    }

    /** How many of {@code count} items of this output come out whole. All of them, but in a dusty clean room. */
    protected int passed(int output, int count) {
        return count;
    }

    /** For machines without a winding: those on the shaft or on fuel. */
    protected final void onlyPart(Part working) {
        parts = new Part[] {working};
        workingPart = working;
    }

    @Override
    public TileScrubber.Smoke smoke() {
        return map.fuel ? TileScrubber.Smoke.SOLID : TileScrubber.Smoke.CHARGE;
    }

    /** The slot for fuel of a machine that burns it: right after the recipe inputs. */
    public int fuelSlot() {
        return map.fuel ? map.itemInputs : -1;
    }

    @Override
    protected boolean isValidInput(int slot, ItemStack stack) {
        if (slot == fuelSlot()) {
            return (net.minecraftforge.common.ForgeHooks.getBurnTime(stack, null) > 0) && !stack.hasCraftingRemainingItem();
        }
        return slot < map.itemInputs && map.isInput(stack);
    }

    // Machines that do not run on EU take none and are on no voltage class.

    @Override
    public boolean usesEu() {
        return map.unit == RecipeMap.Unit.EU;
    }

    @Override
    public boolean acceptsFrom(net.minecraft.core.Direction side) {
        return usesEu() && super.acceptsFrom(side);
    }

    @Override
    public int receiveEu(int amount, mods.ohmworks.energy.PowerClass sent) {
        return usesEu() ? super.receiveEu(amount, sent) : 0;
    }

    @Override
    public int receiveEu(int amount) {
        return usesEu() ? super.receiveEu(amount) : 0;
    }

    @Override
    public mods.ohmworks.energy.PowerClass powerClass() {
        return usesEu() ? super.powerClass() : mods.ohmworks.energy.PowerClass.I;
    }

    @Override
    public String barKey() {
        return map.unit == RecipeMap.Unit.RU ? "gui.ohmworks.rotation"
                : map.unit == RecipeMap.Unit.HEAT ? "gui.ohmworks.heat_store" : super.barKey();
    }

    @Override
    public String rateKey() {
        return map.unit == RecipeMap.Unit.RU ? "gui.ohmworks.rate_ru"
                : map.unit == RecipeMap.Unit.HEAT ? "gui.ohmworks.rate_heat" : super.rateKey();
    }

    /** Heat from fuel, for machines that burn it: one heat per tick of furnace burn time times the base rate. */
    private void burn() {
        if (burnLeft <= 0 && recipe != null && energy + map.defaultEut <= getCapacity()) {
            ItemStack fuel = inventory.getStackInSlot(fuelSlot());
            int time = net.minecraftforge.common.ForgeHooks.getBurnTime(fuel, null);
            if (time > 0 && !fuel.hasCraftingRemainingItem()) {
                burnLeft = time;
                inventory.setStackInSlot(fuelSlot(), ItemHandlerHelper.copyStackWithSize(fuel, fuel.getCount() - 1));
            }
        }
        if (burnLeft > 0) {
            burnLeft--;
            energy = Math.min(getCapacity(), energy + map.defaultEut);
        }
    }

    public boolean isBurning() {
        return burnLeft > 0;
    }

    @Override
    public Part[] parts() {
        return parts;
    }

    @Override
    protected boolean isValidCircuit(ItemStack stack) {
        if (map.dies && stack.getItem() instanceof mods.ohmworks.item.ItemDie) {
            return true;
        }
        return map.molds ? stack.getItem() instanceof mods.ohmworks.item.ItemMold
                && mods.ohmworks.item.ItemMold.machine(((mods.ohmworks.item.ItemMold) stack.getItem()).number).equals(map.name)
                : super.isValidCircuit(stack);
    }

    @Override
    protected boolean isValidInput(ItemStack stack) {
        return map.isInput(stack) || map.fuel && (net.minecraftforge.common.ForgeHooks.getBurnTime(stack, null) > 0);
    }

    @Override
    protected void inventoryChanged() {
        recipeStale = true;
    }

    @Override
    protected void tanksChanged() {
        recipeStale = true;
    }

    /** Number of the programmed circuit in the machine, 0 without one. */
    public int circuit() {
        if (slots.circuit == 0) {
            return 0;
        }
        ItemStack stack = inventory.getStackInSlot(slots.circuitSlot());
        int number = ItemCircuit.number(stack);
        // A die's number is only the die's: a programmed circuit set to it would be a die that never wears.
        if (map.dies && !(stack.getItem() instanceof mods.ohmworks.item.ItemDie)
                && (number == mods.ohmworks.item.ItemDie.STEEL || number == mods.ohmworks.item.ItemDie.DIAMOND)) {
            return 0;
        }
        return number;
    }

    @Nullable
    public Recipe getRecipe() {
        return recipe;
    }

    /** Several recipes at once, or pushed by speed upgrades: the motor sounds busier. */
    @Override
    protected boolean heavyLoad() {
        return batch > 1 || upgrades(ItemUpgrade.Type.SPEED) > 0;
    }

    /** What keeps it from its recipe: nothing to work on, the wrong things, a low class, a full output, no power. */
    @Override
    public Idle idle() {
        if (frame != null && !frame.isFormed()) {
            return Idle.NOT_FORMED;
        }
        if (recipe == null) {
            boolean empty = tanks.inputContents().isEmpty();
            for (int slot = 0; slot < slots.inputs && empty; slot++) {
                empty = inventory.getStackInSlot(slot).isEmpty();
            }
            if (empty) {
                return map.fuel ? Idle.NO_FUEL : neededFluid() != null && slots.inputs == 0 ? Idle.NEEDS_FLUID : Idle.NO_INPUT;
            }
            return map.find(inventory, tanks.inputContents(), circuit(), 99) != null ? Idle.LOW_CLASS : Idle.NO_RECIPE;
        }
        if (possibleOperations() == 0) {
            boolean enough = recipe.match(inventory, map.itemInputs) != null;
            for (FluidStack fluid : recipe.fluidInputs) {
                enough &= tanks.amountOf(fluid) >= fluid.getAmount();
            }
            return enough ? Idle.OUTPUT_FULL : Idle.NO_INPUT;
        }
        if (map.unit == RecipeMap.Unit.RU) {
            return Idle.NO_ROTATION;
        }
        if (map.fuel) {
            return Idle.NO_FUEL;
        }
        return map.unit == RecipeMap.Unit.EU ? Idle.NO_POWER : Idle.NONE;
    }

    @Override
    protected boolean work() {
        if (recipeStale) {
            recipeStale = false;
            Recipe found = map.find(inventory, tanks.inputContents(), circuit(), powerClass().tier());
            if (found == null || recipe != null && !same(found, recipe)) {
                progress = 0;
            }
            recipe = found;
        }
        if (map.fuel) {
            burn();
        }
        int possible = recipe == null ? 0 : possibleOperations();
        if (possible == 0) {
            return false;
        }
        if (progress == 0 || possible < batch) {
            batch = possible;
        }
        if (isSagging() && level.getGameTime() % 4 == 0) {
            return true; // a sagging grid: every fourth tick the motor does not pull through
        }
        double exact = getRate() + unpaid;
        int cost = (int) exact;
        if (energy < cost) {
            return false;
        }
        energy -= cost;
        unpaid = exact - cost;
        if (++progress >= getProgressMax()) {
            finish();
        }
        return true;
    }

    private static boolean same(Recipe a, Recipe b) {
        return a == b || a.id.equals(b.id) && a.ticks == b.ticks && ItemStack.matches(a.primary(), b.primary());
    }

    private int possibleOperations() {
        int[] taken = recipe.match(inventory, map.itemInputs);
        if (taken == null) {
            return 0;
        }
        // A machine of a higher class than the recipe runs twice as many operations per class above it.
        int possible = parallel << Math.max(0, powerClass().tier() - recipe.tier);
        for (int i = 0; i < taken.length; i++) {
            possible = Math.min(possible, inventory.getStackInSlot(taken[i]).getCount() / recipe.inputs.get(i).count);
        }
        for (FluidStack fluid : recipe.fluidInputs) {
            possible = Math.min(possible, tanks.amountOf(fluid) / fluid.getAmount());
        }
        while (possible > 0 && !tanks.fitsOutputs(recipe.fluidOutputs, possible)) {
            possible--;
        }
        for (int i = 0; i < recipe.outputs.size(); i++) {
            possible = Math.min(possible, room(slots.inputs + i, recipe.outputs.get(i).stack));
        }
        return possible;
    }

    /** How many times {@code stack} still fits into the slot. */
    private int room(int slot, ItemStack stack) {
        ItemStack present = inventory.getStackInSlot(slot);
        if (!present.isEmpty() && !ItemHandlerHelper.canItemStacksStack(present, stack)) {
            return 0;
        }
        return (stack.getMaxStackSize() - present.getCount()) / stack.getCount();
    }

    private void finish() {
        progress = 0;
        Recipe done = recipe;
        int[] taken = done.match(inventory, map.itemInputs);
        if (taken == null) {
            return;
        }
        for (int i = 0; i < taken.length; i++) {
            inventory.extractItem(taken[i], done.inputs.get(i).count * batch, false);
        }
        for (FluidStack fluid : done.fluidInputs) {
            tanks.use(new FluidStack(fluid, fluid.getAmount() * batch));
        }
        for (FluidStack fluid : done.fluidOutputs) {
            tanks.produce(new FluidStack(fluid, fluid.getAmount() * batch));
        }
        for (int i = 0; i < done.outputs.size(); i++) {
            Recipe.Output output = done.outputs.get(i);
            int times = batch;
            if (output.chance < 1F) {
                times = 0;
                for (int k = 0; k < batch; k++) {
                    times += level.random.nextFloat() < output.chance ? 1 : 0;
                }
            }
            int count = times > 0 ? passed(i, output.stack.getCount() * times) : 0;
            if (count > 0) {
                inventory.insertItem(slots.inputs + i, ItemHandlerHelper.copyStackWithSize(output.stack, count), false);
            }
        }
        ItemStack die = slots.circuit > 0 ? inventory.getStackInSlot(slots.circuitSlot()) : ItemStack.EMPTY;
        if (die.getItem() instanceof mods.ohmworks.item.ItemDie && done.circuit == ItemCircuit.number(die)) {
            ItemStack left = mods.ohmworks.item.ItemDie.wear(die, batch);
            inventory.setStackInSlot(slots.circuitSlot(), left);
            if (left.isEmpty()) {
                level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.ITEM_BREAK, net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 0.9F);
            }
        }
    }

    @Override
    public double getRate() {
        // Large machines are 25% cheaper per operation.
        double base = (recipe == null ? map.defaultEut : recipe.eut) * Math.max(1, batch) * (parallel > 1 ? 0.75 : 1);
        return base * (has(Part.WINDING) && isWorn(Part.WINDING) ? WORN_PENALTY : 1)
                * Math.pow(ItemUpgrade.SPEED_COST, upgrades(ItemUpgrade.Type.SPEED))
                * Math.pow(ItemUpgrade.EFFICIENCY, upgrades(ItemUpgrade.Type.EFFICIENCY));
    }

    @Override
    public int getProgress() {
        return progress;
    }

    @Override
    public int getProgressMax() {
        return recipe == null ? 1 : Math.max(1, (int) Math.round(recipe.ticks * (isWorn(workingPart) ? WORN_PENALTY : 1)
                * Math.pow(ItemUpgrade.SPEED, upgrades(ItemUpgrade.Type.SPEED))));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        progress = tag.getInt("Progress");
        burnLeft = tag.getInt("BurnLeft");
        batch = tag.getInt("Batch");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putInt("Progress", progress);
        tag.putInt("BurnLeft", burnLeft);
        tag.putInt("Batch", batch);
        super.saveAdditional(tag);
    }

    public static class Crusher extends TileProcessor {
        public Crusher(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.CRUSHER, Part.DRIVE);
        }
    }

    public static class ElectricFurnace extends TileProcessor {
        public ElectricFurnace(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.ELECTRIC_FURNACE, Part.HEATER);
        }
    }

    public static class Press extends TileProcessor {
        public Press(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.PRESS, Part.DRIVE);
        }
    }

    public static class WireMill extends TileProcessor {
        public WireMill(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.WIRE_MILL, Part.DRIVE);
        }
    }

    /** The vacuum pump: pumps the air out of vacuum tubes and seals them. */
    public static class VacuumPump extends TileProcessor {
        public VacuumPump(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.VACUUM_PUMP, Part.DRIVE);
        }
    }

    public static class OreWasher extends TileProcessor {
        public OreWasher(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.ORE_WASHER, Part.DRIVE);
        }
    }

    public static class Centrifuge extends TileProcessor {
        public Centrifuge(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.CENTRIFUGE, Part.DRIVE);
        }
    }

    public static class AlloySmelter extends TileProcessor {
        public AlloySmelter(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.ALLOY_SMELTER, Part.HEATER);
        }
    }

    public static class Electrolyzer extends TileProcessor {
        public Electrolyzer(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.ELECTROLYZER, Part.ELECTRODES);
        }
    }

    public static class BlastFurnace extends TileProcessor {
        public BlastFurnace(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.BLAST_FURNACE, Part.HEATER, 1, new MultiblockFrame(Pattern.blastFurnace()));
        }
    }

    public static class IndustrialCrusher extends TileProcessor {
        public IndustrialCrusher(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.CRUSHER, Part.DRIVE, 8, new MultiblockFrame(Pattern.industrialCrusher()));
        }
    }

    public static class IndustrialFurnace extends TileProcessor {
        public IndustrialFurnace(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.ELECTRIC_FURNACE, Part.HEATER, 8, new MultiblockFrame(Pattern.industrialFurnace()));
        }
    }

    public static class Cutter extends TileProcessor {
        public Cutter(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.CUTTER, Part.DRIVE);
        }
    }

    public static class Bender extends TileProcessor {
        public Bender(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.BENDER, Part.DRIVE);
        }
    }

    /** Hydroponics: plants rooted in water with nutrients under lamps; the seed comes back with the crop. Class I. */
    public static class Hydroponics extends TileProcessor {
        public Hydroponics(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.HYDROPONICS, Part.DRIVE);
        }
    }

    public static class Mixer extends TileProcessor {
        public Mixer(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.MIXER, Part.DRIVE);
        }
    }

    public static class Caster extends TileProcessor {
        public Caster(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.CASTER, Part.HEATER);
        }
    }

    /** The assembly table: the first machine of class II, it puts components together from many parts. */
    public static class Assembler extends TileProcessor {
        public Assembler(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.ASSEMBLER, Part.DRIVE);
            ownClass = mods.ohmworks.energy.PowerClass.II;
        }
    }

    /** The induction furnace: a ring of coils melts what no flame can, tungsten and chrome, and alloys of class II. */
    public static class InductionFurnace extends TileProcessor {
        public InductionFurnace(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.INDUCTION_FURNACE, Part.HEATER, 1, new MultiblockFrame(Pattern.inductionFurnace()));
        }
    }

    /** The crucible furnace: firebrick around a crucible, heated by fuel. Makes the first steel, slowly. */
    public static class Crucible extends TileProcessor {
        public Crucible(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.CRUCIBLE, Part.HEATER, 1, new MultiblockFrame(Pattern.crucible()));
            onlyPart(Part.HEATER);
        }
    }

    /** The refinery: heats shale and crude oil apart into transformer oil, bitumen and sulfur. Class II. */
    public static class Refinery extends TileProcessor {
        public Refinery(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.REFINERY, Part.HEATER);
            ownClass = mods.ohmworks.energy.PowerClass.II;
        }
    }

    /** The chemical reactor: acids, chlorine compounds, plastic and the doping of silicon. Class II. */
    public static class ChemicalReactor extends TileProcessor {
        public ChemicalReactor(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.CHEMICAL_REACTOR, Part.DRIVE);
            ownClass = mods.ohmworks.energy.PowerClass.II;
        }
    }

    /** The electrolytic bath: refines copper and reduces alumina to aluminium. The first machine of class III. */
    /** The cracker: breaks heavy fractions into lighter ones with steam or hydrogen. Class II. */
    public static class Cracker extends TileProcessor {
        public Cracker(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.CRACKER, Part.HEATER);
            ownClass = mods.ohmworks.energy.PowerClass.II;
        }
    }

    /** The desalter: washes the salt out of crude with water; the brine carries salt and lithium. Class II. */
    public static class Desalter extends TileProcessor {
        public Desalter(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.DESALTER, Part.DRIVE);
            ownClass = mods.ohmworks.energy.PowerClass.II;
        }
    }

    /** The evaporator: boils brine down into salt and lithium carbonate. Class II. */
    public static class Evaporator extends TileProcessor {
        public Evaporator(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.EVAPORATOR, Part.HEATER);
            ownClass = mods.ohmworks.energy.PowerClass.II;
        }
    }

    /** The hydrotreater: takes the sulfur out of sour crude with hydrogen. Class III. */
    public static class Hydrotreater extends TileProcessor {
        public Hydrotreater(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.HYDROTREATER, Part.HEATER);
            ownClass = mods.ohmworks.energy.PowerClass.III;
        }
    }

    /** The gas separator: splits refinery gas into methane and propane-butane by cooling. Class II. */
    public static class GasSeparator extends TileProcessor {
        public GasSeparator(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.GAS_SEPARATOR, Part.DRIVE);
            ownClass = mods.ohmworks.energy.PowerClass.II;
        }
    }

    /** The coker: bakes tar into petroleum coke. Class II. */
    public static class Coker extends TileProcessor {
        public Coker(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.COKER, Part.HEATER);
            ownClass = mods.ohmworks.energy.PowerClass.II;
        }
    }

    /** The vacuum distiller: fuel oil into lube oil, paraffin and residue. Class III. */
    public static class VacuumDistiller extends TileProcessor {
        public VacuumDistiller(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.VACUUM_DISTILLER, Part.HEATER);
            ownClass = mods.ohmworks.energy.PowerClass.III;
        }
    }


    // ------------------------------------------------------------------ 3.0 heavy industry

    /** The coke oven battery: coal into coke, tar and coke oven gas. */
    public static class CokeOven extends TileProcessor {
        public CokeOven(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.COKE_OVEN, Part.HEATER, 1, new MultiblockFrame(Pattern.cokeOven()));
        }
    }

    /** The large blast furnace: ore and coke into pig iron and slag; its top gas heats the blast in a hot stove. */
    public static class LargeBlastFurnace extends TileProcessor {
        public LargeBlastFurnace(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.LARGE_BLAST_FURNACE, Part.HEATER, 1, new MultiblockFrame(Pattern.largeBlastFurnace()));
        }
    }

    /** The hot stove: burns fuel gas to heat air for the large blast furnace. Class I. */
    public static class HotStove extends TileProcessor {
        public HotStove(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.HOT_STOVE, Part.HEATER);
        }
    }

    /** The oxygen converter: oxygen blown through pig iron, with a little scrap to cool it, gives steel fast. */
    public static class OxygenConverter extends TileProcessor {
        public OxygenConverter(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.OXYGEN_CONVERTER, Part.VESSEL, 1, new MultiblockFrame(Pattern.oxygenConverter()));
        }
    }

    /**
     * The electric arc furnace: melts scrap and pig iron into steel at class IV. Its pull is never steady: hard while
     * the arc bores into cold scrap, lighter over the flat bath, and flickering all the while, so the grid around it
     * sags unless it is strong or steadied. Its electrodes burn away.
     */
    public static class ArcFurnace extends TileProcessor {
        /** Pull while boring down and over the flat bath, as parts of the recipe's rate. */
        public static final double BORE = 1.5, BATH = 0.6, BORE_PART = 0.4;

        public ArcFurnace(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.ARC_FURNACE, Part.ELECTRODES, 1, new MultiblockFrame(Pattern.arcFurnace()));
        }

        @Override
        public double getRate() {
            double base = super.getRate();
            int max = getProgressMax();
            if (max <= 1) {
                return base;
            }
            double swing = getProgress() < max * BORE_PART ? BORE : BATH;
            long t = level == null ? 0 : level.getGameTime();
            double flicker = 0.85 + 0.3 * Math.floorMod(t * 7919L + worldPosition.hashCode(), 100L) / 100.0;
            return base * swing * flicker;
        }
    }


    /** The continuous caster: liquid steel into slabs, blooms, billets or ingots, by the circuit. Class III. */
    public static class ContinuousCaster extends TileProcessor {
        public ContinuousCaster(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.CONTINUOUS_CASTER, Part.DRIVE, 1, new MultiblockFrame(Pattern.continuousCaster()));
        }
    }

    /** The rolling mill: slabs, blooms and billets rolled into plate, coil, beams, rails and wire rod. Class III. */
    public static class RollingMill extends TileProcessor {
        public RollingMill(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.ROLLING_MILL, Part.DRIVE, 1, new MultiblockFrame(Pattern.rollingMill()));
        }
    }

    /** The pipe mill: billets pierced and rolled into trunk pipe or plain fluid pipe. Class III. */
    /** The helium liquefier: helium gas in, liquid helium out, at class IV. Its compressor is the drive that wears. */
    public static class HeliumLiquefier extends TileProcessor {
        public HeliumLiquefier(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.HELIUM_LIQUEFIER, Part.DRIVE);
            ownClass = mods.ohmworks.energy.PowerClass.IV;
        }
    }

    public static class PipeMill extends TileProcessor {
        public PipeMill(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.PIPE_MILL, Part.DRIVE);
            ownClass = mods.ohmworks.energy.PowerClass.III;
        }
    }

    /** The polymerizer: ethylene, vinyl chloride and tetrafluoroethylene into pellets, phenol into epoxy. Class II. */
    public static class Polymerizer extends TileProcessor {
        public Polymerizer(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.POLYMERIZER, Part.HEATER);
            ownClass = mods.ohmworks.energy.PowerClass.II;
        }
    }

    /** The extruder: melts pellets and pushes them through the die in its slot into sheets, tubes or cable coating. */
    public static class Extruder extends TileProcessor {
        public Extruder(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.EXTRUDER, Part.HEATER);
            ownClass = mods.ohmworks.energy.PowerClass.II;
        }
    }

    /** The injection molder: melts pellets and presses them into the mold in its slot. */
    public static class InjectionMolder extends TileProcessor {
        public InjectionMolder(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.INJECTION_MOLDER, Part.HEATER);
            ownClass = mods.ohmworks.energy.PowerClass.II;
        }
    }

    public static class ElectrolyticBath extends TileProcessor {
        public ElectrolyticBath(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.ELECTROLYTIC_BATH, Part.ELECTRODES);
            ownClass = mods.ohmworks.energy.PowerClass.III;
        }
    }

    /**
     * The photolithograph: prints chips on doped wafers, under the filters of a clean room. Class IV with Energy Input IV.
     * <p>
     * Dust seeps into the room all the time, three times as much in sandy country, and each load of wafers brings some;
     * the filters draw it out, the less the more they are clogged. Each die comes out whole with the chance
     * (1 - dust)^3: about 93 in 100 with new filters.
     */
    public static class Photolithograph extends TileProcessor {
        /** Dust in the air per tick, as a share. */
        public static final double LEAK = 0.0002;
        /** Brought in with each load of wafers. */
        public static final double PER_LOAD = 0.01;
        /** Share of the dust clean filters draw out per tick. */
        public static final double DRAW = 0.01;
        /** Extra filter wear per tick for each whole share of dust they catch. */
        public static final double CLOG = 0.2;

        private double dust;

        public Photolithograph(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.PHOTOLITHOGRAPH, Part.DRIVE, 1, new MultiblockFrame(Pattern.cleanroom()));
            addPart(Part.FILTERS);
        }

        /** Dust in the room, 0 to 1. */
        public double getDust() {
            return dust;
        }

        /** For tests. */
        public void setDust(double dust) {
            this.dust = Math.max(0, Math.min(1, dust));
        }

        /** The chance a die comes out whole. */
        public double yield() {
            return Math.pow(1 - dust, 3);
        }

        public boolean isSandy() {
            return level.getBiome(worldPosition).is(net.minecraftforge.common.Tags.Biomes.IS_SANDY);
        }

        /** One tick of the room's air: dust seeps in, the filters draw it out and clog. */
        public void air() {
            double filters = conditionExact(Part.FILTERS) / INTEGRITY;
            double drawn = dust * DRAW * filters;
            dust = Math.max(0, Math.min(1, dust + LEAK * (isSandy() ? 3 : 1) - drawn));
            if (mods.ohmworks.ModSettings.machineWear) {
                wear(Part.FILTERS, drawn / DRAW * CLOG * 0.05);
            }
        }

        @Override
        protected boolean work() {
            boolean worked = super.work();
            air();
            return worked;
        }

        @Override
        protected int passed(int output, int times) {
            if (output != 0 || times <= 0) {
                return times;
            }
            dust = Math.min(1, dust + PER_LOAD);
            double chance = this.yield();
            int whole = 0;
            for (int i = 0; i < times; i++) {
                whole += level.random.nextDouble() < chance ? 1 : 0;
            }
            return whole;
        }

        @Override
        public int guiExtraSize() {
            return 3;
        }

        /** Sag, dust in particles per litre (a thousand at the worst), the whole-die chance in percent. */
        @Override
        public int[] guiExtra() {
            return new int[] {statusFlag(), (int) Math.round(dust * 1000), (int) Math.round(this.yield() * 100)};
        }

        @Override
        public void load(CompoundTag tag) {
            super.load(tag);
            dust = tag.getDouble("Dust");
        }

        @Override
        protected void saveAdditional(CompoundTag tag) {
            tag.putDouble("Dust", dust);
            super.saveAdditional(tag);
        }
    }
}
