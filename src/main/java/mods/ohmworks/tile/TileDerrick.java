package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

import mods.ohmworks.energy.PowerClass;
import mods.ohmworks.fluid.ModFluids;
import mods.ohmworks.world.OilFields;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.fluids.FluidStack;

/**
 * The oil derrick: a steel base with a lattice tower over the bore. Standing over an oil field it first drills down to
 * the oil, a block of depth every {@link #DRILL_TICKS} ticks, then pumps crude oil out of its output hatches: fast
 * while the field is more than half full, slower as it empties, and at last a thin trickle that never ends. It needs
 * class II through an energy input.
 */
public class TileDerrick extends TileEnergy {

    public static final int EU_PER_TICK = 48;
    public static final int DRILL_TICKS = 20;
    /** mB a tick at most, and the trickle from a spent field. */
    public static final int MAX_RATE = 50, MIN_RATE = 3;
    private static final Part[] PARTS = {Part.WINDING, Part.DRIVE};

    private int bore, progress, rate;
    private boolean drilling;

    public TileDerrick(BlockPos pos, BlockState state) {
        super(pos, state, 20000, new Slots(0, 0, 0, 0), new Tanks(0, 1, OilFields::isCrude), new MultiblockFrame(Pattern.derrick()));
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    /** The field under the derrick; only the overworld has oil. */
    @Nullable
    public OilFields.Field field() {
        return level.dimension() == net.minecraft.world.level.Level.OVERWORLD ? OilFields.at(((net.minecraft.server.level.ServerLevel) level).getSeed(), worldPosition.getX(), worldPosition.getZ()) : null;
    }

    /** Blocks to drill from the derrick's foot down to the oil. */
    public int depth() {
        OilFields.Field field = field();
        return field == null ? 0 : Math.max(1, worldPosition.getY() - field.center.getY());
    }

    public int getBore() {
        return bore;
    }

    /** For tests. */
    public void setBore(int value) {
        bore = value;
    }

    /** How fast a field with this much left gives oil. */
    public static int rateFor(int left, int amount) {
        if (left <= 0) {
            return MIN_RATE;
        }
        double fullness = Math.min(1, 2.0 * left / amount);
        return MIN_RATE + (int) Math.round((MAX_RATE - MIN_RATE) * fullness);
    }

    @Override
    protected boolean work() {
        rate = 0;
        drilling = false;
        OilFields.Field field = field();
        boolean worked = false;
        int cost = isWorn(Part.DRIVE) ? EU_PER_TICK * 5 / 4 : EU_PER_TICK;
        if (field != null && powerClass().above(PowerClass.I) && energy >= cost) {
            if (bore < depth()) {
                energy -= cost;
                drilling = true;
                worked = true;
                if (++progress >= DRILL_TICKS) {
                    progress = 0;
                    bore++;
                }
            } else {
                int left = OilFields.remaining(level, field);
                int want = rateFor(left, field.amount);
                if (isSagging()) {
                    want = want * 3 / 4;
                }
                FluidStack held = tanks.get(0).getFluid();
                // crude of another grade still in the tank (pumped before 3.0 gave fields their grade) waits to be taken
                int room = !held.isEmpty() && held.getFluid() != field.fluid() ? 0
                        : tanks.get(0).getCapacity() - tanks.get(0).getFluidAmount();
                want = Math.min(want, room);
                if (want > 0) {
                    int got = left > 0 ? OilFields.drain(level, field, want) : want;
                    if (got > 0) {
                        energy -= cost;
                        tanks.produce(new FluidStack(field.fluid(), got));
                        rate = got;
                        worked = true;
                    }
                }
            }
        }
        pushFluid(0);
        return worked;
    }

    @Override
    public double getRate() {
        return rate;
    }

    @Override
    public String rateKey() {
        return "gui.ohmworks.rate_oil";
    }

    @Override
    public int guiExtraSize() {
        return 5;
    }

    /** Sag, bore, depth, thousands of mB left (-1 without a field), drilling. */
    @Override
    public int[] guiExtra() {
        OilFields.Field field = field();
        return new int[] {statusFlag(), bore, depth(),
                field == null ? -1 : OilFields.remaining(level, field) / 1000, drilling ? 1 : 0};
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        bore = tag.getInt("Bore");
        progress = tag.getInt("BoreProgress");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putInt("Bore", bore);
        tag.putInt("BoreProgress", progress);
        super.saveAdditional(tag);
    }
}
