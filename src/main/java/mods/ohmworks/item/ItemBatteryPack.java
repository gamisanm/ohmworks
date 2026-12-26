package mods.ohmworks.item;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Worn on the back (chest slot), it charges the electric tools the player carries, {@link #RATE} EU a tick in all.
 * It is charged like a battery, in a machine's charge slot. It does not protect.
 */
public class ItemBatteryPack extends ItemArmor implements Chargeable {

    public static final int CAPACITY = 400000;
    /** EU a tick it hands out, shared by all tools. */
    public static final int RATE = 256;
    private static final int EVERY = 10;

    public ItemBatteryPack(ArmorMaterial material) {
        super(material, 0, EntityEquipmentSlot.CHEST);
        setMaxStackSize(1);
        setNoRepair();
    }

    @Override
    public int capacity() {
        return CAPACITY;
    }

    @Override
    public void onArmorTick(World world, EntityPlayer player, ItemStack pack) {
        if (world.isRemote || world.getTotalWorldTime() % EVERY != 0) {
            return;
        }
        int budget = Math.min(RATE * EVERY, ItemElectric.getEnergy(pack));
        for (int i = 0; i < player.inventory.getSizeInventory() && budget > 0; i++) {
            ItemStack stack = player.inventory.getStackInSlot(i);
            if (stack != pack && stack.getItem() instanceof ItemElectric && stack.getItem().getClass() != ItemElectric.class) {
                int given = ItemElectric.charge(stack, budget);
                budget -= given;
                ItemElectric.use(pack, given);
            }
        }
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return true;
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        return 1D - (double) ItemElectric.getEnergy(stack) / CAPACITY;
    }

    @Override
    public int getRGBDurabilityForDisplay(ItemStack stack) {
        return 0xFFB020;
    }

    @Override
    public boolean isDamageable() {
        return false;
    }

    @Override
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (isInCreativeTab(tab)) {
            items.add(new ItemStack(this));
            ItemStack full = new ItemStack(this);
            ItemElectric.charge(full, CAPACITY);
            items.add(full);
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format("gui.ohmworks.energy", ItemElectric.getEnergy(stack), CAPACITY));
        tooltip.add(I18n.format(getTranslationKey() + ".desc"));
    }
}
