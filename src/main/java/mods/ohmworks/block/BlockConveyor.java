package mods.ohmworks.block;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * A conveyor belt: a low strip that carries whatever lies or stands on it the way it faces, while a conveyor drive
 * runs it. Items at the end go into the inventory there; a solid block stops them, and off an open end they fall.
 */
@SuppressWarnings("deprecation")
public class BlockConveyor extends Block {

    public static final PropertyDirection FACING = BlockHorizontal.FACING;
    public static final PropertyBool RUNNING = PropertyBool.create("running");
    public static final double HEIGHT = 2 / 16D;
    private static final AxisAlignedBB BOX = new AxisAlignedBB(0, 0, 0, 1, HEIGHT, 1);
    /** Blocks per tick. */
    public static final double SPEED = 0.1;

    public BlockConveyor() {
        super(Material.IRON);
        setSoundType(SoundType.METAL);
        setLightOpacity(0);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(RUNNING, false));
    }

    // ---------------------------------------------------------------- the chain a drive runs

    /** The belts joined to this spot, side by side on one level, nearest first, at most {@code limit}. */
    public static List<BlockPos> chain(World world, BlockPos from, int limit) {
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        seen.add(from);
        for (EnumFacing side : EnumFacing.VALUES) {
            queue.add(from.offset(side));
        }
        while (!queue.isEmpty() && found.size() < limit) {
            BlockPos at = queue.poll();
            if (!seen.add(at) || !world.isBlockLoaded(at) || !(world.getBlockState(at).getBlock() instanceof BlockConveyor)) {
                continue;
            }
            found.add(at);
            for (EnumFacing side : EnumFacing.HORIZONTALS) {
                queue.add(at.offset(side));
            }
        }
        return found;
    }

    public static void setRunning(World world, BlockPos at, boolean running) {
        if (!world.isBlockLoaded(at)) {
            return;
        }
        IBlockState state = world.getBlockState(at);
        if (state.getBlock() instanceof BlockConveyor && state.getValue(RUNNING) != running) {
            world.setBlockState(at, state.withProperty(RUNNING, running), 2);
        }
    }

    // ---------------------------------------------------------------- carrying

    @Override
    public void onEntityCollision(World world, BlockPos pos, IBlockState state, Entity entity) {
        if (!state.getValue(RUNNING) || entity.posY < pos.getY() + HEIGHT - 0.05 || entity.posY > pos.getY() + 0.5) {
            return;
        }
        if (entity instanceof EntityPlayer && entity.isSneaking()) {
            return;
        }
        EnumFacing facing = state.getValue(FACING);
        double cx = pos.getX() + 0.5, cz = pos.getZ() + 0.5;
        double along = (entity.posX - cx) * facing.getXOffset() + (entity.posZ - cz) * facing.getZOffset();
        // Items slow down with friction every tick, so they get a stronger push than walkers.
        double speed = entity instanceof EntityItem ? SPEED / 0.6 : SPEED;
        if (entity instanceof EntityItem && along > 0.3 && !world.isRemote && deliver(world, pos, facing, (EntityItem) entity)) {
            return;
        }
        if (entity instanceof EntityItem && along > 0.3 && stopsAt(world, pos.offset(facing))) {
            speed = 0; // waits at the end until there is room
        }
        // Along the belt, and drawn to its middle across it.
        if (facing.getAxis() == EnumFacing.Axis.X) {
            entity.motionX = facing.getXOffset() * speed;
            entity.motionZ = (cz - entity.posZ) * 0.2;
        } else {
            entity.motionZ = facing.getZOffset() * speed;
            entity.motionX = (cx - entity.posX) * 0.2;
        }
        if (entity instanceof EntityItem) {
            ((EntityItem) entity).setNoDespawn();
        }
    }

    /** Whether items stop before this spot: a solid block that is not another belt. */
    private static boolean stopsAt(World world, BlockPos at) {
        IBlockState next = world.getBlockState(at);
        return !(next.getBlock() instanceof BlockConveyor) && next.getMaterial().blocksMovement();
    }

    /** Puts the item into the inventory at the end of the belt. @return whether it all went in */
    private static boolean deliver(World world, BlockPos pos, EnumFacing facing, EntityItem item) {
        BlockPos front = pos.offset(facing);
        if (world.getBlockState(front).getBlock() instanceof BlockConveyor || !world.isBlockLoaded(front)) {
            return false;
        }
        TileEntity tile = world.getTileEntity(front);
        IItemHandler items = tile == null ? null
                : tile.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, facing.getOpposite());
        if (items == null) {
            return false;
        }
        ItemStack stack = item.getItem();
        ItemStack left = ItemHandlerHelper.insertItemStacked(items, stack.copy(), false);
        if (left.isEmpty()) {
            item.setDead();
            return true;
        }
        if (left.getCount() != stack.getCount()) {
            item.setItem(left);
        }
        return false;
    }

    /** Lays an item on a belt or on the ground at this spot, standing still. */
    public static void drop(World world, BlockPos at, ItemStack stack) {
        double y = at.getY() + (world.getBlockState(at).getBlock() instanceof BlockConveyor ? HEIGHT + 0.02 : 0.1);
        EntityItem item = new EntityItem(world, at.getX() + 0.5, y, at.getZ() + 0.5, stack);
        item.motionX = item.motionY = item.motionZ = 0;
        item.setDefaultPickupDelay();
        world.spawnEntity(item);
    }

    // ---------------------------------------------------------------- the block

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return BOX;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return face == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
    }

    @Override
    public BlockRenderLayer getRenderLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    /** The belt runs away from whoever lays it. */
    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float hitX, float hitY, float hitZ,
                                            int meta, EntityLivingBase placer, EnumHand hand) {
        return getDefaultState().withProperty(FACING, placer.getHorizontalFacing());
    }

    @Override
    public boolean rotateBlock(World world, BlockPos pos, EnumFacing axis) {
        IBlockState state = world.getBlockState(pos);
        world.setBlockState(pos, state.withProperty(FACING, state.getValue(FACING).rotateY()));
        return true;
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex() | (state.getValue(RUNNING) ? 4 : 0);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3))
                .withProperty(RUNNING, (meta & 4) != 0);
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rotation) {
        return state.withProperty(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return state.withRotation(mirror.toRotation(state.getValue(FACING)));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, RUNNING);
    }

    /** A belt that stands still drops as a belt; the running state is not kept in the item. */
    @Override
    public int damageDropped(IBlockState state) {
        return 0;
    }
}
