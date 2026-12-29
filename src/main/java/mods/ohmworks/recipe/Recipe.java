package mods.ohmworks.recipe;

import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.items.IItemHandler;

/**
 * One machine recipe: items and fluids in, items (some only by chance) and fluids out, energy per tick, duration,
 * the lowest voltage tier that can run it and the programmed circuit it needs (0 for none).
 */
public final class Recipe {

    /** An ingredient and how many of it one operation takes. */
    public static final class Input {
        public final Ingredient ingredient;
        public final int count;

        public Input(Ingredient ingredient, int count) {
            this.ingredient = ingredient;
            this.count = count;
        }
    }

    /** A result; {@code chance} below 1 gives it only in that share of operations. */
    public static final class Output {
        public final ItemStack stack;
        public final float chance;

        public Output(ItemStack stack, float chance) {
            this.stack = stack;
            this.chance = chance;
        }
    }

    /** Unique within its map, like "ore_copper"; used by config files to remove or replace a recipe. */
    public final String id;
    public final List<Input> inputs;
    public final List<FluidStack> fluidInputs;
    public final List<Output> outputs;
    public final List<FluidStack> fluidOutputs;
    public final int eut;
    public final int ticks;
    public final int tier;
    public final int circuit;

    public Recipe(String id, List<Input> inputs, List<FluidStack> fluidInputs, List<Output> outputs,
                  List<FluidStack> fluidOutputs, int eut, int ticks, int tier, int circuit) {
        this.id = id;
        this.inputs = Collections.unmodifiableList(inputs);
        this.fluidInputs = Collections.unmodifiableList(fluidInputs);
        this.outputs = Collections.unmodifiableList(outputs);
        this.fluidOutputs = Collections.unmodifiableList(fluidOutputs);
        this.eut = eut;
        this.ticks = ticks;
        this.tier = tier;
        this.circuit = circuit;
    }

    /**
     * Which input slot each ingredient takes its items from, or null if the slots do not hold the recipe.
     * Ingredients may lie in any order, one per slot.
     */
    @Nullable
    public int[] match(IItemHandler items, int slots) {
        int[] taken = new int[inputs.size()];
        return assign(items, slots, taken, 0, 0) ? taken : null;
    }

    private boolean assign(IItemHandler items, int slots, int[] taken, int index, int used) {
        if (index == inputs.size()) {
            return true;
        }
        Input input = inputs.get(index);
        for (int slot = 0; slot < slots; slot++) {
            if ((used & 1 << slot) != 0) {
                continue;
            }
            ItemStack stack = items.getStackInSlot(slot);
            if (stack.getCount() >= input.count && input.ingredient.test(stack)) {
                taken[index] = slot;
                if (assign(items, slots, taken, index + 1, used | 1 << slot)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The main result, shown on the progress arrow and used to tell recipes apart. */
    public ItemStack primary() {
        return outputs.isEmpty() ? ItemStack.EMPTY : outputs.get(0).stack;
    }

    @Override
    public String toString() {
        return id;
    }
}
