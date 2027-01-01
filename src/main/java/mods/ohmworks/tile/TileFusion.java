package mods.ohmworks.tile;

import java.util.Collections;

import mods.ohmworks.ModContent;
import mods.ohmworks.ModSettings;
import mods.ohmworks.energy.PowerClass;
import mods.ohmworks.fluid.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

/**
 * The tokamak: a class V power plant that has to be run, not just built.
 * <p>
 * <b>Start.</b> With its magnets cold (liquid helium), deuterium in and {@link #START} EU in its buffer, it starts:
 * the heaters draw up to {@link #HEATER_DRAW} EU a tick from the buffer and warm the plasma. A weak grid can still
 * start it, by filling the buffer first; the buffer running dry before ignition lets the plasma fizzle out.
 * <p>
 * <b>Burn.</b> The plasma heats itself in proportion to the square of its density and to how far it is above
 * 50 MK, and loses heat in proportion to its temperature. Past {@link #IGNITION} at full density it heats itself
 * faster than it cools, so it keeps climbing: past {@link #LIMIT} it disrupts. Nothing explodes, but the divertor
 * takes a hard hit and the start has to be paid again. A redstone signal into the controller cuts the fuel feed in
 * proportion to its strength, the density follows, and the plasma cools: a controller rule "bar above 80%, signal"
 * holds it by itself.
 * <p>
 * <b>Fuel.</b> Deuterium always; tritium when there is any, for four times the power. The breeding blanket turns
 * lithium pebbles into tritium with each reaction, a little more than the burn takes, into its own tritium tank, the
 * surplus to an output. Without pebbles the tritium runs out, and deuterium alone cannot keep the plasma lit.
 * <p>
 * <b>Output.</b> The heat boils water into superheated steam for the steam turbines; heat with no water to take it
 * wears the divertor. The magnets boil off liquid helium, which comes back out as gas with the helium ash.
 */
public class TileFusion extends TileEnergy {

    public static final int CAPACITY = 25_000_000, START = 20_000_000, HEATER_DRAW = 16384;
    /** Temperatures in MK. */
    public static final double IGNITION = 100, HOLD = 110, LIMIT = 200, FIZZLE = 30, AMBIENT = 20;
    /** Heat lost per tick per MK; self-heating per tick at full power; heaters at full draw. */
    public static final double LOSS = 0.002, SELF = 0.4, HEAT = 0.15;
    /** How fast the density follows the fuel feed, per tick. */
    public static final double RELAX = 0.02;
    /** Deuterium-only burns at this part of the power. */
    public static final double DD = 0.25;
    /** Per tick at full power: superheated steam, deuterium and tritium burnt, tritium bred, helium ash. */
    public static final int STEAM = 2048;
    public static final double FUEL = 0.1, BREED = 0.11, ASH = 0.1;
    public static final int HELIUM_BOIL = 1, PEBBLE_TRITIUM = 500;
    public static final double DISRUPTION_WEAR = 150, DRY_WEAR = 0.5;
    private static final Part[] PARTS = {Part.WINDING, Part.DIVERTOR};

    private boolean running, disrupted;
    private double temperature = AMBIENT, density, power;
    private double fuelCarry, breedCarry, ashCarry, pebble;
    private int made;
    /** Ticks the plasma has burnt above ignition since it was lit, for the advancements. */
    private int burnt;
    /** A minute above ignition without a disruption holds the plasma, for the advancement. */
    public static final int HELD_TICKS = 1200;

    public TileFusion(BlockPos pos, BlockState state) {
        super(pos, state, CAPACITY, new Slots(1, 0, 0, 0),
                new Tanks(4, 3, f -> f == Fluids.WATER || f == ModFluids.deuterium || f == ModFluids.tritium
                        || f == ModFluids.liquidHelium, 32000),
                new MultiblockFrame(Pattern.tokamak()));
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    @Override
    protected boolean isValidInput(ItemStack stack) {
        return stack.getItem() == ModContent.stack("breeder_pebbles", 1).getItem();
    }

    public boolean isRunning() {
        return running;
    }

    public double getTemperature() {
        return temperature;
    }

    public double getDensity() {
        return density;
    }

    /** Fusion power last tick: 1 is full density and tritium at 150 MK. */
    public double getPower() {
        return power;
    }

    public boolean wasDisrupted() {
        return disrupted;
    }

    /** The blanket's pebble slot, for tests. */
    public ItemStack getPebbles() {
        return inventory.getStackInSlot(0);
    }

    public void setPebbles(ItemStack stack) {
        inventory.setStackInSlot(0, stack);
    }

    /** For tests. */
    public void setPlasma(double temperature, double density) {
        this.temperature = temperature;
        this.density = density;
        running = true;
    }

    private int amount(Fluid fluid) {
        return tanks.amountOf(new FluidStack(fluid, 1));
    }

    @Override
    protected boolean work() {
        power = 0;
        made = 0;
        boolean cold = amount(ModFluids.liquidHelium) >= HELIUM_BOIL;
        if (!running) {
            temperature = Math.max(AMBIENT, temperature - LOSS * temperature);
            density = 0;
            if (cold && amount(ModFluids.deuterium) > 0 && energy >= START && powerClass() == PowerClass.V) {
                running = true;
                disrupted = false;
                burnt = 0;
                level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5F, 0.6F);
                setChanged();
            }
            pushOutputs();
            return false;
        }
        if (!cold) { // a quench: the magnets warm up and let go of the plasma
            wear(Part.WINDING, 100);
            disrupt();
            return false;
        }
        tanks.use(new FluidStack(ModFluids.liquidHelium, HELIUM_BOIL));
        output(ModFluids.helium, HELIUM_BOIL);

        int signal = level.getBestNeighborSignal(worldPosition);
        double feed = amount(ModFluids.deuterium) > 0 ? (15 - signal) / 15.0 : 0;
        density += (feed - density) * RELAX;
        boolean tritium = amount(ModFluids.tritium) > 0;
        double reactions = density * density * Math.max(0, (temperature - 50) / 100);
        power = reactions * (tritium ? 1 : DD) * (isWorn(Part.DIVERTOR) ? 0.75 : 1);

        double heat = 0;
        if (temperature < HOLD && energy > 0) {
            int draw = Math.min(HEATER_DRAW, energy);
            energy -= draw;
            heat = HEAT * draw / HEATER_DRAW;
        }
        double before = temperature;
        temperature += heat + SELF * power - LOSS * temperature;
        if (before < IGNITION && temperature >= IGNITION) {
            grant("ignition");
        }
        burnt = temperature >= IGNITION ? burnt + 1 : 0;
        if (burnt == HELD_TICKS) {
            grant("plasma_held");
        }

        burn(tritium);
        breed(reactions);
        boil();
        pushOutputs();

        if (temperature > LIMIT) {
            disrupt();
            return false;
        }
        if (temperature < FIZZLE && heat == 0) {
            running = false; // it went out quietly: no harm, but the start is lost
            setChanged();
            return false;
        }
        return true;
    }

    private void burn(boolean tritium) {
        fuelCarry += power * FUEL;
        int whole = (int) fuelCarry;
        if (whole > 0) {
            fuelCarry -= whole;
            tanks.use(new FluidStack(ModFluids.deuterium, whole));
            if (tritium) {
                tanks.use(new FluidStack(ModFluids.tritium, whole));
            }
        }
        ashCarry += power * ASH;
        if (ashCarry >= 1) {
            output(ModFluids.helium, (int) ashCarry);
            ashCarry -= (int) ashCarry;
        }
    }

    /** Each reaction sends a neutron into the blanket; with lithium in it, it makes tritium. */
    private void breed(double reactions) {
        if (reactions <= 0) {
            return;
        }
        if (pebble <= 0) {
            ItemStack stack = inventory.getStackInSlot(0);
            if (stack.isEmpty() || !isValidInput(stack)) {
                return;
            }
            stack.shrink(1);
            pebble += PEBBLE_TRITIUM;
        }
        double bred = Math.min(pebble, reactions * BREED);
        pebble -= bred;
        breedCarry += bred;
        int whole = (int) breedCarry;
        if (whole > 0) {
            breedCarry -= whole;
            FluidStack t = new FluidStack(ModFluids.tritium, whole);
            int kept = tanks.fill(t, IFluidHandler.FluidAction.EXECUTE);
            if (kept < whole) {
                output(ModFluids.tritium, whole - kept);
            }
        }
    }

    private void boil() {
        int want = (int) (power * STEAM);
        if (want <= 0) {
            return;
        }
        made = Math.min(want, amount(Fluids.WATER));
        while (made > 0 && !tanks.fitsOutputs(Collections.singletonList(new FluidStack(ModFluids.superheatedSteam, made)), 1)) {
            made /= 2;
        }
        if (made > 0) {
            tanks.use(new FluidStack(Fluids.WATER, made));
            tanks.produce(new FluidStack(ModFluids.superheatedSteam, made));
        }
        double dry = 1 - made / (double) want;
        if (dry > 0.01 && ModSettings.machineWear) {
            wear(Part.DIVERTOR, DRY_WEAR * dry);
            smoke(20);
        }
    }

    private void grant(String what) {
        TileTower.grant(level, new net.minecraft.resources.ResourceLocation(mods.ohmworks.Ohmworks.MOD_ID, what), worldPosition, 24);
    }

    private void output(Fluid fluid, int amount) {
        FluidStack stack = new FluidStack(fluid, amount);
        if (tanks.fitsOutputs(Collections.singletonList(stack), 1)) {
            tanks.produce(stack);
        }
    }

    private void pushOutputs() {
        for (int i = tanks.inputs; i < tanks.size(); i++) {
            pushFluid(i);
        }
    }

    private void disrupt() {
        running = false;
        disrupted = true;
        temperature = AMBIENT;
        density = 0;
        power = 0;
        if (ModSettings.machineWear) {
            wear(Part.DIVERTOR, DISRUPTION_WEAR);
        }
        level.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 2F, 0.5F);
        level.playSound(null, worldPosition, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 0.6F, 1.6F);
        smoke(1);
        setChanged();
    }

    private void smoke(int every) {
        if (age() % every == 0 && level instanceof ServerLevel) {
            ((ServerLevel) level).sendParticles(ParticleTypes.LARGE_SMOKE, worldPosition.getX() + 0.5,
                    worldPosition.getY() + 1.2, worldPosition.getZ() + 0.5, 6, 0.6, 0.2, 0.6, 0.02);
        }
    }

    /** The divertor wears with the burn, as hard as the plasma runs. */
    @Override
    protected void wearFromWork() {
        double rate = WORK_WEAR * ModSettings.workWear * power;
        if (rate > 0) {
            wear(Part.DIVERTOR, rate);
        }
    }

    // ------------------------------------------------------------------ the window

    @Override
    public Idle idle() {
        if (frame != null && !frame.isFormed()) {
            return Idle.NOT_FORMED;
        }
        if (powerClass() != PowerClass.V) {
            return Idle.LOW_CLASS;
        }
        if (neededFluid() != null) {
            return Idle.NEEDS_FLUID;
        }
        if (energy < START) {
            return disrupted ? Idle.DISRUPTED : Idle.CHARGING;
        }
        return Idle.NONE;
    }

    /** Cold magnets first, then fuel. */
    @Override
    public Fluid neededFluid() {
        if (amount(ModFluids.liquidHelium) < HELIUM_BOIL) {
            return ModFluids.liquidHelium;
        }
        return amount(ModFluids.deuterium) <= 0 ? ModFluids.deuterium : null;
    }

    @Override
    public int barValue() {
        return (int) temperature;
    }

    @Override
    public int barMax() {
        return (int) LIMIT;
    }

    @Override
    public String barKey() {
        return "gui.ohmworks.plasma";
    }

    /** While it runs, the fusion power; while it waits, how full the buffer is towards a start. */
    @Override
    public double getRate() {
        return running ? power * 100 : Math.min(100, energy * 100.0 / START);
    }

    @Override
    public String rateKey() {
        return level != null && getBlockState().getValue(mods.ohmworks.block.BlockMachine.ACTIVE)
                ? "gui.ohmworks.rate_fusion" : "gui.ohmworks.rate_charge";
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        running = tag.getBoolean("Running");
        disrupted = tag.getBoolean("Disrupted");
        temperature = tag.contains("Temperature") ? tag.getDouble("Temperature") : AMBIENT;
        density = tag.getDouble("Density");
        fuelCarry = tag.getDouble("FuelCarry");
        breedCarry = tag.getDouble("BreedCarry");
        ashCarry = tag.getDouble("AshCarry");
        pebble = tag.getDouble("Pebble");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putBoolean("Running", running);
        tag.putBoolean("Disrupted", disrupted);
        tag.putDouble("Temperature", temperature);
        tag.putDouble("Density", density);
        tag.putDouble("FuelCarry", fuelCarry);
        tag.putDouble("BreedCarry", breedCarry);
        tag.putDouble("AshCarry", ashCarry);
        tag.putDouble("Pebble", pebble);
        super.saveAdditional(tag);
    }
}
