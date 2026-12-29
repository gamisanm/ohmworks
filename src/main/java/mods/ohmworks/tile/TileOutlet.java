package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

import mods.ohmworks.ModContent;
import mods.ohmworks.fluid.ModFluids;
import mods.ohmworks.world.Contamination;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

/**
 * Behind the waste outlet: a small tank for chemical waste. Each 1000 mB it pours out as a pool block below it, or beside
 * it when below is taken. The cheap way to be rid of waste, at the cost of the land around.
 */
public class TileOutlet extends BlockEntity implements Ticking {

    public static final int CAPACITY = 4000;
    private final FluidTank tank = new FluidTank(CAPACITY) {
        @Override
        public boolean isFluidValid(FluidStack fluid) {
            return fluid.getFluid() == ModFluids.chemicalWaste;
        }

        /** Pipes only fill it: what is in it goes out into the ground. */
        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private int poured;

    public TileOutlet(BlockPos pos, BlockState state) {
        super(ModContent.typeFor(state), pos, state);
    }

    @Override
    public void tick() {
        if (level.isClientSide || level.getGameTime() % 20 != 0 || tank.getFluidAmount() < 1000 || ModContent.WASTE_BLOCK == null) {
            return;
        }
        if (Contamination.pour(level, worldPosition.below(), 1) == 1 || pourBeside()) {
            tank.getFluid().shrink(1000);
            if (tank.getFluid().isEmpty()) {
                tank.setFluid(FluidStack.EMPTY);
            }
            setChanged();
            poured++;
        }
    }

    private boolean pourBeside() {
        for (Direction f : Direction.Plane.HORIZONTAL) {
            if (level.isEmptyBlock(worldPosition.relative(f))) {
                level.setBlock(worldPosition.relative(f), ModContent.WASTE_BLOCK.defaultBlockState(), 3);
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


    @Nullable
    public <T> T capability(Capability<T> capability, @Nullable Direction facing) {
        if (capability == ForgeCapabilities.FLUID_HANDLER) {
            return (T) (tank);
        }
        return super.getCapability(capability, facing).orElse(null);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        tank.readFromNBT(tag.getCompound("Tank"));
        poured = tag.getInt("Poured");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.put("Tank", tank.writeToNBT(new CompoundTag()));
        tag.putInt("Poured", poured);
        super.saveAdditional(tag);
    }

    @Override
    public <T> net.minecraftforge.common.util.LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction face) {
        T value = capability(cap, face);
        return value != null ? net.minecraftforge.common.util.LazyOptional.of(() -> value) : super.getCapability(cap, face);
    }
}
