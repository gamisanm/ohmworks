package mods.ohmworks.tile;

import mods.ohmworks.Caps;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import mods.ohmworks.ModSettings;
import mods.ohmworks.fluid.ModFluids;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * Burns fuel to boil water. It has to heat up first; hot, it makes 10 mB of steam a tick and pushes it into the
 * blocks around it. Heated without water its fire tubes burn out within ten seconds.
 */
public class TileBoiler extends TileEnergy {

    public static final int HOT = 1000;
    public static final int STEAM = 10;
    private static final int HEAT_UP = 2, COOL_DOWN = 1;
    /** Fire tube condition lost per tick without water. */
    private static final int DRY_WEAR = 5;
    private static final Part[] PARTS = {Part.TUBES};

    private int heat;
    private int burnLeft;
    private int burnTotal;
    private boolean burning;
    private int made;

    public TileBoiler(BlockPos pos, BlockState state) {
        super(pos, state, 0, new Slots(1, 0, 0, 0), new Tanks(1, 1, f -> f == net.minecraft.world.level.material.Fluids.WATER), null);
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    @Override
    protected boolean isValidInput(ItemStack stack) {
        return (net.minecraftforge.common.ForgeHooks.getBurnTime(stack, null) > 0) && !stack.hasCraftingRemainingItem();
    }

    public int getHeat() {
        return heat;
    }

    /** For tests. */
    public void setHeat(int value) {
        heat = Math.max(0, Math.min(HOT, value));
    }

    @Override
    protected boolean work() {
        burning = false;
        made = 0;
        boolean steamFull = tanks.get(1).getFluidAmount() >= tanks.get(1).getCapacity();
        if (burnLeft <= 0 && !steamFull) {
            ItemStack fuel = inventory.getStackInSlot(0);
            int time = net.minecraftforge.common.ForgeHooks.getBurnTime(fuel, null);
            if (time > 0 && isValidInput(fuel)) {
                burnLeft = burnTotal = time;
                inventory.setStackInSlot(0, ItemHandlerHelper.copyStackWithSize(fuel, fuel.getCount() - 1));
            }
        }
        if (burnLeft > 0) {
            burnLeft--;
            burning = true;
            heat = Math.min(HOT, heat + HEAT_UP);
        } else {
            heat = Math.max(0, heat - COOL_DOWN);
        }
        if (burning && heat >= HOT) {
            int steam = isWorn(Part.TUBES) ? STEAM * 3 / 4 : STEAM;
            if (tanks.get(0).getFluidAmount() >= steam) {
                int room = tanks.get(1).getCapacity() - tanks.get(1).getFluidAmount();
                made = Math.min(steam, room);
                if (made > 0) {
                    tanks.get(0).drain(made, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                    tanks.get(1).fill(new FluidStack(ModFluids.steam, made), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                }
            } else if (ModSettings.machineWear) {
                wear(Part.TUBES, DRY_WEAR);
                if (age() % 10 == 0 && level instanceof ServerLevel) {
                    ((ServerLevel) level).sendParticles(ParticleTypes.LARGE_SMOKE, worldPosition.getX() + 0.5,
                            worldPosition.getY() + 1.1, worldPosition.getZ() + 0.5, 3, 0.2, 0.05, 0.2, 0.02);
                }
            }
        }
        pushSteam();
        return burning;
    }

    /** Into every neighbour that takes steam, through sides that allow output. */
    private void pushSteam() {
        for (Direction side : Direction.values()) {
            FluidStack steam = tanks.get(1).getFluid();
            if (steam == null || steam.getAmount() <= 0) {
                return;
            }
            if (!getMode(side).allowsOutput()) {
                continue;
            }
            BlockEntity tile = level.getBlockEntity(worldPosition.relative(side));
            if (tile == null || tile instanceof TileBoiler) {
                continue;
            }
            IFluidHandler target = Caps.get(tile, ForgeCapabilities.FLUID_HANDLER, side.getOpposite());
            if (target != null) {
                int filled = target.fill(steam.copy(), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                if (filled > 0) {
                    tanks.get(1).drain(filled, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                }
            }
        }
    }

    @Override
    public boolean usesEu() {
        return false;
    }

    @Override
    public boolean acceptsFrom(Direction side) {
        return false;
    }

    @Override
    public int receiveEu(int amount) {
        return 0;
    }

    @Override
    public int receiveEu(int amount, mods.ohmworks.energy.PowerClass sent) {
        return 0;
    }

    /** Degrees Celsius, from 20 cold to 100 boiling. */
    @Override
    public int barValue() {
        return 20 + heat * 80 / HOT;
    }

    @Override
    public int barMax() {
        return 100;
    }

    @Override
    public String barKey() {
        return "gui.ohmworks.boiler_heat";
    }

    @Override
    public String rateKey() {
        return "gui.ohmworks.rate_steam";
    }

    @Override
    public double getRate() {
        return made;
    }

    @Override
    public int getProgress() {
        return burnLeft;
    }

    @Override
    public int getProgressMax() {
        return burnTotal;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        heat = tag.getInt("Heat");
        burnLeft = tag.getInt("BurnLeft");
        burnTotal = tag.getInt("BurnTotal");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putInt("Heat", heat);
        tag.putInt("BurnLeft", burnLeft);
        tag.putInt("BurnTotal", burnTotal);
        super.saveAdditional(tag);
    }
}
