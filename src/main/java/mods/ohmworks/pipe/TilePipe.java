package mods.ohmworks.pipe;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import javax.annotation.Nullable;

import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;

/** Moves goods from blocks on extracting sides of a pipe network to blocks on its inserting sides. */
public abstract class TilePipe extends TileEntity implements ITickable {

    /** Set with the wrench for each side. The order is used in saves. */
    public enum Mode {
        INSERT, EXTRACT, OFF;

        public String translationKey() {
            return "pipe_mode.ohmworks." + name().toLowerCase(Locale.ROOT);
        }
    }

    /** How a side is drawn. */
    public enum Link implements IStringSerializable {
        NONE, PIPE, INSERT, EXTRACT;

        @Override
        public String getName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    protected static final int INTERVAL = 10;

    private final Mode[] modes = new Mode[6];
    private final PipeNet net = new PipeNet();
    private int next;
    /** Guards against another mod's pipe handing the goods straight back. */
    private boolean busy;

    protected TilePipe() {
        Arrays.fill(modes, Mode.INSERT);
    }

    /** Whether the neighbour can hold what this pipe carries. Also called on the client. */
    protected abstract boolean canServe(IBlockAccess world, BlockPos pos, EnumFacing side, Mode mode);

    /** Takes goods from the neighbour and delivers them with {@link #route}. */
    protected abstract void pull(BlockPos from, EnumFacing side);

    protected interface Delivery {
        /** Offers the goods to one target. @return whether nothing is left to deliver */
        boolean offer(PipeNet.Target target);
    }

    public Mode getMode(EnumFacing side) {
        return modes[side.getIndex()];
    }

    boolean joins(TilePipe other, EnumFacing side) {
        return other.getClass() == getClass() && getMode(side) != Mode.OFF
                && other.getMode(side.getOpposite()) != Mode.OFF;
    }

    public Link getLink(IBlockAccess world, EnumFacing side) {
        Mode mode = getMode(side);
        if (mode == Mode.OFF) {
            return Link.NONE;
        }
        BlockPos other = pos.offset(side);
        TileEntity tile = world.getTileEntity(other);
        if (tile instanceof TilePipe) {
            return joins((TilePipe) tile, side) ? Link.PIPE : Link.NONE;
        }
        if (!canServe(world, other, side.getOpposite(), mode)) {
            return Link.NONE;
        }
        return mode == Mode.EXTRACT ? Link.EXTRACT : Link.INSERT;
    }

    /** Switches a side to its next mode. Two pipes are only ever joined or apart. @return the new mode */
    public Mode cycle(EnumFacing side) {
        TileEntity tile = world.getTileEntity(pos.offset(side));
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

    public void setMode(EnumFacing side, Mode mode) {
        modes[side.getIndex()] = mode;
        markDirty();
        PipeNet.topologyChanged(world);
        IBlockState state = world.getBlockState(pos);
        world.notifyBlockUpdate(pos, state, state, 3);
    }

    @Override
    public void update() {
        // Pipes take turns instead of all working in the same tick.
        if (world.isRemote || (world.getTotalWorldTime() + (pos.hashCode() & 0xFF)) % INTERVAL != 0) {
            return;
        }
        for (EnumFacing side : EnumFacing.VALUES) {
            BlockPos from = pos.offset(side);
            if (getMode(side) == Mode.EXTRACT && world.isBlockLoaded(from)) {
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
            List<PipeNet.Target> targets = net.targets(world, this);
            int count = targets.size();
            int first = count == 0 ? 0 : next % count;
            for (int i = 0; i < count; i++) {
                PipeNet.Target target = targets.get((first + i) % count);
                if (!target.pos.equals(origin) && world.isBlockLoaded(target.pos) && delivery.offer(target)) {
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
    protected static <T> T handler(IBlockAccess world, BlockPos pos, EnumFacing side, Capability<T> capability) {
        TileEntity tile = world.getTileEntity(pos);
        return tile == null || tile instanceof TilePipe ? null : tile.getCapability(capability, side);
    }

    /** Connections are drawn from the state of the neighbours, the tile itself stays. */
    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    @Override
    public boolean hasCapability(Capability<?> capability, @Nullable EnumFacing side) {
        return getCapability(capability, side) != null;
    }

    private void readModes(NBTTagCompound tag) {
        int packed = tag.getInteger("Modes");
        for (int i = 0; i < modes.length; i++) {
            modes[i] = Mode.values()[(packed >> 2 * i & 3) % Mode.values().length];
        }
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        readModes(tag);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        int packed = 0;
        for (int i = 0; i < modes.length; i++) {
            packed |= modes[i].ordinal() << 2 * i;
        }
        tag.setInteger("Modes", packed);
        return super.writeToNBT(tag);
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        return writeToNBT(new NBTTagCompound());
    }

    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(pos, 0, getUpdateTag());
    }

    @Override
    public void onDataPacket(NetworkManager network, SPacketUpdateTileEntity packet) {
        readModes(packet.getNbtCompound());
        world.markBlockRangeForRenderUpdate(pos.add(-1, -1, -1), pos.add(1, 1, 1));
    }
}
