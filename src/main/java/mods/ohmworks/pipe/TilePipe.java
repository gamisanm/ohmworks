package mods.ohmworks.pipe;

import mods.ohmworks.tile.Ticking;

import mods.ohmworks.Caps;

import mods.ohmworks.ModContent;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import javax.annotation.Nullable;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.Capability;

/** Moves goods from blocks on extracting sides of a pipe network to blocks on its inserting sides. */
public abstract class TilePipe extends BlockEntity implements Ticking {

    /** Set with the wrench for each side. The order is used in saves. */
    public enum Mode {
        INSERT, EXTRACT, OFF;

        public String translationKey() {
            return "pipe_mode.ohmworks." + name().toLowerCase(Locale.ROOT);
        }
    }

    /** How a side is drawn. */
    public enum Link implements StringRepresentable {
        NONE, PIPE, INSERT, EXTRACT;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    protected static final int INTERVAL = 10;

    private final Mode[] modes = new Mode[6];
    private final PipeNet pipeNet = new PipeNet();
    private int next;
    /** Guards against another mod's pipe handing the goods straight back. */
    private boolean busy;

    protected TilePipe(BlockPos pos, BlockState state) {
        super(ModContent.typeFor(state), pos, state);
        Arrays.fill(modes, Mode.INSERT);
    }

    /** Whether the neighbour can hold what this pipe carries. Also called on the client. */
    protected abstract boolean canServe(BlockGetter level, BlockPos worldPosition, Direction side, Mode mode);

    /** Takes goods from the neighbour and delivers them with {@link #route}. */
    protected abstract void pull(BlockPos from, Direction side);

    protected interface Delivery {
        /** Offers the goods to one target. @return whether nothing is left to deliver */
        boolean offer(PipeNet.Target target);
    }

    public Mode getMode(Direction side) {
        return modes[side.get3DDataValue()];
    }

    boolean joins(TilePipe other, Direction side) {
        return other.getClass() == getClass() && getMode(side) != Mode.OFF
                && other.getMode(side.getOpposite()) != Mode.OFF;
    }

    public Link getLink(BlockGetter level, Direction side) {
        Mode mode = getMode(side);
        if (mode == Mode.OFF) {
            return Link.NONE;
        }
        BlockPos other = worldPosition.relative(side);
        BlockEntity tile = level.getBlockEntity(other);
        if (tile instanceof TilePipe) {
            return joins((TilePipe) tile, side) ? Link.PIPE : Link.NONE;
        }
        if (!canServe(level, other, side.getOpposite(), mode)) {
            return Link.NONE;
        }
        return mode == Mode.EXTRACT ? Link.EXTRACT : Link.INSERT;
    }

    /** Switches a side to its next mode. Two pipes are only ever joined or apart. @return the new mode */
    public Mode cycle(Direction side) {
        BlockEntity tile = level.getBlockEntity(worldPosition.relative(side));
        Mode mode;
        if (tile instanceof TilePipe && tile.getClass() == getClass()) {
            mode = joins((TilePipe) tile, side) ? Mode.OFF : Mode.INSERT;
            ((TilePipe) tile).setMode(side.getOpposite(), mode);
        } else {
            mode = Mode.values()[(getMode(side).ordinal() + 1) % Mode.values().length];
        }
        setMode(side, mode);
        return mode;
    }

    public void setMode(Direction side, Mode mode) {
        modes[side.get3DDataValue()] = mode;
        setChanged();
        PipeNet.topologyChanged(level);
        BlockState state = level.getBlockState(worldPosition);
        level.sendBlockUpdated(worldPosition, state, state, 3);
    }

    @Override
    public void tick() {
        // Pipes take turns instead of all working in the same tick.
        if (level.isClientSide || (level.getGameTime() + (worldPosition.hashCode() & 0xFF)) % INTERVAL != 0) {
            return;
        }
        for (Direction side : Direction.values()) {
            BlockPos from = worldPosition.relative(side);
            if (getMode(side) == Mode.EXTRACT && level.isLoaded(from)) {
                pull(from, side.getOpposite());
            }
        }
    }

    /** Offers goods to the targets, starting with a different one each time so that all get their share. */
    protected final void route(BlockPos origin, boolean simulate, Delivery delivery) {
        if (busy) {
            return;
        }
        busy = true;
        try {
            List<PipeNet.Target> targets = pipeNet.targets(level, this);
            int count = targets.size();
            int first = count == 0 ? 0 : next % count;
            for (int i = 0; i < count; i++) {
                PipeNet.Target target = targets.get((first + i) % count);
                if (!target.pos.equals(origin) && level.isLoaded(target.pos) && delivery.offer(target)) {
                    if (!simulate) {
                        next = (first + i + 1) % count;
                    }
                    return;
                }
            }
        } finally {
            busy = false;
        }
    }

    @Nullable
    protected static <T> T handler(BlockGetter level, BlockPos worldPosition, Direction side, Capability<T> capability) {
        BlockEntity tile = level.getBlockEntity(worldPosition);
        return tile == null || tile instanceof TilePipe ? null : Caps.get(tile, capability, side);
    }

    /** What this pipe offers on a side: a handler or null; the kinds of pipe add theirs. */
    @Nullable
    public <T> T capability(Capability<T> capability, @Nullable Direction side) {
        return super.getCapability(capability, side).orElse(null);
    }

    @Override
    public <T> net.minecraftforge.common.util.LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction face) {
        T value = capability(cap, face);
        return value != null ? net.minecraftforge.common.util.LazyOptional.of(() -> value) : super.getCapability(cap, face);
    }

    /** Connections are drawn from the state of the neighbours, the tile itself stays. */


    private void readModes(CompoundTag tag) {
        int packed = tag.getInt("Modes");
        for (int i = 0; i < modes.length; i++) {
            modes[i] = Mode.values()[(packed >> 2 * i & 3) % Mode.values().length];
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readModes(tag);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        int packed = 0;
        for (int i = 0; i < modes.length; i++) {
            packed |= modes[i].ordinal() << 2 * i;
        }
        tag.putInt("Modes", packed);
        super.saveAdditional(tag);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection network, ClientboundBlockEntityDataPacket packet) {
        readModes(packet.getTag());
        mods.ohmworks.client.ClientHooks.redraw(worldPosition, 1);
    }
}
