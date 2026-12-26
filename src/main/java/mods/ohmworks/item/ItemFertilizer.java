package mods.ohmworks.item;

import net.minecraft.block.IGrowable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Nitrogen fertilizer: right-click a plant to push it and every plant around it, 3 by 3, a step on, as bone meal does
 * one. In a greenhouse it doubles the growth.
 */
public class ItemFertilizer extends Item {

    /** Grows the plants around that spot; returns how many it fed. */
    public static int feed(World world, BlockPos center) {
        int fed = 0;
        for (BlockPos p : BlockPos.getAllInBox(center.add(-1, 0, -1), center.add(1, 0, 1))) {
            IBlockState state = world.getBlockState(p);
            if (state.getBlock() instanceof IGrowable && !(state.getBlock() instanceof net.minecraft.block.BlockGrass)) {
                IGrowable plant = (IGrowable) state.getBlock();
                if (plant.canGrow(world, p, state, world.isRemote)) {
                    if (!world.isRemote) {
                        plant.grow(world, world.rand, p, state);
                        world.playEvent(2005, p, 0); // the green sparkles of bone meal
                    }
                    fed++;
                }
            }
        }
        return fed;
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing,
            float hitX, float hitY, float hitZ) {
        if (!player.canPlayerEdit(pos, facing, player.getHeldItem(hand))) {
            return EnumActionResult.FAIL;
        }
        BlockPos center = world.getBlockState(pos).getBlock() instanceof IGrowable ? pos : pos.up();
        if (feed(world, center) == 0) {
            return EnumActionResult.PASS;
        }
        if (!world.isRemote && !player.capabilities.isCreativeMode) {
            ItemStack stack = player.getHeldItem(hand);
            stack.shrink(1);
        }
        return EnumActionResult.SUCCESS;
    }
}
