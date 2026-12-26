package mods.ohmworks.tile;

/** The higher it stands, the more it makes: up to 6 EU/t, half as much again in rain. Needs open sky. */
public class TileWind extends TileSource {

    private int output;

    private static final Part[] PARTS = {Part.WINDING, Part.DRIVE};

    @Override
    public Part[] parts() {
        return PARTS;
    }

    public TileWind() {
        super(4000, LOW_VOLTAGE, new Slots(0, 0, 0, 0), null, null);
    }

    @Override
    protected boolean work() {
        if (world.getTotalWorldTime() % 20 == 0) {
            boolean open = world.provider.hasSkyLight() && world.canSeeSky(pos.up());
            int wind = open ? Math.max(0, Math.min(6, (pos.getY() - 60) / 12)) : 0;
            output = world.isRaining() ? wind * 3 / 2 : wind;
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
