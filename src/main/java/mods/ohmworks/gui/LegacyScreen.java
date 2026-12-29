package mods.ohmworks.gui;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * A container screen drawn the 1.12 way: drawTexturedModalRect from the bound texture, drawRect, drawHoveringText
 * and a fontRenderer, all on top of the frame's GuiGraphics. The mod's screens extend this and keep their code.
 */
public abstract class LegacyScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {

    /** Valid while a frame is drawn. */
    protected GuiGraphics g;
    protected LegacyFont fontRenderer;
    private ResourceLocation texture;

    protected LegacyScreen(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
        fontRenderer = new LegacyFont(font);
    }

    private void begin(GuiGraphics graphics) {
        g = graphics;
        if (fontRenderer == null) {
            fontRenderer = new LegacyFont(font);
        }
        fontRenderer.use(graphics);
    }

    // ------------------------------------------------------------------ the 1.12 entry points

    @Override
    public final void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        begin(graphics);
        drawScreen(mouseX, mouseY, partialTicks);
    }

    /** As GuiScreen.drawScreen: call drawDefaultBackground, superRender and renderHoveredToolTip in it. */
    protected void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        superRender(mouseX, mouseY, partialTicks);
        renderHoveredToolTip(mouseX, mouseY);
    }

    protected void drawDefaultBackground() {
        renderBackground(g);
    }

    protected void superRender(int mouseX, int mouseY, float partialTicks) {
        super.render(g, mouseX, mouseY, partialTicks);
        begin(g);
    }

    protected void renderHoveredToolTip(int mouseX, int mouseY) {
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected final void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        begin(graphics);
        drawGuiContainerBackgroundLayer(partialTicks, mouseX, mouseY);
    }

    @Override
    protected final void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        begin(graphics);
        drawGuiContainerForegroundLayer(mouseX, mouseY);
    }

    protected abstract void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY);

    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {}

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return mouseClicked((int) Math.floor(mouseX), (int) Math.floor(mouseY), button);
    }

    /** As GuiScreen.mouseClicked; return what superMouseClicked gives, or true when the click was taken. */
    protected boolean mouseClicked(int mouseX, int mouseY, int button) {
        return superMouseClicked(mouseX, mouseY, button);
    }

    protected boolean superMouseClicked(int mouseX, int mouseY, int button) {
        return super.mouseClicked(mouseX, mouseY, button);
    }

    // ------------------------------------------------------------------ the 1.12 drawing helpers

    protected void bindTexture(ResourceLocation location) {
        texture = location;
    }

    protected void drawTexturedModalRect(int x, int y, int u, int v, int width, int height) {
        g.blit(texture, x, y, u, v, width, height);
    }

    protected void drawTexturedModalRect(int x, int y, TextureAtlasSprite sprite, int width, int height) {
        g.blit(x, y, 0, width, height, sprite);
    }

    protected void drawRect(int left, int top, int right, int bottom, int color) {
        g.fill(left, top, right, bottom, color);
    }

    protected void color(float r, float gr, float b, float a) {
        g.setColor(r, gr, b, a);
    }

    protected void enableBlend() {
        RenderSystem.enableBlend();
    }

    protected void disableBlend() {
        RenderSystem.disableBlend();
    }

    protected void drawHoveringText(List<String> lines, int x, int y) {
        List<Component> text = new ArrayList<>();
        for (String line : lines) {
            text.add(Component.literal(line));
        }
        g.renderComponentTooltip(font, text, x, y);
    }

    protected void drawHoveringText(String line, int x, int y) {
        drawHoveringText(List.of(line), x, y);
    }

    protected boolean isPointInRegion(int x, int y, int width, int height, int mouseX, int mouseY) {
        return isHovering(x, y, width, height, mouseX, mouseY);
    }

    protected static boolean isShiftKeyDown() {
        return Screen.hasShiftDown();
    }

    /** Sends a button click to the menu on the server (clickMenuButton). */
    protected void sendButton(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    protected void playClick() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1F));
        }
    }
}
