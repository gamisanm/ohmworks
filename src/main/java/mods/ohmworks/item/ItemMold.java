package mods.ohmworks.item;

import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * A mold or die: lies in a machine's mold slot like a programmed circuit and is never used up. Its number picks the
 * recipe. Casting molds (1–4) go into the caster, extrusion dies (11–13) into the extruder, injection molds (31–34) into
 * the injection molder; each machine takes only its own.
 */
public class ItemMold extends Item {

    public static final String[] SHAPES = {"plate", "rod", "gear", "bulb"};
    public static final String[] DIES = {"sheet", "tube", "coating"};
    public static final String[] INJECTION = {"gear", "board", "panel", "grate"};
    public static final int DIE_BASE = 11, INJECTION_BASE = 31;

    public final int number;

    public ItemMold(int number) {
        super(new Item.Properties().stacksTo(1));
        this.number = number;
    }

    /** Every mold and die number there is. */
    public static List<Integer> numbers() {
        List<Integer> all = new ArrayList<>();
        for (int i = 0; i < SHAPES.length; i++) all.add(1 + i);
        for (int i = 0; i < DIES.length; i++) all.add(DIE_BASE + i);
        for (int i = 0; i < INJECTION.length; i++) all.add(INJECTION_BASE + i);
        return all;
    }

    /** Registry name of the mold with this number, or "" if there is none. */
    public static String name(int number) {
        if (number >= INJECTION_BASE && number < INJECTION_BASE + INJECTION.length) {
            return "injection_mold_" + INJECTION[number - INJECTION_BASE];
        }
        if (number >= DIE_BASE && number < DIE_BASE + DIES.length) {
            return "extrusion_die_" + DIES[number - DIE_BASE];
        }
        if (number >= 1 && number <= SHAPES.length) {
            return "mold_" + SHAPES[number - 1];
        }
        return "";
    }

    /** The machine (its recipe map's name) that this mold goes into. */
    public static String machine(int number) {
        return number >= INJECTION_BASE ? "injection_molder" : number >= DIE_BASE ? "extruder" : "caster";
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        String kind = number >= INJECTION_BASE ? "injection_mold" : number >= DIE_BASE ? "extrusion_die" : "mold";
        tooltip.add(Component.translatable("item.ohmworks." + kind + ".desc"));
    }
}
