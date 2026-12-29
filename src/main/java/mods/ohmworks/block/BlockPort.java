package mods.ohmworks.block;

import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.ModContent;
import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.tile.Hatch;
import mods.ohmworks.tile.TileEnergy;
import mods.ohmworks.tile.TilePort;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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

/** The universal port and every hatch of a multiblock: one block class, told apart by {@link #hatch}. */
public class BlockPort extends Block implements EntityBlock {

    public final Hatch hatch;

    public BlockPort(Properties properties, Hatch hatch) {
        super(properties);
        this.hatch = hatch;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return ModContent.typeFor(state).create(pos, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!old.is(this)) {
            EnergyNet.topologyChanged(level);
            mods.ohmworks.shaft.ShaftNet.changed(level);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            EnergyNet.topologyChanged(level);
            mods.ohmworks.shaft.ShaftNet.changed(level);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        BlockEntity te = level.getBlockEntity(pos);
        if (!level.isClientSide && te instanceof TilePort port) {
            TileEnergy controller = port.getController();
            if (controller != null) {
                BlockMachine.use(controller, player, hand);
            } else {
                player.sendSystemMessage(Component.translatable("message.ohmworks.port_idle"));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc"));
    }
}
