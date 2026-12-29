package mods.ohmworks.item;

import net.minecraft.network.chat.Component;

import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.ModContent;
import mods.ohmworks.tile.Part;
import mods.ohmworks.tile.TileEnergy;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

/**
 * Right-click a machine (or a port of a multiblock) to replace its part of this kind. Used up; the old part comes
 * back worn and can be refurbished on a fitter's bench for {@link #repair}, much cheaper than a new one.
 * Grade 1 parts, of better alloys, wear half as fast and take speed upgrades better; grade 2 parts, of plastic, a third.
 * Only the drive (plastic gears) and the winding (fluoroplastic insulation) come in grade 2.
 */
public class ItemSparePart extends Item {

    public final Part part;
    public final int grade;
    /** Forge tag path of what refurbishing it takes, e.g. "wires/copper". */
    public final String repair;

    public ItemSparePart(Part part, int grade, String repair) {
        super(new Item.Properties().stacksTo(16));
        this.part = part;
        this.grade = grade;
        this.repair = repair;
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
        CompoundTag tag = new CompoundTag();
        tag.putInt("Worn", Math.max(0, condition));
        stack.setTag(tag);
        return stack;
    }

    public static boolean isWorn(ItemStack stack) {
        return stack.getItem() instanceof ItemSparePart && stack.hasTag() && stack.getTag().contains("Worn");
    }

    /** What refurbishing it takes, as an item tag. */
    public TagKey<Item> repairTag() {
        return TagKey.create(Registries.ITEM, new ResourceLocation("forge", repair));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return isWorn(stack);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return isWorn(stack) ? Math.round(13F * stack.getTag().getInt("Worn") / TileEnergy.INTEGRITY) : 13;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (isWorn(stack)) {
            tooltip.add(Component.translatable("item.ohmworks.spare.worn", stack.getTag().getInt("Worn") * 100 / TileEnergy.INTEGRITY));
            tooltip.add(Component.translatable("item.ohmworks.spare.refurbish"));
            return;
        }
        tooltip.add(Component.translatable(ModContent.ITEMS.get(part.spare()).getDescriptionId() + ".desc"));
        if (grade > 1) {
            tooltip.add(Component.translatable("item.ohmworks.spare.plastic"));
        } else if (grade > 0) {
            tooltip.add(Component.translatable("item.ohmworks.spare.better"));
        }
        tooltip.add(Component.translatable("item.ohmworks.spare.desc"));
    }
}
