package mods.ohmworks.client;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * A renderer that writes block-atlas quads straight into the cutout layer, as the old fast renderers did. Positions
 * are relative to the block. A renderer that also draws something see-through says so in {@link #translucent()},
 * and is called a second time with {@link #pass} 1 and the translucent layer.
 */
public abstract class FastRenderer<T extends BlockEntity> implements BlockEntityRenderer<T> {

    private Level level;
    /** 0 for the cutout layer, 1 for the translucent one. */
    protected int pass;

    @Override
    public void render(T te, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        level = te.getLevel();
        if (level == null) {
            return;
        }
        pass = 0;
        renderTileEntityFast(te, 0, 0, 0, partialTicks, -1, 1F,
                new LegacyBuffer(pose.last(), buffers.getBuffer(RenderType.cutout()), true));
        if (translucent()) {
            pass = 1;
            renderTileEntityFast(te, 0, 0, 0, partialTicks, -1, 1F,
                    new LegacyBuffer(pose.last(), buffers.getBuffer(RenderType.translucent()), true));
        }
    }

    public abstract void renderTileEntityFast(T te, double x, double y, double z, float partialTicks, int destroyStage,
                                              float partial, LegacyBuffer buffer);

    protected boolean translucent() {
        return false;
    }

    protected Level getLevel() {
        return level;
    }

    /** Sky and block light at a position, packed. */
    static int light(Level level, BlockPos pos) {
        return LevelRenderer.getLightColor(level, pos);
    }

    /** A sprite of the block atlas by its name, such as {@code ohmworks:block/shaft}. */
    static TextureAtlasSprite atlas(String name) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(new ResourceLocation(name));
    }

    /** One of our block sprites, such as {@code shape/steel}. */
    static TextureAtlasSprite sprite(String name) {
        return atlas("ohmworks:block/" + name);
    }
}
