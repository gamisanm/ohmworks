package mods.ohmworks.client;

import mods.ohmworks.Ohmworks;

import mods.ohmworks.shaft.BlockShaft;
import mods.ohmworks.shaft.TileShaft;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Draws shafts turning while their network runs, and the belt from a shaft to its partner. */
public class ShaftRenderer extends FastRenderer<TileShaft> {

    private static final double RADIUS = 3 / 16D;
    private static final double BELT_WIDTH = 0.3, BELT_GAP = 0.24;
    /** Radians per tick. */
    private static final double SPEED = 0.25;

    @Override
    public void renderTileEntityFast(TileShaft te, double x, double y, double z, float partialTicks, int destroyStage,
                                     float partial, LegacyBuffer buffer) {
        BlockState state = te.getLevel().getBlockState(te.getBlockPos());
        if (!(state.getBlock() instanceof BlockShaft)) {
            return;
        }
        Direction.Axis axis = state.getValue(BlockShaft.AXIS);
        int light = light(te.getLevel(), te.getBlockPos());
        int sky = light >> 16 & 0xFFFF, block = light & 0xFFFF;
        double angle = te.isSpinning() ? (te.getLevel().getGameTime() % 10000 + partialTicks) * SPEED : 0;

        Vec3 a = axisVector(axis);
        Vec3 u = axis == Direction.Axis.Y ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 v = a.cross(u);
        Vec3 ru = u.scale(Math.cos(angle)).add(v.scale(Math.sin(angle))).scale(RADIUS);
        Vec3 rv = v.scale(Math.cos(angle)).subtract(u.scale(Math.sin(angle))).scale(RADIUS);
        Vec3 center = new Vec3(x + 0.5, y + 0.5, z + 0.5);
        Vec3 start = center.subtract(a.scale(0.5)), end = center.add(a.scale(0.5));

        TextureAtlasSprite sprite = sprite("shaft");
        // Four long faces, light and dark alternately so the turning shows.
        Vec3[] corners = {ru.add(rv), ru.subtract(rv), ru.scale(-1).subtract(rv), ru.scale(-1).add(rv)};
        for (int i = 0; i < 4; i++) {
            Vec3 c1 = corners[i], c2 = corners[(i + 1) % 4];
            float shade = i % 2 == 0 ? 1F : 0.72F;
            quad(buffer, sprite, start.add(c1), end.add(c1), end.add(c2), start.add(c2), 0, 16, 5, 11, shade, sky, block);
        }
        // The ends.
        quad(buffer, sprite, start.add(corners[0]), start.add(corners[1]), start.add(corners[2]), start.add(corners[3]),
                5, 11, 5, 11, 0.85F, sky, block);
        quad(buffer, sprite, end.add(corners[3]), end.add(corners[2]), end.add(corners[1]), end.add(corners[0]),
                5, 11, 5, 11, 0.85F, sky, block);

        BlockPos link = te.getLink();
        if (link != null && te.getBlockPos().asLong() < link.asLong()) {
            belt(te, link, axis, center, a, sprite, buffer, sky, block);
        }
    }

    private static void belt(TileShaft te, BlockPos link, Direction.Axis axis, Vec3 center, Vec3 a,
                             TextureAtlasSprite shaftSprite, LegacyBuffer buffer, int sky, int block) {
        TextureAtlasSprite sprite = sprite("belt");
        BlockPos d = link.subtract(te.getBlockPos());
        Vec3 span = new Vec3(d.getX(), d.getY(), d.getZ());
        Vec3 side = a.cross(span).normalize().scale(BELT_GAP);
        Vec3 half = a.scale(BELT_WIDTH / 2);
        float length = (float) Math.min(16, span.length() * 4);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 p0 = center.add(side.scale(s)), p1 = p0.add(span);
            // Both windings, so the strip is seen from either side.
            quad(buffer, sprite, p0.subtract(half), p1.subtract(half), p1.add(half), p0.add(half), 0, length, 4, 12, 0.9F, sky, block);
            quad(buffer, sprite, p0.add(half), p1.add(half), p1.subtract(half), p0.subtract(half), 0, length, 4, 12, 0.7F, sky, block);
        }
    }

    private static Vec3 axisVector(Direction.Axis axis) {
        return axis == Direction.Axis.X ? new Vec3(1, 0, 0) : axis == Direction.Axis.Y ? new Vec3(0, 1, 0) : new Vec3(0, 0, 1);
    }

    private static void quad(LegacyBuffer buffer, TextureAtlasSprite sprite, Vec3 p1, Vec3 p2, Vec3 p3, Vec3 p4,
                             float u1, float u2, float v1, float v2, float shade, int sky, int block) {
        int c = (int) (255 * shade);
        double minU = sprite.getU(u1), maxU = sprite.getU(u2);
        double minV = sprite.getV(v1), maxV = sprite.getV(v2);
        buffer.pos(p1.x, p1.y, p1.z).color(c, c, c, 255).tex(minU, minV).lightmap(sky, block).endVertex();
        buffer.pos(p2.x, p2.y, p2.z).color(c, c, c, 255).tex(maxU, minV).lightmap(sky, block).endVertex();
        buffer.pos(p3.x, p3.y, p3.z).color(c, c, c, 255).tex(maxU, maxV).lightmap(sky, block).endVertex();
        buffer.pos(p4.x, p4.y, p4.z).color(c, c, c, 255).tex(minU, maxV).lightmap(sky, block).endVertex();
    }
}
