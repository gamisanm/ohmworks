package mods.ohmworks.shaft;

import mods.ohmworks.ModContent;

import javax.annotation.Nullable;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.BlockPos;

/** A shaft: knows whether it turns, for drawing, and which shaft its belt goes to. */
public class TileShaft extends BlockEntity {

    public TileShaft(BlockPos pos, BlockState state) {
        super(ModContent.typeFor(state), pos, state);
    }

    @Nullable
    private BlockPos link;
    private boolean spinning;

    @Nullable
    public BlockPos getLink() {
        return link;
    }

    public void setLink(@Nullable BlockPos partner) {
        link = partner;
        setChanged();
        sync();
        ShaftNet.changed(level);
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
        if (level != null && !level.isClientSide) {
            BlockState state = level.getBlockState(worldPosition);
            level.sendBlockUpdated(worldPosition, state, state, 2);
        }
    }

    @Override
    public void onLoad() {
        ShaftNet.add(level, worldPosition);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        ShaftNet.remove(level, worldPosition);
    }

    @Override
    public void onChunkUnloaded() {
        ShaftNet.remove(level, worldPosition);
    }

    @Override
    public AABB getRenderBoundingBox() {
        // The belt reaches over to the other shaft.
        return link == null ? new AABB(worldPosition) : new AABB(worldPosition, link).inflate(1);
    }


    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        link = tag.contains("Link") ? BlockPos.of(tag.getLong("Link")) : null;
        spinning = tag.getBoolean("Spinning");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        if (link != null) {
            tag.putLong("Link", link.asLong());
        }
        tag.putBoolean("Spinning", spinning);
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
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet) {
        load(packet.getTag());
    }
}
