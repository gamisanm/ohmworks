package mods.ohmworks.tile;

import mods.ohmworks.Caps;

import mods.ohmworks.ModContent;

import javax.annotation.Nullable;

import mods.ohmworks.energy.IEuHandler;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraftforge.common.capabilities.Capability;

/** Part of a multiblock wall that stands in for the controller: the universal port or one of the hatches. */
public class TilePort extends BlockEntity implements IEuHandler, mods.ohmworks.shaft.IShaftNode {

    public TilePort(BlockPos pos, BlockState state) {
        super(ModContent.typeFor(state), pos, state);
    }

    @Override
    public boolean shaftConnects(Direction side) {
        return hatch() == Hatch.SHAFT && getOwner() != null;
    }

    @Override
    public void onLoad() {
        if (hatch() == Hatch.SHAFT) {
            mods.ohmworks.shaft.ShaftNet.add(level, worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        mods.ohmworks.shaft.ShaftNet.remove(level, worldPosition);
    }

    @Override
    public void onChunkUnloaded() {
        mods.ohmworks.shaft.ShaftNet.remove(level, worldPosition);
    }

    /** What this block does, from its block; the universal port when not in a level yet. */
    public Hatch hatch() {
        if (level == null) {
            return Hatch.PORT;
        }
        net.minecraft.world.level.block.Block block = level.getBlockState(worldPosition).getBlock();
        return block instanceof mods.ohmworks.block.BlockPort ? ((mods.ohmworks.block.BlockPort) block).hatch : Hatch.PORT;
    }

    @Nullable
    private BlockPos controller;

    void setController(@Nullable BlockPos position) {
        controller = position;
        mods.ohmworks.shaft.ShaftNet.changed(level);
        setChanged();
        BlockState state = level.getBlockState(worldPosition);
        level.sendBlockUpdated(worldPosition, state, state, 3);
    }

    /** The machine this port was last assigned to. Enough for drawing, known on the client too. */
    @Nullable
    public TileEnergy getOwner() {
        if (controller == null || !level.isLoaded(controller)) {
            return null;
        }
        BlockEntity tile = level.getBlockEntity(controller);
        return tile instanceof TileEnergy && ((TileEnergy) tile).frame != null ? (TileEnergy) tile : null;
    }

    /** Server side: the machine, if the structure is complete and this port is part of it. */
    @Nullable
    public TileEnergy getController() {
        TileEnergy tile = getOwner();
        return tile != null && tile.frame.isFormed() && tile.frame.getPorts().contains(worldPosition) ? tile : null;
    }

    @Override
    public boolean acceptsFrom(Direction side) {
        TileEnergy tile = getController();
        if (tile == null) {
            return false;
        }
        Hatch hatch = hatch();
        return hatch == Hatch.PORT ? tile.acceptsFrom(side) : hatch.energyIn() && tile.takesHatchEnergy();
    }

    @Override
    public boolean emitsTo(Direction side) {
        TileEnergy tile = getController();
        if (tile == null) {
            return false;
        }
        Hatch hatch = hatch();
        return hatch == Hatch.PORT ? tile.emitsTo(side) : hatch == Hatch.ENERGY_OUT && tile instanceof TileSource;
    }

    @Override
    public boolean connectsTo(Direction side) {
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


    @Nullable
    public <T> T capability(Capability<T> capability, @Nullable Direction side) {
        TileEnergy tile = level.isClientSide ? getOwner() : getController();
        if (tile == null) {
            return super.getCapability(capability, side).orElse(null);
        }
        Hatch hatch = hatch();
        if (capability == net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY && hatch != Hatch.PORT) {
            // FE for other mods: an energy input fills the controller, an energy output drains a generator.
            boolean in = hatch.energyIn() && tile.takesHatchEnergy();
            boolean out = hatch == Hatch.ENERGY_OUT && tile instanceof TileSource;
            T fe = in || out ? tile.capability(capability, null) : null;
            return fe != null ? fe : super.getCapability(capability, side).orElse(null);
        }
        T own = hatch == Hatch.PORT ? Caps.get(tile, capability, side) : tile.hatchCapability(capability, hatch, worldPosition);
        return own != null ? own : super.getCapability(capability, side).orElse(null);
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
        // the packet carries no tag when there was nothing to send (a port of no structure)
        load(packet.getTag() != null ? packet.getTag() : new CompoundTag());
        mods.ohmworks.client.ClientHooks.redraw(worldPosition, 1);
    }


    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        controller = tag.contains("Controller") ? BlockPos.of(tag.getLong("Controller")) : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        if (controller != null) {
            tag.putLong("Controller", controller.asLong());
        }
        super.saveAdditional(tag);
    }

    @Override
    public <T> net.minecraftforge.common.util.LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction face) {
        T value = capability(cap, face);
        return value != null ? net.minecraftforge.common.util.LazyOptional.of(() -> value) : super.getCapability(cap, face);
    }
}
