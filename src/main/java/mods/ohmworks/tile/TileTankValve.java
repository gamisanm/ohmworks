package mods.ohmworks.tile;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.Nullable;

import mods.ohmworks.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;

/**
 * A valve in the wall of a tank farm tank: a hollow box of tank walls, {@link #MIN} to {@link #MAX_BASE} blocks
 * across and up to {@link #MAX_HEIGHT} high, empty inside, with one valve or more in its walls. It holds
 * {@link #PER_BLOCK} mB for each block of room inside, one fluid at a time. The lowest valve keeps the contents;
 * the others pass through to it. A broken wall closes the valves, and the contents wait until it is mended.
 */
public class TileTankValve extends BlockEntity implements Ticking {

    public static final int PER_BLOCK = 16000, MIN = 3, MAX_BASE = 9, MAX_HEIGHT = 16;
    private static final int SCAN_LIMIT = 1500;

    private final FluidTank store = new FluidTank(PER_BLOCK) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final IFluidHandler access = new Access();
    private final LazyOptional<IFluidHandler> capability = LazyOptional.of(() -> access);

    private boolean formed;
    @Nullable
    private BlockPos master, min, max;
    private final List<BlockPos> valves = new ArrayList<>();
    private Component problem = Component.translatable("message.ohmworks.tank_unchecked");
    private int age;
    private int sentAmount = -1;
    private boolean sentFormed;

    public TileTankValve(BlockPos pos, BlockState state) {
        super(ModContent.typeFor(state), pos, state);
    }

    public static boolean isPart(BlockState state) {
        return state.getBlock() == ModContent.TANK_WALL || state.getBlock() == ModContent.TANK_VALVE
                || state.getBlock() == ModContent.POLYCARBONATE_GLASS;
    }

    public boolean isFormed() {
        return formed;
    }

    public boolean isMaster() {
        return formed && worldPosition.equals(master);
    }

    @Nullable
    public BlockPos getMin() {
        return min;
    }

    @Nullable
    public BlockPos getMax() {
        return max;
    }

    public FluidTank getStore() {
        return store;
    }

    /** The valve that keeps the contents, if the tank is whole. */
    @Nullable
    public TileTankValve master() {
        if (!formed || master == null || level == null) {
            return null;
        }
        if (master.equals(worldPosition)) {
            return this;
        }
        return level.isLoaded(master) && level.getBlockEntity(master) instanceof TileTankValve v ? v : null;
    }

    @Override
    public void tick() {
        age++;
        if (age % 20 == 1) {
            scan();
        }
        TileTankValve keeper = master();
        if (keeper != null && keeper != this && !store.isEmpty()) {
            // a valve that used to keep the contents hands them on
            int moved = keeper.store.fill(store.getFluid().copy(), IFluidHandler.FluidAction.EXECUTE);
            store.drain(moved, IFluidHandler.FluidAction.EXECUTE);
        }
        if (age % 10 == 0 && (formed != sentFormed || isMaster() && Math.abs(store.getFluidAmount() - sentAmount)
                > Math.max(1, store.getCapacity() / 200))) {
            sentFormed = formed;
            sentAmount = store.getFluidAmount();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** Finds the tank this valve is in, and checks it. */
    public void scan() {
        formed = false;
        valves.clear();
        Set<BlockPos> shell = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        shell.add(worldPosition);
        queue.add(worldPosition);
        while (!queue.isEmpty()) {
            BlockPos at = queue.poll();
            for (Direction side : Direction.values()) {
                BlockPos next = at.relative(side);
                if (!shell.contains(next) && level.isLoaded(next) && isPart(level.getBlockState(next))) {
                    if (shell.size() >= SCAN_LIMIT) {
                        problem = Component.translatable("message.ohmworks.tank_size", MAX_BASE, MAX_HEIGHT);
                        return;
                    }
                    shell.add(next);
                    queue.add(next);
                }
            }
        }
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE;
        int x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (BlockPos p : shell) {
            x0 = Math.min(x0, p.getX());
            y0 = Math.min(y0, p.getY());
            z0 = Math.min(z0, p.getZ());
            x1 = Math.max(x1, p.getX());
            y1 = Math.max(y1, p.getY());
            z1 = Math.max(z1, p.getZ());
        }
        int dx = x1 - x0 + 1, dy = y1 - y0 + 1, dz = z1 - z0 + 1;
        if (dx < MIN || dz < MIN || dy < MIN || dx > MAX_BASE || dz > MAX_BASE || dy > MAX_HEIGHT) {
            problem = Component.translatable("message.ohmworks.tank_size", MAX_BASE, MAX_HEIGHT);
            return;
        }
        BlockPos keeper = null;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    p.set(x, y, z);
                    boolean wall = x == x0 || x == x1 || y == y0 || y == y1 || z == z0 || z == z1;
                    if (wall) {
                        if (!shell.contains(p)) {
                            problem = Component.translatable("message.ohmworks.tank_gap", x, y, z);
                            return;
                        }
                        if (level.getBlockState(p).getBlock() == ModContent.TANK_VALVE) {
                            BlockPos v = p.immutable();
                            valves.add(v);
                            if (keeper == null || v.getY() < keeper.getY()
                                    || v.getY() == keeper.getY() && (v.getX() < keeper.getX()
                                    || v.getX() == keeper.getX() && v.getZ() < keeper.getZ())) {
                                keeper = v;
                            }
                        }
                    } else if (!level.isEmptyBlock(p)) {
                        problem = Component.translatable("message.ohmworks.tank_blocked", x, y, z);
                        return;
                    }
                }
            }
        }
        formed = true;
        master = keeper;
        min = new BlockPos(x0, y0, z0);
        max = new BlockPos(x1, y1, z1);
        problem = null;
        TileTower.grant(level, new net.minecraft.resources.ResourceLocation(mods.ohmworks.Ohmworks.MOD_ID, "tank_farm"), worldPosition, 16);
        if (worldPosition.equals(master)) {
            store.setCapacity(Math.max(store.getFluidAmount(), (dx - 2) * (dy - 2) * (dz - 2) * PER_BLOCK));
        }
    }

    /** The capacity the tank would have, or 0 when it is not whole. */
    public int capacity() {
        TileTankValve keeper = master();
        return keeper == null || keeper.min == null ? 0 : (keeper.max.getX() - keeper.min.getX() - 1)
                * (keeper.max.getY() - keeper.min.getY() - 1) * (keeper.max.getZ() - keeper.min.getZ() - 1) * PER_BLOCK;
    }

    /** A line for the player who clicks the valve. */
    public Component status() {
        TileTankValve keeper = master();
        if (keeper == null) {
            return problem != null ? problem : Component.translatable("message.ohmworks.tank_unchecked");
        }
        FluidStack fluid = keeper.store.getFluid();
        Component what = fluid.isEmpty() ? Component.translatable("message.ohmworks.tank_empty") : fluid.getDisplayName();
        return Component.translatable("message.ohmworks.tank_status", max.getX() - min.getX() + 1,
                max.getZ() - min.getZ() + 1, max.getY() - min.getY() + 1, keeper.store.getFluidAmount(), capacity(), what);
    }

    /** Before the valve is taken away: its contents go to another valve of the same tank, if there is one. */
    public void handOver() {
        if (store.isEmpty() || level == null) {
            return;
        }
        for (BlockPos v : valves) {
            if (!v.equals(worldPosition) && level.getBlockEntity(v) instanceof TileTankValve other) {
                other.store.setCapacity(Math.max(other.store.getCapacity(), store.getCapacity()));
                other.store.setFluid(store.getFluid().copy());
                store.setFluid(FluidStack.EMPTY);
                other.setChanged();
                return;
            }
        }
    }

    /** What pipes see: the keeper's store while the tank is whole, nothing otherwise. */
    private class Access implements IFluidHandler {
        @Nullable
        private FluidTank target() {
            TileTankValve keeper = master();
            return keeper == null ? null : keeper.store;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            FluidTank t = target();
            return t == null ? FluidStack.EMPTY : t.getFluid();
        }

        @Override
        public int getTankCapacity(int tank) {
            FluidTank t = target();
            return t == null ? 0 : t.getCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return target() != null;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            FluidTank t = target();
            return t == null ? 0 : t.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            FluidTank t = target();
            return t == null ? FluidStack.EMPTY : t.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            FluidTank t = target();
            return t == null ? FluidStack.EMPTY : t.drain(maxDrain, action);
        }
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction side) {
        return cap == ForgeCapabilities.FLUID_HANDLER ? capability.cast() : super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        capability.invalidate();
    }

    @Override
    public AABB getRenderBoundingBox() {
        return min != null && max != null ? new AABB(min, max.offset(1, 1, 1)) : new AABB(worldPosition);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        store.setCapacity(Math.max(PER_BLOCK, tag.getInt("Capacity")));
        store.readFromNBT(tag.getCompound("Store"));
        formed = tag.getBoolean("Formed");
        master = tag.contains("Master") ? BlockPos.of(tag.getLong("Master")) : null;
        min = tag.contains("Min") ? BlockPos.of(tag.getLong("Min")) : null;
        max = tag.contains("Max") ? BlockPos.of(tag.getLong("Max")) : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Capacity", store.getCapacity());
        tag.put("Store", store.writeToNBT(new CompoundTag()));
        tag.putBoolean("Formed", formed);
        if (master != null) {
            tag.putLong("Master", master.asLong());
        }
        if (min != null && max != null) {
            tag.putLong("Min", min.asLong());
            tag.putLong("Max", max.asLong());
        }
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
