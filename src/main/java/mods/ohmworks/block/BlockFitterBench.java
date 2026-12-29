package mods.ohmworks.block;

import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.item.ItemSparePart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A worn spare part clicked on the bench is refurbished, for one item of its repair material. */
public class BlockFitterBench extends Block {

    public BlockFitterBench(Properties properties) {
        super(properties);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (!ItemSparePart.isWorn(held)) {
            if (!level.isClientSide && hand == InteractionHand.MAIN_HAND) {
                player.displayClientMessage(Component.translatable("message.ohmworks.bench_hint"), true);
            }
            return hand == InteractionHand.MAIN_HAND ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        ItemSparePart spare = (ItemSparePart) held.getItem();
        if (!player.getAbilities().instabuild && !take(player, spare.repairTag())) {
            Component need = BuiltInRegistries.ITEM.getTag(spare.repairTag())
                    .flatMap(set -> set.stream().findFirst())
                    .map(item -> item.value().getDescription())
                    .orElse(Component.literal(spare.repair));
            player.displayClientMessage(Component.translatable("message.ohmworks.bench_need", need), true);
            return InteractionResult.SUCCESS;
        }
        ItemStack fresh = new ItemStack(spare);
        if (held.getCount() == 1) {
            player.setItemInHand(hand, fresh);
        } else {
            held.shrink(1);
            if (!player.getInventory().add(fresh)) {
                player.drop(fresh, false);
            }
        }
        level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5F, 1.6F);
        player.displayClientMessage(Component.translatable("message.ohmworks.bench_done",
                Component.translatable(spare.getDescriptionId())), true);
        return InteractionResult.SUCCESS;
    }

    /** Takes one item with this tag from the player's inventory. */
    public static boolean take(Player player, TagKey<Item> tag) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && !ItemSparePart.isWorn(stack) && stack.is(tag)) {
                inventory.removeItem(i, 1);
                return true;
            }
        }
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("block.ohmworks.fitter_bench.desc"));
    }
}
