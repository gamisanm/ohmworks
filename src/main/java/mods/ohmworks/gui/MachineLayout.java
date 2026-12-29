package mods.ohmworks.gui;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

import mods.ohmworks.tile.Slots;
import mods.ohmworks.tile.Tanks;

/**
 * Where a machine window puts its slots, tanks and progress mark; the container and the screen share it. The usual
 * places are kept while nothing in them collides. A machine with many slots and tanks gets a packed row instead:
 * input tanks, input slots, the mark, output slots, output tanks, spread over the width, the tanks narrowed if need be.
 */
public final class MachineLayout {

    public static final int BAR_X = 8, BAR_Y = 17, BAR_WIDTH = 12, BAR_HEIGHT = 54;
    private static final int TANK_X = 129, INNER_LEFT = 7, INNER_RIGHT = 169, UPGRADE_X = 152;

    /** Machine slots in container order: inputs, outputs, upgrades, charging, circuit. */
    public final int[] slotX, slotY;
    public final int[] tankX;
    public final int tankWidth;
    /** The progress mark: an arrow when there are one to three outputs, else a flame, or none without inputs. */
    public final Rectangle mark;
    public final boolean arrow;
    public final boolean packed;
    /** Ghost slots of a filter, which the screen frames and text keeps clear of. */
    public final int[] filterX, filterY;

    private MachineLayout(int[] slotX, int[] slotY, int[] tankX, int tankWidth, Rectangle mark, boolean arrow, boolean packed) {
        this(slotX, slotY, tankX, tankWidth, mark, arrow, packed, new int[0], new int[0]);
    }

    private MachineLayout(int[] slotX, int[] slotY, int[] tankX, int tankWidth, Rectangle mark, boolean arrow, boolean packed,
                          int[] filterX, int[] filterY) {
        this.filterX = filterX;
        this.filterY = filterY;
        this.slotX = slotX;
        this.slotY = slotY;
        this.tankX = tankX;
        this.tankWidth = tankWidth;
        this.mark = mark;
        this.arrow = arrow;
        this.packed = packed;
    }

    /** The same with a filter's ghost slots. */
    public MachineLayout withFilter(int[] x, int[] y) {
        return new MachineLayout(slotX, slotY, tankX, tankWidth, mark, arrow, packed, x, y);
    }

    public static MachineLayout of(Slots slots, Tanks tanks) {
        boolean tanksOnly = slots.inputs == 0 && slots.outputs == 0 && tanks.outputs > 0;
        MachineLayout usual = usual(slots, tanks);
        return !tanksOnly && usual.problem(slots) == null ? usual : packed(slots, tanks);
    }

    /** The places machines always had. */
    private static MachineLayout usual(Slots slots, Tanks tanks) {
        int[] x = new int[slots.total()], y = new int[slots.total()];
        int slot = 0;
        if (slots.inputs > 3) { // many inputs: two columns, up to three rows
            int rows = (slots.inputs + 1) / 2;
            for (int i = 0; i < slots.inputs; i++, slot++) {
                x[slot] = 38 + 18 * (i % 2);
                y[slot] = 35 - 9 * (rows - 1) + 18 * (i / 2);
            }
        } else {
            for (int i = 0; i < slots.inputs; i++, slot++) {
                x[slot] = slots.outputs > 0 ? 56 - 20 * (slots.inputs - 1 - i) : 80;
                y[slot] = slots.outputs > 0 ? 35 : 44;
            }
        }
        slot = outputs(slots, x, y, slot, 106, 130);
        slot = rest(slots, x, y, slot, 56);
        int[] tx = new int[tanks.size()];
        for (int i = 0; i < tx.length; i++) {
            if (tanks.outputs == 0) {
                // by the upgrades if there are any, else at the right edge, leaving the text room
                tx[i] = (slots.upgrades > 0 ? TANK_X : INNER_RIGHT - 1 - BAR_WIDTH) - 14 * (tanks.inputs - 1 - i);
            } else {
                tx[i] = tanks.isInput(i) ? 38 - 14 * (tanks.inputs - 1 - i) : 125 + 13 * (i - tanks.inputs);
            }
        }
        boolean arrow = slots.outputs > 0 && slots.outputs <= 3;
        Rectangle mark = arrow ? new Rectangle(77, 35, 24, 16) : slots.inputs > 0 ? new Rectangle(81, 26, 14, 14) : null;
        return new MachineLayout(x, y, tx, BAR_WIDTH, mark, arrow, false);
    }

    /** Output slots: a column of up to three, else a grid; {@code gridRight} is the x of the grid's right column. */
    private static int outputs(Slots slots, int[] x, int[] y, int slot, int columnX, int gridRight) {
        int columns = slots.outputs == 4 ? 2 : 3, rows = (slots.outputs + columns - 1) / columns;
        for (int i = 0; i < slots.outputs; i++, slot++) {
            if (slots.outputs > 3) { // a store, as a quarry has
                x[slot] = gridRight - 18 * (columns - 1 - i % columns);
                y[slot] = 35 - 9 * (rows - 1) + 18 * (i / columns);
            } else {
                x[slot] = columnX;
                y[slot] = 35 - 9 * (slots.outputs - 1) + 18 * i;
            }
        }
        return slot;
    }

    private static int rest(Slots slots, int[] x, int[] y, int slot, int circuitX) {
        for (int i = 0; i < slots.upgrades; i++, slot++) {
            x[slot] = UPGRADE_X;
            y[slot] = 8 + 18 * i;
        }
        for (int i = 0; i < slots.charging; i++, slot++) {
            x[slot] = 80;
            y[slot] = 48;
        }
        for (int i = 0; i < slots.circuit; i++, slot++) {
            x[slot] = circuitX;
            y[slot] = 55; // clear of the line of warnings at the bottom
        }
        return slot;
    }

    /** A row of groups spread over the free width. */
    private static MachineLayout packed(Slots slots, Tanks tanks) {
        int left = BAR_X + BAR_WIDTH + 3, right = slots.upgrades > 0 ? UPGRADE_X - 2 : INNER_RIGHT - 1;
        boolean arrow = slots.outputs > 0 && slots.outputs <= 3;
        int inColumns = slots.inputs > 3 ? 2 : slots.inputs;
        int inWidth = 18 * inColumns;
        int outColumns = slots.outputs > 3 ? (slots.outputs == 4 ? 2 : 3) : Math.min(1, slots.outputs);
        int outWidth = 18 * outColumns;
        int markWidth = arrow ? 24 : slots.inputs > 0 ? 14 : 0;
        MachineLayout best = null;
        for (int width : new int[] {BAR_WIDTH, 10, 8}) {
            int pitch = width + 1;
            int inTanks = tanks.inputs > 0 ? pitch * tanks.inputs - 1 : 0;
            int outTanks = tanks.outputs > 0 ? pitch * tanks.outputs - 1 : 0;
            int from = left + (inTanks > 0 ? inTanks + 3 : 0), to = right - (outTanks > 0 ? outTanks + 3 : 0);
            int[] parts = {inWidth, markWidth, outWidth};
            int used = 0, groups = 0;
            for (int part : parts) {
                used += part;
                groups += part > 0 ? 1 : 0;
            }
            int gap = groups > 1 ? (to - from - used) / (groups + 1) : 0;
            if (to - from < used + 2 * Math.max(0, groups - 1) && width > 8) {
                continue; // narrower tanks, then
            }
            gap = Math.max(2, Math.min(gap, 10));
            int x = from + (to - from - used - gap * Math.max(0, groups - 1)) / 2;
            int[] start = new int[5];
            start[0] = left;
            start[4] = right - outTanks;
            for (int i = 0; i < parts.length; i++) {
                start[i + 1] = x;
                if (parts[i] > 0) {
                    x += parts[i] + gap;
                }
            }
            int[] sx = new int[slots.total()], sy = new int[slots.total()];
            int slot = 0;
            int rows = (slots.inputs + inColumns - 1) / Math.max(1, inColumns);
            for (int i = 0; i < slots.inputs; i++, slot++) {
                sx[slot] = start[1] + 1 + 18 * (i % inColumns);
                sy[slot] = 35 - 9 * (rows - 1) + 18 * (i / inColumns);
            }
            slot = outputs(slots, sx, sy, slot, start[3] + 1, start[3] + 1 + 18 * (outColumns - 1));
            int circuitX = slots.inputs > 0 ? sx[slots.inputs - 1] : 56;
            slot = rest(slots, sx, sy, slot, circuitX);
            if (slots.circuit > 0 && slots.inputs > 0) { // under the inputs, clear of a grid
                sy[slots.circuitSlot()] = Math.max(55, sy[slots.inputs - 1] + 19);
            }
            int[] tx = new int[tanks.size()];
            for (int i = 0; i < tx.length; i++) {
                tx[i] = tanks.isInput(i) ? start[0] + pitch * i : start[4] + pitch * (i - tanks.inputs);
            }
            Rectangle mark = markWidth == 0 ? null
                    : arrow ? new Rectangle(start[2], 35, 24, 16) : new Rectangle(start[2], 26, 14, 14);
            best = new MachineLayout(sx, sy, tx, width, mark, arrow, true);
            if (best.problem(slots) == null) {
                return best;
            }
        }
        return best;
    }

    /** What collides or sticks out of the window, or null when all is clear; for the self test as well. */
    public String problem(Slots slots) {
        List<Rectangle> boxes = new ArrayList<>();
        List<String> names = new ArrayList<>();
        boxes.add(new Rectangle(BAR_X, BAR_Y, BAR_WIDTH, BAR_HEIGHT));
        names.add("energy bar");
        for (int i = 0; i < tankX.length; i++) {
            boxes.add(new Rectangle(tankX[i], BAR_Y, tankWidth, BAR_HEIGHT));
            names.add("tank " + i);
        }
        for (int i = 0; i < slotX.length; i++) {
            boxes.add(new Rectangle(slotX[i] - 1, slotY[i] - 1, 18, 18));
            names.add("slot " + i);
        }
        for (int i = 0; i < filterX.length; i++) {
            boxes.add(new Rectangle(filterX[i] - 1, filterY[i] - 1, 18, 18));
            names.add("filter " + i);
        }
        if (mark != null) {
            boxes.add(mark);
            names.add("mark");
        }
        for (int i = 0; i < boxes.size(); i++) {
            Rectangle a = boxes.get(i);
            if (a.x < INNER_LEFT || a.x + a.width > INNER_RIGHT || a.y < 7 || a.y + a.height > 82) {
                return names.get(i) + " outside the window";
            }
            for (int j = i + 1; j < boxes.size(); j++) {
                if (a.intersects(boxes.get(j))) {
                    return names.get(i) + " overlaps " + names.get(j);
                }
            }
        }
        return null;
    }

    /** Everything drawn in the machine area, for text to keep clear of. */
    public List<Rectangle> boxes() {
        List<Rectangle> boxes = new ArrayList<>();
        boxes.add(new Rectangle(BAR_X, BAR_Y, BAR_WIDTH, BAR_HEIGHT));
        for (int x : tankX) {
            boxes.add(new Rectangle(x, BAR_Y, tankWidth, BAR_HEIGHT));
        }
        for (int i = 0; i < slotX.length; i++) {
            boxes.add(new Rectangle(slotX[i] - 1, slotY[i] - 1, 18, 18));
        }
        for (int i = 0; i < filterX.length; i++) {
            boxes.add(new Rectangle(filterX[i] - 1, filterY[i] - 1, 18, 18));
        }
        if (mark != null) {
            boxes.add(mark);
        }
        return boxes;
    }
}
