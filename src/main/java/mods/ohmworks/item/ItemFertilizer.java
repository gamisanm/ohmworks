package mods.ohmworks.item;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.GrassBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Nitrogen fertilizer: right-click a plant to push it and every plant around it, 3 by 3, a step on, as bone meal does
 * one. In a greenhouse it doubles the growth.
 */
public class ItemFertilizer extends Item {

    public ItemFertilizer() {
        super(new Item.Properties());
    }

    /** Grows the plants around that spot; returns how many it fed. */
    public static int feed(Level level, BlockPos center) {
        int fed = 0;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 0, 1))) {
            BlockState state = level.getBlockState(p);
            if (state.getBlock() instanceof BonemealableBlock plant && !(state.getBlock() instanceof GrassBlock)) {
                if (plant.isValidBonemealTarget(level, p, state, level.isClientSide)) {
                    if (level instanceof ServerLevel server) {
                        plant.performBonemeal(server, server.random, p.immutable(), state);
                        level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, p, 0);
                    }
                    fed++;
                }
            }
        }
        return fed;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (player == null || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())) {
            return InteractionResult.FAIL;
        }
        BlockPos center = level.getBlockState(pos).getBlock() instanceof BonemealableBlock ? pos : pos.above();
        if (feed(level, center) == 0) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && !player.getAbilities().instabuild) {
            context.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
