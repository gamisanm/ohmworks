package mods.ohmworks.tile;

import mods.ohmworks.shaft.IShaftConsumer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;

/**
 * The dynamo: turns rotation from the shaft into electricity of class I, 2 RU for 1 EU, up to {@link #MAX_IN} RU a
 * tick. The way from the workshop to the electric age.
 */
public class TileDynamo extends TileSource implements IShaftConsumer {

    public static final int MAX_IN = 20;
    private static final Part[] PARTS = {Part.WINDING, Part.DRIVE};

    private int carry;
    private int lastIn;
    private long lastTick = -10;

    public TileDynamo() {
        super(4000, LOW_VOLTAGE, new Slots(0, 0, 0, 0), null, null);
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    @Override
    public boolean shaftConnects(EnumFacing side) {
        return true;
    }

    @Override
    public int shaftDemand() {
        if (isBroken()) {
            return 0;
        }
        return Math.max(0, Math.min(MAX_IN, (getCapacity() - energy) * 2 - carry));
    }

    @Override
    public void shaftReceive(int amount) {
        if (amount > 0) {
            carry += amount;
            energy = Math.min(getCapacity(), energy + carry / 2);
            carry %= 2;
            lastTick = world.getTotalWorldTime();
        }
        lastIn = amount;
    }

    private boolean turning() {
        return lastIn > 0 && world.getTotalWorldTime() - lastTick <= 1;
    }

    @Override
    protected boolean work() {
        push();
        return turning();
    }

    @Override
    public double getRate() {
        return turning() ? lastIn / 2.0 : 0;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        carry = tag.getInteger("Carry");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setInteger("Carry", carry);
        return super.writeToNBT(tag);
    }
}
