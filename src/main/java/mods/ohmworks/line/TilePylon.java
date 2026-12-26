package mods.ohmworks.line;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.energy.IEuHandler;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;

/**
 * The top of a power-line pylon: holds up to four wires to other pylons. The energy network passes through it as
 * through a cable, and along its wires with a loss that grows with their length and falls with the voltage class.
 */
public class TilePylon extends TileEntity implements IEuHandler {

    public static final int MAX_LINKS = 4;

    private final List<BlockPos> links = new ArrayList<>();

    public List<BlockPos> getLinks() {
        return Collections.unmodifiableList(links);
    }

    public boolean isFull() {
        return links.size() >= MAX_LINKS;
    }

    public boolean isLinked(BlockPos other) {
        return links.contains(other);
    }

    void addLink(BlockPos other) {
        if (!isFull() && !links.contains(other)) {
            links.add(other.toImmutable());
            changed();
        }
    }

    void removeLink(BlockPos other) {
        if (links.remove(other)) {
            changed();
        }
    }

    private void changed() {
        markDirty();
        if (world != null && !world.isRemote) {
            EnergyNet.topologyChanged(world);
            IBlockState state = world.getBlockState(pos);
            world.notifyBlockUpdate(pos, state, state, 2);
        }
    }

    /** Where the wire hangs from: the top of the insulator. */
    public static double hookY() {
        return 0.97;
    }

    // Not a receiver: the network walks through pylons itself. Only so cables are drawn joined to it.

    @Override
    public boolean acceptsFrom(EnumFacing side) {
        return false;
    }

    @Override
    public boolean emitsTo(EnumFacing side) {
        return false;
    }

    @Override
    public int receiveEu(int amount) {
        return 0;
    }

    @Override
    public boolean connectsTo(EnumFacing side) {
        return side != EnumFacing.UP;
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        if (links.isEmpty()) {
            return new AxisAlignedBB(pos);
        }
        AxisAlignedBB box = new AxisAlignedBB(pos);
        for (BlockPos link : links) {
            box = box.union(new AxisAlignedBB(link));
        }
        return box.grow(1);
    }

    @Override
    public double getMaxRenderDistanceSquared() {
        return 192 * 192;
    }

    @Override
    public boolean hasFastRenderer() {
        return true;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        links.clear();
        NBTTagList list = tag.getTagList("Links", 4);
        for (int i = 0; i < list.tagCount(); i++) {
            links.add(BlockPos.fromLong(((NBTTagLong) list.get(i)).getLong()));
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        NBTTagList list = new NBTTagList();
        for (BlockPos link : links) {
            list.appendTag(new NBTTagLong(link.toLong()));
        }
        tag.setTag("Links", list);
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
    public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity packet) {
        readFromNBT(packet.getNbtCompound());
    }
}
