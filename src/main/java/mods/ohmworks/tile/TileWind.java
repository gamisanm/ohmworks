package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

/** The higher it stands, the more it makes: up to 6 EU/t, half as much again in rain. Needs open sky. */
public class TileWind extends TileSource {

    private int output;

    private static final Part[] PARTS = {Part.WINDING, Part.DRIVE};

    @Override
    public Part[] parts() {
        return PARTS;
    }

    public TileWind(BlockPos pos, BlockState state) {
        super(pos, state, 4000, LOW_VOLTAGE, new Slots(0, 0, 0, 0), null, null);
    }

    /** It needs open sky and height: the wind starts above Y 72. */
    @Override
    public Idle idle() {
        return !level.canSeeSky(worldPosition.above()) ? Idle.NO_SKY : output == 0 ? Idle.NO_WIND : super.idle();
    }

    @Override
    protected boolean work() {
        if (level.getGameTime() % 20 == 0) {
            boolean open = level.dimensionType().hasSkyLight() && level.canSeeSky(worldPosition.above());
            int wind = open ? Math.max(0, Math.min(6, (worldPosition.getY() - 60) / 12)) : 0;
            output = level.isRaining() ? wind * 3 / 2 : wind;
        }
        boolean producing = output > 0 && energy < getCapacity();
        if (producing) {
            energy = Math.min(getCapacity(), energy + output);
        }
        push();
        return producing;
    }

    @Override
    public double getRate() {
        return output;
    }
}
