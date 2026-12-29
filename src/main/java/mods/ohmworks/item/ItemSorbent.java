package mods.ohmworks.item;

import mods.ohmworks.ModContent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.Level;

/** Sorbent: right-click poisoned soil to make it dirt again, or a pool of chemical waste to soak it up. One use. */
public class ItemSorbent extends Item {

    public ItemSorbent() {
        super(new Item.Properties());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return InteractionResultHolder.pass(stack);
        }
        BlockPos at = hit.getBlockPos();
        BlockState state = level.getBlockState(at);
        if (state.getBlock() != ModContent.WASTE_BLOCK && state.getBlock() != ModContent.CONTAMINATED_SOIL
                || !level.mayInteract(player, at)) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide) {
            level.setBlock(at, state.getBlock() == ModContent.CONTAMINATED_SOIL ? Blocks.DIRT.defaultBlockState()
                    : Blocks.AIR.defaultBlockState(), 3);
            level.playSound(null, at, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.8F, 1.2F);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
