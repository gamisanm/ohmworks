package mods.ohmworks.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mods.ohmworks.ModContent;
import mods.ohmworks.Ohmworks;
import mods.ohmworks.tile.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** A JEI page per multiblock: its layers seen from above, the blocks it takes and the hatches it can have. */
final class JeiStructures {

    static final RecipeType<Wrapper> TYPE = RecipeType.create(Ohmworks.MOD_ID, "structure", Wrapper.class);
    private static final int WIDTH = 160, HEIGHT = 132;
    /** The button under the page that shows the building as a hologram where the player looks. */
    private static final int BUTTON_Y = 120, BUTTON_H = 12;
    private static final int CELL = 10, LAYER_GAP = 8, TOP = 11, SLOTS_Y = 98;

    private JeiStructures() {
    }

    static List<Wrapper> all() {
        return Arrays.asList(
                new Wrapper(ModContent.BLAST_FURNACE, Pattern.blastFurnace()),
                new Wrapper(ModContent.INDUSTRIAL_CRUSHER, Pattern.industrialCrusher()),
                new Wrapper(ModContent.INDUSTRIAL_FURNACE, Pattern.industrialFurnace()),
                new Wrapper(ModContent.LARGE_GENERATOR, Pattern.largeGenerator()),
                new Wrapper(ModContent.STEAM_ENGINE, Pattern.steamEngine()),
                new Wrapper(ModContent.CRUCIBLE, Pattern.crucible()),
                new Wrapper(ModContent.INDUCTION_FURNACE, Pattern.inductionFurnace()),
                new Wrapper(ModContent.DISTRIBUTION_BOARD, Pattern.distributionBoard()),
                new Wrapper(ModContent.SUBSTATION, Pattern.substation()),
                new Wrapper(ModContent.HIGH_PRESSURE_BOILER, Pattern.highPressureBoiler()),
                new Wrapper(ModContent.STEAM_TURBINE, Pattern.steamTurbine()),
                new Wrapper(ModContent.HYDRO_TURBINE, Pattern.hydroTurbine()),
                new Wrapper(ModContent.NUCLEAR_REACTOR, Pattern.reactor()),
                new Wrapper(ModContent.HEAT_EXCHANGER, Pattern.heatExchanger()),
                new Wrapper(ModContent.COOLING_TOWER, Pattern.coolingTower()),
                new Wrapper(ModContent.PUMPED_STORAGE, Pattern.pumpedStorage()),
                new Wrapper(ModContent.PHOTOLITHOGRAPH, Pattern.cleanroom()),
                new Wrapper(ModContent.CRYOGENIC_PLANT, Pattern.cryogenicPlant()),
                new Wrapper(ModContent.GREENHOUSE, Pattern.greenhouse()),
                new Wrapper(ModContent.BATTERY_ARRAY, Pattern.batteryArray()),
                new Wrapper(ModContent.SUPERCONDUCTING_STORE, Pattern.superconductingStore()),
                new Wrapper(ModContent.DISPATCHER, Pattern.dispatcher()),
                new Wrapper(ModContent.RESONANCE_TOWER, Pattern.resonanceTower()),
                new Wrapper(ModContent.OIL_DERRICK, Pattern.derrick()),
                new Wrapper(ModContent.DISTILLATION_COLUMN, Pattern.distillationColumn()),
                new Wrapper(ModContent.ORE_DRILL, Pattern.oreDrill()),
                new Wrapper(ModContent.GAS_TURBINE, Pattern.gasTurbine()),
                new Wrapper(ModContent.FLARE_STACK, Pattern.flareStack()),
                new Wrapper(ModContent.COKE_OVEN, Pattern.cokeOven()),
                new Wrapper(ModContent.LARGE_BLAST_FURNACE, Pattern.largeBlastFurnace()),
                new Wrapper(ModContent.OXYGEN_CONVERTER, Pattern.oxygenConverter()),
                new Wrapper(ModContent.ARC_FURNACE, Pattern.arcFurnace()),
                new Wrapper(ModContent.CONTINUOUS_CASTER, Pattern.continuousCaster()),
                new Wrapper(ModContent.ROLLING_MILL, Pattern.rollingMill()),
                new Wrapper(ModContent.CAPACITOR_BANK, Pattern.capacitorBank()),
                new Wrapper(ModContent.TOKAMAK, Pattern.tokamak()));
    }

    static List<ItemStack> hatches() {
        List<ItemStack> stacks = new ArrayList<>();
        stacks.add(new ItemStack(ModContent.MACHINE_PORT));
        for (Block hatch : ModContent.HATCHES) {
            stacks.add(new ItemStack(hatch));
        }
        return stacks;
    }

    static final class Category implements IRecipeCategory<Wrapper> {

        private final IDrawable background;
        private final IDrawable icon;
        private final IDrawable slot;

        Category(IGuiHelper helper) {
            background = helper.createBlankDrawable(WIDTH, HEIGHT);
            icon = helper.createDrawableItemStack(new ItemStack(ModContent.MACHINE_PORT));
            slot = helper.getSlotDrawable();
        }

        @Override
        public RecipeType<Wrapper> getRecipeType() {
            return TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.ohmworks.structure");
        }

        @SuppressWarnings("removal")
        public IDrawable getBackground() {
            return background;
        }

        public int getWidth() {
            return WIDTH;
        }

        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, Wrapper wrapper, IFocusGroup focuses) {
            List<List<ItemStack>> inputs = wrapper.inputs();
            for (int i = 0; i < inputs.size(); i++) {
                var s = builder.addSlot(RecipeIngredientRole.INPUT, i * 20 + 1, SLOTS_Y + 1).setBackground(slot, -1, -1)
                        .addItemStacks(inputs.get(i));
                if (i == inputs.size() - 1) {
                    s.addTooltipCallback((view, tooltip) ->
                            tooltip.add(Component.translatable("jei.ohmworks.hatches").withStyle(ChatFormatting.GRAY)));
                }
            }
            builder.addInvisibleIngredients(RecipeIngredientRole.OUTPUT).addItemStack(new ItemStack(wrapper.controller));
        }

        @Override
        public void draw(Wrapper wrapper, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            wrapper.draw(g);
            boolean over = mouseY >= BUTTON_Y && mouseY < BUTTON_Y + BUTTON_H && mouseX >= 0 && mouseX < WIDTH;
            g.fill(0, BUTTON_Y, WIDTH, BUTTON_Y + BUTTON_H, 0xFF373737);
            g.fill(1, BUTTON_Y + 1, WIDTH - 1, BUTTON_Y + BUTTON_H - 1, over ? 0xFFA8B8E0 : 0xFF8B8B8B);
            Font font = Minecraft.getInstance().font;
            String text = I18n.get("jei.ohmworks.show_hologram");
            g.drawString(font, text, (WIDTH - font.width(text)) / 2, BUTTON_Y + 2, 0xFFFFFF, false);
        }

        @Override
        public boolean handleInput(Wrapper wrapper, double mouseX, double mouseY, com.mojang.blaze3d.platform.InputConstants.Key key) {
            if (key.getType() != com.mojang.blaze3d.platform.InputConstants.Type.MOUSE || key.getValue() != 0
                    || mouseY < BUTTON_Y || mouseY >= BUTTON_Y + BUTTON_H || mouseX < 0 || mouseX >= WIDTH) {
                return false;
            }
            Minecraft.getInstance().setScreen(null);
            Hologram.plan(wrapper.controller, wrapper.pattern);
            return true;
        }

        @Override
        public List<Component> getTooltipStrings(Wrapper wrapper, IRecipeSlotsView slots, double mouseX, double mouseY) {
            List<Component> lines = new ArrayList<>();
            for (String line : wrapper.tooltip((int) mouseX, (int) mouseY)) {
                lines.add(Component.literal(line));
            }
            return lines;
        }
    }

    static final class Wrapper {

        final Block controller;
        private final Pattern pattern;

        Wrapper(Block controller, Pattern pattern) {
            this.controller = controller;
            this.pattern = pattern;
        }

        List<List<ItemStack>> inputs() {
            List<List<ItemStack>> inputs = new ArrayList<>();
            inputs.add(Collections.singletonList(new ItemStack(controller)));
            int casings = pattern.count(Pattern.CASING) + pattern.count(Pattern.CASING_ONLY);
            inputs.add(Collections.singletonList(new ItemStack(pattern.casing, casings)));
            int chimneys = pattern.count(Pattern.CHIMNEY);
            if (chimneys > 0) {
                inputs.add(Collections.singletonList(new ItemStack(ModContent.CHIMNEY, chimneys)));
            }
            for (java.util.Map.Entry<Character, net.minecraft.world.level.block.Block> extra : pattern.extras.entrySet()) {
                inputs.add(Collections.singletonList(new ItemStack(extra.getValue(), pattern.count(extra.getKey()))));
            }
            inputs.add(hatches());
            return inputs;
        }

        private int layerX(int layer) {
            return layer * (columns() * CELL + LAYER_GAP);
        }

        private int columns() {
            int columns = 0;
            for (int l = 0; l < pattern.height(); l++) {
                for (String row : pattern.layer(l)) {
                    columns = Math.max(columns, row.length());
                }
            }
            return columns;
        }

        private int rows() {
            int rows = 0;
            for (int l = 0; l < pattern.height(); l++) {
                rows = Math.max(rows, pattern.layer(l).length);
            }
            return rows;
        }

        /** The grid cell under the mouse: layer, row, column; the front row is drawn at the bottom. */
        private int[] cellAt(int mouseX, int mouseY) {
            for (int l = 0; l < pattern.height(); l++) {
                String[] rows = pattern.layer(l);
                int x = mouseX - layerX(l), y = mouseY - TOP;
                if (x < 0 || y < 0 || x >= columns() * CELL || y >= rows() * CELL) {
                    continue;
                }
                int row = rows() - 1 - y / CELL, column = x / CELL;
                if (row < rows.length && column < rows[row].length()) {
                    return new int[] {l, row, column};
                }
            }
            return null;
        }

        private ItemStack stackFor(char kind) {
            switch (kind) {
                case Pattern.CONTROLLER:
                    return new ItemStack(controller);
                case Pattern.CASING:
                case Pattern.CASING_ONLY:
                    return new ItemStack(pattern.casing);
                case Pattern.CHIMNEY:
                    return new ItemStack(ModContent.CHIMNEY);
                default:
                    net.minecraft.world.level.block.Block extra = pattern.extras.get(kind);
                    return extra == null ? ItemStack.EMPTY : new ItemStack(extra);
            }
        }

        void draw(GuiGraphics g) {
            Font font = Minecraft.getInstance().font;
            int rows = rows();
            for (int l = 0; l < pattern.height(); l++) {
                String[] layer = pattern.layer(l);
                int left = layerX(l);
                // the label over its own layer: just the number when the layer is too narrow for the word
                String label = I18n.get("jei.ohmworks.layer", l + 1);
                if (font.width(label) > columns() * CELL + LAYER_GAP - 2) {
                    label = String.valueOf(l + 1);
                }
                g.drawString(font, label, left, 0, 0x404040, false);
                for (int r = 0; r < layer.length; r++) {
                    for (int c = 0; c < layer[r].length(); c++) {
                        int x = left + c * CELL, y = TOP + (rows - 1 - r) * CELL;
                        char kind = layer[r].charAt(c);
                        g.fill(x, y, x + CELL, y + CELL, 0xFF8B8B8B);
                        g.fill(x, y, x + CELL - 1, y + CELL - 1, kind == Pattern.AIR ? 0xFF555555 : 0xFFC6C6C6);
                        ItemStack stack = stackFor(kind);
                        if (!stack.isEmpty()) {
                            g.pose().pushPose();
                            g.pose().translate(x + 1, y + 1, 0);
                            g.pose().scale(0.5F, 0.5F, 1F);
                            g.renderItem(stack, 0, 0);
                            g.pose().popPose();
                        }
                    }
                }
            }
            int below = TOP + rows * CELL + 2;
            g.drawString(font, "\u25B2 " + I18n.get("jei.ohmworks.front"), 0, below, 0x606060, false);
            List<FormattedCharSequence> notes = font.split(Component.translatable("message.ohmworks.hologram_hint"), WIDTH);
            int y = below + 11;
            if (controller != ModContent.LARGE_GENERATOR) {
                g.drawString(font, I18n.get("jei.ohmworks.class_note"), 0, y, 0x606060, false);
                y += 10;
            }
            for (FormattedCharSequence line : notes) {
                if (y + 8 <= SLOTS_Y - 1) {
                    g.drawString(font, line, 0, y, 0x808080, false);
                    y += 9;
                }
            }
        }

        List<String> tooltip(int mouseX, int mouseY) {
            int[] cell = cellAt(mouseX, mouseY);
            if (cell == null) {
                return Collections.emptyList();
            }
            char kind = pattern.layer(cell[0])[cell[1]].charAt(cell[2]);
            if (kind == Pattern.AIR) {
                return Collections.singletonList(I18n.get("jei.ohmworks.air_cell"));
            }
            ItemStack stack = stackFor(kind);
            if (stack.isEmpty()) {
                return Collections.emptyList();
            }
            List<String> lines = new ArrayList<>();
            lines.add(stack.getHoverName().getString());
            if (kind == Pattern.CASING) {
                lines.add(ChatFormatting.GRAY + I18n.get("jei.ohmworks.hatches"));
            }
            return lines;
        }
    }
}
