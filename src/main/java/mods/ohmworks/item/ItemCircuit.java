package mods.ohmworks.item;

import java.util.List;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * A programmed circuit: lies in a machine's circuit slot and is never used up. Its number, kept in the stack's tag,
 * picks between recipes that take the same items. Right-click sets the next number, sneak-right-click the previous.
 */
public class ItemCircuit extends Item implements TabFiller {

    public static final int MAX = 24;
    private static final String TAG = "Number";

    public ItemCircuit() {
        super(new Item.Properties());
    }

    public static int number(ItemStack stack) {
        if (stack.getItem() instanceof ItemMold) {
            return ((ItemMold) stack.getItem()).number;
        }
        if (stack.getItem() instanceof ItemDie) {
            return ((ItemDie) stack.getItem()).number;
        }
        if (!(stack.getItem() instanceof ItemCircuit)) {
            return 0;
        }
        return Math.min(MAX, Math.max(1, stack.hasTag() ? stack.getTag().getInt(TAG) : 1));
    }

    /** A circuit set to a number. */
    public static ItemStack withNumber(Item circuit, int number) {
        ItemStack stack = new ItemStack(circuit);
        stack.getOrCreateTag().putInt(TAG, number);
        return stack;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int next = Math.floorMod(number(stack) - 1 + (player.isShiftKeyDown() ? -1 : 1), MAX) + 1;
        stack.getOrCreateTag().putInt(TAG, next);
        if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable("message.ohmworks.circuit", next), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.empty().append(super.getName(stack)).append(" #" + number(stack));
    }

    @Override
    public void fillTab(Consumer<ItemStack> output) {
        output.accept(withNumber(this, 1));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc1"));
        tooltip.add(Component.translatable(getDescriptionId() + ".desc2"));
    }
}
