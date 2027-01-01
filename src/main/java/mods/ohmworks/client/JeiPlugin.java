package mods.ohmworks.client;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import mods.ohmworks.ModContent;
import mods.ohmworks.Ohmworks;
import mods.ohmworks.gui.GuiMachine;
import mods.ohmworks.item.ItemFluidCell;
import mods.ohmworks.recipe.Recipe;
import mods.ohmworks.recipe.RecipeLoader;
import mods.ohmworks.recipe.RecipeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

/** Shows machine recipes and multiblocks in JEI. Loaded only when JEI is installed. */
@mezz.jei.api.JeiPlugin
public class JeiPlugin implements IModPlugin {

    private static final ResourceLocation UID = new ResourceLocation(Ohmworks.MOD_ID, "jei");
    /** Set once JEI is ready; null without JEI. */
    public static IJeiRuntime runtime;
    private static final Map<RecipeMap, RecipeType<Wrapper>> TYPES = new LinkedHashMap<>();
    private static final int ARROW_X = 58;
    /** The building pages, for opening one from a multiblock's window. */
    private static JeiStructures.Category structures;

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
        runtime.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK,
                List.of(new ItemStack(ModContent.QUARRY_FRAME)));
    }

    private static RecipeType<Wrapper> type(RecipeMap map) {
        return TYPES.computeIfAbsent(map, m -> RecipeType.create(Ohmworks.MOD_ID, m.name, Wrapper.class));
    }

    private static Block machine(RecipeMap map) {
        return ForgeRegistries.BLOCKS.getValue(new ResourceLocation(Ohmworks.MOD_ID, map.name));
    }

    private static boolean shown(RecipeMap map) {
        return map != RecipeMap.ELECTRIC_FURNACE;
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        for (Item item : ModContent.ITEMS.values()) {
            if (item instanceof mods.ohmworks.item.ItemCircuit) {
                registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, item,
                        (stack, context) -> stack.hasTag() ? String.valueOf(stack.getTag().getInt("Number")) : "");
            }
        }
        Item cell = ModContent.ITEMS.get("fluid_cell");
        if (cell != null) {
            registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, cell, (stack, context) -> {
                FluidStack fluid = ItemFluidCell.contents(stack);
                return fluid == null ? "" : String.valueOf(ForgeRegistries.FLUIDS.getKey(fluid.getFluid()));
            });
        }
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registry) {
        IGuiHelper helper = registry.getJeiHelpers().getGuiHelper();
        for (RecipeMap map : RecipeMap.ALL.values()) {
            if (shown(map)) {
                registry.addRecipeCategories(new Category(helper, map));
            }
        }
        structures = new JeiStructures.Category(helper);
        registry.addRecipeCategories(structures);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registry) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            // JEI may ask before our own listener has filled the maps from the server's recipes.
            RecipeLoader.load(mc.level.getRecipeManager(), mc.level.registryAccess());
        }
        for (RecipeMap map : RecipeMap.ALL.values()) {
            if (shown(map)) {
                List<Wrapper> wrappers = new ArrayList<>();
                for (Recipe recipe : map.list()) {
                    wrappers.add(new Wrapper(map, recipe));
                }
                registry.addRecipes(type(map), wrappers);
            }
        }
        registry.addRecipes(JeiStructures.TYPE, JeiStructures.all());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registry) {
        for (RecipeMap map : RecipeMap.ALL.values()) {
            if (shown(map)) {
                registry.addRecipeCatalyst(new ItemStack(machine(map)), type(map));
            }
        }
        registry.addRecipeCatalyst(new ItemStack(ModContent.MACHINE_PORT), JeiStructures.TYPE);
        registry.addRecipeCatalyst(new ItemStack(ModContent.INDUSTRIAL_CRUSHER), type(RecipeMap.CRUSHER));
        registry.addRecipeCatalyst(new ItemStack(ModContent.ELECTRIC_FURNACE), RecipeTypes.SMELTING);
        registry.addRecipeCatalyst(new ItemStack(ModContent.INDUSTRIAL_FURNACE), RecipeTypes.SMELTING);
        registry.addRecipeCatalyst(new ItemStack(ModContent.GENERATOR), RecipeTypes.FUELING);
        registry.addRecipeCatalyst(new ItemStack(ModContent.LARGE_GENERATOR), RecipeTypes.FUELING);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registry) {
        registry.addGuiContainerHandler(GuiMachine.class, new IGuiContainerHandler<GuiMachine>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(GuiMachine gui) {
                List<Rect2i> areas = new ArrayList<>();
                for (Rectangle r : gui.getExtraAreas()) {
                    areas.add(new Rect2i(r.x, r.y, r.width, r.height));
                }
                return areas;
            }

            /** A tank: its fluid, for looking up recipes (click, or the R and U keys). */
            @Override
            public java.util.Optional<mezz.jei.api.runtime.IClickableIngredient<?>> getClickableIngredientUnderMouse(
                    GuiMachine gui, double mouseX, double mouseY) {
                var tank = gui.tankUnderMouse(mouseX, mouseY);
                if (tank == null || runtime == null) {
                    return java.util.Optional.empty();
                }
                Rectangle r = tank.getValue();
                return runtime.getIngredientManager().createClickableIngredient(ForgeTypes.FLUID_STACK, tank.getKey(),
                        new Rect2i(r.x, r.y, r.width, r.height), false).map(c -> c);
            }

            /**
             * The progress arrow (or flame) opens the recipes of the machine whose window it is; a multiblock with no
             * recipes of its own opens its building page instead.
             */
            @Override
            public java.util.Collection<mezz.jei.api.gui.handlers.IGuiClickableArea> getGuiClickableAreas(GuiMachine gui,
                    double mouseX, double mouseY) {
                Rectangle mark = gui.getMenu().layout.mark;
                if (mark == null) {
                    return List.of();
                }
                int width = gui.getMenu().layout.arrow ? 24 : 14;
                int height = gui.getMenu().layout.arrow ? 16 : 14;
                mods.ohmworks.tile.TileEnergy tile = gui.getMenu().tile;
                RecipeType<?> type = recipesOf(tile);
                if (type != null) {
                    return List.of(mezz.jei.api.gui.handlers.IGuiClickableArea.createBasic(mark.x, mark.y, width, height, type));
                }
                if (tile.frame != null && structures != null) {
                    Block block = tile.getBlockState().getBlock();
                    List<JeiStructures.Wrapper> pages = JeiStructures.all().stream().filter(w -> w.controller == block).toList();
                    if (!pages.isEmpty()) {
                        return List.of(new mezz.jei.api.gui.handlers.IGuiClickableArea() {
                            @Override
                            public Rect2i getArea() {
                                return new Rect2i(mark.x, mark.y, width, height);
                            }

                            @Override
                            public void onClick(mezz.jei.api.recipe.IFocusFactory focuses, mezz.jei.api.runtime.IRecipesGui recipes) {
                                recipes.showRecipes(structures, pages, List.of());
                            }
                        });
                    }
                }
                return List.of();
            }
        });
    }

    /** The JEI recipe list a machine works from, or null if it has none to show. */
    @javax.annotation.Nullable
    private static RecipeType<?> recipesOf(mods.ohmworks.tile.TileEnergy tile) {
        if (tile instanceof mods.ohmworks.tile.TileProcessor processor) {
            if (processor.map == RecipeMap.ELECTRIC_FURNACE) {
                return RecipeTypes.SMELTING;
            }
            return shown(processor.map) ? type(processor.map) : null;
        }
        if (tile instanceof mods.ohmworks.tile.TileGenerator || tile instanceof mods.ohmworks.tile.TileBoiler
                || tile instanceof mods.ohmworks.tile.TileHpBoiler) {
            return RecipeTypes.FUELING; // the flame: what burns in it
        }
        return null;
    }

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

    /** A recipe slot in the old frame coordinates: the slot's corner, the item one pixel in. */
    private static IRecipeSlotBuilder slot(IRecipeLayoutBuilder builder, RecipeIngredientRole role, int x, int y, IDrawable back) {
        return builder.addSlot(role, x + 1, y + 1).setBackground(back, -1, -1);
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
            icon = helper.createDrawableItemStack(new ItemStack(machine(map)));
            slot = helper.getSlotDrawable();
            arrow = helper.createDrawable(GuiMachine.TEXTURE, 200, 72, 24, 16);
        }

        @Override
        public RecipeType<Wrapper> getRecipeType() {
            return type(map);
        }

        @Override
        public Component getTitle() {
            return machine(map).getName();
        }

        @SuppressWarnings("removal")
        public IDrawable getBackground() {
            return background;
        }

        public int getWidth() {
            return 150;
        }

        public int getHeight() {
            return 50;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, Wrapper wrapper, IFocusGroup focuses) {
            Recipe recipe = wrapper.recipe;
            int inputs = map.itemInputs;
            // Items, then input fluids, in a grid of up to three columns left of the arrow.
            int cells = inputs + recipe.fluidInputs.size();
            int columns = Math.min(3, Math.max(1, cells));
            for (int i = 0; i < inputs; i++) {
                IRecipeSlotBuilder s = slot(builder, RecipeIngredientRole.INPUT, cellX(i, columns), cellY(i, columns), slot);
                if (i < recipe.inputs.size()) {
                    Recipe.Input input = recipe.inputs.get(i);
                    List<ItemStack> choices = new ArrayList<>();
                    for (ItemStack stack : input.ingredient.getItems()) {
                        choices.add(stack.copyWithCount(input.count));
                    }
                    s.addItemStacks(choices);
                }
            }
            for (int i = 0; i < map.itemOutputs; i++) {
                IRecipeSlotBuilder s = slot(builder, RecipeIngredientRole.OUTPUT, ARROW_X + 28 + 18 * i, 4, slot);
                if (i < recipe.outputs.size()) {
                    Recipe.Output output = recipe.outputs.get(i);
                    s.addItemStack(output.stack.copy());
                    if (output.chance < 1F) {
                        s.addTooltipCallback((view, tooltip) ->
                                tooltip.add(Component.translatable("jei.ohmworks.chance", percent(output.chance))));
                    }
                }
            }
            if (recipe.circuit > 0) {
                slot(builder, RecipeIngredientRole.CATALYST, ARROW_X + 3, 24, slot).addItemStack(map.circuitItem(recipe.circuit));
            }
            for (int i = 0; i < recipe.fluidInputs.size(); i++) {
                FluidStack fluid = recipe.fluidInputs.get(i);
                slot(builder, RecipeIngredientRole.INPUT, cellX(inputs + i, columns), cellY(inputs + i, columns), slot)
                        .addIngredient(ForgeTypes.FLUID_STACK, fluid).setFluidRenderer(fluid.getAmount(), false, 16, 16);
            }
            for (int i = 0; i < recipe.fluidOutputs.size(); i++) {
                FluidStack fluid = recipe.fluidOutputs.get(i);
                slot(builder, RecipeIngredientRole.OUTPUT, ARROW_X + 28 + 18 * (map.itemOutputs + i), 4, slot)
                        .addIngredient(ForgeTypes.FLUID_STACK, fluid).setFluidRenderer(fluid.getAmount(), false, 16, 16);
            }
        }

        @Override
        public void draw(Wrapper wrapper, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            arrow.draw(g, ARROW_X, 5);
            Recipe recipe = wrapper.recipe;
            Font font = Minecraft.getInstance().font;
            for (int i = 0; i < recipe.outputs.size(); i++) {
                if (recipe.outputs.get(i).chance < 1F) {
                    String text = percent(recipe.outputs.get(i).chance);
                    g.drawString(font, text, ARROW_X + 28 + 18 * i + 9 - font.width(text) / 2, 24, 0x606060, false);
                }
            }
            String unit = I18n.get(map.unit.key());
            String text = I18n.get("jei.ohmworks.cost_unit", map.unit.shown((long) recipe.ticks * recipe.eut), unit,
                    recipe.ticks / 20F) + ", " + I18n.get("jei.ohmworks.rate_unit", map.unit.shown(recipe.eut), unit);
            if (map.fuel) {
                g.drawString(font, I18n.get("jei.ohmworks.fuel"), 0, 32, 0x606060, false);
            }
            g.drawString(font, text, 0, 42, 0x606060, false);
            if (recipe.tier > 1) {
                String tier = I18n.get("jei.ohmworks.tier", I18n.get(
                        mods.ohmworks.energy.PowerClass.values()[Math.min(4, recipe.tier - 1)].translationKey()));
                g.drawString(font, tier, 150 - font.width(tier), 32, 0xA04020, false);
            }
        }

        /** Hovering the class says what it asks of the machine. */
        @Override
        public List<Component> getTooltipStrings(Wrapper wrapper, IRecipeSlotsView slots, double mouseX, double mouseY) {
            Recipe recipe = wrapper.recipe;
            if (recipe.tier <= 1) {
                return List.of();
            }
            String name = I18n.get(mods.ohmworks.energy.PowerClass.values()[Math.min(4, recipe.tier - 1)].translationKey());
            int width = Minecraft.getInstance().font.width(I18n.get("jei.ohmworks.tier", name));
            if (mouseX < 150 - width || mouseX > 150 || mouseY < 31 || mouseY > 41) {
                return List.of();
            }
            return List.of(Component.translatable("jei.ohmworks.tier", name).withStyle(net.minecraft.ChatFormatting.GOLD),
                    Component.translatable("jei.ohmworks.tier_tip.1", name),
                    Component.translatable("jei.ohmworks.tier_tip.2").withStyle(net.minecraft.ChatFormatting.GRAY),
                    Component.translatable("jei.ohmworks.tier_tip.3").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }

    static final class Wrapper {

        final RecipeMap map;
        final Recipe recipe;

        Wrapper(RecipeMap map, Recipe recipe) {
            this.map = map;
            this.recipe = recipe;
        }
    }

    /** The item under the mouse in JEI's list, bookmarks or a recipe page, or empty. */
    public static ItemStack hoveredItem() {
        if (runtime == null) {
            return ItemStack.EMPTY;
        }
        ItemStack s = runtime.getIngredientListOverlay().getIngredientUnderMouse(VanillaTypes.ITEM_STACK);
        if (s == null) {
            s = runtime.getBookmarkOverlay().getIngredientUnderMouse(VanillaTypes.ITEM_STACK);
        }
        if (s == null) {
            s = runtime.getRecipesGui().getIngredientUnderMouse(VanillaTypes.ITEM_STACK).orElse(null);
        }
        return s == null ? ItemStack.EMPTY : s;
    }

    /** Whether JEI's search field has the keyboard, so a letter is typing, not a key. */
    public static boolean typing() {
        return runtime != null && runtime.getIngredientListOverlay().hasKeyboardFocus();
    }
}
