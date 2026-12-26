package mods.ohmworks.item;

import mods.ohmworks.ModContent;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;

/** Sorbent: right-click poisoned soil to make it dirt again, or a pool of chemical waste to soak it up. One use. */
public class ItemSorbent extends Item {

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        RayTraceResult hit = rayTrace(world, player, true);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) {
            return new ActionResult<>(EnumActionResult.PASS, stack);
        }
        BlockPos at = hit.getBlockPos();
        IBlockState state = world.getBlockState(at);
        if (state.getBlock() != ModContent.WASTE_BLOCK && state.getBlock() != ModContent.CONTAMINATED_SOIL
                || !world.isBlockModifiable(player, at)) {
            return new ActionResult<>(EnumActionResult.PASS, stack);
        }
        if (!world.isRemote) {
            world.setBlockState(at, state.getBlock() == ModContent.CONTAMINATED_SOIL ? Blocks.DIRT.getDefaultState()
                    : Blocks.AIR.getDefaultState());
            world.playSound(null, at, SoundEvents.BLOCK_GRAVEL_PLACE, SoundCategory.BLOCKS, 0.8F, 1.2F);
            if (!player.capabilities.isCreativeMode) {
                stack.shrink(1);
            }
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }
}
