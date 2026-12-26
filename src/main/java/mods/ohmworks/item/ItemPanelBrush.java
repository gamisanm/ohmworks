package mods.ohmworks.item;

import mods.ohmworks.tile.TileSolar;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * The panel brush: right-click a solar panel to sweep the dust off it and every panel within {@link #REACH} blocks on
 * the same level. Wears one point a sweep.
 */
public class ItemPanelBrush extends Item {

    public static final int REACH = 2, USES = 128;

    public ItemPanelBrush() {
        setMaxStackSize(1);
        setMaxDamage(USES);
    }

    /** Sweeps around the panel at that spot; returns how many dusty panels it cleaned. */
    public static int sweep(World world, BlockPos at) {
        int cleaned = 0;
        for (BlockPos p : BlockPos.getAllInBoxMutable(at.add(-REACH, 0, -REACH), at.add(REACH, 0, REACH))) {
            TileEntity tile = world.getTileEntity(p);
            if (tile instanceof TileSolar && ((TileSolar) tile).clean()) {
                cleaned++;
            }
        }
        return cleaned;
    }

    /** Before the panel's own window opens. */
    @Override
    public EnumActionResult onItemUseFirst(EntityPlayer player, World world, BlockPos pos, EnumFacing side, float hitX,
            float hitY, float hitZ, EnumHand hand) {
        if (!(world.getTileEntity(pos) instanceof TileSolar) || !world.isBlockModifiable(player, pos)) {
            return EnumActionResult.PASS;
        }
        if (!world.isRemote && sweep(world, pos) > 0) {
            world.playSound(null, pos, SoundEvents.BLOCK_SAND_STEP, SoundCategory.BLOCKS, 0.8F, 1.3F);
            player.getHeldItem(hand).damageItem(1, player);
        }
        return EnumActionResult.SUCCESS;
    }
}
