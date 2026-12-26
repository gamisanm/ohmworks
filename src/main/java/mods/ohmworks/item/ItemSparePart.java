package mods.ohmworks.item;

import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.ModContent;
import mods.ohmworks.tile.Part;
import mods.ohmworks.tile.TileEnergy;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Right-click a machine (or a port of a multiblock) to replace its part of this kind. Used up; the old part comes
 * back worn and can be refurbished on a fitter's bench for {@link #repair}, much cheaper than a new one.
 * Grade 1 parts, of better alloys, wear half as fast and take speed upgrades better; grade 2 parts, of plastic, a third.
 * Only the drive (plastic gears) and the winding (fluoroplastic insulation) come in grade 2.
 */
public class ItemSparePart extends Item {

    public final Part part;
    public final int grade;
    /** Ore dictionary name of what refurbishing it takes. */
    public final String repair;

    public ItemSparePart(Part part, int grade, String repair) {
        this.part = part;
        this.grade = grade;
        this.repair = repair;
        setMaxStackSize(16);
    }

    /** Registry name of the spare of this part and grade. */
    public static String name(Part part, int grade) {
        if (grade == 0) {
            return part.spare();
        }
        if (grade >= 2) {
            switch (part) {
                case WINDING: return part.spare() + "_fluoroplastic";
                case DRIVE: return part.spare() + "_plastic";
                default: return name(part, 1);
            }
        }
        switch (part) {
            case WINDING: return part.spare() + "_insulated";
            case DRIVE: return part.spare() + "_steel";
            case HEATER: return part.spare() + "_nichrome";
            default: return part.spare();
        }
    }

    /** The part a machine gives back when it is replaced, keeping how worn it was. */
    public static ItemStack worn(Part part, int grade, int condition) {
        Item item = ModContent.ITEMS.get(name(part, grade));
        if (item == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(item);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("Worn", Math.max(0, condition));
        stack.setTagCompound(tag);
        return stack;
    }

    public static boolean isWorn(ItemStack stack) {
        return stack.getItem() instanceof ItemSparePart && stack.hasTagCompound() && stack.getTagCompound().hasKey("Worn");
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return isWorn(stack);
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        return isWorn(stack) ? 1 - stack.getTagCompound().getInteger("Worn") / (double) TileEnergy.INTEGRITY : 0;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        if (isWorn(stack)) {
            tooltip.add(I18n.format("item.ohmworks.spare.worn", stack.getTagCompound().getInteger("Worn") * 100 / TileEnergy.INTEGRITY));
            tooltip.add(I18n.format("item.ohmworks.spare.refurbish"));
            return;
        }
        tooltip.add(I18n.format(ModContent.ITEMS.get(part.spare()).getTranslationKey() + ".desc"));
        if (grade > 1) {
            tooltip.add(I18n.format("item.ohmworks.spare.plastic"));
        } else if (grade > 0) {
            tooltip.add(I18n.format("item.ohmworks.spare.better"));
        }
        tooltip.add(I18n.format("item.ohmworks.spare.desc"));
    }
}
