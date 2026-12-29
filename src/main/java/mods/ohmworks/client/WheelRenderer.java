package mods.ohmworks.client;

import mods.ohmworks.Ohmworks;

import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.tile.TileRiver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * The river turbine's paddle wheel, turning while the turbine works. The generator panel and the frame are the
 * block model (tools/shapes.py); the wheel turns behind the panel on an axle running from it to the back bearing.
 */
public class WheelRenderer extends SideRenderer<TileRiver> {

    @Override
    protected boolean translucent() {
        return true; // the river surface through the frame
    }

    /** Radians per tick at work. */
    private static final double SPEED = 0.12;
    private static final double PX = 1 / 16D, CENTER_Y = 7.5 * PX, BACK = 1.5 * PX;
    private static final double RADIUS = 6.8;

    @Override
    public void renderTileEntityFast(TileRiver te, double x, double y, double z, float partialTicks, int destroyStage,
                                     float partial, LegacyBuffer buffer) {
        BlockState state = te.getLevel().getBlockState(te.getBlockPos());
        if (pass == 1) {
            water(te, x, y, z, buffer);
            return;
        }
        super.renderTileEntityFast(te, x, y, z, partialTicks, destroyStage, partial, buffer);
        if (!(state.getBlock() instanceof BlockMachine)) {
            return;
        }
        Direction facing = state.getValue(BlockMachine.FACING);
        boolean active = state.getValue(BlockMachine.ACTIVE);
        int light = light(te.getLevel(), te.getBlockPos().above());
        int sky = light >> 16 & 0xFFFF, block = light & 0xFFFF;
        // Each wheel starts at its own angle, so a row of them does not turn in step.
        double angle = (active ? (te.getLevel().getGameTime() % 100000 + partialTicks) * SPEED : 0)
                + (te.getBlockPos().hashCode() & 7) * Math.PI / 32;

        // The axle runs front to back; the wheel's middle is a little behind the block's, clear of the panel.
        Vec3 a = new Vec3(facing.getStepX(), 0, facing.getStepZ());
        Vec3 up = new Vec3(0, 1, 0), side = a.cross(up);
        Vec3 center = new Vec3(x + 0.5, y + CENTER_Y, z + 0.5).subtract(a.scale(BACK));
        TextureAtlasSprite bronze = sprite("bronze_block"), steel = sprite("shape/steel");

        // The axle through the bearings, and the hub
        box(buffer, steel, center, a, up, side, angle, -6, 6, -0.6, 0.6, -0.6, 0.6, sky, block);
        box(buffer, steel, center, a, up, side, angle, -5, 5, -1.5, 1.5, -1.5, 1.5, sky, block);
        for (int i = 0; i < 8; i++) {
            double at = angle + i * Math.PI / 4;
            // A paddle from the hub out, and the rim segments that tie the paddles at both ends
            box(buffer, bronze, center, a, up, side, at, -5, 5, 1.4, RADIUS, -0.45, 0.45, sky, block);
            double rim = at + Math.PI / 8, half = RADIUS * Math.tan(Math.PI / 8);
            box(buffer, steel, center, a, up, side, rim, -5.5, -5, RADIUS - 0.8, RADIUS, -half, half, sky, block);
            box(buffer, steel, center, a, up, side, rim, 5, 5.5, RADIUS - 0.8, RADIUS, -half, half, sky, block);
        }
    }

    /**
     * The block holds no water of its own, so the river's surface is drawn through the frame, at the height of the
     * water beside it, when there is water on at least two sides.
     */
    private static void water(TileRiver te, double x, double y, double z, LegacyBuffer buffer) {
        int sides = 0;
        float top = 0;
        for (Direction f : Direction.Plane.HORIZONTAL) {
            BlockState next = te.getLevel().getBlockState(te.getBlockPos().relative(f));
            if (next.getFluidState().is(net.minecraft.tags.FluidTags.WATER)) {
                sides++;
                top = Math.max(top, next.getFluidState().getOwnHeight());
            }
        }
        if (sides < 2) {
            return;
        }
        int light = light(te.getLevel(), te.getBlockPos().above());
        int sky = light >> 16 & 0xFFFF, block = light & 0xFFFF;
        TextureAtlasSprite still = atlas("minecraft:block/water_still");
        int color = net.minecraft.client.renderer.BiomeColors.getAverageWaterColor(te.getLevel(), te.getBlockPos());
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
        double h = y + top - 0.01, x1 = x + 0.01, x2 = x + 0.99, z1 = z + 0.01, z2 = z + 0.99;
        double u1 = still.getU0(), u2 = still.getU1(), v1 = still.getV0(), v2 = still.getV1();
        for (int pass = 0; pass < 2; pass++) { // seen from above and from under the water
            double[][] corners = pass == 0 ? new double[][] {{x1, z1}, {x1, z2}, {x2, z2}, {x2, z1}}
                    : new double[][] {{x1, z1}, {x2, z1}, {x2, z2}, {x1, z2}};
            double[][] uv = {{u1, v1}, {u1, v2}, {u2, v2}, {u2, v1}};
            for (int i = 0; i < 4; i++) {
                buffer.pos(corners[i][0], h, corners[i][1]).color(r, g, b, 170).tex(uv[i][0], uv[i][1]).lightmap(sky, block).endVertex();
            }
        }
    }


    /**
     * A box in the wheel's own frame, in pixels: along the axle {@code a}, out from it along the radius at
     * {@code angle}, and across along the tangent. Each face is drawn both ways round, so culling never hides it.
     */
    static void box(LegacyBuffer buffer, TextureAtlasSprite sprite, Vec3 center, Vec3 a, Vec3 up, Vec3 side,
                            double angle, double a1, double a2, double r1, double r2, double t1, double t2, int sky, int block) {
        Vec3 r = up.scale(Math.cos(angle)).add(side.scale(Math.sin(angle)));
        Vec3 t = side.scale(Math.cos(angle)).subtract(up.scale(Math.sin(angle)));
        Vec3[] c = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            double da = (i & 1) == 0 ? a1 : a2, dr = (i & 2) == 0 ? r1 : r2, dt = (i & 4) == 0 ? t1 : t2;
            c[i] = center.add(a.scale(da * PX)).add(r.scale(dr * PX)).add(t.scale(dt * PX));
        }
        // faces: the two ends along the axle, the inner and outer, the two sides
        int[][] faces = {{0, 2, 6, 4}, {1, 5, 7, 3}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 1, 3, 2}, {4, 6, 7, 5}};
        float[] shades = {0.8F, 0.8F, 0.6F, 1F, 0.9F, 0.7F};
        float lengthA = (float) Math.min(16, Math.abs(a2 - a1)), lengthR = (float) Math.min(16, Math.abs(r2 - r1));
        for (int f = 0; f < faces.length; f++) {
            int[] q = faces[f];
            float u2 = f < 2 ? lengthR : lengthA, v2 = f < 2 ? 4 : Math.max(1, lengthR);
            quad(buffer, sprite, c[q[0]], c[q[1]], c[q[2]], c[q[3]], 0, u2, 0, v2, shades[f], sky, block);
            quad(buffer, sprite, c[q[3]], c[q[2]], c[q[1]], c[q[0]], 0, u2, 0, v2, shades[f], sky, block);
        }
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
