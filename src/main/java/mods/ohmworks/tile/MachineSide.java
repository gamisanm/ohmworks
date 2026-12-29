package mods.ohmworks.tile;

import java.util.Locale;

import net.minecraft.core.Direction;

/** A side of a machine relative to its front, so that settings turn together with the machine. */
public enum MachineSide {
    DOWN, UP, FRONT, BACK, LEFT, RIGHT;

    /** Left and right are those of somebody looking at the front. */
    public static MachineSide of(Direction side, Direction front) {
        if (side.getAxis().isVertical()) {
            return side == Direction.UP ? UP : DOWN;
        }
        return side == front ? FRONT : side == front.getOpposite() ? BACK : side == front.getClockWise() ? LEFT : RIGHT;
    }

    public String translationKey() {
        return "side.ohmworks." + name().toLowerCase(Locale.ROOT);
    }
}
