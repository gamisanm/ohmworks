package mods.ohmworks.tile;

import javax.annotation.Nullable;

import mods.ohmworks.ModContent;
import mods.ohmworks.ModSettings;
import mods.ohmworks.energy.PowerClass;
import mods.ohmworks.item.ItemUpgrade;
import mods.ohmworks.mining.BlockMarker;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.fluids.IFluidBlock;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * The quarry. Set two survey markers on opposite corners of a rectangle, at one height, and the quarry beside one of
 * them: it frames the rectangle in steel and digs out everything inside, layer by layer, down to bedrock. Each block
 * costs energy by its hardness. What it digs goes into a chest or pipe beside it, or waits in its own store; with the
 * store full it stops. Liquids, bedrock and blocks holding a machine or a chest are left alone. Class II.
 */
public class TileQuarry extends TileEnergy {

    public static final int EU_BASE = 160, EU_PER_HARDNESS = 64;
    /** Ticks a block takes without speed upgrades. */
    public static final int TICKS = 5;
    /** Positions looked at in one tick while looking for the next block to dig. */
    private static final int SEARCH = 256;
    private static final Part[] PARTS = {Part.WINDING, Part.DRIVE};

    /** The pit, inside the frame; null until the markers are found. */
    @Nullable
    private BlockPos min, max;
    private int cursor = -1, layer;
    private int progress, mined;
    private boolean done, digging;

    public TileQuarry(BlockPos pos, BlockState state) {
        super(pos, state, 40000, new Slots(0, 9, Slots.UPGRADES, 0), Tanks.none(), null);
        ownClass = PowerClass.II;
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    @Override
    protected boolean alwaysEjects() {
        return true;
    }

    public boolean hasArea() {
        return min != null;
    }

    public boolean isDone() {
        return done;
    }

    public int getLayer() {
        return layer;
    }

    public int getMined() {
        return mined;
    }

    @Nullable
    public BlockPos getMin() {
        return min;
    }

    @Nullable
    public BlockPos getMax() {
        return max;
    }

    /** Looks beside the quarry for a marker and, level with it, for the marker on the opposite corner. */
    private boolean findArea() {
        int reach = ModSettings.quarryMaxSize - 1;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos a = worldPosition.relative(side);
            if (!(level.getBlockState(a).getBlock() instanceof BlockMarker)) {
                continue;
            }
            BlockPos best = null;
            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    if (Math.abs(dx) < 2 || Math.abs(dz) < 2) {
                        continue;
                    }
                    BlockPos b = a.offset(dx, 0, dz);
                    if (level.isLoaded(b) && level.getBlockState(b).getBlock() instanceof BlockMarker
                            && (best == null || a.distSqr(b) > a.distSqr(best))) {
                        best = b;
                    }
                }
            }
            if (best != null) {
                frame(a, best);
                return true;
            }
        }
        return false;
    }

    /** Puts the steel frame on the edge of the rectangle, the markers included, and sets the pit inside it. */
    private void frame(BlockPos a, BlockPos b) {
        int x0 = Math.min(a.getX(), b.getX()), x1 = Math.max(a.getX(), b.getX());
        int z0 = Math.min(a.getZ(), b.getZ()), z1 = Math.max(a.getZ(), b.getZ());
        int y = a.getY();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (x != x0 && x != x1 && z != z0 && z != z1) {
                    continue;
                }
                BlockPos at = new BlockPos(x, y, z);
                BlockState state = level.getBlockState(at);
                if (!at.equals(worldPosition) && (state.getBlock() instanceof BlockMarker || state.canBeReplaced())) {
                    level.setBlock(at, ModContent.QUARRY_FRAME.defaultBlockState(), 3);
                }
            }
        }
        min = new BlockPos(x0 + 1, y, z0 + 1);
        max = new BlockPos(x1 - 1, y, z1 - 1);
        layer = y;
        cursor = -1;
        done = false;
        setChanged();
    }

    private int width() {
        return max.getX() - min.getX() + 1;
    }

    private int depth() {
        return max.getZ() - min.getZ() + 1;
    }

    /** The spot of a cursor in the current layer: rows back and forth, so the digger never jumps across. */
    private BlockPos spot(int index) {
        int row = index / width(), col = index % width();
        if ((row & 1) == 1) {
            col = width() - 1 - col;
        }
        return new BlockPos(min.getX() + col, layer, min.getZ() + row);
    }

    /** Whether the quarry digs this block, or passes it by. */
    private boolean diggable(BlockPos at, BlockState state) {
        Block block = state.getBlock();
        return !state.isAir() && !(block instanceof IFluidBlock)
                && !(block instanceof net.minecraft.world.level.block.LiquidBlock) && state.getDestroySpeed(level, at) >= 0
                && !state.hasBlockEntity() && block != ModContent.QUARRY_FRAME;
    }

    /** Moves the cursor to the next block worth digging; @return false when it must wait or the pit is done */
    private boolean advance() {
        for (int i = 0; i < SEARCH; i++) {
            if (cursor >= 0 && cursor < width() * depth()) {
                BlockPos at = spot(cursor);
                if (!level.isLoaded(at)) {
                    return false;
                }
                if (diggable(at, level.getBlockState(at))) {
                    return true;
                }
            }
            cursor++;
            if (cursor >= width() * depth()) {
                cursor = 0;
                layer--;
                if (layer < 1) {
                    done = true;
                    setChanged();
                    return false;
                }
            }
        }
        return false;
    }

    /** Without an area or when done its own window says so; else the usual reasons. */
    @Override
    public Idle idle() {
        return min == null || done ? Idle.NONE : super.idle(); // its window already says it has no area or is done
    }

    @Override
    protected boolean work() {
        digging = false;
        if (min == null) {
            if (age() % 40 == 1) {
                findArea();
            }
            return false;
        }
        if (done || !advance()) {
            return false;
        }
        BlockPos at = spot(cursor);
        BlockState state = level.getBlockState(at);
        int cost = cost(state.getDestroySpeed(level, at));
        int speed = upgrades(ItemUpgrade.Type.SPEED);
        int perTick = (int) Math.ceil(cost / (double) TICKS * Math.pow(ItemUpgrade.SPEED_COST / ItemUpgrade.SPEED, speed)
                * Math.pow(ItemUpgrade.EFFICIENCY, upgrades(ItemUpgrade.Type.EFFICIENCY)));
        if (isWorn(Part.DRIVE)) {
            perTick = perTick * 5 / 4;
        }
        if (energy < perTick) {
            return false;
        }
        energy -= perTick;
        digging = true;
        int ticks = Math.max(1, (int) Math.round(TICKS * Math.pow(ItemUpgrade.SPEED, speed) * (isSagging() ? 1.33 : 1)));
        if (++progress < ticks) {
            return true;
        }
        progress = 0;
        dig(at, state);
        return true;
    }

    public static int cost(float hardness) {
        return EU_BASE + Math.round(EU_PER_HARDNESS * Math.max(0, hardness));
    }

    /** Breaks the block into the store, if what it drops fits there and nothing protects it. */
    private void dig(BlockPos at, BlockState state) {
        FakePlayer player = FakePlayerFactory.getMinecraft((ServerLevel) level);
        BlockEvent.BreakEvent event = new BlockEvent.BreakEvent(level, at, state, player);
        if (MinecraftForge.EVENT_BUS.post(event)) {
            cursor++;
            return;
        }
        java.util.List<ItemStack> drops = Block.getDrops(state, (ServerLevel) level, at, level.getBlockEntity(at), player,
                ItemStack.EMPTY);
        for (ItemStack drop : drops) {
            if (!fits(drop)) {
                return; // the store is full: wait for it to empty
            }
        }
        for (ItemStack drop : drops) {
            store(drop);
        }
        if (mined % 4 == 0) {
            level.levelEvent(2001, at, Block.getId(state));
        }
        level.removeBlock(at, false);
        mined++;
        cursor++;
    }

    private boolean fits(ItemStack stack) {
        ItemStack left = stack.copy();
        for (int slot = slots.inputs; slot < slots.inputs + slots.outputs && !left.isEmpty(); slot++) {
            ItemStack in = inventory.getStackInSlot(slot);
            if (in.isEmpty()) {
                return true;
            }
            if (ItemHandlerHelper.canItemStacksStack(in, left)) {
                left.shrink(Math.min(left.getCount(), in.getMaxStackSize() - in.getCount()));
            }
        }
        return left.isEmpty();
    }

    private void store(ItemStack stack) {
        ItemStack left = stack.copy();
        for (int slot = slots.inputs; slot < slots.inputs + slots.outputs && !left.isEmpty(); slot++) {
            ItemStack in = inventory.getStackInSlot(slot);
            if (in.isEmpty()) {
                inventory.setStackInSlot(slot, left);
                return;
            }
            if (ItemHandlerHelper.canItemStacksStack(in, left)) {
                int move = Math.min(left.getCount(), in.getMaxStackSize() - in.getCount());
                inventory.setStackInSlot(slot, ItemHandlerHelper.copyStackWithSize(in, in.getCount() + move));
                left.shrink(move);
            }
        }
    }

    @Override
    public double getRate() {
        return digging ? mined : 0;
    }

    @Override
    public int guiExtraSize() {
        return 4;
    }

    /** Sag, state (0 no markers, 1 digging, 2 done), layer, blocks dug. */
    @Override
    public int[] guiExtra() {
        return new int[] {statusFlag(), min == null ? 0 : done ? 2 : 1, layer, mined};
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("PitMin")) {
            min = BlockPos.of(tag.getLong("PitMin"));
            max = BlockPos.of(tag.getLong("PitMax"));
        }
        cursor = tag.getInt("Cursor");
        layer = tag.getInt("Layer");
        mined = tag.getInt("Mined");
        done = tag.getBoolean("Done");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        if (min != null) {
            tag.putLong("PitMin", min.asLong());
            tag.putLong("PitMax", max.asLong());
        }
        tag.putInt("Cursor", cursor);
        tag.putInt("Layer", layer);
        tag.putInt("Mined", mined);
        tag.putBoolean("Done", done);
        super.saveAdditional(tag);
    }
}
