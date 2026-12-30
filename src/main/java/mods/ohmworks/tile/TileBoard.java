package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

import mods.ohmworks.energy.PowerClass;
import mods.ohmworks.item.ItemFuse;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;

/**
 * The distribution board of a shop: energy comes in through energy inputs and goes out through energy outputs, up to
 * the class of the fuse in it. A higher class burns the fuse, not the machines behind it. Keeps count of what it gives.
 */
public class TileBoard extends TileSource {

    private static final double SMOOTH = 0.05;

    private double averageIn, averageOut;
    private long totalOut;
    private int inThisTick;
    /** 1 vital, 2 ordinary, 3 secondary: the dispatcher cuts secondary shops first when the stores run low. */
    private int priority = 2;
    private long shedUntil;
    /** Switched off by hand from a dispatcher's panel; stays off until switched on there. */
    private boolean manualOff;

    public TileBoard(BlockPos pos, BlockState state) {
        super(pos, state, 20000, PowerClass.II.limit, new Slots(0, 0, 0, 0, 1), null, new MultiblockFrame(Pattern.distributionBoard()));
    }

    @Nullable
    public PowerClass fuse() {
        ItemStack stack = inventory.getStackInSlot(slots.circuitSlot());
        return stack.getItem() instanceof ItemFuse ? ((ItemFuse) stack.getItem()).rating : null;
    }

    @Override
    protected boolean isValidCircuit(ItemStack stack) {
        return stack.getItem() instanceof ItemFuse;
    }

    @Override
    public PowerClass outputClass() {
        PowerClass fuse = fuse();
        return fuse == null ? PowerClass.I : fuse;
    }

    @Override
    protected int maxOutput() {
        PowerClass fuse = fuse();
        return fuse == null || !frame.isFormed() || isShed() || manualOff ? 0 : fuse.limit;
    }

    @Override
    public boolean takesHatchEnergy() {
        return true;
    }

    @Override
    public int receiveEu(int amount, PowerClass sent) {
        PowerClass fuse = fuse();
        if (fuse == null || isBroken()) {
            return 0;
        }
        if (sent.above(fuse)) {
            blow();
            return 0;
        }
        int accepted = receiveEu(amount);
        inThisTick += accepted;
        return accepted;
    }

    /** Energy above an input's class burns the fuse instead of the winding. */
    @Override
    void overload() {
        if (fuse() != null) {
            blow();
        }
    }

    private void blow() {
        inventory.setStackInSlot(slots.circuitSlot(), ItemStack.EMPTY);
        level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1F, 1.6F);
        if (level instanceof ServerLevel) {
            ((ServerLevel) level).sendParticles(ParticleTypes.LARGE_SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 1,
                    worldPosition.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0.01);
        }
        setChanged();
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
        totalOut += out;
        averageOut += (out - averageOut) * SMOOTH;
        averageIn += (inThisTick - averageIn) * SMOOTH;
        inThisTick = 0;
        if (isSagging()) {
            sagNet(sagUntil());
        }
        return out > 0;
    }

    public int getPriority() {
        return priority;
    }

    public void setPriority(int value) {
        priority = Math.max(1, Math.min(3, value));
        setChanged();
    }

    /** Switched off by a dispatcher until then. */
    public void shed(long until) {
        shedUntil = until;
    }

    public boolean isManualOff() {
        return manualOff;
    }

    public void setManualOff(boolean off) {
        manualOff = off;
        setChanged();
    }

    public boolean isShed() {
        return level != null && level.getGameTime() < shedUntil;
    }

    public double getAverageIn() {
        return averageIn;
    }

    public double getAverageOut() {
        return averageOut;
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
        return "gui.ohmworks.board_rate";
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        totalOut = tag.getLong("TotalOut");
        priority = tag.contains("Priority") ? tag.getInt("Priority") : 2;
        manualOff = tag.getBoolean("ManualOff");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putLong("TotalOut", totalOut);
        tag.putInt("Priority", priority);
        tag.putBoolean("ManualOff", manualOff);
        super.saveAdditional(tag);
    }
}
