package mods.ohmworks.item;

import java.util.List;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import mods.ohmworks.ModSettings;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * An item that stores energy (in mod units; players see FE). Used directly it is a battery: right-click charges the
 * tools the player carries.
 */
public class ItemElectric extends Item implements Chargeable, TabFiller {

    private static final String TAG = "EU";
    static final int BAR_COLOR = 0xFFB020;

    public final int capacity;

    public ItemElectric(int capacity) {
        this(capacity, new Item.Properties());
    }

    protected ItemElectric(int capacity, Item.Properties properties) {
        super(properties.stacksTo(1).setNoRepair());
        this.capacity = capacity;
    }

    @Override
    public int capacity() {
        return capacity;
    }

    public static int getEnergy(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getInt(TAG);
    }

    static void setEnergy(ItemStack stack, int energy) {
        stack.getOrCreateTag().putInt(TAG, energy);
    }

    /** @return how much was stored; 0 for items that hold no energy */
    public static int charge(ItemStack stack, int amount) {
        if (amount <= 0 || !(stack.getItem() instanceof Chargeable)) {
            return 0;
        }
        int energy = getEnergy(stack);
        int accepted = Math.min(amount, ((Chargeable) stack.getItem()).capacity() - energy);
        if (accepted > 0) {
            setEnergy(stack, energy + accepted);
        }
        return Math.max(0, accepted);
    }

    /** @return whether there was enough energy */
    public static boolean use(ItemStack stack, int amount) {
        int energy = getEnergy(stack);
        if (energy < amount) {
            return false;
        }
        setEnergy(stack, energy - amount);
        return true;
    }

    /** Whether a stack is a tool that batteries and the battery pack charge (not a battery itself). */
    static boolean isTool(ItemStack stack) {
        return stack.getItem() instanceof ItemElectric && stack.getItem().getClass() != ItemElectric.class;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack battery = player.getItemInHand(hand);
        if (!level.isClientSide) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (isTool(stack)) {
                    use(battery, charge(stack, getEnergy(battery)));
                }
            }
        }
        return InteractionResultHolder.sidedSuccess(battery, level.isClientSide);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13F * getEnergy(stack) / capacity);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return BAR_COLOR;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
        return oldStack.getItem() != newStack.getItem();
    }

    @Override
    public void fillTab(Consumer<ItemStack> output) {
        output.accept(new ItemStack(this));
        ItemStack full = new ItemStack(this);
        charge(full, capacity);
        output.accept(full);
    }

    /** The "energy: x / y FE" tooltip line. */
    static Component energyLine(ItemStack stack, int capacity) {
        return Component.translatable("gui.ohmworks.energy", ModSettings.fe(getEnergy(stack)), ModSettings.fe(capacity));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(energyLine(stack, capacity));
        tooltip.add(Component.translatable(getDescriptionId() + ".desc"));
    }

    @Override
    public net.minecraftforge.common.capabilities.ICapabilityProvider initCapabilities(ItemStack stack,
            @javax.annotation.Nullable net.minecraft.nbt.CompoundTag nbt) {
        return new ItemEnergyCaps(stack, !isTool(stack)); // batteries give FE, tools only take it
    }
}
