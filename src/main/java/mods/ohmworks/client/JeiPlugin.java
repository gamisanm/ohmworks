package mods.ohmworks.client;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import mezz.jei.api.IGuiHelper;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.gui.IAdvancedGuiHandler;
import mezz.jei.api.gui.IDrawable;
import mezz.jei.api.gui.IGuiFluidStackGroup;
import mezz.jei.api.gui.IGuiItemStackGroup;
import mezz.jei.api.gui.IRecipeLayout;
import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.ingredients.VanillaTypes;
import mezz.jei.api.recipe.IRecipeCategory;
import mezz.jei.api.recipe.IRecipeCategoryRegistration;
import mezz.jei.api.recipe.IRecipeWrapper;
import mezz.jei.api.recipe.VanillaRecipeCategoryUid;
import mods.ohmworks.ModContent;
import mods.ohmworks.Tags;
import mods.ohmworks.gui.GuiMachine;
import mods.ohmworks.recipe.Recipe;
import mods.ohmworks.recipe.RecipeMap;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.items.ItemHandlerHelper;

/** Shows machine recipes in JEI. Loaded only when JEI is installed. */
@JEIPlugin
public class JeiPlugin implements IModPlugin {

    public static final String STRUCTURES = JeiStructures.UID;
    /** Set once JEI is ready; null without JEI. */
    public static mezz.jei.api.IJeiRuntime runtime;

    @Override
    public void onRuntimeAvailable(mezz.jei.api.IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
    }

    private static String uid(RecipeMap map) {
        return Tags.MOD_ID + "." + map.name;
    }

    private static Block machine(RecipeMap map) {
        return ForgeRegistries.BLOCKS.getValue(new ResourceLocation(Tags.MOD_ID, map.name));
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registry) {
        IGuiHelper helper = registry.getJeiHelpers().getGuiHelper();
        for (RecipeMap map : RecipeMap.ALL.values()) {
            if (map != RecipeMap.ELECTRIC_FURNACE) {
                registry.addRecipeCategories(new Category(helper, map));
            }
        }
        registry.addRecipeCategories(new JeiStructures.Category(helper));
    }

    @Override
    public void register(IModRegistry registry) {
        registry.getJeiHelpers().getIngredientBlacklist().addIngredientToBlacklist(new net.minecraft.item.ItemStack(mods.ohmworks.ModContent.QUARRY_FRAME));
        registry.addAdvancedGuiHandlers(new IAdvancedGuiHandler<GuiMachine>() {
            @Override
            public Class<GuiMachine> getGuiContainerClass() {
                return GuiMachine.class;
            }

            @Override
            public List<Rectangle> getGuiExtraAreas(GuiMachine gui) {
                return gui.getExtraAreas();
            }
        });
        for (RecipeMap map : RecipeMap.ALL.values()) {
            if (map != RecipeMap.ELECTRIC_FURNACE) {
                List<Wrapper> wrappers = new ArrayList<>();
                for (Recipe recipe : map.list()) {
                    wrappers.add(new Wrapper(map, recipe));
                }
                registry.addRecipes(wrappers, uid(map));
                registry.addRecipeCatalyst(new ItemStack(machine(map)), uid(map));
            }
        }
        registry.addRecipes(JeiStructures.all(), JeiStructures.UID);
        registry.addRecipeCatalyst(new ItemStack(ModContent.MACHINE_PORT), JeiStructures.UID);
        registry.addRecipeCatalyst(new ItemStack(ModContent.INDUSTRIAL_CRUSHER), uid(RecipeMap.CRUSHER));
        registry.addRecipeCatalyst(new ItemStack(ModContent.ELECTRIC_FURNACE), VanillaRecipeCategoryUid.SMELTING);
        registry.addRecipeCatalyst(new ItemStack(ModContent.INDUSTRIAL_FURNACE), VanillaRecipeCategoryUid.SMELTING);
        registry.addRecipeCatalyst(new ItemStack(ModContent.GENERATOR), VanillaRecipeCategoryUid.FUEL);
        registry.addRecipeCatalyst(new ItemStack(ModContent.LARGE_GENERATOR), VanillaRecipeCategoryUid.FUEL);
    }

    private static class Category implements IRecipeCategory<Wrapper> {

        private final RecipeMap map;
        private final IDrawable background;
        private final IDrawable icon;
        private final IDrawable slot;
        private final IDrawable arrow;

        Category(IGuiHelper helper, RecipeMap map) {
            this.map = map;
            background = helper.createBlankDrawable(150, 50);
            icon = helper.createDrawableIngredient(new ItemStack(machine(map)));
            slot = helper.getSlotDrawable();
            arrow = helper.createDrawable(GuiMachine.TEXTURE, 200, 72, 24, 16);
        }

        @Override
        public String getUid() {
            return uid(map);
        }

        @Override
        public String getTitle() {
            return machine(map).getLocalizedName();
        }

        @Override
        public String getModName() {
            return Tags.MOD_NAME;
        }

        @Override
        public IDrawable getBackground() {
            return background;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void drawExtras(Minecraft minecraft) {
            arrow.draw(minecraft, ARROW_X, 5);
        }

        @Override
        public void setRecipe(IRecipeLayout layout, Wrapper wrapper, IIngredients ingredients) {
            Recipe recipe = wrapper.recipe;
            IGuiItemStackGroup stacks = layout.getItemStacks();
            int index = 0;
            int inputs = map.itemInputs;
            // Items, then input fluids, in a grid of up to three columns left of the arrow.
            int cells = inputs + recipe.fluidInputs.size();
            int columns = Math.min(3, Math.max(1, cells));
            for (int i = 0; i < inputs; i++) {
                stacks.init(index, true, cellX(i, columns), cellY(i, columns));
                stacks.setBackground(index++, slot);
            }
            for (int i = 0; i < map.itemOutputs; i++) {
                stacks.init(index, false, ARROW_X + 28 + 18 * i, 4);
                stacks.setBackground(index++, slot);
            }
            if (recipe.circuit > 0) {
                stacks.init(index, true, ARROW_X + 3, 24);
                stacks.setBackground(index, slot);
                stacks.set(index, map.circuitItem(recipe.circuit));
            }
            stacks.addTooltipCallback((slotIndex, input, stack, tooltip) -> {
                int output = slotIndex - inputs;
                if (!input && output >= 0 && output < recipe.outputs.size() && recipe.outputs.get(output).chance < 1F) {
                    tooltip.add(I18n.format("jei.ohmworks.chance", percent(recipe.outputs.get(output).chance)));
                }
            });
            IGuiFluidStackGroup fluids = layout.getFluidStacks();
            for (int i = 0; i < recipe.fluidInputs.size(); i++) {
                fluids.init(i, true, cellX(inputs + i, columns) + 1, cellY(inputs + i, columns) + 1, 16, 16,
                        recipe.fluidInputs.get(i).amount, false, null);
                fluids.setBackground(i, slot);
            }
            for (int i = 0; i < recipe.fluidOutputs.size(); i++) {
                int x = ARROW_X + 28 + 18 * (map.itemOutputs + i);
                fluids.init(recipe.fluidInputs.size() + i, false, x + 1, 5, 16, 16,
                        recipe.fluidOutputs.get(i).amount, false, null);
                fluids.setBackground(recipe.fluidInputs.size() + i, slot);
            }
            stacks.set(ingredients);
            fluids.set(ingredients);
        }
    }

    private static final int ARROW_X = 58;

    private static int cellX(int cell, int columns) {
        return ARROW_X - 4 - 18 * (columns - cell % columns);
    }

    private static int cellY(int cell, int columns) {
        return 4 + 18 * (cell / columns);
    }

    private static String percent(float chance) {
        float value = chance * 100;
        return value == Math.round(value) ? Math.round(value) + "%" : String.format("%.1f%%", value);
    }

    private static class Wrapper implements IRecipeWrapper {

        private final RecipeMap map;
        final Recipe recipe;

        Wrapper(RecipeMap map, Recipe recipe) {
            this.map = map;
            this.recipe = recipe;
        }

        @Override
        public void getIngredients(IIngredients ingredients) {
            List<List<ItemStack>> inputs = new ArrayList<>();
            for (Recipe.Input input : recipe.inputs) {
                List<ItemStack> choices = new ArrayList<>();
                for (ItemStack stack : input.ingredient.getMatchingStacks()) {
                    choices.add(ItemHandlerHelper.copyStackWithSize(stack, input.count));
                }
                inputs.add(choices);
            }
            List<ItemStack> outputs = new ArrayList<>();
            for (Recipe.Output output : recipe.outputs) {
                outputs.add(output.stack);
            }
            ingredients.setInputLists(VanillaTypes.ITEM, inputs);
            ingredients.setOutputs(VanillaTypes.ITEM, outputs);
            ingredients.setInputs(VanillaTypes.FLUID, recipe.fluidInputs);
            ingredients.setOutputs(VanillaTypes.FLUID, recipe.fluidOutputs);
        }

        @Override
        public void drawInfo(Minecraft minecraft, int width, int height, int mouseX, int mouseY) {
            for (int i = 0; i < recipe.outputs.size(); i++) {
                if (recipe.outputs.get(i).chance < 1F) {
                    String text = percent(recipe.outputs.get(i).chance);
                    int x = ARROW_X + 28 + 18 * i + 9 - minecraft.fontRenderer.getStringWidth(text) / 2;
                    minecraft.fontRenderer.drawString(text, x, 24, 0x606060);
                }
            }
            String unit = I18n.format(map.unit.key());
            String text = I18n.format("jei.ohmworks.cost_unit", recipe.ticks * recipe.eut, unit, recipe.ticks / 20F)
                    + ", " + I18n.format("jei.ohmworks.rate_unit", recipe.eut, unit);
            if (map.fuel) {
                minecraft.fontRenderer.drawString(I18n.format("jei.ohmworks.fuel"), 0, 32, 0x606060);
            }
            minecraft.fontRenderer.drawString(text, 0, 42, 0x606060);
            if (recipe.tier > 1) {
                String tier = I18n.format("jei.ohmworks.tier", I18n.format(
                        mods.ohmworks.energy.PowerClass.values()[Math.min(4, recipe.tier - 1)].translationKey()));
                minecraft.fontRenderer.drawString(tier, 150 - minecraft.fontRenderer.getStringWidth(tier), 32, 0xA04020);
            }
        }
    }
}
