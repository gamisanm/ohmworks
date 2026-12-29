package mods.ohmworks.shaft;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * A leather belt between two parallel shafts up to {@link #REACH} blocks apart. Click the first shaft, then the
 * second; the belt is used up when it is put on. Breaking either shaft drops it again.
 */
public class ItemBelt extends Item {

    public static final int REACH = 8;

    public ItemBelt() {
        super(new Item.Properties().stacksTo(16));
    }

    @Override
    public InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        InteractionHand hand = context.getHand();
        Direction facing = context.getClickedFace();
        if (player == null) {
            return InteractionResult.PASS;
        }
        BlockEntity tile = level.getBlockEntity(pos);
        if (!(tile instanceof TileShaft)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = player.getItemInHand(hand);
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains("First")) {
            CompoundTag first = new CompoundTag();
            first.putLong("First", pos.asLong());
            first.putString("Dim", level.dimension().location().toString());
            stack.setTag(first);
            player.displayClientMessage(Component.translatable("message.ohmworks.belt_first"), true);
            return InteractionResult.SUCCESS;
        }
        BlockPos first = BlockPos.of(tag.getLong("First"));
        boolean sameWorld = tag.getString("Dim").equals(level.dimension().location().toString());
        stack.setTag(null);
        String problem = sameWorld ? check(level, first, pos) : "message.ohmworks.belt_far";
        if (problem != null) {
            player.displayClientMessage(Component.translatable(problem), true);
            return InteractionResult.FAIL;
        }
        TileShaft a = (TileShaft) level.getBlockEntity(first);
        TileShaft b = (TileShaft) tile;
        a.setLink(pos);
        b.setLink(first);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        player.displayClientMessage(Component.translatable("message.ohmworks.belt_done"), true);
        return InteractionResult.SUCCESS;
    }

    /** @return why the belt cannot go between these shafts, or null */
    @Nullable
    public static String check(Level level, BlockPos a, BlockPos b) {
        BlockEntity first = level.getBlockEntity(a);
        BlockEntity second = level.getBlockEntity(b);
        if (!(first instanceof TileShaft) || !(second instanceof TileShaft) || a.equals(b)) {
            return "message.ohmworks.belt_shafts";
        }
        if (((TileShaft) first).getLink() != null || ((TileShaft) second).getLink() != null) {
            return "message.ohmworks.belt_taken";
        }
        Direction.Axis axis = level.getBlockState(a).getValue(BlockShaft.AXIS);
        if (level.getBlockState(b).getValue(BlockShaft.AXIS) != axis) {
            return "message.ohmworks.belt_parallel";
        }
        BlockPos d = b.subtract(a);
        int along = axis == Direction.Axis.X ? d.getX() : axis == Direction.Axis.Y ? d.getY() : d.getZ();
        if (along != 0) {
            return "message.ohmworks.belt_parallel";
        }
        if (Math.abs(d.getX()) + Math.abs(d.getY()) + Math.abs(d.getZ()) > REACH * 2
                || Math.max(Math.abs(d.getX()), Math.max(Math.abs(d.getY()), Math.abs(d.getZ()))) > REACH) {
            return "message.ohmworks.belt_far";
        }
        return null;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains("First");
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc", REACH));
    }
}
