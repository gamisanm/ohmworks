package mods.ohmworks.tile;

import mods.ohmworks.ModContent;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import mods.ohmworks.ModSettings;
import mods.ohmworks.energy.PowerClass;
import mods.ohmworks.fluid.ModFluids;
import mods.ohmworks.item.ItemCircuit;
import net.minecraft.nbt.CompoundTag;

/**
 * The substation: oil-cooled transformers between steel floor and roof, radiators along the sides. It takes energy
 * through its energy inputs at their class and gives it out of its energy outputs at the class the programmed
 * circuit picks (1 to 4; class III without one), up to four times that class per tick. The transformer oil ages as
 * energy passes.
 * <p>
 * It heats with the square of its load and cools towards the air around it, which is as warm as the biome. Oil cools
 * the cores four times better than air, and each radiator with water against it adds a quarter. Above
 * {@link #DERATE} it gives less, above {@link #HOT} the winding wears and the oil ages faster, and at {@link #TRIP}
 * the protection switches it off until it is down to {@link #RESET}. Dry, it holds about a quarter of its load.
 */
public class TileSubstation extends TileSource {

    /** Energy that ages one mB of oil. */
    public static final int EU_PER_MB = 4000;
    /** Share lost in the cores. */
    public static final double LOSS = 0.02;
    /** How long one overloaded tick keeps the grid behind it sagging. */
    public static final int SAG_TICKS = 40;
    private static final double SMOOTH = 0.05;

    /** Degrees per tick at full load. */
    public static final double HEAT = 0.075;
    /** Share of the difference to the air lost per tick, with oil: steady at full load 90 degrees over the air. */
    public static final double COOL_OIL = 1 / 1200D;
    /** Without oil the cores cool four times worse. */
    public static final double COOL_DRY = COOL_OIL / 4;
    /** Each radiator with water against it cools this much more. */
    public static final double WATER_BONUS = 0.25;
    /** Each radiator a cryo cooler chills cools this much more. */
    public static final double COLD_BONUS = 1.0;
    public static final int DERATE = 90, HOT = 110, TRIP = 130, RESET = 70;

    private double temperature = Double.NaN;
    private boolean tripped;
    private int wetRadiators, coldRadiators;
    /** Ticks of {@link #heat} since the radiators were last counted. */
    private int sinceCount = 100;

    private double averageOut;
    private boolean overloaded;
    private long totalOut;
    private double oilAge;
    private double lossCarry;

    public TileSubstation(BlockPos pos, BlockState state) {
        super(pos, state, 200000, PowerClass.III.limit, new Slots(0, 0, 0, 0, 1), ModFluids.transformerOil,
                new MultiblockFrame(Pattern.substation()));
    }

    @Override
    public PowerClass outputClass() {
        int number = ItemCircuit.number(inventory.getStackInSlot(slots.circuitSlot()));
        return number >= 1 && number <= 5 ? PowerClass.values()[number - 1] : PowerClass.III;
    }

    /** It takes what its energy inputs take. */
    @Override
    public PowerClass powerClass() {
        return frame.powerClass();
    }

    @Override
    public boolean takesHatchEnergy() {
        return true;
    }

    public boolean hasOil() {
        return tanks.get(0).getFluidAmount() > 0;
    }

    @Override
    protected int maxOutput() {
        if (!frame.isFormed()) {
            return 0;
        }
        return (int) (rated() * derating());
    }

    /** Four times the output class, before heat takes its share. */
    public int rated() {
        return outputClass().limit * 4;
    }

    /** Share of the rated output it may give at this temperature: all below {@link #DERATE}, none once tripped. */
    public double derating() {
        if (tripped) {
            return 0;
        }
        double t = Double.isNaN(temperature) ? 0 : temperature;
        return t <= DERATE ? 1 : Math.max(0.1, 1 - (t - DERATE) / (TRIP - DERATE) * 0.9);
    }

    /** The air around it, in degrees: from the biome, 21 on plains, 45 in the desert, 5 in the snow. */
    public double ambient() {
        float biome = level.getBiome(worldPosition).value().getBaseTemperature();
        return Math.max(-10, Math.min(50, 5 + 20 * biome));
    }

    public double getTemperature() {
        return Double.isNaN(temperature) ? ambient() : temperature;
    }

    public boolean isTripped() {
        return tripped;
    }

    public int getWetRadiators() {
        return wetRadiators;
    }

    public int getColdRadiators() {
        return coldRadiators;
    }

    /** Counts the radiators near the controller chilled by a cryo cooler, and of the rest those with water on some side. */
    private void countRadiators() {
        int wet = 0, cold = 0;
        for (net.minecraft.core.BlockPos at : net.minecraft.core.BlockPos.betweenClosed(worldPosition.offset(-3, -3, -3), worldPosition.offset(3, 3, 3))) {
            if (level.getBlockState(at).getBlock() != mods.ohmworks.ModContent.RADIATOR) {
                continue;
            }
            if (TileCooler.chills(level, at)) {
                cold++;
                continue;
            }
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                if (level.getBlockState(at.relative(side)).getFluidState().is(net.minecraft.tags.FluidTags.WATER)) {
                    wet++;
                    break;
                }
            }
        }
        coldRadiators = Math.min(6, cold);
        wetRadiators = Math.min(6 - coldRadiators, wet);
    }

    /** Sets the temperature, the protection reset with it below the trip point. */
    public void setTemperature(double degrees) {
        temperature = degrees;
        tripped = degrees >= TRIP;
    }

    /** One tick of heating by the load just given (EU this tick) and cooling towards the air. */
    public void heat(int out) {
        double air = ambient();
        if (Double.isNaN(temperature)) {
            temperature = air;
        }
        if (++sinceCount >= 100) {
            sinceCount = 0;
            countRadiators();
        }
        double load = rated() > 0 ? out / (double) rated() : 0;
        double cool = (hasOil() ? COOL_OIL : COOL_DRY) * (1 + WATER_BONUS * wetRadiators + COLD_BONUS * coldRadiators);
        temperature += HEAT * load * load - cool * (temperature - air);
        if (temperature >= TRIP) {
            tripped = true;
        } else if (tripped && temperature <= RESET) {
            tripped = false;
        }
        if (temperature > HOT && ModSettings.machineWear) {
            wear(Part.WINDING, 0.025 * (temperature - HOT)); // at the trip point as fast as dry cores burned before
        }
    }

    /** Hot oil ages faster: twice as fast for every 15 degrees over 85. */
    private double agingFactor() {
        return temperature > 85 ? Math.pow(2, (temperature - 85) / 15) : 1;
    }

    @Override
    public int receiveEu(int amount) {
        int accepted = super.receiveEu(amount);
        lossCarry += accepted * LOSS;
        int lost = (int) lossCarry;
        energy -= lost;
        lossCarry -= lost;
        return accepted;
    }

    /** A store or a link in the grid: standing still is no fault. (The solar panel tells its weather itself.) */
    @Override
    public Idle idle() {
        return frame != null && !frame.isFormed() ? Idle.NOT_FORMED : Idle.NONE;
    }

    @Override
    protected boolean work() {
        int before = energy;
        push();
        int out = before - energy;
        heat(out);
        totalOut += out;
        averageOut += (out - averageOut) * SMOOTH;
        // At its limit, or drained by more than comes in: the grid behind it sags, and so does one behind a sagging one.
        int max = maxOutput();
        overloaded = max > 0 && out > 0 && (out >= max * 0.95 || energy < max / 10);
        if (overloaded) {
            sagNet(level.getGameTime() + SAG_TICKS);
        } else if (isSagging()) {
            sagNet(sagUntil());
        }
        if (out > 0) {
            if (hasOil()) {
                oilAge += out / (double) EU_PER_MB * agingFactor();
                int used = (int) oilAge;
                if (used > 0) {
                    tanks.get(0).drain(used, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                    oilAge -= used;
                }
            }
        }
        return out > 0 || tripped;
    }

    @Override
    public int guiExtraSize() {
        return 6;
    }

    /** Sag, the temperature in tenths of a degree, the share it may give in percent, tripped, wet and chilled radiators. */
    @Override
    public int[] guiExtra() {
        return new int[] {statusFlag(), (int) Math.round(getTemperature() * 10), (int) Math.round(derating() * 100),
                tripped ? 1 : 0, wetRadiators, coldRadiators};
    }

    public boolean isOverloaded() {
        return overloaded;
    }

    public long getTotalOut() {
        return totalOut;
    }

    @Override
    public double getRate() {
        return averageOut;
    }

    @Override
    public String rateKey() {
        return "gui.ohmworks.board_rate"; // the tank beside it shows whether there is oil
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        totalOut = tag.getLong("TotalOut");
        oilAge = tag.getDouble("OilAge");
        temperature = tag.contains("Temperature") ? tag.getDouble("Temperature") : Double.NaN;
        tripped = tag.getBoolean("Tripped");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putLong("TotalOut", totalOut);
        tag.putDouble("OilAge", oilAge);
        if (!Double.isNaN(temperature)) {
            tag.putDouble("Temperature", temperature);
        }
        tag.putBoolean("Tripped", tripped);
        super.saveAdditional(tag);
    }
}
