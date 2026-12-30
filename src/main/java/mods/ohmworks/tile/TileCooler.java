package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import mods.ohmworks.ModContent;
import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.fluid.ModFluids;
import net.minecraft.world.level.block.Block;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;

/**
 * The cryo cooler: a tank of liquid nitrogen that chills what it touches. Beside a pylon it halves the loss on every
 * wire of that pylon (a wire cooled at both ends loses a quarter); beside a substation radiator it cools four times
 * better than water. Each pylon or radiator it chills drinks {@link #PER_TARGET} mB a second. Needs no energy.
 */
public class TileCooler extends TileEnergy {

    /** mB of liquid nitrogen a second for each pylon or radiator it chills. */
    public static final int PER_TARGET = 1;
    /** How much a chilled end cuts a wire's loss. */
    public static final double LINE_FACTOR = 0.5;
    private static final Part[] NO_PARTS = {};

    private boolean cooling;
    private int pylons, radiators;
    private double carry;

    public TileCooler(BlockPos pos, BlockState state) {
        super(pos, state, 0, new Slots(0, 0, 0, 0), new Tanks(1, 0, f -> f == ModFluids.liquidNitrogen), null);
    }

    @Override
    public Part[] parts() {
        return NO_PARTS;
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

    public boolean isCooling() {
        return cooling;
    }

    public int getPylons() {
        return pylons;
    }

    public int getRadiators() {
        return radiators;
    }

    private void count() {
        pylons = 0;
        radiators = 0;
        for (Direction side : Direction.values()) {
            Block block = level.getBlockState(worldPosition.relative(side)).getBlock();
            if (block instanceof mods.ohmworks.line.BlockPylon) {
                pylons++;
            } else if (block == ModContent.RADIATOR) {
                radiators++;
            }
        }
    }

    /** It cools pylons and radiators next to it. */
    @Override
    public Idle idle() {
        return pylons + radiators == 0 ? Idle.NO_TARGETS : super.idle();
    }

    @Override
    protected boolean work() {
        if (level.getGameTime() % 20 == 0 || !cooling && pylons + radiators == 0) {
            count();
        }
        int targets = pylons + radiators;
        boolean now = targets > 0 && tanks.get(0).getFluidAmount() > 0;
        if (now) {
            carry += targets * PER_TARGET / 20.0;
            int used = (int) carry;
            if (used > 0) {
                tanks.get(0).drain(used, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                carry -= used;
            }
        }
        if (now != cooling) {
            cooling = now;
            setChanged();
            if (pylons > 0) {
                EnergyNet.topologyChanged(level); // the wires' losses change
            }
        }
        return now;
    }

    /** Whether a cooler beside this block is chilling it. */
    public static boolean chills(BlockGetter level, BlockPos target) {
        for (Direction side : Direction.values()) {
            BlockEntity tile = level.getBlockEntity(target.relative(side));
            if (tile instanceof TileCooler && ((TileCooler) tile).isCooling()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public double getRate() {
        return cooling ? (pylons + radiators) * PER_TARGET : 0;
    }

    @Override
    public String rateKey() {
        return "gui.ohmworks.cooler_rate";
    }

    @Override
    public int guiExtraSize() {
        return 4;
    }

    /** Sag, pylons, radiators, cooling. */
    @Override
    public int[] guiExtra() {
        return new int[] {0, pylons, radiators, cooling ? 1 : 0};
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        cooling = tag.getBoolean("Cooling");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putBoolean("Cooling", cooling);
        super.saveAdditional(tag);
    }
}
