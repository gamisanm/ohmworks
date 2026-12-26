package mods.ohmworks.client;

import mods.ohmworks.Tags;
import mods.ohmworks.shaft.BlockShaft;
import mods.ohmworks.shaft.TileShaft;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.model.animation.FastTESR;

/** Draws shafts turning while their network runs, and the belt from a shaft to its partner. */
public class ShaftRenderer extends FastTESR<TileShaft> {

    private static final double RADIUS = 3 / 16D;
    private static final double BELT_WIDTH = 0.3, BELT_GAP = 0.24;
    /** Radians per tick. */
    private static final double SPEED = 0.25;

    @Override
    public void renderTileEntityFast(TileShaft te, double x, double y, double z, float partialTicks, int destroyStage,
                                     float partial, BufferBuilder buffer) {
        IBlockState state = te.getWorld().getBlockState(te.getPos());
        if (!(state.getBlock() instanceof BlockShaft)) {
            return;
        }
        EnumFacing.Axis axis = state.getValue(BlockShaft.AXIS);
        int light = te.getWorld().getCombinedLight(te.getPos(), 0);
        int sky = light >> 16 & 0xFFFF, block = light & 0xFFFF;
        double angle = te.isSpinning() ? (te.getWorld().getTotalWorldTime() % 10000 + partialTicks) * SPEED : 0;

        Vec3d a = axisVector(axis);
        Vec3d u = axis == EnumFacing.Axis.Y ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0);
        Vec3d v = a.crossProduct(u);
        Vec3d ru = u.scale(Math.cos(angle)).add(v.scale(Math.sin(angle))).scale(RADIUS);
        Vec3d rv = v.scale(Math.cos(angle)).subtract(u.scale(Math.sin(angle))).scale(RADIUS);
        Vec3d center = new Vec3d(x + 0.5, y + 0.5, z + 0.5);
        Vec3d start = center.subtract(a.scale(0.5)), end = center.add(a.scale(0.5));

        TextureAtlasSprite sprite = Minecraft.getMinecraft().getTextureMapBlocks()
                .getAtlasSprite(Tags.MOD_ID + ":blocks/shaft");
        // Four long faces, light and dark alternately so the turning shows.
        Vec3d[] corners = {ru.add(rv), ru.subtract(rv), ru.scale(-1).subtract(rv), ru.scale(-1).add(rv)};
        for (int i = 0; i < 4; i++) {
            Vec3d c1 = corners[i], c2 = corners[(i + 1) % 4];
            float shade = i % 2 == 0 ? 1F : 0.72F;
            quad(buffer, sprite, start.add(c1), end.add(c1), end.add(c2), start.add(c2), 0, 16, 5, 11, shade, sky, block);
        }
        // The ends.
        quad(buffer, sprite, start.add(corners[0]), start.add(corners[1]), start.add(corners[2]), start.add(corners[3]),
                5, 11, 5, 11, 0.85F, sky, block);
        quad(buffer, sprite, end.add(corners[3]), end.add(corners[2]), end.add(corners[1]), end.add(corners[0]),
                5, 11, 5, 11, 0.85F, sky, block);

        BlockPos link = te.getLink();
        if (link != null && te.getPos().toLong() < link.toLong()) {
            belt(te, link, axis, center, a, sprite, buffer, sky, block);
        }
    }

    private static void belt(TileShaft te, BlockPos link, EnumFacing.Axis axis, Vec3d center, Vec3d a,
                             TextureAtlasSprite shaftSprite, BufferBuilder buffer, int sky, int block) {
        TextureAtlasSprite sprite = Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(Tags.MOD_ID + ":blocks/belt");
        BlockPos d = link.subtract(te.getPos());
        Vec3d span = new Vec3d(d.getX(), d.getY(), d.getZ());
        Vec3d side = a.crossProduct(span).normalize().scale(BELT_GAP);
        Vec3d half = a.scale(BELT_WIDTH / 2);
        float length = (float) Math.min(16, span.length() * 4);
        for (int s = -1; s <= 1; s += 2) {
            Vec3d p0 = center.add(side.scale(s)), p1 = p0.add(span);
            // Both windings, so the strip is seen from either side.
            quad(buffer, sprite, p0.subtract(half), p1.subtract(half), p1.add(half), p0.add(half), 0, length, 4, 12, 0.9F, sky, block);
            quad(buffer, sprite, p0.add(half), p1.add(half), p1.subtract(half), p0.subtract(half), 0, length, 4, 12, 0.7F, sky, block);
        }
    }

    private static Vec3d axisVector(EnumFacing.Axis axis) {
        return axis == EnumFacing.Axis.X ? new Vec3d(1, 0, 0) : axis == EnumFacing.Axis.Y ? new Vec3d(0, 1, 0) : new Vec3d(0, 0, 1);
    }

    private static void quad(BufferBuilder buffer, TextureAtlasSprite sprite, Vec3d p1, Vec3d p2, Vec3d p3, Vec3d p4,
                             float u1, float u2, float v1, float v2, float shade, int sky, int block) {
        int c = (int) (255 * shade);
        double minU = sprite.getInterpolatedU(u1), maxU = sprite.getInterpolatedU(u2);
        double minV = sprite.getInterpolatedV(v1), maxV = sprite.getInterpolatedV(v2);
        buffer.pos(p1.x, p1.y, p1.z).color(c, c, c, 255).tex(minU, minV).lightmap(sky, block).endVertex();
        buffer.pos(p2.x, p2.y, p2.z).color(c, c, c, 255).tex(maxU, minV).lightmap(sky, block).endVertex();
        buffer.pos(p3.x, p3.y, p3.z).color(c, c, c, 255).tex(maxU, maxV).lightmap(sky, block).endVertex();
        buffer.pos(p4.x, p4.y, p4.z).color(c, c, c, 255).tex(minU, maxV).lightmap(sky, block).endVertex();
    }
}
