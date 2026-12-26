package mods.ohmworks.tile;

import mods.ohmworks.recipe.RecipeMap;
import mods.ohmworks.shaft.IShaftConsumer;
import net.minecraft.util.EnumFacing;

/** A workshop machine: runs on rotation from any shaft it touches, has a drive and no winding. */
public class TileShaftProcessor extends TileProcessor implements IShaftConsumer {

    public TileShaftProcessor(RecipeMap map) {
        super(map, Part.DRIVE);
        onlyPart(Part.DRIVE);
    }

    @Override
    public boolean shaftConnects(EnumFacing side) {
        return true;
    }

    /** Keeps two ticks of work in store, only while it has something to do: once full it asks for one tick's worth. */
    @Override
    public int shaftDemand() {
        if (isBroken() || getRecipe() == null) {
            return 0;
        }
        int store = Math.min(getCapacity(), (int) Math.ceil(getRate()) * 2);
        return Math.max(0, store - energy);
    }

    @Override
    public void shaftReceive(int amount) {
        energy = Math.min(getCapacity(), energy + amount);
    }

    public static class Millstone extends TileShaftProcessor {
        public Millstone() {
            super(RecipeMap.MILLSTONE);
        }
    }

    public static class CrankPress extends TileShaftProcessor {
        public CrankPress() {
            super(RecipeMap.CRANK_PRESS);
        }
    }

    public static class Lathe extends TileShaftProcessor {
        public Lathe() {
            super(RecipeMap.LATHE);
        }
    }

    public static class PowerHammer extends TileShaftProcessor {
        public PowerHammer() {
            super(RecipeMap.POWER_HAMMER);
        }
    }
}
