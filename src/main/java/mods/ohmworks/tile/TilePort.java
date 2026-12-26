package mods.ohmworks.tile;

import javax.annotation.Nullable;

import mods.ohmworks.energy.IEuHandler;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.capabilities.Capability;

/** Part of a multiblock wall that stands in for the controller: the universal port or one of the hatches. */
public class TilePort extends TileEntity implements IEuHandler, mods.ohmworks.shaft.IShaftNode {

    @Override
    public boolean shaftConnects(EnumFacing side) {
        return hatch() == Hatch.SHAFT && getOwner() != null;
    }

    @Override
    public void onLoad() {
        if (hatch() == Hatch.SHAFT) {
            mods.ohmworks.shaft.ShaftNet.add(world, pos);
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        mods.ohmworks.shaft.ShaftNet.remove(world, pos);
    }

    @Override
    public void onChunkUnload() {
        mods.ohmworks.shaft.ShaftNet.remove(world, pos);
    }

    /** What this block does, from its block; the universal port when not in a world yet. */
    public Hatch hatch() {
        if (world == null) {
            return Hatch.PORT;
        }
        net.minecraft.block.Block block = world.getBlockState(pos).getBlock();
        return block instanceof mods.ohmworks.block.BlockPort ? ((mods.ohmworks.block.BlockPort) block).hatch : Hatch.PORT;
    }

    @Nullable
    private BlockPos controller;

    void setController(@Nullable BlockPos position) {
        controller = position;
        mods.ohmworks.shaft.ShaftNet.changed(world);
        markDirty();
        IBlockState state = world.getBlockState(pos);
        world.notifyBlockUpdate(pos, state, state, 3);
    }

    /** The machine this port was last assigned to. Enough for drawing, known on the client too. */
    @Nullable
    public TileEnergy getOwner() {
        if (controller == null || !world.isBlockLoaded(controller)) {
            return null;
        }
        TileEntity tile = world.getTileEntity(controller);
        return tile instanceof TileEnergy && ((TileEnergy) tile).frame != null ? (TileEnergy) tile : null;
    }

    /** Server side: the machine, if the structure is complete and this port is part of it. */
    @Nullable
    public TileEnergy getController() {
        TileEnergy tile = getOwner();
        return tile != null && tile.frame.isFormed() && tile.frame.getPorts().contains(pos) ? tile : null;
    }

    @Override
    public boolean acceptsFrom(EnumFacing side) {
        TileEnergy tile = getController();
        if (tile == null) {
            return false;
        }
        Hatch hatch = hatch();
        return hatch == Hatch.PORT ? tile.acceptsFrom(side) : hatch.energyIn() && tile.takesHatchEnergy();
    }

    @Override
    public boolean emitsTo(EnumFacing side) {
        TileEnergy tile = getController();
        if (tile == null) {
            return false;
        }
        Hatch hatch = hatch();
        return hatch == Hatch.PORT ? tile.emitsTo(side) : hatch == Hatch.ENERGY_OUT && tile instanceof TileSource;
    }

    @Override
    public boolean connectsTo(EnumFacing side) {
        Hatch hatch = hatch();
        if (hatch != Hatch.PORT) {
            return hatch.energyIn() || hatch == Hatch.ENERGY_OUT;
        }
        TileEnergy tile = getOwner(); // the client does not know whether the structure is complete
        return tile == null || tile.connectsTo(side);
    }

    @Override
    public int receiveEu(int amount, mods.ohmworks.energy.PowerClass sent) {
        TileEnergy tile = getController();
        Hatch hatch = hatch();
        if (tile == null || hatch != Hatch.PORT && !hatch.energyIn()) {
            return 0;
        }
        if (hatch.energyIn() && sent.above(hatch.powerClass)) {
            // A class above the input burns the controller's winding, as it would a single machine's.
            if (mods.ohmworks.ModSettings.machineWear) {
                tile.overload();
            }
            return 0;
        }
        return tile.receiveEu(amount, sent);
    }

    @Override
    public int receiveEu(int amount) {
        TileEnergy tile = getController();
        Hatch hatch = hatch();
        return tile == null || hatch != Hatch.PORT && !hatch.energyIn() ? 0 : tile.receiveEu(amount);
    }

    @Override
    public boolean hasCapability(Capability<?> capability, @Nullable EnumFacing side) {
        return getCapability(capability, side) != null;
    }

    @Nullable
    @Override
    public <T> T getCapability(Capability<T> capability, @Nullable EnumFacing side) {
        TileEnergy tile = world.isRemote ? getOwner() : getController();
        if (tile == null) {
            return super.getCapability(capability, side);
        }
        Hatch hatch = hatch();
        T own = hatch == Hatch.PORT ? tile.getCapability(capability, side) : tile.hatchCapability(capability, hatch, pos);
        return own != null ? own : super.getCapability(capability, side);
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
        readFromNBT(packet.getNbtCompound());
        world.markBlockRangeForRenderUpdate(pos.add(-1, -1, -1), pos.add(1, 1, 1));
    }

    @Override
    public boolean hasFastRenderer() {
        return true;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        controller = tag.hasKey("Controller") ? BlockPos.fromLong(tag.getLong("Controller")) : null;
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        if (controller != null) {
            tag.setLong("Controller", controller.toLong());
        }
        return super.writeToNBT(tag);
    }
}
