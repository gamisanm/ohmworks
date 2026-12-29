package mods.ohmworks.item;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import mods.ohmworks.ModSettings;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;

/**
 * Forge Energy for a chargeable item, so chargers of other mods fill our tools and batteries:
 * {@link ModSettings#FE_PER_UNIT} FE to one unit of the item's own charge. Batteries also give FE; tools only take it.
 */
public final class ItemEnergyCaps implements ICapabilityProvider, IEnergyStorage {

    private final ItemStack stack;
    private final boolean gives;
    private final LazyOptional<IEnergyStorage> self = LazyOptional.of(() -> this);

    public ItemEnergyCaps(ItemStack stack, boolean gives) {
        this.stack = stack;
        this.gives = gives;
    }

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        return ForgeCapabilities.ENERGY.orEmpty(cap, self);
    }

    private int capacity() {
        return stack.getItem() instanceof Chargeable c ? c.capacity() : 0;
    }

    @Override
    public int receiveEnergy(int fe, boolean simulate) {
        int units = fe / ModSettings.FE_PER_UNIT;
        int taken = simulate ? Math.max(0, Math.min(units, capacity() - ItemElectric.getEnergy(stack)))
                : ItemElectric.charge(stack, units);
        return taken * ModSettings.FE_PER_UNIT;
    }

    @Override
    public int extractEnergy(int fe, boolean simulate) {
        if (!gives) {
            return 0;
        }
        int units = Math.min(ItemElectric.getEnergy(stack), fe / ModSettings.FE_PER_UNIT);
        if (!simulate && units > 0) {
            ItemElectric.use(stack, units);
        }
        return units * ModSettings.FE_PER_UNIT;
    }

    @Override
    public int getEnergyStored() {
        return (int) Math.min(Integer.MAX_VALUE, (long) ItemElectric.getEnergy(stack) * ModSettings.FE_PER_UNIT);
    }

    @Override
    public int getMaxEnergyStored() {
        return (int) Math.min(Integer.MAX_VALUE, (long) capacity() * ModSettings.FE_PER_UNIT);
    }

    @Override
    public boolean canExtract() {
        return gives;
    }

    @Override
    public boolean canReceive() {
        return true;
    }
}
