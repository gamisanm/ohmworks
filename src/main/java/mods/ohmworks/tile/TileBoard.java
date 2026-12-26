package mods.ohmworks.tile;

import javax.annotation.Nullable;

import mods.ohmworks.energy.PowerClass;
import mods.ohmworks.item.ItemFuse;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.WorldServer;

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

    public TileBoard() {
        super(20000, PowerClass.II.limit, new Slots(0, 0, 0, 0, 1), null, new MultiblockFrame(Pattern.distributionBoard()));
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
        world.playSound(null, pos, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, 1F, 1.6F);
        if (world instanceof WorldServer) {
            ((WorldServer) world).spawnParticle(EnumParticleTypes.SMOKE_LARGE, pos.getX() + 0.5, pos.getY() + 1,
                    pos.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0.01);
        }
        markDirty();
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
        markDirty();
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
        markDirty();
    }

    public boolean isShed() {
        return world != null && world.getTotalWorldTime() < shedUntil;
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
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        totalOut = tag.getLong("TotalOut");
        priority = tag.hasKey("Priority") ? tag.getInteger("Priority") : 2;
        manualOff = tag.getBoolean("ManualOff");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setLong("TotalOut", totalOut);
        tag.setInteger("Priority", priority);
        tag.setBoolean("ManualOff", manualOff);
        return super.writeToNBT(tag);
    }
}
