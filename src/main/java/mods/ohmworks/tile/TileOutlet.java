package mods.ohmworks.tile;

import javax.annotation.Nullable;

import mods.ohmworks.ModContent;
import mods.ohmworks.fluid.ModFluids;
import mods.ohmworks.world.Contamination;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTank;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;

/**
 * Behind the waste outlet: a small tank for chemical waste. Each 1000 mB it pours out as a pool block below it, or beside
 * it when below is taken. The cheap way to be rid of waste, at the cost of the land around.
 */
public class TileOutlet extends TileEntity implements ITickable {

    public static final int CAPACITY = 4000;
    private final FluidTank tank = new FluidTank(CAPACITY) {
        @Override
        public boolean canFillFluidType(FluidStack fluid) {
            return fluid != null && fluid.getFluid() == ModFluids.chemicalWaste;
        }

        @Override
        protected void onContentsChanged() {
            markDirty();
        }
    };
    private int poured;

    public TileOutlet() {
        tank.setCanDrain(false);
    }

    @Override
    public void update() {
        if (world.isRemote || world.getTotalWorldTime() % 20 != 0 || tank.getFluidAmount() < 1000 || ModContent.WASTE_BLOCK == null) {
            return;
        }
        if (Contamination.pour(world, pos.down(), 1) == 1 || pourBeside()) {
            tank.drainInternal(1000, true);
            poured++;
        }
    }

    private boolean pourBeside() {
        for (EnumFacing f : EnumFacing.HORIZONTALS) {
            if (world.isAirBlock(pos.offset(f))) {
                world.setBlockState(pos.offset(f), ModContent.WASTE_BLOCK.getDefaultState(), 3);
                return true;
            }
        }
        return false;
    }

    public FluidTank getTank() {
        return tank;
    }

    /** Pool blocks poured since it was placed; for the self test. */
    public int getPoured() {
        return poured;
    }

    @Override
    public boolean hasCapability(Capability<?> capability, @Nullable EnumFacing facing) {
        return capability == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY || super.hasCapability(capability, facing);
    }

    @Nullable
    @Override
    public <T> T getCapability(Capability<T> capability, @Nullable EnumFacing facing) {
        if (capability == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY) {
            return CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY.cast(tank);
        }
        return super.getCapability(capability, facing);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        tank.readFromNBT(tag.getCompoundTag("Tank"));
        poured = tag.getInteger("Poured");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setTag("Tank", tank.writeToNBT(new NBTTagCompound()));
        tag.setInteger("Poured", poured);
        return super.writeToNBT(tag);
    }
}
