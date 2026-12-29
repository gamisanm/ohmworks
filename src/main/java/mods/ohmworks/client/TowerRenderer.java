package mods.ohmworks.client;

import java.util.List;
import java.util.Random;

import mods.ohmworks.tile.TileTower;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Arcs of the resonance tower: jagged bolts from the resonator to the machines it feeds. Each machine is struck now
 * and then, a few at a time, and every bolt changes its shape a few times a second. When receivers draw from the
 * tower, a bolt also rises from the top into the sky, and a tower that draws from another of the network is joined to
 * it by a bolt between their tops. The side marks of the controller are drawn as usual.
 */
public class TowerRenderer implements BlockEntityRenderer<TileTower> {

    private final SideRenderer<TileTower> sides = new SideRenderer<>();
    private final Random random = new Random();

    @Override
    public boolean shouldRenderOffScreen(TileTower te) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 160;
    }

    @Override
    public void render(TileTower te, float partialTicks, PoseStack pose, MultiBufferSource buffers, int packedLight, int overlay) {
        sides.render(te, partialTicks, pose, buffers, packedLight, overlay);
        double x = 0, y = 0, z = 0;
        if (!te.showsResonance() || te.getLevel() == null) {
            return;
        }
        long time = te.getLevel().getGameTime();
        BlockPos origin = te.getBlockPos();
        BlockPos top = te.arcSource();
        Vec3 start = new Vec3(x + top.getX() - origin.getX() + 0.5, y + top.getY() - origin.getY() + 0.9,
                z + top.getZ() - origin.getZ() + 0.5);

        // Additive, unlit and untextured, as lightning is drawn.
        LegacyBuffer buffer = new LegacyBuffer(pose.last(), buffers.getBuffer(RenderType.lightning()), false);

        List<BlockPos> arcs = te.getArcs();
        for (int i = 0; i < arcs.size(); i++) {
            // Each machine is struck for 4 ticks out of every 20 or so, at its own moment.
            long beat = (time + i * 7L) / 4;
            random.setSeed(beat * 341873128712L + i * 132897987541L);
            if (random.nextInt(5) != 0) {
                continue;
            }
            BlockPos target = arcs.get(i);
            Vec3 end = new Vec3(x + target.getX() - origin.getX() + 0.5, y + target.getY() - origin.getY() + 0.6,
                    z + target.getZ() - origin.getZ() + 0.5);
            random.setSeed((time / 2) * 49157L + i * 7919L); // a new shape every two ticks
            bolt(buffer, start, end, 0.6);
        }
        BlockPos link = te.getLink();
        if (link != null && (time / 4) % 3 != 0) {
            Vec3 end = new Vec3(x + link.getX() - origin.getX() + 0.5, y + link.getY() - origin.getY() + 0.9,
                    z + link.getZ() - origin.getZ() + 0.5);
            random.setSeed((time / 2) * 15485863L + 17);
            bolt(buffer, end, start, 1.4); // from the tower that gives
        }
        if (te.showsReceivers() && (time / 3) % 3 != 0) {
            random.setSeed((time / 2) * 104729L);
            bolt(buffer, start, start.add(random.nextGaussian() * 2, 14 + random.nextDouble() * 6, random.nextGaussian() * 2), 1.0);
        }
    }

    /** A jagged line, wider and fainter for the glow, thin and bright for the core. */
    private void bolt(LegacyBuffer buffer, Vec3 from, Vec3 to, double jag) {
        Vec3 span = to.subtract(from);
        double length = span.length();
        int segments = Math.max(8, Math.min(96, (int) (length * 2.5)));
        Vec3[] points = new Vec3[segments + 1];
        double reach = jag * Math.min(0.45, 0.08 + length / 60);
        for (int k = 0; k <= segments; k++) {
            double t = k / (double) segments;
            double bow = Math.sin(Math.PI * t);
            Vec3 p = from.add(span.scale(t)).add(0, bow * length * 0.08, 0); // a slight arch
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
            Vec3 fork = points[at].add(random.nextGaussian() * 0.6, random.nextGaussian() * 0.3 - 0.4, random.nextGaussian() * 0.6);
            segment(buffer, points[at], fork, 0.15, 0x60C8FF, 80);
            segment(buffer, points[at], fork, 0.04, 0xD8F4FF, 200);
        }
    }

    /** Two crossed strips along the segment, so it shows from every side. */
    private static void segment(LegacyBuffer buffer, Vec3 a, Vec3 b, double width, int rgb, int alpha) {
        Vec3 dir = b.subtract(a);
        if (dir.lengthSqr() < 1e-6) {
            return;
        }
        dir = dir.normalize();
        Vec3 side = dir.cross(Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize().scale(width / 2);
        Vec3 other = dir.cross(side).normalize().scale(width / 2);
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, bl = rgb & 255;
        for (Vec3 offset : new Vec3[] {side, other}) {
            buffer.pos(a.x - offset.x, a.y - offset.y, a.z - offset.z).color(r, g, bl, alpha).endVertex();
            buffer.pos(a.x + offset.x, a.y + offset.y, a.z + offset.z).color(r, g, bl, alpha).endVertex();
            buffer.pos(b.x + offset.x, b.y + offset.y, b.z + offset.z).color(r, g, bl, alpha).endVertex();
            buffer.pos(b.x - offset.x, b.y - offset.y, b.z - offset.z).color(r, g, bl, alpha).endVertex();
            // and the other way round, since the layer culls back faces
            buffer.pos(b.x - offset.x, b.y - offset.y, b.z - offset.z).color(r, g, bl, alpha).endVertex();
            buffer.pos(b.x + offset.x, b.y + offset.y, b.z + offset.z).color(r, g, bl, alpha).endVertex();
            buffer.pos(a.x + offset.x, a.y + offset.y, a.z + offset.z).color(r, g, bl, alpha).endVertex();
            buffer.pos(a.x - offset.x, a.y - offset.y, a.z - offset.z).color(r, g, bl, alpha).endVertex();
        }
    }

}
