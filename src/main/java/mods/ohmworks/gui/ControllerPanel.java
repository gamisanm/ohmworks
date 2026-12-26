package mods.ohmworks.gui;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntUnaryOperator;

import mods.ohmworks.tile.MachineSide;
import mods.ohmworks.tile.TileController;
import mods.ohmworks.tile.TileController.Sensor;
import mods.ohmworks.tile.TileEnergy;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.TextFormatting;

/**
 * The controller's rules, right of its window: "If [sensor] [side] / [&gt;] [number] now X / then [action] [side]".
 * Each box is a button: left click steps forward, right click back, Shift takes the big step on numbers. Drawn and
 * hit in the window's coordinates.
 */
final class ControllerPanel {

    static final Rectangle AREA = new Rectangle(174, 4, 124, 162);
    private static final int TOP = 16, RULE = 36, LINE = 12, BOX = 11;
    /** Boxes: field, line, x, width. */
    private static final int[][] BOXES = {
            {TileController.SENSOR, 0, 28, 52}, {TileController.SENSOR_SIDE, 0, 84, 34},
            {TileController.COMPARE, 1, 6, 14}, {TileController.VALUE, 1, 22, 36},
            {TileController.ACTION, 2, 28, 52}, {TileController.ACTION_SIDE, 2, 84, 34}};

    private final FontRenderer font;
    private final IntUnaryOperator data;
    private final int head;

    ControllerPanel(FontRenderer font, IntUnaryOperator data, int head) {
        this.font = font;
        this.data = data;
        this.head = head;
    }

    private int packed(int rule) {
        return data.applyAsInt(head + 1 + TileController.EXTRA_PER_RULE * rule);
    }

    private int value(int rule) {
        return data.applyAsInt(head + 2 + TileController.EXTRA_PER_RULE * rule);
    }

    private int reading(int rule) {
        return data.applyAsInt(head + 3 + TileController.EXTRA_PER_RULE * rule);
    }

    private static Rectangle box(int rule, int[] b) {
        return new Rectangle(AREA.x + b[2], AREA.y + TOP + RULE * rule + LINE * b[1], b[3], BOX);
    }

    /** The rule and box under the mouse, as {rule, field}, or null. */
    private static int[] at(int x, int y) {
        for (int rule = 0; rule < TileController.RULES; rule++) {
            for (int[] b : BOXES) {
                if (box(rule, b).contains(x, y)) {
                    return new int[] {rule, b[0]};
                }
            }
        }
        return null;
    }

    /** The button a click sends, or -1: big steps on the number with Shift, back with the right button. */
    static int button(int x, int y, int mouseButton, boolean shift) {
        int[] hit = at(x, y);
        if (hit == null || mouseButton > 1) {
            return -1;
        }
        int field = hit[1] == TileController.VALUE && shift ? TileController.VALUE_BIG : hit[1];
        return TileEnergy.FIRST_BUTTON + hit[0] * 16 + field * 2 + mouseButton;
    }

    private static String side(MachineSide side) {
        return I18n.format("gui.ohmworks.ctrl.side." + side.name().toLowerCase(Locale.ROOT));
    }

    private static String sensor(Sensor sensor) {
        return I18n.format("gui.ohmworks.ctrl.sensor." + sensor.name().toLowerCase(Locale.ROOT));
    }

    private static String number(Sensor sensor, int n) {
        if (sensor == Sensor.NONE || n < 0) {
            return "\u2014";
        }
        if (sensor.max == 1) {
            return I18n.format(n > 0 ? "gui.ohmworks.ctrl.yes" : "gui.ohmworks.ctrl.no");
        }
        return sensor.percent() ? n + "%" : String.valueOf(n);
    }

    private String label(int rule, int field) {
        int packed = packed(rule);
        Sensor sensor = TileController.sensorOf(packed);
        switch (field) {
            case TileController.SENSOR:
                return sensor(sensor);
            case TileController.SENSOR_SIDE:
                return sensor == Sensor.DAYLIGHT ? "\u2014" : side(TileController.sensorSideOf(packed));
            case TileController.COMPARE:
                return sensor.max == 1 ? "=" : TileController.aboveOf(packed) ? ">" : "<";
            case TileController.VALUE:
                // A yes/no rule reads "above 0" as yes and "below 1" as no.
                return sensor.max == 1 ? number(sensor, TileController.aboveOf(packed) ? 1 : 0) : number(sensor, value(rule));
            case TileController.ACTION:
                return I18n.format("gui.ohmworks.ctrl.action." + TileController.actionOf(packed).name().toLowerCase(Locale.ROOT));
            case TileController.ACTION_SIDE:
                return side(TileController.actionSideOf(packed));
            default:
                return "";
        }
    }

    void draw(int mouseX, int mouseY) {
        Rectangle c = AREA;
        Gui.drawRect(c.x, c.y, c.x + c.width, c.y + c.height, 0xFF000000);
        Gui.drawRect(c.x + 1, c.y + 1, c.x + c.width - 1, c.y + c.height - 1, 0xFFFFFFFF);
        Gui.drawRect(c.x + 2, c.y + 2, c.x + c.width - 1, c.y + c.height - 1, 0xFF555555);
        Gui.drawRect(c.x + 2, c.y + 2, c.x + c.width - 2, c.y + c.height - 2, 0xFFC6C6C6);
        font.drawString(I18n.format("gui.ohmworks.ctrl.title"), c.x + 6, c.y + 6, 0x404040);
        int[] hover = at(mouseX, mouseY);
        for (int rule = 0; rule < TileController.RULES; rule++) {
            int top = c.y + TOP + RULE * rule;
            boolean off = TileController.sensorOf(packed(rule)) == Sensor.NONE;
            if (rule > 0) {
                Gui.drawRect(c.x + 4, top - 2, c.x + c.width - 4, top - 1, 0xFF9A9A9A);
            }
            font.drawString(fit(I18n.format("gui.ohmworks.ctrl.if"), 21), c.x + 6, top + 2, 0x404040);
            font.drawString(fit(I18n.format("gui.ohmworks.ctrl.then"), 21), c.x + 6, top + 2 * LINE + 2, off ? 0x909090 : 0x404040);
            for (int[] b : BOXES) {
                Rectangle r = box(rule, b);
                boolean lit = hover != null && hover[0] == rule && hover[1] == b[0];
                boolean dim = off && b[0] != TileController.SENSOR;
                Gui.drawRect(r.x, r.y, r.x + r.width, r.y + r.height, 0xFF373737);
                Gui.drawRect(r.x + 1, r.y + 1, r.x + r.width - 1, r.y + r.height - 1,
                        lit ? 0xFFA8B8E0 : dim ? 0xFFA0A0A0 : 0xFF8B8B8B);
                String text = fit(label(rule, b[0]), r.width - 3);
                font.drawString(text, r.x + (r.width - font.getStringWidth(text)) / 2 + 1, r.y + 2, dim ? 0xD8D8D8 : 0xFFFFFF);
            }
            if (!off) {
                int packed = packed(rule);
                String now = fit(I18n.format("gui.ohmworks.ctrl.now", number(TileController.sensorOf(packed), reading(rule))), 44);
                font.drawString(now, c.x + 62, top + LINE + 2, 0x404040);
                // The lamp: lit while the rule holds.
                int lx = c.x + c.width - 12, ly = top + LINE + 2;
                Gui.drawRect(lx, ly, lx + 7, ly + 7, 0xFF202020);
                Gui.drawRect(lx + 1, ly + 1, lx + 6, ly + 6, TileController.firingOf(packed) ? 0xFF40D040 : 0xFF3A4A3A);
            }
        }
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    private String fit(String text, int width) {
        return font.trimStringToWidth(text, width);
    }

    List<String> tooltip(int mouseX, int mouseY) {
        int[] hit = at(mouseX, mouseY);
        List<String> lines = new ArrayList<>();
        if (hit == null) {
            return lines;
        }
        lines.add(I18n.format("gui.ohmworks.ctrl.field" + hit[1]));
        if (hit[1] == TileController.SENSOR) {
            lines.add(TextFormatting.GRAY + I18n.format("gui.ohmworks.ctrl.sensor."
                    + TileController.sensorOf(packed(hit[0])).name().toLowerCase(Locale.ROOT) + ".hint"));
        }
        lines.add(TextFormatting.DARK_GRAY + I18n.format(hit[1] == TileController.VALUE
                ? "gui.ohmworks.ctrl.hint_value" : "gui.ohmworks.ctrl.hint"));
        return lines;
    }
}
