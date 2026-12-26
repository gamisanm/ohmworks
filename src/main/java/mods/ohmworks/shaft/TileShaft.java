package mods.ohmworks.shaft;

import javax.annotation.Nullable;

import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;

/** A shaft: knows whether it turns, for drawing, and which shaft its belt goes to. */
public class TileShaft extends TileEntity {

    @Nullable
    private BlockPos link;
    private boolean spinning;

    @Nullable
    public BlockPos getLink() {
        return link;
    }

    public void setLink(@Nullable BlockPos partner) {
        link = partner;
        markDirty();
        sync();
        ShaftNet.changed(world);
    }

    public boolean isSpinning() {
        return spinning;
    }

    void setSpinning(boolean now) {
        if (spinning != now) {
            spinning = now;
            sync();
        }
    }

    private void sync() {
        if (world != null && !world.isRemote) {
            IBlockState state = world.getBlockState(pos);
            world.notifyBlockUpdate(pos, state, state, 2);
        }
    }

    @Override
    public void onLoad() {
        ShaftNet.add(world, pos);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        ShaftNet.remove(world, pos);
    }

    @Override
    public void onChunkUnload() {
        ShaftNet.remove(world, pos);
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        // The belt reaches over to the other shaft.
        return link == null ? new AxisAlignedBB(pos) : new AxisAlignedBB(pos, link).grow(1);
    }

    @Override
    public boolean hasFastRenderer() {
        return true;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        link = tag.hasKey("Link") ? BlockPos.fromLong(tag.getLong("Link")) : null;
        spinning = tag.getBoolean("Spinning");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        if (link != null) {
            tag.setLong("Link", link.toLong());
        }
        tag.setBoolean("Spinning", spinning);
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
