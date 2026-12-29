package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import mods.ohmworks.recipe.RecipeMap;
import mods.ohmworks.shaft.IShaftConsumer;
import net.minecraft.core.Direction;

/** A workshop machine: runs on rotation from any shaft it touches, has a drive and no winding. */
public class TileShaftProcessor extends TileProcessor implements IShaftConsumer {

    public TileShaftProcessor(BlockPos pos, BlockState state, RecipeMap map) {
        super(pos, state, map, Part.DRIVE);
        onlyPart(Part.DRIVE);
    }

    @Override
    public boolean shaftConnects(Direction side) {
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
        public Millstone(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.MILLSTONE);
        }
    }

    public static class CrankPress extends TileShaftProcessor {
        public CrankPress(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.CRANK_PRESS);
        }
    }

    public static class Lathe extends TileShaftProcessor {
        public Lathe(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.LATHE);
        }
    }

    public static class PowerHammer extends TileShaftProcessor {
        public PowerHammer(BlockPos pos, BlockState state) {
            super(pos, state, RecipeMap.POWER_HAMMER);
        }
    }
}
