package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import mods.ohmworks.shaft.IShaftConsumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;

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

    public TileDynamo(BlockPos pos, BlockState state) {
        super(pos, state, 4000, LOW_VOLTAGE, new Slots(0, 0, 0, 0), null, null);
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    @Override
    public boolean shaftConnects(Direction side) {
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
            lastTick = level.getGameTime();
        }
        lastIn = amount;
    }

    private boolean turning() {
        return lastIn > 0 && level.getGameTime() - lastTick <= 1;
    }

    /** It needs a turning shaft. */
    @Override
    public Idle idle() {
        return !turning() ? Idle.NO_ROTATION : super.idle();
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
    public void load(CompoundTag tag) {
        super.load(tag);
        carry = tag.getInt("Carry");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putInt("Carry", carry);
        super.saveAdditional(tag);
    }
}
