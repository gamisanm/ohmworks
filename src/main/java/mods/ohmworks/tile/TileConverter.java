package mods.ohmworks.tile;

import javax.annotation.Nullable;

import mods.ohmworks.ModSettings;
import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.energy.PowerClass;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.energy.CapabilityEnergy;
import net.minecraftforge.energy.IEnergyStorage;

/**
 * Joins the EU network to machines of other mods, which speak Forge Energy (FE). The front is the FE side, the other
 * five sides are EU at class II. By default it takes EU and hands FE out of the front, pushing it into whatever stands
 * there and letting FE cables pull it; sneak-right-click with an empty hand turns it round, to take FE at the front and
 * send EU. One EU is {@link ModSettings#feRatio} FE.
 */
public class TileConverter extends TileSource {

    public static final int CAPACITY = 20000;

    /** False: EU in, FE out at the front. True: FE in at the front, EU out. */
    private boolean toEu;
    /** FE taken in that does not make a whole EU yet. */
    private int feLeft;

    private final IEnergyStorage storage = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            if (!toEu || isBroken()) {
                return 0;
            }
            int ratio = ratio();
            long room = (long) (getCapacity() - energy) * ratio - feLeft;
            int taken = (int) Math.max(0, Math.min(maxReceive, Math.min(room, (long) outputLimit * ratio)));
            if (!simulate && taken > 0) {
                feLeft += taken;
                energy += feLeft / ratio;
                feLeft %= ratio;
                world.markChunkDirty(pos, TileConverter.this);
            }
            return taken;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            if (toEu || isBroken()) {
                return 0;
            }
            int ratio = ratio();
            int eu = Math.min(Math.min(energy, outputLimit), maxExtract / ratio);
            if (!simulate && eu > 0) {
                energy -= eu;
                world.markChunkDirty(pos, TileConverter.this);
            }
            return eu * ratio;
        }

        @Override
        public int getEnergyStored() {
            return (int) Math.min(Integer.MAX_VALUE, (long) energy * ratio() + feLeft);
        }

        @Override
        public int getMaxEnergyStored() {
            return (int) Math.min(Integer.MAX_VALUE, (long) getCapacity() * ratio());
        }

        @Override
        public boolean canExtract() {
            return !toEu;
        }

        @Override
        public boolean canReceive() {
            return toEu;
        }
    };

    public TileConverter() {
        super(CAPACITY, PowerClass.II.limit, new Slots(0, 0, 0, 0), null, null);
    }

    public static int ratio() {
        return Math.max(1, ModSettings.feRatio);
    }

    public boolean isToEu() {
        return toEu;
    }

    /** @return whether it now turns FE into EU */
    public boolean toggle() {
        toEu = !toEu;
        feLeft = 0;
        markDirty();
        EnergyNet.topologyChanged(world);
        IBlockState state = world.getBlockState(pos);
        world.notifyBlockUpdate(pos, state, state, 3);
        return toEu;
    }

    public IEnergyStorage feStorage() {
        return storage;
    }

    private boolean isFront(EnumFacing side) {
        return relative(side) == MachineSide.FRONT;
    }

    @Nullable
    private EnumFacing front() {
        for (EnumFacing side : EnumFacing.VALUES) {
            if (isFront(side)) {
                return side;
            }
        }
        return null;
    }

    @Override
    public boolean acceptsFrom(EnumFacing side) {
        return !toEu && !isFront(side) && getMode(side) != SideMode.OFF;
    }

    @Override
    public boolean emitsTo(EnumFacing side) {
        return toEu && !isFront(side) && getMode(side) != SideMode.OFF;
    }

    @Override
    protected SideMode[] modes() {
        return new SideMode[] {SideMode.BOTH, SideMode.OFF};
    }

    @Override
    protected boolean work() {
        int before = energy;
        if (toEu) {
            push();
        } else {
            pushFe();
        }
        return energy != before;
    }

    /** Hands FE to the machine at the front, in whole EU. */
    private void pushFe() {
        EnumFacing front = front();
        if (front == null || energy <= 0) {
            return;
        }
        TileEntity tile = world.isBlockLoaded(pos.offset(front)) ? world.getTileEntity(pos.offset(front)) : null;
        if (tile == null) {
            return;
        }
        IEnergyStorage target = tile.getCapability(CapabilityEnergy.ENERGY, front.getOpposite());
        if (target == null || !target.canReceive()) {
            return;
        }
        int ratio = ratio();
        int offered = Math.min(energy, outputLimit) * ratio;
        int eu = target.receiveEnergy(offered, true) / ratio;
        if (eu > 0) {
            energy -= target.receiveEnergy(eu * ratio, false) / ratio;
        }
    }

    @Nullable
    @Override
    public <T> T getCapability(Capability<T> capability, @Nullable EnumFacing side) {
        if (capability == CapabilityEnergy.ENERGY) {
            return side == null || isFront(side) ? CapabilityEnergy.ENERGY.cast(storage) : null;
        }
        return super.getCapability(capability, side);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        toEu = tag.getBoolean("ToEu");
        feLeft = tag.getInteger("FeLeft");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setBoolean("ToEu", toEu);
        tag.setInteger("FeLeft", feLeft);
        return super.writeToNBT(tag);
    }
}
