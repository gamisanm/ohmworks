package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

/**
 * Produces energy from the sun. The output follows the sun's height (all of it at noon, none at night), drops in
 * rain ({@link #RAIN}) and thunder ({@link #THUNDER}), and falls as dust settles on the glass: up to
 * {@link #DUST_LOSS} less when fully dusty. Rain washes the dust off; a panel brush cleans by hand. In dry biomes,
 * where it never rains, dust settles twice as fast.
 */
public class TileSolar extends TileSource {

    public static final double RAIN = 0.4, THUNDER = 0.15, DUST_LOSS = 0.6;
    /** Dust in thousandths. It settles one step every {@link #DUST_PERIOD} looks, a full coat in five days. */
    public static final int DUST_MAX = 1000, DUST_PERIOD = 6, WASH = 25;
    public static final int CLEAR = 0, RAINY = 1, STORMY = 2, NO_SKY = 3;

    private final int output;
    private int dust;
    private int looks;
    /** What the last look saw: the sun's share (0..1), the weather, and the output that follows. */
    private double sun;
    private int weather = NO_SKY;
    private double rate;
    /** Fractions of an EU carried from tick to tick, so a 1 EU/t panel at a low sun still gives its part. */
    private double carry;

    public TileSolar(BlockPos pos, BlockState state) {
        this(pos, state, 1);
    }

    protected TileSolar(BlockPos pos, BlockState state, int output) {
        super(pos, state, 1000 * output, LOW_VOLTAGE, new Slots(0, 0, 0, 0), null, null);
        this.output = output;
    }

    public static class Advanced extends TileSolar {
        public Advanced(BlockPos pos, BlockState state) {
            super(pos, state, 8);
        }
    }

    public int getDust() {
        return dust;
    }

    public void setDust(int dust) {
        this.dust = Mth.clamp(dust, 0, DUST_MAX);
        setChanged();
    }

    /** The panel brush. */
    public boolean clean() {
        boolean was = dust > 0;
        setDust(0);
        return was;
    }

    /** The sun's share at this moment: 1 at noon, 0 from sunset to sunrise. */
    public static double sunHeight(net.minecraft.world.level.Level level) {
        double h = Math.cos(level.getTimeOfDay(1F) * Math.PI * 2);
        return Mth.clamp((h - 0.05) / 0.95, 0, 1);
    }

    private void look() {
        boolean sky = level.dimensionType().hasSkyLight() && level.canSeeSky(worldPosition.above());
        boolean dry = !level.getBiome(worldPosition).value().hasPrecipitation();
        boolean raining = level.isRaining() && !dry;
        weather = !sky ? NO_SKY : raining && level.isThundering() ? STORMY : raining ? RAINY : CLEAR;
        sun = sky ? sunHeight(level) : 0;
        if (raining && sky) {
            dust = Math.max(0, dust - WASH);
        } else if (++looks % DUST_PERIOD == 0 && dust < DUST_MAX) {
            dust = Math.min(DUST_MAX, dust + (dry ? 2 : 1));
        }
        double w = weather == STORMY ? THUNDER : weather == RAINY ? RAIN : weather == CLEAR ? 1 : 0;
        rate = output * sun * w * (1 - DUST_LOSS * dust / DUST_MAX);
    }

    /** A store or a link in the grid: standing still is no fault. (The solar panel tells its weather itself.) */
    @Override
    public Idle idle() {
        return frame != null && !frame.isFormed() ? Idle.NOT_FORMED : Idle.NONE;
    }

    @Override
    protected boolean work() {
        if (level.getGameTime() % 20 == 0) {
            look();
        }
        boolean producing = rate > 0 && energy < getCapacity();
        if (producing) {
            carry += rate;
            int whole = (int) carry;
            carry -= whole;
            energy = Math.min(getCapacity(), energy + whole);
        }
        push();
        return producing;
    }

    @Override
    public double getRate() {
        return rate;
    }

    /** {flag, sun %, weather, dust %, output in hundredths of an EU/t}. */
    @Override
    public int[] guiExtra() {
        return new int[] {statusFlag(), (int) Math.round(sun * 100), weather, dust / 10, (int) Math.round(rate * 100)};
    }

    @Override
    public int guiExtraSize() {
        return 5;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        dust = Mth.clamp(tag.getInt("Dust"), 0, DUST_MAX);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putInt("Dust", dust);
        super.saveAdditional(tag);
    }
}
