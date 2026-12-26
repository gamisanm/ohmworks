package mods.ohmworks.client;

import java.util.List;
import java.util.Random;

import org.lwjgl.opengl.GL11;

import mods.ohmworks.tile.TileTower;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Arcs of the resonance tower: jagged bolts from the resonator to the machines it feeds. Each machine is struck now
 * and then, a few at a time, and every bolt changes its shape a few times a second. When receivers draw from the
 * tower, a bolt also rises from the top into the sky, and a tower that draws from another of the network is joined to
 * it by a bolt between their tops. The side marks of the controller are drawn as usual.
 */
public class TowerRenderer extends TileEntitySpecialRenderer<TileTower> {

    private final SideRenderer<TileTower> sides = new SideRenderer<>();
    private final Random random = new Random();

    @Override
    public boolean isGlobalRenderer(TileTower te) {
        return true;
    }

    @Override
    public void render(TileTower te, double x, double y, double z, float partialTicks, int destroyStage, float alpha) {
        sides.setRendererDispatcher(rendererDispatcher);
        sides.render(te, x, y, z, partialTicks, destroyStage, alpha);
        if (!te.showsResonance() || te.getWorld() == null) {
            return;
        }
        long time = te.getWorld().getTotalWorldTime();
        BlockPos origin = te.getPos();
        BlockPos top = te.arcSource();
        Vec3d start = new Vec3d(x + top.getX() - origin.getX() + 0.5, y + top.getY() - origin.getY() + 0.9,
                z + top.getZ() - origin.getZ() + 0.5);

        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.depthMask(false);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240F, 240F);
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);

        List<BlockPos> arcs = te.getArcs();
        for (int i = 0; i < arcs.size(); i++) {
            // Each machine is struck for 4 ticks out of every 20 or so, at its own moment.
            long beat = (time + i * 7L) / 4;
            random.setSeed(beat * 341873128712L + i * 132897987541L);
            if (random.nextInt(5) != 0) {
                continue;
            }
            BlockPos target = arcs.get(i);
            Vec3d end = new Vec3d(x + target.getX() - origin.getX() + 0.5, y + target.getY() - origin.getY() + 0.6,
                    z + target.getZ() - origin.getZ() + 0.5);
            random.setSeed((time / 2) * 49157L + i * 7919L); // a new shape every two ticks
            bolt(buffer, start, end, 0.6);
        }
        BlockPos link = te.getLink();
        if (link != null && (time / 4) % 3 != 0) {
            Vec3d end = new Vec3d(x + link.getX() - origin.getX() + 0.5, y + link.getY() - origin.getY() + 0.9,
                    z + link.getZ() - origin.getZ() + 0.5);
            random.setSeed((time / 2) * 15485863L + 17);
            bolt(buffer, end, start, 1.4); // from the tower that gives
        }
        if (te.showsReceivers() && (time / 3) % 3 != 0) {
            random.setSeed((time / 2) * 104729L);
            bolt(buffer, start, start.add(random.nextGaussian() * 2, 14 + random.nextDouble() * 6, random.nextGaussian() * 2), 1.0);
        }
        tessellator.draw();

        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }

    /** A jagged line, wider and fainter for the glow, thin and bright for the core. */
    private void bolt(BufferBuilder buffer, Vec3d from, Vec3d to, double jag) {
        Vec3d span = to.subtract(from);
        double length = span.length();
        int segments = Math.max(8, Math.min(96, (int) (length * 2.5)));
        Vec3d[] points = new Vec3d[segments + 1];
        double reach = jag * Math.min(0.45, 0.08 + length / 60);
        for (int k = 0; k <= segments; k++) {
            double t = k / (double) segments;
            double bow = Math.sin(Math.PI * t);
            Vec3d p = from.add(span.scale(t)).add(0, bow * length * 0.08, 0); // a slight arch
            if (k > 0 && k < segments) {
                p = p.add(random.nextGaussian() * reach * bow, random.nextGaussian() * reach * bow, random.nextGaussian() * reach * bow);
            }
            points[k] = p;
        }
        for (int k = 0; k < segments; k++) {
            segment(buffer, points[k], points[k + 1], 0.2, 0x9050FF, 60);
            segment(buffer, points[k], points[k + 1], 0.06, 0xE8D8FF, 230);
        }
        // a short fork now and then
        if (segments > 8 && random.nextInt(2) == 0) {
            int at = 2 + random.nextInt(segments - 4);
            Vec3d fork = points[at].add(random.nextGaussian() * 0.6, random.nextGaussian() * 0.3 - 0.4, random.nextGaussian() * 0.6);
            segment(buffer, points[at], fork, 0.15, 0x60C8FF, 80);
            segment(buffer, points[at], fork, 0.04, 0xD8F4FF, 200);
        }
    }

    /** Two crossed strips along the segment, so it shows from every side. */
    private static void segment(BufferBuilder buffer, Vec3d a, Vec3d b, double width, int rgb, int alpha) {
        Vec3d dir = b.subtract(a);
        if (dir.lengthSquared() < 1e-6) {
            return;
        }
        dir = dir.normalize();
        Vec3d side = dir.crossProduct(Math.abs(dir.y) > 0.9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)).normalize().scale(width / 2);
        Vec3d other = dir.crossProduct(side).normalize().scale(width / 2);
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, bl = rgb & 255;
        for (Vec3d offset : new Vec3d[] {side, other}) {
            buffer.pos(a.x - offset.x, a.y - offset.y, a.z - offset.z).color(r, g, bl, alpha).endVertex();
            buffer.pos(a.x + offset.x, a.y + offset.y, a.z + offset.z).color(r, g, bl, alpha).endVertex();
            buffer.pos(b.x + offset.x, b.y + offset.y, b.z + offset.z).color(r, g, bl, alpha).endVertex();
            buffer.pos(b.x - offset.x, b.y - offset.y, b.z - offset.z).color(r, g, bl, alpha).endVertex();
        }
    }

}
