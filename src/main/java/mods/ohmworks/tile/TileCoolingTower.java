package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;

/**
 * The cooling tower: a condenser for the steam turbines around it. A steam turbine within {@link #RANGE} blocks of a
 * working tower exhausts into a vacuum: it makes {@link TileTurbine.Steam#EU_PER_MB_COOLED} EU per mB instead of
 * {@link TileTurbine.Steam#EU_PER_MB} and gets all its water back. The tower loses a little to evaporation: one mB of
 * make-up water for every {@link #STEAM_PER_WATER} mB it condenses, and it condenses up to {@link #CAPACITY} mB/t.
 */
public class TileCoolingTower extends TileEnergy {

    public static final int RANGE = 24, CAPACITY = 2048, STEAM_PER_WATER = 20;
    private static final Set<TileCoolingTower> ACTIVE = Collections.newSetFromMap(new WeakHashMap<>());

    private int usedThisTick, used;
    private double evaporated;
    private double average;

    public TileCoolingTower(BlockPos pos, BlockState state) {
        super(pos, state, 0, new Slots(0, 0, 0, 0), Tanks.of(net.minecraft.world.level.material.Fluids.WATER), new MultiblockFrame(Pattern.coolingTower()));
    }

    /** The nearest working tower within reach of a turbine. */
    @Nullable
    public static TileCoolingTower near(Level level, BlockPos turbine) {
        TileCoolingTower best = null;
        double bestDistance = (double) RANGE * RANGE;
        for (TileCoolingTower tower : ACTIVE) {
            if (tower.level != level || tower.isRemoved() || !tower.frame.isFormed()) {
                continue;
            }
            double d = tower.worldPosition.distSqr(turbine);
            if (d <= bestDistance) {
                best = tower;
                bestDistance = d;
            }
        }
        return best;
    }

    /** @return whether the tower takes this much exhaust steam this tick; it pays the make-up water then */
    public boolean condense(int steam) {
        if (steam <= 0 || usedThisTick + steam > CAPACITY || isBroken()) {
            return false;
        }
        double water = evaporated + steam / (double) STEAM_PER_WATER;
        int whole = (int) water;
        if (tanks.get(0).getFluidAmount() < whole) {
            return false;
        }
        if (whole > 0) {
            tanks.get(0).drain(whole, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        }
        evaporated = water - whole;
        usedThisTick += steam;
        return true;
    }

    @Override
    protected boolean work() {
        used = usedThisTick;
        usedThisTick = 0;
        average += (used - average) * 0.05;
        ACTIVE.add(this);
        if (used > 0 && age() % 6 == 0 && level instanceof ServerLevel) {
            BlockPos top = worldPosition.above(5).relative(level.getBlockState(worldPosition).getValue(mods.ohmworks.block.BlockMachine.FACING).getOpposite());
            ((ServerLevel) level).sendParticles(ParticleTypes.CLOUD, top.getX() + 0.5, top.getY() + 0.8, top.getZ() + 0.5,
                    4, 0.4, 0.3, 0.4, 0.02);
        }
        return used > 0;
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        ACTIVE.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        ACTIVE.remove(this);
    }

    @Override
    protected void wearFromWork() {}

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

    @Override
    public String rateKey() {
        return "gui.ohmworks.rate_condensed";
    }

    @Override
    public double getRate() {
        return average;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        evaporated = tag.getDouble("Evaporated");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putDouble("Evaporated", evaporated);
        super.saveAdditional(tag);
    }
}
