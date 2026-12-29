package mods.ohmworks.line;

import mods.ohmworks.ModContent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.energy.IEuHandler;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.BlockPos;

/**
 * The top of a power-line pylon: holds up to four wires to other pylons. The energy network passes through it as
 * through a cable, and along its wires with a loss that grows with their length and falls with the voltage class.
 */
public class TilePylon extends BlockEntity implements IEuHandler {

    public TilePylon(BlockPos pos, BlockState state) {
        super(ModContent.typeFor(state), pos, state);
    }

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
            links.add(other.immutable());
            changed();
        }
    }

    void removeLink(BlockPos other) {
        if (links.remove(other)) {
            changed();
        }
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            EnergyNet.topologyChanged(level);
            BlockState state = level.getBlockState(worldPosition);
            level.sendBlockUpdated(worldPosition, state, state, 2);
        }
    }

    /** Where the wire hangs from: the top of the insulator. */
    public static double hookY() {
        return 0.97;
    }

    // Not a receiver: the network walks through pylons itself. Only so cables are drawn joined to it.

    @Override
    public boolean acceptsFrom(Direction side) {
        return false;
    }

    @Override
    public boolean emitsTo(Direction side) {
        return false;
    }

    @Override
    public int receiveEu(int amount) {
        return 0;
    }

    @Override
    public boolean connectsTo(Direction side) {
        return side != Direction.UP;
    }

    @Override
    public AABB getRenderBoundingBox() {
        if (links.isEmpty()) {
            return new AABB(worldPosition);
        }
        AABB box = new AABB(worldPosition);
        for (BlockPos link : links) {
            box = box.minmax(new AABB(link));
        }
        return box.inflate(1);
    }



    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        links.clear();
        ListTag list = tag.getList("Links", 4);
        for (int i = 0; i < list.size(); i++) {
            links.add(BlockPos.of(((net.minecraft.nbt.LongTag) list.get(i)).getAsLong()));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        ListTag list = new ListTag();
        for (BlockPos link : links) {
            list.add(net.minecraft.nbt.LongTag.valueOf(link.asLong()));
        }
        tag.put("Links", list);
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
