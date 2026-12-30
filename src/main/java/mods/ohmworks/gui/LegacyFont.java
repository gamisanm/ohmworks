package mods.ohmworks.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/**
 * The 1.12 way of drawing text and boxes (drawString, getStringWidth, drawRect...), on top of the GuiGraphics of
 * the frame being drawn. Lets the mod's screens keep their layout code as it was.
 */
public final class LegacyFont {

    public static final int FONT_HEIGHT = 9;

    private final Font font;
    GuiGraphics g;

    public LegacyFont(Font font) {
        this.font = font;
    }

    public Font font() {
        return font;
    }

    /** The GuiGraphics this frame draws with; set by the screen before it draws. */
    public void use(GuiGraphics graphics) {
        g = graphics;
    }

    public int drawString(String text, int x, int y, int color) {
        return g.drawString(font, text, x, y, color, false);
    }

    /** Text squeezed sideways to {@code width} pixels, for a line that would not fit otherwise. */
    public void drawStringSqueezed(String text, int x, int y, int color, int width) {
        float scale = Math.min(1F, width / (float) Math.max(1, font.width(text)));
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, 1F, 1F);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    public int drawStringWithShadow(String text, float x, float y, int color) {
        return g.drawString(font, text, (int) x, (int) y, color, true);
    }

    public int getStringWidth(String text) {
        return font.width(text);
    }

    public String trimStringToWidth(String text, int width) {
        return font.plainSubstrByWidth(text, width);
    }

    public List<String> listFormattedStringToWidth(String text, int width) {
        List<String> lines = new ArrayList<>();
        font.getSplitter().splitLines(text, width, Style.EMPTY).forEach(line -> lines.add(line.getString()));
        return lines;
    }

    public void drawSplitString(String text, int x, int y, int width, int color) {
        g.drawWordWrap(font, Component.literal(text), x, y, width, color);
    }

    public void drawRect(int left, int top, int right, int bottom, int color) {
        g.fill(left, top, right, bottom, color);
    }
}
