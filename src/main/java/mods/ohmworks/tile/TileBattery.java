package mods.ohmworks.tile;

import mods.ohmworks.item.ItemElectric;
import net.minecraft.util.EnumFacing;

/** Stores energy and charges items. At first the front is the output and the other five sides are inputs. */
public class TileBattery extends TileSource {

    public TileBattery() {
        this(40000, LOW_VOLTAGE);
    }

    protected TileBattery(int capacity, int limit) {
        super(capacity, limit, new Slots(0, 0, 0, 1), null, null);
    }

    public static class EnergyCell extends TileBattery {
        public EnergyCell() {
            super(400000, MEDIUM_VOLTAGE);
        }
    }

    @Override
    protected boolean work() {
        energy -= ItemElectric.charge(inventory.getStackInSlot(slots.firstCharging()), Math.min(energy, outputLimit));
        push();
        return false;
    }

    @Override
    protected SideMode[] modes() {
        return new SideMode[] {SideMode.INPUT, SideMode.OUTPUT, SideMode.OFF};
    }

    @Override
    protected SideMode defaultMode(MachineSide side) {
        return side == MachineSide.FRONT ? SideMode.OUTPUT : SideMode.INPUT;
    }

    @Override
    public boolean acceptsFrom(EnumFacing side) {
        return getMode(side).allowsInput();
    }
}
