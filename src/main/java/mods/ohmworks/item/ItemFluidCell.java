package mods.ohmworks.item;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.NonNullList;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.templates.FluidHandlerItemStackSimple;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Holds one bucket of any fluid, gases included. Empty cells stack; a filled cell is used on a machine or tank
 * like a bucket. Fill and empty them by right-clicking a machine.
 */
public class ItemFluidCell extends Item {

    public static final int CAPACITY = Fluid.BUCKET_VOLUME;

    public ItemFluidCell() {
        setMaxStackSize(64);
        addPropertyOverride(new net.minecraft.util.ResourceLocation("filled"),
                (stack, world, entity) -> contents(stack) == null ? 0F : 1F);
    }

    /** Color of the contents for the cell's window; water and lava are colored by their textures, not tinted. */
    public static int color(ItemStack stack) {
        FluidStack fluid = contents(stack);
        if (fluid == null) {
            return -1;
        }
        if (fluid.getFluid() == FluidRegistry.WATER) {
            return 0x3F76E4;
        }
        if (fluid.getFluid() == FluidRegistry.LAVA) {
            return 0xE8641C;
        }
        return fluid.getFluid().getColor(fluid);
    }

    @Nullable
    public static FluidStack contents(ItemStack stack) {
        return FluidUtil.getFluidContained(stack);
    }

    @Override
    public int getItemStackLimit(ItemStack stack) {
        return contents(stack) == null ? 64 : 1;
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable NBTTagCompound nbt) {
        return new FluidHandlerItemStackSimple(stack, CAPACITY);
    }

    public ItemStack filled(Fluid fluid) {
        ItemStack stack = new ItemStack(this);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setTag(FluidHandlerItemStackSimple.FLUID_NBT_KEY, new FluidStack(fluid, CAPACITY).writeToNBT(new NBTTagCompound()));
        stack.setTagCompound(tag);
        return stack;
    }

    @Override
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (isInCreativeTab(tab)) {
            items.add(new ItemStack(this));
            for (String name : new String[] {"water", "lava", "steam", "hydrogen", "oxygen"}) {
                Fluid fluid = FluidRegistry.getFluid(name);
                if (fluid != null) {
                    items.add(filled(fluid));
                }
            }
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public String getItemStackDisplayName(ItemStack stack) {
        FluidStack fluid = contents(stack);
        return fluid == null ? super.getItemStackDisplayName(stack)
                : net.minecraft.util.text.translation.I18n.translateToLocalFormatted(getTranslationKey() + ".filled.name", fluid.getLocalizedName());
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        FluidStack fluid = contents(stack);
        tooltip.add(fluid == null ? I18n.format(getTranslationKey() + ".desc")
                : I18n.format("gui.ohmworks.amount", fluid.amount, CAPACITY));
    }
}
