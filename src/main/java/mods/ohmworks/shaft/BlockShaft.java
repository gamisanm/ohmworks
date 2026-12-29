package mods.ohmworks.shaft;

import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** An iron shaft. Turns along its axis; drawn by {@link mods.ohmworks.client.ShaftRenderer} so it can spin. */
public class BlockShaft extends Block implements EntityBlock {

    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
    private static final VoxelShape[] SHAPES = {
            Block.box(0, 5, 5, 16, 11, 11),
            Block.box(5, 0, 5, 11, 16, 11),
            Block.box(5, 5, 0, 11, 11, 16)};

    public BlockShaft(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Y));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // Placed against a shaft it continues that shaft's line; otherwise it points away from the clicked face.
        Direction facing = context.getClickedFace();
        BlockState against = context.getLevel().getBlockState(context.getClickedPos().relative(facing.getOpposite()));
        Direction.Axis axis = against.getBlock() == this ? against.getValue(AXIS) : facing.getAxis();
        return defaultBlockState().setValue(AXIS, axis);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(AXIS).ordinal()];
    }

    @Override
    @SuppressWarnings("deprecation")
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TileShaft(pos, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!old.is(state.getBlock())) {
            ShaftNet.changed(level);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof TileShaft shaft && shaft.getLink() != null) {
                unlink(level, shaft);
            }
            ShaftNet.changed(level);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    /** Takes the belt off both shafts and drops it. */
    public static void unlink(Level level, TileShaft shaft) {
        BlockPos partner = shaft.getLink();
        shaft.setLink(null);
        if (partner != null) {
            BlockEntity other = level.getBlockEntity(partner);
            if (other instanceof TileShaft && shaft.getBlockPos().equals(((TileShaft) other).getLink())) {
                ((TileShaft) other).setLink(null);
            }
        }
        if (!level.isClientSide) {
            BlockPos pos = shaft.getBlockPos();
            level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    ModContent.stack("belt", 1)));
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (!player.getItemInHand(hand).isEmpty() || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            report(level, pos, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Tells the player what goes through the network at this block. */
    public static void report(Level level, BlockPos pos, Player player) {
        ShaftNet.Network network = ShaftNet.find(level, pos);
        if (network == null) {
            player.displayClientMessage(Component.translatable("message.ohmworks.shaft_idle"), true);
        } else {
            player.displayClientMessage(Component.translatable(network.supply < network.demand
                    ? "message.ohmworks.shaft_short" : "message.ohmworks.shaft",
                    network.supply, network.demand), true);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc"));
    }
}
