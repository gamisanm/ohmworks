package mods.ohmworks.block;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import mods.ohmworks.Caps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * A conveyor belt: a low strip that carries whatever lies or stands on it the way it faces, while a conveyor drive
 * runs it. Items at the end go into the inventory there; a solid block stops them, and off an open end they fall.
 */
@SuppressWarnings("deprecation")
public class BlockConveyor extends Block {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty RUNNING = BooleanProperty.create("running");
    public static final double HEIGHT = 2 / 16D;
    private static final VoxelShape BOX = Block.box(0, 0, 0, 16, 2, 16);
    /** Blocks per tick. */
    public static final double SPEED = 0.1;

    public BlockConveyor(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(RUNNING, false));
    }

    // ---------------------------------------------------------------- the chain a drive runs

    /** The belts joined to this spot, side by side on one level, nearest first, at most {@code limit}. */
    public static List<BlockPos> chain(Level level, BlockPos from, int limit) {
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        seen.add(from);
        for (Direction side : Direction.values()) {
            queue.add(from.relative(side));
        }
        while (!queue.isEmpty() && found.size() < limit) {
            BlockPos at = queue.poll();
            if (!seen.add(at) || !level.isLoaded(at) || !(level.getBlockState(at).getBlock() instanceof BlockConveyor)) {
                continue;
            }
            found.add(at);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                queue.add(at.relative(side));
            }
        }
        return found;
    }

    public static void setRunning(Level level, BlockPos at, boolean running) {
        if (!level.isLoaded(at)) {
            return;
        }
        BlockState state = level.getBlockState(at);
        if (state.getBlock() instanceof BlockConveyor && state.getValue(RUNNING) != running) {
            level.setBlock(at, state.setValue(RUNNING, running), 2);
        }
    }

    // ---------------------------------------------------------------- carrying

    @Override
    @SuppressWarnings("deprecation")
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!state.getValue(RUNNING) || entity.getY() < pos.getY() + HEIGHT - 0.05 || entity.getY() > pos.getY() + 0.5) {
            return;
        }
        if (entity instanceof Player && entity.isShiftKeyDown()) {
            return;
        }
        Direction facing = state.getValue(FACING);
        double cx = pos.getX() + 0.5, cz = pos.getZ() + 0.5;
        double along = (entity.getX() - cx) * facing.getStepX() + (entity.getZ() - cz) * facing.getStepZ();
        // Items slow down with friction every tick, so they get a stronger push than walkers.
        double speed = entity instanceof ItemEntity ? SPEED / 0.6 : SPEED;
        if (entity instanceof ItemEntity && along > 0.3 && !level.isClientSide && deliver(level, pos, facing, (ItemEntity) entity)) {
            return;
        }
        if (entity instanceof ItemEntity && along > 0.3 && stopsAt(level, pos.relative(facing))) {
            speed = 0; // waits at the end until there is room
        }
        // Along the belt, and drawn to its middle across it.
        double up = entity.getDeltaMovement().y;
        if (facing.getAxis() == Direction.Axis.X) {
            entity.setDeltaMovement(facing.getStepX() * speed, up, (cz - entity.getZ()) * 0.2);
        } else {
            entity.setDeltaMovement((cx - entity.getX()) * 0.2, up, facing.getStepZ() * speed);
        }
        if (entity instanceof ItemEntity item) {
            item.setExtendedLifetime();
        }
    }

    /** Whether items stop before this spot: a solid block that is not another belt. */
    private static boolean stopsAt(Level level, BlockPos at) {
        BlockState next = level.getBlockState(at);
        return !(next.getBlock() instanceof BlockConveyor) && next.blocksMotion();
    }

    /** Puts the item into the inventory at the end of the belt. @return whether it all went in */
    private static boolean deliver(Level level, BlockPos pos, Direction facing, ItemEntity item) {
        BlockPos front = pos.relative(facing);
        if (level.getBlockState(front).getBlock() instanceof BlockConveyor || !level.isLoaded(front)) {
            return false;
        }
        BlockEntity tile = level.getBlockEntity(front);
        IItemHandler items = tile == null ? null
                : Caps.get(tile, ForgeCapabilities.ITEM_HANDLER, facing.getOpposite());
        if (items == null) {
            return false;
        }
        ItemStack stack = item.getItem();
        ItemStack left = ItemHandlerHelper.insertItemStacked(items, stack.copy(), false);
        if (left.isEmpty()) {
            item.discard();
            return true;
        }
        if (left.getCount() != stack.getCount()) {
            item.setItem(left);
        }
        return false;
    }

    /** Lays an item on a belt or on the ground at this spot, standing still. */
    public static void drop(Level level, BlockPos at, ItemStack stack) {
        double y = at.getY() + (level.getBlockState(at).getBlock() instanceof BlockConveyor ? HEIGHT + 0.02 : 0.1);
        ItemEntity item = new ItemEntity(level, at.getX() + 0.5, y, at.getZ() + 0.5, stack);
        item.setDeltaMovement(Vec3.ZERO);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
    }

    // ---------------------------------------------------------------- the block

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BOX;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    /** The belt runs away from whoever lays it. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    /** A turn with the wrench. */
    public boolean rotateBlock(Level level, BlockPos pos, Direction axis) {
        BlockState state = level.getBlockState(pos);
        level.setBlock(pos, state.setValue(FACING, state.getValue(FACING).getClockWise()), 3);
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, RUNNING);
    }
}
