package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

import mods.ohmworks.block.BlockConveyor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;

/**
 * The conveyor drive: an electric motor that runs the belts joined to it, up to {@link #REACH} of them, for half an
 * EU per tick each. Without enough energy every belt it runs stops. Class I.
 */
public class TileConveyorDrive extends TileEnergy {

    public static final int REACH = 32;
    /** Energy per belt for each round of {@link #PERIOD} ticks: half an EU per tick. */
    public static final int EU_PER_BELT = 10;
    private static final int PERIOD = 20;
    private static final Part[] PARTS = {Part.WINDING, Part.DRIVE};

    /** The belts it ran last round, to stop those that drop out. */
    private final List<BlockPos> running = new ArrayList<>();
    private int belts;
    private boolean powered;

    public TileConveyorDrive(BlockPos pos, BlockState state) {
        super(pos, state, 4000, new Slots(0, 0, 0, 0), Tanks.none(), null);
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    public int getBelts() {
        return belts;
    }

    public boolean isPowered() {
        return powered;
    }

    /** It needs conveyor belts in front of it. */
    @Override
    public Idle idle() {
        return belts == 0 && energy > 0 ? Idle.NO_BELTS : super.idle();
    }

    @Override
    protected boolean work() {
        if (age() % PERIOD == 0) {
            List<BlockPos> chain = BlockConveyor.chain(level, worldPosition, REACH);
            belts = chain.size();
            int cost = belts * EU_PER_BELT;
            powered = belts > 0 && energy >= cost;
            if (powered) {
                energy -= cost;
            }
            for (BlockPos old : running) {
                if (!powered || !chain.contains(old)) {
                    BlockConveyor.setRunning(level, old, false);
                }
            }
            running.clear();
            if (powered) {
                for (BlockPos belt : chain) {
                    BlockConveyor.setRunning(level, belt, true);
                }
                running.addAll(chain);
            }
        }
        return powered;
    }

    /** Held by a controller: its belts stop until it lets go. */
    @Override
    protected void whileHeld() {
        if (!running.isEmpty()) {
            for (BlockPos belt : running) {
                BlockConveyor.setRunning(level, belt, false);
            }
            running.clear();
        }
        powered = false;
    }

    @Override
    public double getRate() {
        return powered ? belts * EU_PER_BELT / (double) PERIOD : 0;
    }

    /** Taken away or blown up: its belts stop. Not when its chunk unloads, which does not come here. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide) {
            for (BlockPos belt : running) {
                BlockConveyor.setRunning(level, belt, false);
            }
            running.clear();
        }
    }

    @Override
    public int[] guiExtra() {
        return new int[] {statusFlag(), belts, powered ? 1 : 0};
    }

    @Override
    public int guiExtraSize() {
        return 3;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        running.clear();
        net.minecraft.nbt.ListTag list = tag.getList("Running", net.minecraft.nbt.Tag.TAG_LONG);
        for (int i = 0; i < list.size(); i++) {
            running.add(BlockPos.of(((net.minecraft.nbt.LongTag) list.get(i)).getAsLong()));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        for (BlockPos belt : running) {
            list.add(net.minecraft.nbt.LongTag.valueOf(belt.asLong()));
        }
        tag.put("Running", list);
        super.saveAdditional(tag);
    }
}
