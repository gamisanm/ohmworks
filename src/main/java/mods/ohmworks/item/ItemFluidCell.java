package mods.ohmworks.item;

import java.util.List;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import mods.ohmworks.fluid.ModFluids;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.templates.FluidHandlerItemStackSimple;

/**
 * Holds one bucket of any fluid, gases included. Empty cells stack; a filled cell is used on a machine or tank
 * like a bucket. Fill and empty them by right-clicking a machine.
 */
public class ItemFluidCell extends Item implements TabFiller {

    public static final int CAPACITY = FluidType.BUCKET_VOLUME;

    public ItemFluidCell() {
        super(new Item.Properties().stacksTo(64));
    }

    /** Color of the contents for the cell's window; water and lava are colored here, not by a tint of their own. */
    public static int color(ItemStack stack) {
        FluidStack fluid = contents(stack);
        if (fluid == null) {
            return -1;
        }
        if (fluid.getFluid().isSame(Fluids.WATER)) {
            return 0x3F76E4;
        }
        if (fluid.getFluid().isSame(Fluids.LAVA)) {
            return 0xE8641C;
        }
        return IClientFluidTypeExtensions.of(fluid.getFluid()).getTintColor(fluid);
    }

    /** What the cell holds, or null when empty. */
    @Nullable
    public static FluidStack contents(ItemStack stack) {
        return FluidUtil.getFluidContained(stack).filter(f -> !f.isEmpty()).orElse(null);
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return contents(stack) == null ? 64 : 1;
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return new FluidHandlerItemStackSimple(stack, CAPACITY);
    }

    public ItemStack filled(Fluid fluid) {
        ItemStack stack = new ItemStack(this);
        stack.getOrCreateTag().put(FluidHandlerItemStackSimple.FLUID_NBT_KEY,
                new FluidStack(fluid, CAPACITY).writeToNBT(new CompoundTag()));
        return stack;
    }

    @Override
    public void fillTab(Consumer<ItemStack> output) {
        output.accept(new ItemStack(this));
        output.accept(filled(Fluids.WATER));
        output.accept(filled(Fluids.LAVA));
        for (String name : new String[] {"steam", "hydrogen", "oxygen"}) {
            ModFluids.Def def = ModFluids.ALL.get(name);
            if (def != null) {
                output.accept(filled(def.source()));
            }
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        FluidStack fluid = contents(stack);
        return fluid == null ? super.getName(stack)
                : Component.translatable(getDescriptionId() + ".filled", fluid.getDisplayName());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        FluidStack fluid = contents(stack);
        tooltip.add(fluid == null ? Component.translatable(getDescriptionId() + ".desc")
                : Component.translatable("gui.ohmworks.amount", fluid.getAmount(), CAPACITY));
    }
}
