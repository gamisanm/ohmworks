package mods.ohmworks.line;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.ModContent;
import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.energy.PowerClass;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A power-line pylon head: a steel post with a porcelain insulator. Cables join it from the sides and below; line
 * wire joins it to other pylons up to {@link ItemLineWire#REACH} blocks away.
 */
public class BlockPylon extends Block implements EntityBlock {

    /** Units per tick a line carries: it never limits a substation. */
    public static final int LIMIT = 8192;
    /** The highest class the porcelain holds. */
    public static final PowerClass CLASS = PowerClass.IV;

    public BlockPylon(Properties properties) {
        super(properties);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BlockMast.SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TilePylon(pos, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!old.is(state.getBlock())) {
            EnergyNet.topologyChanged(level);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof TilePylon pylon && !level.isClientSide) {
                for (BlockPos far : new ArrayList<>(pylon.getLinks())) {
                    cut(level, pylon, far, true);
                }
            }
            EnergyNet.topologyChanged(level);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    /** Takes the wire between two pylons down; {@code drop} gives the wire back at the first one. */
    static void cut(Level level, TilePylon pylon, BlockPos far, boolean drop) {
        pylon.removeLink(far);
        if (level.isLoaded(far) && level.getBlockEntity(far) instanceof TilePylon other) {
            other.removeLink(pylon.getBlockPos());
        }
        if (drop) {
            BlockPos pos = pylon.getBlockPos();
            level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    ModContent.stack("line_wire", ItemLineWire.wiresFor(pos, far))));
        }
    }

    /** Right-click with an empty hand: the lines from here and what they lose. */
    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (!player.getItemInHand(hand).isEmpty() || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof TilePylon pylon) {
            List<BlockPos> links = pylon.getLinks();
            double length = 0;
            for (BlockPos link : links) {
                length += Math.sqrt(pos.distSqr(link));
            }
            PowerClass live = EnergyNet.liveClass(level, pos);
            player.displayClientMessage(Component.translatable("message.ohmworks.pylon", links.size(),
                    TilePylon.MAX_LINKS, Math.round(length), ItemLineWire.reach(level, pos),
                    live == null ? Component.translatable("message.ohmworks.pylon_dead")
                            : Component.translatable(live.translationKey())), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc"));
        tooltip.add(Component.translatable("tooltip.ohmworks.pylon_class", Component.translatable(CLASS.translationKey())));
    }
}
