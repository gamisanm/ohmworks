package mods.ohmworks.client;

import mods.ohmworks.Tags;
import mods.ohmworks.line.TilePylon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.model.animation.FastTESR;

/** Draws the wires between pylons, sagging under their own weight. */
public class LineRenderer extends FastTESR<TilePylon> {

    private static final int SEGMENTS = 20;
    private static final double HALF_WIDTH = 0.045;

    @Override
    public void renderTileEntityFast(TilePylon te, double x, double y, double z, float partialTicks, int destroyStage,
                                     float partial, BufferBuilder buffer) {
        if (te.getLinks().isEmpty()) {
            return;
        }
        TextureAtlasSprite sprite = Minecraft.getMinecraft().getTextureMapBlocks()
                .getAtlasSprite(Tags.MOD_ID + ":blocks/line_wire");
        BlockPos pos = te.getPos();
        for (BlockPos link : te.getLinks()) {
            // Each wire is drawn once, by the pylon with the lower position, unless the other one is not loaded here.
            TileEntity other = te.getWorld().isBlockLoaded(link) ? te.getWorld().getTileEntity(link) : null;
            if (other instanceof TilePylon && pos.toLong() > link.toLong()) {
                continue;
            }
            wire(te, buffer, sprite, new Vec3d(x + 0.5, y + TilePylon.hookY(), z + 0.5),
                    new Vec3d(link.getX() - pos.getX(), link.getY() - pos.getY(), link.getZ() - pos.getZ()));
        }
    }

    private static void wire(TilePylon te, BufferBuilder buffer, TextureAtlasSprite sprite, Vec3d start, Vec3d span) {
        double length = span.length();
        double sag = 0.15 + length * 0.035;
        Vec3d flat = new Vec3d(span.x, 0, span.z);
        Vec3d side = flat.lengthSquared() < 1e-4 ? new Vec3d(HALF_WIDTH, 0, 0)
                : new Vec3d(-flat.z, 0, flat.x).normalize().scale(HALF_WIDTH);
        Vec3d up = new Vec3d(0, HALF_WIDTH, 0);
        BlockPos origin = te.getPos();
        Vec3d previous = start;
        for (int i = 1; i <= SEGMENTS; i++) {
            double t = i / (double) SEGMENTS;
            Vec3d point = start.add(span.scale(t)).add(0, -4 * sag * t * (1 - t), 0);
            Vec3d middle = span.scale(t - 0.5 / SEGMENTS);
            int light = te.getWorld().getCombinedLight(origin.add(middle.x + 0.5, middle.y + 0.9 - 4 * sag * t * (1 - t), middle.z + 0.5), 0);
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

    private static void quad(BufferBuilder buffer, TextureAtlasSprite sprite, Vec3d p1, Vec3d p2, Vec3d p3, Vec3d p4,
                             float u1, float u2, float shade, int sky, int block) {
        int c = (int) (255 * shade);
        double minU = sprite.getInterpolatedU(u1), maxU = sprite.getInterpolatedU(u2);
        double minV = sprite.getInterpolatedV(6), maxV = sprite.getInterpolatedV(10);
        buffer.pos(p1.x, p1.y, p1.z).color(c, c, c, 255).tex(minU, minV).lightmap(sky, block).endVertex();
        buffer.pos(p2.x, p2.y, p2.z).color(c, c, c, 255).tex(maxU, minV).lightmap(sky, block).endVertex();
        buffer.pos(p3.x, p3.y, p3.z).color(c, c, c, 255).tex(maxU, maxV).lightmap(sky, block).endVertex();
        buffer.pos(p4.x, p4.y, p4.z).color(c, c, c, 255).tex(minU, maxV).lightmap(sky, block).endVertex();
    }
}
