package mods.ohmworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import mods.ohmworks.tile.TileTankValve;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidStack;
import org.joml.Matrix4f;

/**
 * The contents of a tank farm tank, drawn by the valve that keeps them: a block of fluid inside the walls up to its
 * level, one tile of the fluid's texture per block. Seen from the top, or through a glass roof or wall if one day
 * there is one; the walls hide it otherwise, which is as a steel tank is.
 */
public class TankRenderer implements BlockEntityRenderer<TileTankValve> {

    private static final float INSET = 0.002F;

    @Override
    public void render(TileTankValve valve, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!valve.isMaster() || valve.getMin() == null) {
            return;
        }
        FluidStack fluid = valve.getStore().getFluid();
        int capacity = valve.getStore().getCapacity();
        if (fluid.isEmpty() || capacity <= 0) {
            return;
        }
        BlockPos base = valve.getBlockPos();
        BlockPos lo = valve.getMin().offset(1, 1, 1);
        BlockPos hi = valve.getMax(); // exclusive
        int inner = hi.getY() - lo.getY();
        float level = inner * Math.min(1F, fluid.getAmount() / (float) capacity);
        if (level <= 0.01F) {
            return;
        }
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(fluid.getFluid());
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ext.getStillTexture(fluid));
        int tint = ext.getTintColor(fluid);
        // lit as the air over the roof: inside a closed tank it is always dark
        int light2 = LevelRenderer.getLightColor(valve.getLevel(), new BlockPos((lo.getX() + hi.getX()) / 2, hi.getY() + 1, (lo.getZ() + hi.getZ()) / 2));
        VertexConsumer out = buffers.getBuffer(RenderType.translucent());
        pose.pushPose();
        pose.translate(lo.getX() - base.getX(), lo.getY() - base.getY(), lo.getZ() - base.getZ());
        Matrix4f m = pose.last().pose();
        int w = hi.getX() - lo.getX(), d = hi.getZ() - lo.getZ();
        float top = level - INSET;
        for (int x = 0; x < w; x++) { // the surface
            for (int z = 0; z < d; z++) {
                quad(out, m, sprite, tint, light2, x, top, z, x, top, z + 1, x + 1, top, z + 1, x + 1, top, z, 0, 1, 0, 1);
            }
        }
        for (int y = 0; y < Math.ceil(level); y++) { // the sides, seen from inside the walls
            float y0 = y, y1 = Math.min(level, y + 1) - INSET, v1 = y1 - y0;
            for (int x = 0; x < w; x++) {
                quad(out, m, sprite, tint, light2, x, y0, INSET, x + 1, y0, INSET, x + 1, y1, INSET, x, y1, INSET, 0, 1, 0, v1);
                quad(out, m, sprite, tint, light2, x + 1, y0, d - INSET, x, y0, d - INSET, x, y1, d - INSET, x + 1, y1, d - INSET, 0, 1, 0, v1);
            }
            for (int z = 0; z < d; z++) {
                quad(out, m, sprite, tint, light2, INSET, y0, z + 1, INSET, y0, z, INSET, y1, z, INSET, y1, z + 1, 0, 1, 0, v1);
                quad(out, m, sprite, tint, light2, w - INSET, y0, z, w - INSET, y0, z + 1, w - INSET, y1, z + 1, w - INSET, y1, z, 0, 1, 0, v1);
            }
        }
        pose.popPose();
    }

    private static void quad(VertexConsumer out, Matrix4f m, TextureAtlasSprite s, int tint, int light,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3,
                             float u0, float u1, float v0, float v1) {
        float a = (tint >>> 24 & 255) / 255F, r = (tint >> 16 & 255) / 255F, g = (tint >> 8 & 255) / 255F, b = (tint & 255) / 255F;
        float ua = s.getU(u0 * 16), ub = s.getU(u1 * 16), va = s.getV(v0 * 16), vb = s.getV(v1 * 16);
        vertex(out, m, x0, y0, z0, ua, vb, r, g, b, a, light);
        vertex(out, m, x1, y1, z1, ub, vb, r, g, b, a, light);
        vertex(out, m, x2, y2, z2, ub, va, r, g, b, a, light);
        vertex(out, m, x3, y3, z3, ua, va, r, g, b, a, light);
        // and the back, so it shows from either side
        vertex(out, m, x3, y3, z3, ua, va, r, g, b, a, light);
        vertex(out, m, x2, y2, z2, ub, va, r, g, b, a, light);
        vertex(out, m, x1, y1, z1, ub, vb, r, g, b, a, light);
        vertex(out, m, x0, y0, z0, ua, vb, r, g, b, a, light);
    }

    private static void vertex(VertexConsumer out, Matrix4f m, float x, float y, float z, float u, float v,
                               float r, float g, float b, float a, int light) {
        out.vertex(m, x, y, z).color(r, g, b, a).uv(u, v).uv2(light).normal(0, 1, 0).endVertex();
    }

    @Override
    public boolean shouldRenderOffScreen(TileTankValve valve) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
