package mods.ohmworks.gui;

import net.minecraft.core.BlockPos;

import mods.ohmworks.Ohmworks;

import java.awt.Rectangle;
import java.util.Arrays;

import javax.annotation.Nullable;

import mods.ohmworks.tile.Part;
import mods.ohmworks.tile.MachineSide;
import mods.ohmworks.tile.Tanks;
import mods.ohmworks.tile.TileEnergy;
import mods.ohmworks.tile.SideMode;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.ChatFormatting;
import net.minecraftforge.fluids.FluidStack;
import net.minecraft.world.level.material.Fluid;

public class GuiMachine extends LegacyScreen<ContainerMachine> {

    public static final ResourceLocation TEXTURE = new ResourceLocation(Ohmworks.MOD_ID, "textures/gui/machine.png");
    private static final int BAR_X = 8;
    private static final int BAR_Y = 17;
    private static final int BAR_WIDTH = 12;
    private static final int BAR_HEIGHT = 54;

    /** The panel with the side modes, left of the window. Coordinates are relative to the window. */
    private static final Rectangle PANEL = new Rectangle(-66, 4, 68, 84);
    private static final Rectangle CLOSED_TAB = new Rectangle(-20, 4, 22, 22);
    private static final Rectangle OPEN_TAB = new Rectangle(-19, 6, 18, 18);
    private static final int BUTTON = 18;
    /** Column and row of each side's button, indexed by {@link MachineSide}: an unfolded cube. */
    private static final int[][] BUTTONS = {{1, 2}, {1, 0}, {1, 1}, {2, 2}, {0, 1}, {2, 1}};

    /** Stays as the player left it while going from machine to machine. */
    private static boolean sidesOpen;
    /** The parts panel; the same size as the side panel, below it or below its tab. */
    public static boolean partsOpen;
    private static final int PART_ROW = 19;

    private final ContainerMachine container;

    // ---------------------------------------------------------------- the dispatcher's control panel, right of the window
    private static final Rectangle CONTROL = new Rectangle(174, 4, 134, 162);
    private static final int ROW_TOP = 70, ROW = 11, VISIBLE = 8, MINUS_X = 84, PLUS_X = 116, ARROW_X = 106;
    private static final int[] THRESHOLD_Y = {30, 43};
    private static int scroll;

    private boolean controller() {
        return container.tile instanceof mods.ohmworks.tile.TileController;
    }

    private ControllerPanel controllerPanel() {
        return new ControllerPanel(fontRenderer, this::data, container.extra());
    }

    private boolean dispatcher() {
        return container.tile instanceof mods.ohmworks.tile.TileDispatcher;
    }

    private int panel(int index) {
        return data(container.extra() + mods.ohmworks.tile.TileDispatcher.EXTRA_PANEL + index);
    }

    private int rowCount() {
        return Math.min(mods.ohmworks.tile.TileDispatcher.ROWS, panel(2));
    }

    private Rectangle control(int x, int y, int width, int height) {
        return new Rectangle(CONTROL.x + x, CONTROL.y + y, width, height);
    }

    /** What the mouse is over on the panel: a button number, or -1. Rows give their switch button. */
    private int controlAt(int mouseX, int mouseY) {
        if (container.tile.filter() != null && isOver(MODE, mouseX, mouseY)) {
            return mods.ohmworks.tile.TileEnergy.FIRST_BUTTON; // the filter's mode, the same number on every machine with one
        }
        if (!dispatcher()) {
            return -1;
        }
        int[] downs = {mods.ohmworks.tile.TileDispatcher.SECONDARY_DOWN, mods.ohmworks.tile.TileDispatcher.ORDINARY_DOWN};
        for (int i = 0; i < 2; i++) {
            if (isOver(control(MINUS_X, THRESHOLD_Y[i], 10, 10), mouseX, mouseY)) return downs[i];
            if (isOver(control(PLUS_X, THRESHOLD_Y[i], 10, 10), mouseX, mouseY)) return downs[i] + 1;
        }
        for (int i = 0; i < Math.min(VISIBLE, rowCount() - scroll); i++) {
            int row = scroll + i;
            if (isOver(control(6, ROW_TOP + ROW * i, 10, 10), mouseX, mouseY)) return mods.ohmworks.tile.TileDispatcher.PRIORITY + row;
            if (isOver(control(6, ROW_TOP + ROW * i, CONTROL.width - 12, ROW), mouseX, mouseY)) return mods.ohmworks.tile.TileDispatcher.SWITCH + row;
        }
        return -1;
    }

    /** The filter's mode button: only the items set, or all but them. */
    private static final Rectangle MODE = new Rectangle(24, 30, 40, 14);

    private void drawModeButton(int mouseX, int mouseY) {
        boolean hover = isOver(MODE, mouseX, mouseY);
        drawRect(MODE.x, MODE.y, MODE.x + MODE.width, MODE.y + MODE.height, 0xFF373737);
        drawRect(MODE.x + 1, MODE.y + 1, MODE.x + MODE.width - 1, MODE.y + MODE.height - 1, hover ? 0xFFA8B8E0 : 0xFF8B8B8B);
        String label = I18n.get(data(container.extra() + 1) == 1 ? "gui.ohmworks.filter_except" : "gui.ohmworks.filter_only");
        label = fontRenderer.trimStringToWidth(label, MODE.width - 4);
        text(label, MODE.x + (MODE.width - fontRenderer.getStringWidth(label)) / 2, MODE.y + 3, 0xFFFFFF);
    }

    private void clampScroll() {
        scroll = Math.max(0, Math.min(scroll, rowCount() - VISIBLE));
    }

    private void button(int x, int y, String label, boolean hover) {
        Rectangle r = control(x, y, 10, 10);
        drawRect(r.x, r.y, r.x + 10, r.y + 10, 0xFF373737);
        drawRect(r.x + 1, r.y + 1, r.x + 9, r.y + 9, hover ? 0xFFA8B8E0 : 0xFF8B8B8B);
        fontRenderer.drawString(label, r.x + 5 - fontRenderer.getStringWidth(label) / 2, r.y + 1, 0xFFFFFF);
    }

    private static final int[] PRIORITY_COLOR = {0xFF808080, 0xFFC03030, 0xFFC8A020, 0xFF707070};
    private static final int[] LAMP = {0xFF40D040, 0xFFE08020, 0xFFD02020};

    private String percent(int thousandths) {
        return thousandths / 10 + "%";
    }

    /** Drawn in the window's coordinates, after the slots. */
    private void drawControl(int mouseX, int mouseY) {
        clampScroll();
        int hover = controlAt(mouseX, mouseY);
        Rectangle c = CONTROL;
        drawRect(c.x, c.y, c.x + c.width, c.y + c.height, 0xFF000000);
        drawRect(c.x + 1, c.y + 1, c.x + c.width - 1, c.y + c.height - 1, 0xFFFFFFFF);
        drawRect(c.x + 2, c.y + 2, c.x + c.width - 1, c.y + c.height - 1, 0xFF555555);
        drawRect(c.x + 2, c.y + 2, c.x + c.width - 2, c.y + c.height - 2, 0xFFC6C6C6);
        fontRenderer.drawString(I18n.get("gui.ohmworks.panel"), c.x + 6, c.y + 6, 0x404040);
        fontRenderer.drawString(I18n.get("gui.ohmworks.panel.cut_below"), c.x + 6, c.y + 18, 0x606060);
        int[] downs = {mods.ohmworks.tile.TileDispatcher.SECONDARY_DOWN, mods.ohmworks.tile.TileDispatcher.ORDINARY_DOWN};
        for (int i = 0; i < 2; i++) {
            int y = THRESHOLD_Y[i];
            fontRenderer.drawString(I18n.get("gui.ohmworks.panel.queue", 3 - i), c.x + 6, c.y + y + 1, 0x404040);
            button(MINUS_X, y, "-", hover == downs[i]);
            button(PLUS_X, y, "+", hover == downs[i] + 1);
            String value = percent(panel(i));
            fontRenderer.drawString(value, c.x + (MINUS_X + 10 + PLUS_X) / 2 - fontRenderer.getStringWidth(value) / 2, c.y + y + 1, 0x202020);
        }
        int rows = rowCount();
        fontRenderer.drawString(I18n.get("gui.ohmworks.panel.boards", panel(2)), c.x + 6, c.y + ROW_TOP - 12, 0x404040);
        if (rows > VISIBLE) {
            button(ARROW_X, ROW_TOP - 13, "\u25B2", isOver(control(ARROW_X, ROW_TOP - 13, 10, 10), mouseX, mouseY));
            button(PLUS_X, ROW_TOP - 13, "\u25BC", isOver(control(PLUS_X, ROW_TOP - 13, 10, 10), mouseX, mouseY));
        }
        if (rows == 0) {
            fontRenderer.drawSplitString(I18n.get("gui.ohmworks.panel.none"), c.x + 6, c.y + ROW_TOP + 2, c.width - 12, 0x606060);
        }
        net.minecraft.core.BlockPos at = container.tile.getBlockPos();
        for (int i = 0; i < Math.min(VISIBLE, rows - scroll); i++) {
            int packed = panel(3 + 2 * (scroll + i));
            int y = c.y + ROW_TOP + ROW * i, x = c.x + 6;
            int switchButton = mods.ohmworks.tile.TileDispatcher.SWITCH + scroll + i;
            if (hover == switchButton) {
                drawRect(x - 1, y - 1, x + c.width - 11, y + ROW - 1, 0xFFB0B8C8);
            }
            int priority = mods.ohmworks.tile.TileDispatcher.rowPriority(packed);
            int state = mods.ohmworks.tile.TileDispatcher.rowState(packed);
            drawRect(x, y, x + 10, y + 10, hover == mods.ohmworks.tile.TileDispatcher.PRIORITY + scroll + i ? 0xFFFFFFFF : 0xFF373737);
            drawRect(x + 1, y + 1, x + 9, y + 9, PRIORITY_COLOR[priority]);
            fontRenderer.drawString(String.valueOf(priority), x + 3, y + 1, 0xFFFFFF);
            drawRect(x + 14, y + 2, x + 20, y + 8, 0xFF202020);
            drawRect(x + 15, y + 3, x + 19, y + 7, LAMP[Math.min(2, state)]);
            net.minecraft.core.BlockPos b = at.offset(mods.ohmworks.tile.TileDispatcher.rowOffset(packed));
            fontRenderer.drawString(b.getX() + " " + b.getY() + " " + b.getZ(), x + 24, y + 1, state == 0 ? 0x404040 : 0x808080);
        }
        color(1F, 1F, 1F, 1F);
    }

    private void controlTooltip(int mouseX, int mouseY) {
        int id = controlAt(mouseX, mouseY);
        if (id < 0) {
            return;
        }
        java.util.List<String> lines = new java.util.ArrayList<>();
        if (id < mods.ohmworks.tile.TileDispatcher.SWITCH) {
            int which = id < mods.ohmworks.tile.TileDispatcher.ORDINARY_DOWN ? 0 : 1;
            int cut = panel(which);
            lines.add(I18n.get("gui.ohmworks.panel.priority" + (3 - which)));
            lines.add(ChatFormatting.GRAY + I18n.get("gui.ohmworks.panel.cut_hint", percent(cut),
                    percent(Math.min(1000, cut + mods.ohmworks.tile.TileDispatcher.MARGIN))));
        } else {
            int row = (id - mods.ohmworks.tile.TileDispatcher.SWITCH) % mods.ohmworks.tile.TileDispatcher.ROWS;
            int packed = panel(3 + 2 * row);
            net.minecraft.core.BlockPos b = container.tile.getBlockPos().offset(mods.ohmworks.tile.TileDispatcher.rowOffset(packed));
            int state = mods.ohmworks.tile.TileDispatcher.rowState(packed);
            lines.add(I18n.get("gui.ohmworks.panel.board", b.getX(), b.getY(), b.getZ()));
            lines.add(I18n.get("gui.ohmworks.panel.priority" + mods.ohmworks.tile.TileDispatcher.rowPriority(packed)));
            lines.add((state == 0 ? ChatFormatting.GREEN : state == 1 ? ChatFormatting.GOLD : ChatFormatting.RED)
                    + I18n.get(state == 0 ? "gui.ohmworks.panel.on" : state == 1 ? "gui.ohmworks.panel.shed" : "gui.ohmworks.panel.manual"));
            lines.add(I18n.get("gui.ohmworks.panel.gives", fe(panel(4 + 2 * row))));
            lines.add(ChatFormatting.GRAY + I18n.get("gui.ohmworks.panel.row_hint"));
        }
        drawHoveringText(lines, mouseX, mouseY);
    }

    public GuiMachine(ContainerMachine container, net.minecraft.world.entity.player.Inventory inventory,
                      net.minecraft.network.chat.Component title) {
        super(container, inventory, title);
        this.container = container;
    }

    /** Energy in FE for the player; the machines count in units of {@link mods.ohmworks.ModSettings#FE_PER_UNIT}. */
    private static long fe(long units) {
        return units * mods.ohmworks.ModSettings.FE_PER_UNIT;
    }

    private static final java.util.Set<String> FE_KEYS = java.util.Set.of("gui.ohmworks.energy", "gui.ohmworks.rate",
            "gui.ohmworks.board_rate", "gui.ohmworks.tower_rate", "gui.ohmworks.receiver_rate");

    private int data(int index) {
        return container.data[index];
    }

    @Override
    protected void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        superRender(mouseX, mouseY, partialTicks);
        renderHoveredToolTip(mouseX, mouseY);
        if (dispatcher()) {
            controlTooltip(mouseX, mouseY);
        }
        if (controller()) {
            java.util.List<String> lines = controllerPanel().tooltip(mouseX - leftPos, mouseY - topPos);
            if (!lines.isEmpty()) {
                drawHoveringText(lines, mouseX, mouseY);
            }
        }
        if (container.tile.filter() != null && isOver(MODE, mouseX, mouseY)) {
            drawHoveringText(Arrays.asList(I18n.get(data(container.extra() + 1) == 1
                    ? "gui.ohmworks.filter_except.hint" : "gui.ohmworks.filter_only.hint"),
                    ChatFormatting.GRAY + I18n.get("gui.ohmworks.filter.hint")), mouseX, mouseY);
        }
        if (isPointInRegion(BAR_X, BAR_Y, BAR_WIDTH, BAR_HEIGHT, mouseX, mouseY)) {
            java.util.List<String> lines = new java.util.ArrayList<>(Arrays.asList(energyText(), rateText()));
            if (container.tile.usesEu()) {
                lines.add(ChatFormatting.GRAY + I18n.get("gui.ohmworks.class",
                        I18n.get(container.tile.powerClass().translationKey())));
            }
            drawHoveringText(lines, mouseX, mouseY);
        }
        MachineSide side = sideAt(mouseX, mouseY);
        if (side != null) {
            drawHoveringText(Arrays.asList(I18n.get(side.translationKey()),
                    ChatFormatting.AQUA + I18n.get(mode(side).translationKey()),
                    ChatFormatting.WHITE + I18n.get(container.tile.sideHint(mode(side))),
                    ChatFormatting.GRAY + I18n.get("gui.ohmworks.sides.hint")), mouseX, mouseY);
        } else if (isOver(sidesOpen ? OPEN_TAB : CLOSED_TAB, mouseX, mouseY)) {
            drawHoveringText(I18n.get("gui.ohmworks.sides.title"), mouseX, mouseY);
        } else if (isOver(partsTab(), mouseX, mouseY)) {
            drawHoveringText(I18n.get("gui.ohmworks.parts.title"), mouseX, mouseY);
        } else if (partsOpen) {
            Part[] parts = container.tile.parts();
            for (int i = 0; i < Math.min(3, parts.length); i++) {
                Rectangle panel = partsPanel();
                if (isOver(new Rectangle(panel.x + 4, panel.y + 20 + PART_ROW * i, panel.width - 8, PART_ROW), mouseX, mouseY)) {
                    drawHoveringText(partTooltip(parts[i], part(i)), mouseX, mouseY);
                }
            }
        }
        if (overWarning(mouseX, mouseY)) {
            drawHoveringText(ChatFormatting.BLUE + I18n.get("gui.ohmworks.why_hint"), mouseX, mouseY);
        }
        for (int i = 0; i < container.tile.tanks.size(); i++) {
            if (isPointInRegion(tankX(i), BAR_Y, container.layout.tankWidth, BAR_HEIGHT, mouseX, mouseY)) {
                FluidStack fluid = fluid(i);
                String name = fluid == null ? I18n.get("gui.ohmworks.empty") : fluid.getDisplayName().getString();
                drawHoveringText(Arrays.asList(I18n.get("gui.ohmworks.fluid", name,
                        fluid == null ? 0 : fluid.getAmount(), container.tile.tanks.get(i).getCapacity()), ChatFormatting.GRAY + I18n.get(
                        container.tile.tanks.isInput(i) ? "gui.ohmworks.tank_in" : "gui.ohmworks.tank_out")),
                        mouseX, mouseY);
            }
        }
    }

    /** The panels outside the window, in screen coordinates. JEI keeps clear of them. */
    public java.util.List<Rectangle> getExtraAreas() {
        Rectangle sides = new Rectangle(sidesOpen ? PANEL : CLOSED_TAB);
        Rectangle parts = new Rectangle(partsOpen ? partsPanel() : partsTab());
        sides.translate(leftPos, topPos);
        parts.translate(leftPos, topPos);
        if (dispatcher() || controller()) {
            Rectangle control = new Rectangle(dispatcher() ? CONTROL : ControllerPanel.area());
            control.translate(leftPos, topPos);
            return Arrays.asList(sides, parts, control);
        }
        return Arrays.asList(sides, parts);
    }

    private boolean inExtraArea(int mouseX, int mouseY) {
        for (Rectangle area : getExtraAreas()) {
            if (area.contains(mouseX, mouseY)) {
                return true;
            }
        }
        return false;
    }

    /** Top of the parts panel or tab: under the side panel, or under the closed side tab. */
    private static int partsTop() {
        return (sidesOpen ? PANEL.y + PANEL.height : CLOSED_TAB.y + CLOSED_TAB.height) + 2;
    }

    private static Rectangle partsPanel() {
        return new Rectangle(PANEL.x, partsTop(), PANEL.width, PANEL.height - 8);
    }

    /** The tab that opens or closes the parts panel. */
    private static Rectangle partsTab() {
        int top = partsTop();
        return partsOpen ? new Rectangle(OPEN_TAB.x, top + 2, OPEN_TAB.width, OPEN_TAB.height)
                : new Rectangle(CLOSED_TAB.x, top, CLOSED_TAB.width, CLOSED_TAB.height);
    }

    private int part(int index) {
        return ContainerMachine.unpackPart(data(ContainerMachine.PARTS), index);
    }

    private java.util.List<String> partTooltip(Part part, int condition) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        lines.add(I18n.get(part.translationKey()) + ": " + condition * 100 / TileEnergy.INTEGRITY + "%");
        if (condition <= 0) {
            lines.add(ChatFormatting.RED + I18n.get("gui.ohmworks.part.broken"));
        } else if (condition < TileEnergy.WORN) {
            lines.add(ChatFormatting.GOLD + I18n.get(part == Part.WINDING ? "gui.ohmworks.part.worn_winding" : "gui.ohmworks.part.worn"));
        }
        if (part == Part.DRIVE && container.tile.takesLubricant()) {
            int oil = data(ContainerMachine.LUBE);
            lines.add((oil > 0 ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY)
                    + I18n.get(oil > 0 ? "gui.ohmworks.part.oiled" : "gui.ohmworks.part.dry", oil, TileEnergy.LUBE_CAPACITY));
        }
        lines.add(ChatFormatting.GRAY + I18n.get("gui.ohmworks.part.spare",
                I18n.get("item.ohmworks." + part.spare())));
        lines.add(ChatFormatting.DARK_GRAY + I18n.get(part == Part.WINDING ? "gui.ohmworks.part.wear_winding" : "gui.ohmworks.part.wear"));
        return lines;
    }

    /** The worst condition among the parts, for the colour of the tab. */
    private int worstPart() {
        int worst = TileEnergy.INTEGRITY;
        for (int i = 0; i < Math.min(3, container.tile.parts().length); i++) {
            worst = Math.min(worst, part(i));
        }
        return worst;
    }

    private static int partColor(int condition) {
        return condition <= 0 ? 0xFFC02020 : condition < TileEnergy.WORN ? 0xFFE08020
                : condition < TileEnergy.INTEGRITY / 2 ? 0xFFD8C030 : 0xFF40B040;
    }

    private boolean isOver(Rectangle area, int mouseX, int mouseY) {
        return area.contains(mouseX - leftPos, mouseY - topPos);
    }

    private static int buttonX(MachineSide side) {
        return PANEL.x + 6 + BUTTONS[side.ordinal()][0] * (BUTTON + 1);
    }

    private static int buttonY(MachineSide side) {
        return PANEL.y + 22 + BUTTONS[side.ordinal()][1] * (BUTTON + 1);
    }

    @Nullable
    private MachineSide sideAt(int mouseX, int mouseY) {
        for (MachineSide side : MachineSide.values()) {
            if (sidesOpen && isOver(new Rectangle(buttonX(side), buttonY(side), BUTTON, BUTTON), mouseX, mouseY)) {
                return side;
            }
        }
        return null;
    }

    private SideMode mode(MachineSide side) {
        return SideMode.values()[data(ContainerMachine.SIDES) >> 2 * side.ordinal() & 3];
    }

    @Override
    protected boolean mouseClicked(int mouseX, int mouseY, int button) {
        MachineSide side = sideAt(mouseX, mouseY);
        int control = controlAt(mouseX, mouseY);
        int rule = controller() ? ControllerPanel.button(mouseX - leftPos, mouseY - topPos, button, isShiftKeyDown()) : -1;
        if (controller() && ControllerPanel.overToggle(mouseX - leftPos, mouseY - topPos)) {
            ControllerPanel.open = !ControllerPanel.open;
        } else if (rule >= 0) {
            sendButton(rule);
        } else if (controller() && isOver(ControllerPanel.area(), mouseX, mouseY)) {
            return true;
        } else if (dispatcher() && rowCount() > VISIBLE && (isOver(control(ARROW_X, ROW_TOP - 13, 10, 10), mouseX, mouseY)
                || isOver(control(PLUS_X, ROW_TOP - 13, 10, 10), mouseX, mouseY))) {
            scroll += isOver(control(ARROW_X, ROW_TOP - 13, 10, 10), mouseX, mouseY) ? -VISIBLE : VISIBLE;
            clampScroll();
        } else if (control >= 0 && button == 0) {
            sendButton(control);
        } else if (dispatcher() && isOver(CONTROL, mouseX, mouseY)) {
            return true;
        } else if (side != null && button <= 1) {
            sendButton(ContainerMachine.button(side, button == 1));
        } else if (isOver(sidesOpen ? OPEN_TAB : CLOSED_TAB, mouseX, mouseY)) {
            sidesOpen = !sidesOpen;
        } else if (isOver(partsTab(), mouseX, mouseY)) {
            partsOpen = !partsOpen;
        } else if (button == 0 && overWarning(mouseX, mouseY)) {
            mods.ohmworks.client.GuiHandbook.showFrom(this, warningTopic());
        } else {
            return superMouseClicked(mouseX, mouseY, button);
        }
        playClick();
        return true;
    }

    /** Without this a held stack would be thrown away by a click on the panel. */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        return super.hasClickedOutside(mouseX, mouseY, left, top, button) && !inExtraArea((int) mouseX, (int) mouseY);
    }

    private void drawSides() {
        if (!sidesOpen) {
            drawTexturedModalRect(leftPos + CLOSED_TAB.x, topPos + CLOSED_TAB.y, 68, 188, 22, 22);
            return;
        }
        drawTexturedModalRect(leftPos + PANEL.x, topPos + PANEL.y, 0, 168, PANEL.width, PANEL.height);
        drawTexturedModalRect(leftPos + OPEN_TAB.x, topPos + OPEN_TAB.y, 70, 190, OPEN_TAB.width, OPEN_TAB.height);
        for (MachineSide side : MachineSide.values()) {
            drawTexturedModalRect(leftPos + buttonX(side), topPos + buttonY(side),
                    68 + BUTTON * mode(side).ordinal(), 168, BUTTON, BUTTON);
        }
    }

    private void drawParts() {
        Rectangle tab = partsTab();
        if (!partsOpen) {
            drawTexturedModalRect(leftPos + tab.x, topPos + tab.y, 90, 188, 22, 22);
        } else {
            Rectangle panel = partsPanel();
            // The side panel's frame, cut shorter: top part, then its bottom edge.
            drawTexturedModalRect(leftPos + panel.x, topPos + panel.y, 0, 168, panel.width, panel.height - 4);
            drawTexturedModalRect(leftPos + panel.x, topPos + panel.y + panel.height - 4, 0, 168 + PANEL.height - 4, panel.width, 4);
            drawTexturedModalRect(leftPos + tab.x, topPos + tab.y, 92, 190, tab.width, tab.height);
        }
        int worst = worstPart();
        if (worst < TileEnergy.WORN) {
            // A warning light on the tab.
            int lx = leftPos + tab.x + tab.width - 6, ly = topPos + tab.y + 2;
            drawRect(lx, ly, lx + 4, ly + 4, 0xFF202020);
            drawRect(lx + 1, ly + 1, lx + 3, ly + 3, partColor(worst));
            // drawRect leaves its colour behind, which would tint the whole window.
            color(1F, 1F, 1F, 1F);
        }
    }

    private void drawPartBars() {
        if (!partsOpen) {
            return;
        }
        Rectangle panel = partsPanel();
        Part[] parts = container.tile.parts();
        for (int i = 0; i < Math.min(3, parts.length); i++) {
            int condition = part(i);
            int bx = panel.x + 6, by = panel.y + 20 + PART_ROW * i + 10, width = panel.width - 12;
            drawRect(bx, by, bx + width, by + 4, 0xFF373737);
            drawRect(bx + 1, by + 1, bx + width - 1, by + 3, 0xFF8B8B8B);
            int filled = (width - 2) * condition / TileEnergy.INTEGRITY;
            if (filled > 0) {
                drawRect(bx + 1, by + 1, bx + 1 + filled, by + 3, partColor(condition));
            }
            String name = I18n.get(parts[i].translationKey());
            String percent = condition * 100 / TileEnergy.INTEGRITY + "%";
            // the name gives way to the percentage: squeezed into what is left of the line
            int room = width - fontRenderer.getStringWidth(percent) - 3;
            if (fontRenderer.getStringWidth(name) > room) {
                fontRenderer.drawStringSqueezed(name, bx, by - 9, 0x404040, room);
            } else {
                fontRenderer.drawString(name, bx, by - 9, 0x404040);
            }
            fontRenderer.drawString(percent, bx + width - fontRenderer.getStringWidth(percent), by - 9,
                    condition < TileEnergy.WORN ? partColor(condition) & 0xFFFFFF : 0x404040);
        }
        color(1F, 1F, 1F, 1F);
    }

    private String energyText() {
        boolean fe = FE_KEYS.contains(container.tile.barKey());
        return I18n.get(container.tile.barKey(), fe ? fe(data(ContainerMachine.ENERGY)) : data(ContainerMachine.ENERGY),
                fe ? fe(data(ContainerMachine.CAPACITY)) : data(ContainerMachine.CAPACITY));
    }

    /** The energy line, then shorter ones for a narrow gap: "15.6k / 25.6k FE", then "15.6k FE". */
    private String[] energyTexts() {
        boolean fe = FE_KEYS.contains(container.tile.barKey());
        long energy = data(ContainerMachine.ENERGY), capacity = data(ContainerMachine.CAPACITY);
        if (fe) {
            energy = fe(energy);
            capacity = fe(capacity);
        }
        return new String[] {energyText(), I18n.get(container.tile.barKey(), compact(energy), compact(capacity)),
                compact(energy) + (fe ? " FE" : "")};
    }

    static String compact(long value) {
        if (value < 10_000) {
            return String.valueOf(value);
        }
        if (value < 10_000_000) {
            return String.format(java.util.Locale.ROOT, "%.1fk", value / 1000.0);
        }
        return String.format(java.util.Locale.ROOT, "%.1fM", value / 1_000_000.0);
    }

    private String rateText() {
        float rate = data(ContainerMachine.RATE) / 10F;
        return I18n.get(container.tile.rateKey(), FE_KEYS.contains(container.tile.rateKey()) ? rate * mods.ohmworks.ModSettings.FE_PER_UNIT : rate);
    }

    /** The handbook page that explains the line at the bottom of the window, or null when there is none. */
    @Nullable
    private String warningTopic() {
        String key;
        if (worstPart() <= 0) {
            key = "topic:wear";
        } else if (data(container.extra()) == 2) {
            key = "topic:controller";
        } else if (data(container.extra()) != 0) {
            key = "topic:sag";
        } else {
            int index = data(ContainerMachine.IDLE) & 0xFF;
            mods.ohmworks.tile.Idle[] all = mods.ohmworks.tile.Idle.values();
            if (index <= 0 || index >= all.length) {
                return null;
            }
            key = "topic:idle_" + all[index].name().toLowerCase(java.util.Locale.ROOT);
        }
        return mods.ohmworks.client.GuiHandbook.hasPage(key) ? key : null;
    }

    /** Where the line at the bottom is, for a click on it. */
    private Rectangle warningArea() {
        return new Rectangle(8, 71, (container.slotSet.upgrades > 0 ? 149 : imageWidth - 8) - 8, 10);
    }

    private boolean overWarning(int mouseX, int mouseY) {
        if (!isOver(warningArea(), mouseX, mouseY)) {
            return false;
        }
        for (Slot slot : menu.slots) {
            if (slot.isActive() && isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY)) {
                return false;
            }
        }
        return warningTopic() != null;
    }

    /** Why the machine stands still, as the server says, or null when it works or has nothing to tell. */
    @Nullable
    private String idleText() {
        int code = data(ContainerMachine.IDLE);
        mods.ohmworks.tile.Idle[] all = mods.ohmworks.tile.Idle.values();
        int index = code & 0xFF;
        if (index <= 0 || index >= all.length) {
            return null;
        }
        Fluid fluid = Tanks.fluidById((code >> 8) - 1);
        String name = fluid == null ? "?" : new FluidStack(fluid, 1).getDisplayName().getString();
        return I18n.get(all[index].translationKey(), name);
    }

    @Nullable
    private FluidStack fluid(int tank) {
        int amount = data(ContainerMachine.TANKS + 2 * tank);
        Fluid fluid = Tanks.fluidById(data(ContainerMachine.TANKS + 2 * tank + 1));
        return fluid == null || amount <= 0 ? null : new FluidStack(fluid, amount);
    }

    /** For an empty tank: the one fluid it takes, if it takes only one; looked up once per window. */
    @Nullable
    private FluidStack[] onlyFluid;

    /**
     * For JEI: the fluid in the tank under the mouse and the tank's area on screen, or null. An empty tank that takes
     * only one fluid (diesel, lava) gives that fluid, so its recipes can be looked up before there is any.
     */
    @Nullable
    public java.util.Map.Entry<FluidStack, Rectangle> tankUnderMouse(double mouseX, double mouseY) {
        for (int i = 0; i < container.tile.tanks.size(); i++) {
            Rectangle area = new Rectangle(leftPos + tankX(i), topPos + BAR_Y, container.layout.tankWidth, BAR_HEIGHT);
            if (!area.contains(mouseX, mouseY)) {
                continue;
            }
            FluidStack fluid = fluid(i);
            if (fluid == null) {
                if (onlyFluid == null) {
                    onlyFluid = new FluidStack[1];
                    Fluid found = null;
                    int count = 0;
                    for (Fluid f : net.minecraftforge.registries.ForgeRegistries.FLUIDS.getValues()) {
                        if (f != net.minecraft.world.level.material.Fluids.EMPTY && f.isSource(f.defaultFluidState())
                                && container.tile.tanks.accepts(f)) {
                            found = f;
                            count++;
                        }
                    }
                    onlyFluid[0] = count == 1 ? new FluidStack(found, 1000) : null;
                }
                fluid = onlyFluid[0];
            }
            return fluid == null ? null : new java.util.AbstractMap.SimpleEntry<>(fluid, area);
        }
        return null;
    }

    /**
     * Where a tank is drawn. A machine with only input tanks keeps them at the right, as before; with output tanks
     * the inputs go left of the item inputs and the outputs right of the item outputs.
     */
    private int tankX(int tank) {
        return container.layout.tankX[tank];
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        color(1F, 1F, 1F, 1F);
        bindTexture(TEXTURE);
        drawSides();
        drawParts();
        drawTexturedModalRect(leftPos, topPos, 0, 0, imageWidth, imageHeight);
        for (int i = 0; i < container.machineSlots; i++) {
            Slot slot = container.slots.get(i);
            boolean upgrade = container.slotSet.isUpgrade(i);
            drawTexturedModalRect(leftPos + slot.x - 1, topPos + slot.y - 1, upgrade ? 194 : 176, 0, 18, 18);
        }
        for (int i = 0; i < container.layout.filterX.length; i++) { // ghost slots, framed like the rest
            drawTexturedModalRect(leftPos + container.layout.filterX[i] - 1, topPos + container.layout.filterY[i] - 1, 176, 0, 18, 18);
        }

        int capacity = Math.max(1, data(ContainerMachine.CAPACITY));
        int filled = (int) Math.min(BAR_HEIGHT, (long) data(ContainerMachine.ENERGY) * BAR_HEIGHT / capacity);
        drawTexturedModalRect(leftPos + BAR_X, topPos + BAR_Y, 176, 18, BAR_WIDTH, BAR_HEIGHT);
        drawTexturedModalRect(leftPos + BAR_X, topPos + BAR_Y + BAR_HEIGHT - filled,
                188, 18 + BAR_HEIGHT - filled, BAR_WIDTH, filled);

        int progress = data(ContainerMachine.PROGRESS);
        int max = Math.max(1, data(ContainerMachine.PROGRESS_MAX));
        java.awt.Rectangle mark = container.layout.mark;
        if (container.tile instanceof mods.ohmworks.tile.TileRemediation) {
            mark = null; // it shows no progress, and its text runs across where the flame would be
        }
        if (mark != null && container.layout.arrow) {
            drawTexturedModalRect(leftPos + mark.x, topPos + mark.y, 176, 72, 24, 16);
            drawTexturedModalRect(leftPos + mark.x, topPos + mark.y, 200, 72, Math.min(24, 24 * progress / max), 16);
        } else if (mark != null) {
            int flame = Math.min(14, 14 * progress / max);
            drawTexturedModalRect(leftPos + mark.x, topPos + mark.y, 176, 88, 14, 14);
            drawTexturedModalRect(leftPos + mark.x, topPos + mark.y + 14 - flame, 190, 88 + 14 - flame, 14, flame);
        }
        for (int i = 0; i < container.tile.tanks.size(); i++) {
            drawTank(i);
        }
        if (container.tile instanceof mods.ohmworks.tile.TileDispatcher) {
            drawGraph();
        }
    }

    /** The dispatcher's chart: what flowed into the stores (green) and out of them (orange), oldest on the left. */
    private void drawGraph() {
        int head = container.extra() + mods.ohmworks.tile.TileDispatcher.EXTRA_HEAD;
        int samples = mods.ohmworks.tile.TileDispatcher.SAMPLES;
        int left = leftPos + 32, top = topPos + 46, width = 2 * samples, height = 32;
        drawRect(left - 1, top - 1, left + width + 1, top + height + 1, 0xFF373737);
        drawRect(left, top, left + width, top + height, 0xFF1E2A22);
        int peak = 1;
        for (int i = 0; i < 2 * samples; i++) {
            peak = Math.max(peak, data(head + i));
        }
        for (int i = 0; i < samples; i++) {
            int in = data(head + i) * height / peak, out = data(head + samples + i) * height / peak;
            int x = left + 2 * i;
            drawRect(x, top + height - in, x + 1, top + height, 0xFF4FD06A);
            drawRect(x + 1, top + height - out, x + 2, top + height, 0xFFE89A3A);
        }
    }

    private void drawTank(int tank) {
        int x = tankX(tank), width = container.layout.tankWidth, half = width / 2;
        // A narrowed tank is its frame's left and right edges drawn closer together.
        drawTexturedModalRect(leftPos + x, topPos + BAR_Y, 200, 18, half, BAR_HEIGHT);
        drawTexturedModalRect(leftPos + x + half, topPos + BAR_Y, 200 + BAR_WIDTH - (width - half), 18, width - half, BAR_HEIGHT);
        FluidStack fluid = fluid(tank);
        if (fluid == null) {
            return;
        }
        int inner = BAR_HEIGHT - 2;
        int height = Math.max(1, (int) ((long) fluid.getAmount() * inner / container.tile.tanks.get(tank).getCapacity()));
        net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions look =
                net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions.of(fluid.getFluid());
        TextureAtlasSprite sprite = minecraft.getTextureAtlas(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS)
                .apply(look.getStillTexture(fluid));
        int color = look.getTintColor(fluid);
        enableBlend();
        color((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, 1F);
        for (int y = 0; y < height; y += 16) {
            int part = Math.min(16, height - y);
            drawTexturedModalRect(leftPos + x + 1, topPos + BAR_Y + 1 + inner - y - part, sprite, width - 2, part);
        }
        color(1F, 1F, 1F, 1F);
        disableBlend();
        // A light line on the surface, so a dark fluid (crude oil, tar) shows how high it stands in the dark tank.
        int surface = topPos + BAR_Y + 1 + inner - height;
        drawRect(leftPos + x + 1, surface, leftPos + x + width - 1, surface + 1, 0xB0E8E8E8);
        color(1F, 1F, 1F, 1F);
        bindTexture(TEXTURE);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        if (sidesOpen) {
            fontRenderer.drawString(I18n.get("gui.ohmworks.sides"), PANEL.x + 6, PANEL.y + 8, 0x404040);
        }
        String title = container.tile.getBlockState().getBlock().getName().getString();
        text(title, (imageWidth - fontRenderer.getStringWidth(title)) / 2, 6, 0x404040);
        if (partsOpen) {
            Rectangle panel = partsPanel();
            fontRenderer.drawString(I18n.get("gui.ohmworks.parts"), panel.x + 6, panel.y + 8, 0x404040);
            drawPartBars();
        }
        // Warnings on the bottom line, clear of the upgrades; a broken machine does not run, so it does not sag either.
        int warningsEnd = container.slotSet.upgrades > 0 ? 149 : imageWidth - 8;
        if (worstPart() <= 0) {
            String text = I18n.get("gui.ohmworks.broken");
            text(text, warningsEnd - fontRenderer.getStringWidth(text), 72, 0xC02020);
        } else if (data(container.extra()) == 2) {
            text(fontRenderer.trimStringToWidth(I18n.get("gui.ohmworks.held"), warningsEnd - 8), 8, 72, 0x2050C0);
        } else if (data(container.extra()) != 0) {
            text(fontRenderer.trimStringToWidth(I18n.get("gui.ohmworks.sag"), warningsEnd - 8), 8, 72, 0xC07010);
        } else if (idleText() != null) {
            String text = idleText();
            int room = warningsEnd - 8;
            if (fontRenderer.getStringWidth(text) > room) {
                fontRenderer.drawStringSqueezed(text, 8, 72, 0x9A5A20, room);
                if (audit != null) {
                    audit.add(new java.awt.Rectangle(8, 72, room, 8));
                }
            } else {
                text(text, 8, 72, 0x9A5A20);
            }
        }
        if (container.tile instanceof mods.ohmworks.tile.TileTransferArm) {
            int head = container.extra();
            drawModeButton(mouseX, mouseY);
            text(I18n.get("gui.ohmworks.arm_moved"), 24, 50, 0x404040);
            text(String.valueOf(data(head + 2)), 24, 60, 0x404040);
            return;
        }
        if (container.tile instanceof mods.ohmworks.tile.TileSorter) {
            int head = container.extra();
            drawModeButton(mouseX, mouseY);
            centered(I18n.get("gui.ohmworks.sorter_hint"), 16);
            centered(I18n.get("gui.ohmworks.sorter_sorted", data(head + 2)), 64);
            return;
        }
        if (container.tile instanceof mods.ohmworks.tile.TileGasHolder) {
            FluidStack gas = fluid(0);
            centeredFit(24, energyTexts());
            centered(gas == null ? I18n.get("gui.ohmworks.empty") : gas.getDisplayName().getString(), 38);
            return;
        }
        if (container.tile instanceof mods.ohmworks.tile.TileSolar) {
            int head = container.extra(), dust = data(head + 3);
            String[] weathers = {"clear", "rain", "storm", "no_sky"};
            centeredFit(18, energyTexts());
            centered(I18n.get("gui.ohmworks.solar_sun", data(head + 1),
                    I18n.get("gui.ohmworks.solar_" + weathers[Math.max(0, Math.min(3, data(head + 2)))])), 30);
            centered(I18n.get("gui.ohmworks.solar_dust", dust), 42, dust >= 50 ? 0xC07010 : 0x404040);
            centered(I18n.get("gui.ohmworks.solar_output", String.format(java.util.Locale.ROOT, "%.2f", fe(data(head + 4)) / 100.0)), 54);
            return;
        }
        if (controller()) {
            controllerPanel().draw(mouseX - leftPos, mouseY - topPos);
            int head = container.extra(), firing = 0, set = 0;
            for (int r = 0; r < mods.ohmworks.tile.TileController.RULES; r++) {
                int packed = data(head + 1 + mods.ohmworks.tile.TileController.EXTRA_PER_RULE * r);
                set += mods.ohmworks.tile.TileController.sensorOf(packed) != mods.ohmworks.tile.TileController.Sensor.NONE ? 1 : 0;
                firing += mods.ohmworks.tile.TileController.firingOf(packed) ? 1 : 0;
            }
            centeredFit(20, energyTexts());
            centered(I18n.get("gui.ohmworks.ctrl.status", set, firing), 34);
            centered(I18n.get("gui.ohmworks.ctrl.side_hint"), 50, 0x707070);
            return;
        }
        if (container.tile instanceof mods.ohmworks.tile.TileConveyorDrive) {
            int head = container.extra();
            centeredFit(24, energyTexts());
            centered(rateText(), 36);
            centered(I18n.get(data(head + 2) == 1 ? "gui.ohmworks.drive_belts" : "gui.ohmworks.drive_stopped",
                    data(head + 1), mods.ohmworks.tile.TileConveyorDrive.REACH), 48);
            return;
        }
        if (container.tile instanceof mods.ohmworks.tile.TileTower) {
            int head = container.extra();
            boolean on = data(head + 1) == 1;
            centered(on ? I18n.get("gui.ohmworks.tower_on") : I18n.get("gui.ohmworks.tower_charging",
                    (int) ((long) data(ContainerMachine.ENERGY) * 100 / mods.ohmworks.tile.TileTower.START)), 16);
            centeredFit(26, energyTexts());
            centered(I18n.get("gui.ohmworks.tower_counts", data(head + 2), data(head + 3)), 36);
            centered(rateText(), 46);
            if (data(head + 4) > 0) {
                centered(I18n.get("gui.ohmworks.tower_linked", data(head + 4)), 56);
            }
            return;
        }
        if (container.tile instanceof mods.ohmworks.tile.TileDispatcher) {
            drawControl(mouseX, mouseY);
            int head = container.extra();
            centered(I18n.get("gui.ohmworks.grid_flow", fe(data(head + 4)), fe(data(head + 5))), 16);
            centeredFit(26, energyTexts());
            centered(I18n.get("gui.ohmworks.grid_counts", data(head + 1), data(head + 2), data(head + 3)), 36);
            return;
        }
        if (container.tile instanceof mods.ohmworks.tile.TileProcessor.Photolithograph) {
            int head = container.extra();
            int chance = data(head + 2);
            String dust = I18n.get("gui.ohmworks.cleanroom_dust", data(head + 1), chance);
            centered(dust, 18, chance < 75 ? 0xC02020 : chance < 88 ? 0xC07010 : 0x404040);
        }
        if (container.tile instanceof mods.ohmworks.tile.TileDerrick) {
            int head = container.extra();
            centeredFit(16, energyTexts());
            int bore = data(head + 1), depth = data(head + 2), left = data(head + 3);
            if (left < 0) {
                centered(I18n.get("gui.ohmworks.derrick_no_field"), 28);
            } else if (bore < depth) {
                centered(I18n.get("gui.ohmworks.derrick_drilling", bore, depth), 28);
            } else {
                centered(rateText(), 28);
                centered(I18n.get("gui.ohmworks.derrick_left", left), 40);
            }
            return;
        }
        if (container.tile instanceof mods.ohmworks.tile.TileQuarry) {
            int head = container.extra(), state = data(head + 1);
            if (state == 0) {
                left(I18n.get("gui.ohmworks.quarry_no_markers"), 24);
                left(I18n.get("gui.ohmworks.quarry_hint"), 36);
            } else {
                left(I18n.get(state == 2 ? "gui.ohmworks.quarry_done" : "gui.ohmworks.quarry_layer", data(head + 2)), 24);
                left(I18n.get("gui.ohmworks.quarry_mined", data(head + 3)), 36);
            }
            return;
        }
        if (container.tile instanceof mods.ohmworks.tile.TileOreDrill) {
            int head = container.extra();
            int bore = data(head + 1), depth = data(head + 2), left = data(head + 3);
            if (left < 0) {
                left(I18n.get("gui.ohmworks.ore_drill_no_deposit"), 24);
            } else if (bore < depth) {
                left(I18n.get("gui.ohmworks.ore_drill_drilling", bore, depth), 24);
            } else {
                left(I18n.get("gui.ohmworks.ore_drill_brought", data(head + 5)), 24);
                left(left > 0 ? I18n.get("gui.ohmworks.ore_drill_left", left)
                        : I18n.get("gui.ohmworks.ore_drill_spent"), 36);
            }
            return;
        }
        if (container.tile instanceof mods.ohmworks.tile.TileRemediation) {
            int head = container.extra();
            centeredFit(20, energyTexts()); // the sorbent slot sits in the middle, below these
            if (worstPart() <= 0) { // broken: its mark takes the middle; what it did goes below the slot
                centered(I18n.get("gui.ohmworks.remediation_cleaned", data(head + 1)), 63);
                return;
            }
            centered(I18n.get("gui.ohmworks.remediation_cleaned", data(head + 1)), 32);
            if (data(head + 2) >= 0) {
                centered(I18n.get("gui.ohmworks.remediation_left", data(head + 2)), 63);
            }
            return;
        }
        if (container.tile instanceof mods.ohmworks.tile.TileDam) {
            int head = container.extra();
            centeredFit(20, energyTexts());
            centered(rateText(), 32);
            centered(I18n.get("gui.ohmworks.dam_water", data(head + 1)), 44);
            centered(I18n.get("gui.ohmworks.dam_turbines", data(head + 2), mods.ohmworks.tile.TileDam.TURBINES), 56);
            return;
        }
        if (container.tile instanceof mods.ohmworks.tile.TileRiver) {
            int head = container.extra();
            centeredFit(20, energyTexts());
            centered(rateText(), 32);
            centered(I18n.get("gui.ohmworks.river_flow", data(head + 1)), 44);
            if (data(head + 2) > 1) {
                centered(I18n.get("gui.ohmworks.river_shared", data(head + 2)), 56);
            }
            return;
        }
        if (container.tile instanceof mods.ohmworks.tile.TileCooler) {
            int head = container.extra();
            centered(I18n.get("gui.ohmworks.cooler_targets", data(head + 1), data(head + 2)), 24);
            centered(data(head + 3) == 1 ? rateText() : I18n.get(data(head + 1) + data(head + 2) == 0
                    ? "gui.ohmworks.cooler_idle" : "gui.ohmworks.cooler_dry"), 36);
            return;
        }
        if (container.tile instanceof mods.ohmworks.tile.TileSubstation) {
            int head = container.extra();
            centeredFit(16, energyTexts());
            centered(rateText(), 26);
            int share = data(head + 2);
            boolean tripped = data(head + 3) == 1;
            int color = tripped || share < 100 ? 0xC02020 : data(head + 1) > mods.ohmworks.tile.TileSubstation.DERATE * 10 - 150 ? 0xC07010 : 0x404040;
            int wet = data(head + 4), cold = data(head + 5);
            String temp = cold > 0 ? I18n.get("gui.ohmworks.substation_temp_cold", data(head + 1) / 10, cold)
                    : wet > 0 ? I18n.get("gui.ohmworks.substation_temp_wet", data(head + 1) / 10, wet)
                    : I18n.get("gui.ohmworks.substation_temp", data(head + 1) / 10);
            centered(temp, 36, color);
            if (tripped) {
                centered(I18n.get("gui.ohmworks.substation_tripped", mods.ohmworks.tile.TileSubstation.RESET), 46);
            } else if (share < 100) {
                centered(I18n.get("gui.ohmworks.substation_derated", share), 46);
            }
            return;
        }
        if (container.slotSet.inputs == 0) {
            centeredFit(24, energyTexts());
            if (container.slotSet.charging == 0) {
                centered(rateText(), 36);
            }
        }
    }

    private int leftY;

    /** Lines in the space between the energy bar and a grid of slots, wrapped to fit, from the top down. */
    private void left(String text, int y) {
        int to = imageWidth - 8;
        for (java.awt.Rectangle box : boxes()) {
            if (box.x > 26) {
                to = Math.min(to, box.x - 2);
            }
        }
        if (y == 24) {
            leftY = 22;
        }
        for (String line : fontRenderer.listFormattedStringToWidth(text, to - 26)) {
            text(line, 26, leftY, 0x404040);
            leftY += 10;
        }
        leftY += 2;
    }

    private void centered(String text, int y) {
        centered(text, y, 0x404040);
    }

    /** The first of these that fits the gap on this line, centred in it; the last if none does. */
    private void centeredFit(int y, String... options) {
        int[] gap = gap(y);
        for (String option : options) {
            if (fontRenderer.getStringWidth(option) <= gap[1] - gap[0]) {
                centered(option, y);
                return;
            }
        }
        centered(options[options.length - 1], y);
    }

    /** What text keeps clear of: the layout's boxes, less a progress mark the window does not draw. */
    private java.util.List<java.awt.Rectangle> boxes() {
        java.util.List<java.awt.Rectangle> boxes = container.layout.boxes();
        if (container.tile instanceof mods.ohmworks.tile.TileRemediation) {
            boxes.remove(container.layout.mark);
        }
        return boxes;
    }

    /** From where to where a line of text at this height is clear of slots and tanks. */
    private int[] gap(int y) {
        int from = 8, to = imageWidth - 8;
        for (java.awt.Rectangle box : boxes()) {
            if (box.y < y + 9 && box.y + box.height > y - 1) {
                if (box.x + box.width / 2 < imageWidth / 2) {
                    from = Math.max(from, box.x + box.width + 2);
                } else {
                    to = Math.min(to, box.x - 2);
                }
            }
        }
        return new int[] {from, to};
    }

    /** Centred in the window, or in the gap the slots and tanks leave on this line when they are in the way. */
    private void centered(String text, int y, int color) {
        int width = fontRenderer.getStringWidth(text), from = 8, to = imageWidth - 8;
        for (java.awt.Rectangle box : boxes()) {
            if (box.y < y + 9 && box.y + box.height > y - 1) {
                if (box.x + box.width / 2 < imageWidth / 2) {
                    from = Math.max(from, box.x + box.width + 2);
                } else {
                    to = Math.min(to, box.x - 2);
                }
            }
        }
        if (width > to - from) {
            // wider than the clear gap on this line: squeezed into it, or into the window if the gap is too narrow
            if (width <= imageWidth - 16 && to - from < 60) {
                text(text, (imageWidth - width) / 2, y, color);
                return;
            }
            int left = to - from >= 60 ? from : 8, room = to - from >= 60 ? to - from : imageWidth - 16;
            fontRenderer.drawStringSqueezed(text, left, y, color, room);
            if (audit != null) {
                audit.add(new java.awt.Rectangle(left, y, room, 8));
            }
            return;
        }
        int x = to - from >= width ? (from + to - width) / 2 : (imageWidth - width) / 2;
        text(text, x, y, color);
    }

    /** Text in the window; the self test reads back where each line went. */
    private void text(String text, int x, int y, int color) {
        fontRenderer.drawString(text, x, y, color);
        if (audit != null) {
            audit.add(new java.awt.Rectangle(x, y, fontRenderer.getStringWidth(text), 8));
        }
    }

    /** Set by the self test: the boxes of the text drawn since. */
    @Nullable
    public static java.util.List<java.awt.Rectangle> audit;

    /** For the self test: what in the open window's text collides with its slots or tanks, or sticks out. */
    public java.util.List<String> textProblems() {
        java.util.List<String> found = new java.util.ArrayList<>();
        java.util.List<java.awt.Rectangle> boxes = boxes();
        for (java.awt.Rectangle r : audit) {
            if (r.x < 7 || r.x + r.width > imageWidth - 7) {
                found.add("text at " + r.x + "," + r.y + " width " + r.width + " sticks out");
            }
            for (java.awt.Rectangle box : boxes) {
                if (r.intersects(box)) {
                    found.add("text at " + r.x + "," + r.y + " width " + r.width + " overlaps " + box.x + "," + box.y + " " + box.width + "x" + box.height);
                }
            }
        }
        return found;
    }
}
