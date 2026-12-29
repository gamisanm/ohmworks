package mods.ohmworks.client;

import mods.ohmworks.Ohmworks;

import mods.ohmworks.line.TilePylon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Draws the wires between pylons, sagging under their own weight. */
public class LineRenderer extends FastRenderer<TilePylon> {

    @Override
    public boolean shouldRenderOffScreen(TilePylon te) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    private static final int SEGMENTS = 20;
    private static final double HALF_WIDTH = 0.065;
    /** Farther off a wire grows, so that it keeps about its width on screen instead of vanishing. */
    private static final double WIDEN = 0.0012;

    @Override
    public void renderTileEntityFast(TilePylon te, double x, double y, double z, float partialTicks, int destroyStage,
                                     float partial, LegacyBuffer buffer) {
        if (te.getLinks().isEmpty()) {
            return;
        }
        TextureAtlasSprite sprite = sprite("line_wire");
        BlockPos pos = te.getBlockPos();
        for (BlockPos link : te.getLinks()) {
            // Each wire is drawn once, by the pylon with the lower position, unless the other one is not loaded here.
            BlockEntity other = te.getLevel().isLoaded(link) ? te.getLevel().getBlockEntity(link) : null;
            if (other instanceof TilePylon && pos.asLong() > link.asLong()) {
                continue;
            }
            wire(te, buffer, sprite, new Vec3(x + 0.5, y + TilePylon.hookY(), z + 0.5),
                    new Vec3(link.getX() - pos.getX(), link.getY() - pos.getY(), link.getZ() - pos.getZ()));
        }
    }

    private static void wire(TilePylon te, LegacyBuffer buffer, TextureAtlasSprite sprite, Vec3 start, Vec3 span) {
        double length = span.length();
        double sag = 0.15 + length * 0.035;
        Vec3 flat = new Vec3(span.x, 0, span.z);
        Vec3 across = flat.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : new Vec3(-flat.z, 0, flat.x).normalize();
        BlockPos origin = te.getBlockPos();
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()
                .subtract(origin.getX(), origin.getY(), origin.getZ());
        Vec3 previous = start;
        for (int i = 1; i <= SEGMENTS; i++) {
            double t = i / (double) SEGMENTS;
            Vec3 point = start.add(span.scale(t)).add(0, -4 * sag * t * (1 - t), 0);
            double half = Math.max(HALF_WIDTH, point.distanceTo(camera) * WIDEN);
            Vec3 side = across.scale(half), up = new Vec3(0, half, 0);
            Vec3 middle = span.scale(t - 0.5 / SEGMENTS);
            int light = light(te.getLevel(), BlockPos.containing(origin.getX() + middle.x + 0.5, origin.getY() + middle.y + 0.9 - 4 * sag * t * (1 - t), origin.getZ() + middle.z + 0.5));
            int sky = light >> 16 & 0xFFFF, block = light & 0xFFFF;
            float u1 = (i - 1) % 4 * 4, u2 = u1 + 4;
            // A flat strip and an upright one, each with both windings, so it shows from every side.
            quad(buffer, sprite, previous.subtract(side), point.subtract(side), point.add(side), previous.add(side), u1, u2, 0.85F, sky, block);
            quad(buffer, sprite, previous.add(side), point.add(side), point.subtract(side), previous.subtract(side), u1, u2, 0.6F, sky, block);
            quad(buffer, sprite, previous.subtract(up), point.subtract(up), point.add(up), previous.add(up), u1, u2, 0.75F, sky, block);
            quad(buffer, sprite, previous.add(up), point.add(up), point.subtract(up), previous.subtract(up), u1, u2, 0.75F, sky, block);
            previous = point;
        }
    }

    private static void quad(LegacyBuffer buffer, TextureAtlasSprite sprite, Vec3 p1, Vec3 p2, Vec3 p3, Vec3 p4,
                             float u1, float u2, float shade, int sky, int block) {
        int c = (int) (255 * shade);
        double minU = sprite.getU(u1), maxU = sprite.getU(u2);
        double minV = sprite.getV(6), maxV = sprite.getV(10);
        buffer.pos(p1.x, p1.y, p1.z).color(c, c, c, 255).tex(minU, minV).lightmap(sky, block).endVertex();
        buffer.pos(p2.x, p2.y, p2.z).color(c, c, c, 255).tex(maxU, minV).lightmap(sky, block).endVertex();
        buffer.pos(p3.x, p3.y, p3.z).color(c, c, c, 255).tex(maxU, maxV).lightmap(sky, block).endVertex();
        buffer.pos(p4.x, p4.y, p4.z).color(c, c, c, 255).tex(minU, maxV).lightmap(sky, block).endVertex();
    }
}
