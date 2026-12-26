package mods.ohmworks.item;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** An item that stores EU. Used directly it is a battery: right-click charges the tools the player carries. */
public class ItemElectric extends Item implements Chargeable {

    private static final String TAG = "EU";

    public final int capacity;

    public ItemElectric(int capacity) {
        this.capacity = capacity;
        setMaxStackSize(1);
        setNoRepair();
    }

    @Override
    public int capacity() {
        return capacity;
    }

    public static int getEnergy(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag == null ? 0 : tag.getInteger(TAG);
    }

    static void setEnergy(ItemStack stack, int energy) {
        if (!stack.hasTagCompound()) {
            stack.setTagCompound(new NBTTagCompound());
        }
        stack.getTagCompound().setInteger(TAG, energy);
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

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack battery = player.getHeldItem(hand);
        if (!world.isRemote) {
            for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
                ItemStack stack = player.inventory.getStackInSlot(i);
                if (stack.getItem() instanceof ItemElectric && stack.getItem().getClass() != ItemElectric.class) {
                    use(battery, charge(stack, getEnergy(battery)));
                }
            }
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, battery);
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return true;
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        return 1D - (double) getEnergy(stack) / capacity;
    }

    @Override
    public int getRGBDurabilityForDisplay(ItemStack stack) {
        return 0xFFB020;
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
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (isInCreativeTab(tab)) {
            items.add(new ItemStack(this));
            ItemStack full = new ItemStack(this);
            charge(full, capacity);
            items.add(full);
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format("gui.ohmworks.energy", getEnergy(stack), capacity));
        tooltip.add(I18n.format(getTranslationKey() + ".desc"));
    }
}
