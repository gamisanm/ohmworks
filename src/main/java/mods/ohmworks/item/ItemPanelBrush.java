package mods.ohmworks.item;

import mods.ohmworks.tile.TileSolar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * The panel brush: right-click a solar panel to sweep the dust off it and every panel within {@link #REACH} blocks on
 * the same level. Wears one point a sweep.
 */
public class ItemPanelBrush extends Item {

    public static final int REACH = 2, USES = 128;

    public ItemPanelBrush() {
        super(new Item.Properties().stacksTo(1).durability(USES));
    }

    /** Sweeps around the panel at that spot; returns how many dusty panels it cleaned. */
    public static int sweep(Level level, BlockPos at) {
        int cleaned = 0;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-REACH, 0, -REACH), at.offset(REACH, 0, REACH))) {
            BlockEntity tile = level.getBlockEntity(p);
            if (tile instanceof TileSolar && ((TileSolar) tile).clean()) {
                cleaned++;
            }
        }
        return cleaned;
    }

    /** Before the panel's own window opens. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (player == null || !(level.getBlockEntity(pos) instanceof TileSolar) || !level.mayInteract(player, pos)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && sweep(level, pos) > 0) {
            level.playSound(null, pos, SoundEvents.SAND_STEP, SoundSource.BLOCKS, 0.8F, 1.3F);
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(context.getHand()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
