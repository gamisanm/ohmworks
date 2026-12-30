package mods.ohmworks.client;

import java.util.ArrayList;
import java.util.List;

import mods.ohmworks.Ohmworks;

import mods.ohmworks.shaft.BlockShaft;
import mods.ohmworks.shaft.TileShaft;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Draws shafts turning while their network runs, and the belt from a shaft to its partner: a pulley on each of the
 * two shafts, the belt round both pulleys, its leather moving at the speed of their rims.
 * A shaft is an eight-sided steel bar with a keyway on one face, so the turning shows; where it does not go on into
 * another shaft of the same axis, a still bearing collar holds its end. Faces are shaded by where they point, the way
 * block faces are, so the bar reads as round. Texture layout: tools/shafts.py.
 */
public class ShaftRenderer extends FastRenderer<TileShaft> {

    /** Corner radius of the bar and of the collar, and the collar's length. */
    private static final double R = 3.2 / 16, RC = 4.6 / 16, COLLAR = 3 / 16D;
    /** Pulley radius and width; belt width and thickness; the belt's texture repeats once per block. */
    private static final double RP = 6 / 16D, PW = 6 / 16D, BW = 4.5 / 16D, BT = 0.8 / 16D;
    private static final int PULLEY_SIDES = 16, ARC = 10;
    /** Radians per tick. */
    private static final double SPEED = 0.25;
    private static final int SIDES = 8;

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
        Vec3 center = new Vec3(x + 0.5, y + 0.5, z + 0.5);
        Vec3 start = center.subtract(a.scale(0.5)), end = center.add(a.scale(0.5));
        TextureAtlasSprite sprite = sprite("shaft");

        // the bar: eight long faces, the first one with the keyway
        Vec3[] bar = ring(u, v, R, angle);
        for (int i = 0; i < SIDES; i++) {
            Vec3 c1 = bar[i], c2 = bar[(i + 1) % SIDES];
            float shade = shade(c1.add(c2));
            quad(buffer, sprite, start.add(c1), end.add(c1), end.add(c2), start.add(c2), 0, 16, i == 0 ? 6 : 1, i == 0 ? 10 : 5,
                    shade, sky, block);
        }
        // a collar at each end that does not go on into a shaft of this axis
        BlockPos pos = te.getBlockPos();
        Direction negative = Direction.get(Direction.AxisDirection.NEGATIVE, axis), positive = negative.getOpposite();
        Vec3[] still = ring(u, v, R, 0), collar = ring(u, v, RC, 0);
        if (!continues(te, pos.relative(negative), axis)) {
            collar(buffer, sprite, start, start.add(a.scale(COLLAR)), start, u, v, bar, still, collar, sky, block);
        }
        if (!continues(te, pos.relative(positive), axis)) {
            collar(buffer, sprite, end.subtract(a.scale(COLLAR)), end, end, u, v, bar, still, collar, sky, block);
        }

        BlockPos link = te.getLink();
        if (link != null) {
            pulley(buffer, sprite, sprite("pulley"), center, a, u, v, angle, sky, block);
            if (te.getBlockPos().asLong() < link.asLong()) {
                BlockPos d = link.subtract(pos);
                belt(buffer, sprite("belt"), center, center.add(d.getX(), d.getY(), d.getZ()), a, angle * RP, sky, block);
            }
        }
    }

    private static boolean continues(TileShaft te, BlockPos next, Direction.Axis axis) {
        BlockState s = te.getLevel().getBlockState(next);
        return s.getBlock() instanceof BlockShaft && s.getValue(BlockShaft.AXIS) == axis;
    }

    /** Corners of an eight-sided ring around the axis, turned by the angle, in the order the faces wind. */
    private static Vec3[] ring(Vec3 u, Vec3 v, double radius, double angle) {
        Vec3[] corners = new Vec3[SIDES];
        for (int i = 0; i < SIDES; i++) {
            double phi = angle + Math.PI / 8 - i * Math.PI / 4;
            corners[i] = u.scale(Math.cos(phi) * radius).add(v.scale(Math.sin(phi) * radius));
        }
        return corners;
    }

    /** How light a face pointing this way is: up 1, down 0.5, north-south 0.8, east-west 0.6, as block faces. */
    private static float shade(Vec3 normal) {
        Vec3 n = normal.normalize();
        double h2 = n.x * n.x + n.z * n.z;
        double h = h2 < 1e-6 ? 0.8 : (0.6 * n.x * n.x + 0.8 * n.z * n.z) / h2;
        return (float) (n.y >= 0 ? h + (1 - h) * n.y : h + (0.5 - h) * -n.y);
    }

    /**
     * A still collar from one plane to another along the axis: its sides, its two faces, and at the outer plane the
     * bar's own end, turning with it.
     */
    private static void collar(LegacyBuffer buffer, TextureAtlasSprite sprite, Vec3 from, Vec3 to, Vec3 outerPlane, Vec3 u, Vec3 v,
                               Vec3[] bar, Vec3[] inner, Vec3[] outer, int sky, int block) {
        for (int i = 0; i < SIDES; i++) {
            Vec3 c1 = outer[i], c2 = outer[(i + 1) % SIDES];
            quad(buffer, sprite, from.add(c1), to.add(c1), to.add(c2), from.add(c2), 7, 10, 10, 13, shade(c1.add(c2)), sky, block);
        }
        Vec3 axis = to.subtract(from).normalize();
        for (Vec3 plane : new Vec3[] {from, to}) {
            float shade = shade(plane == from ? axis.scale(-1) : axis);
            for (int i = 0; i < SIDES; i++) {
                int j = (i + 1) % SIDES;
                // the collar's face: a ring of eight pieces, mapped as a disc around (13, 13)
                twoSided(buffer, sprite, plane.add(outer[i]), plane.add(outer[j]), plane.add(inner[j]), plane.add(inner[i]),
                        disc(outer[i], u, v, 13, 13, RC), disc(outer[j], u, v, 13, 13, RC), disc(inner[j], u, v, 13, 13, RC),
                        disc(inner[i], u, v, 13, 13, RC), shade, sky, block);
                if (plane == outerPlane) {
                    // the bar's end: a fan mapped as a disc around (3, 13)
                    twoSided(buffer, sprite, plane.add(bar[i]), plane.add(bar[j]), plane, plane,
                            disc(bar[i], u, v, 3, 13, R), disc(bar[j], u, v, 3, 13, R), new float[] {3, 13}, new float[] {3, 13},
                            shade * 0.95F, sky, block);
                }
            }
        }
    }

    /** Texture position of a corner on a 3-pixel disc around a centre; a corner at radius {@code full} lands on its rim. */
    private static float[] disc(Vec3 corner, Vec3 u, Vec3 v, float cu, float cv, double full) {
        double k = 2.9 / full;
        return new float[] {(float) (cu + corner.dot(u) * k), (float) (cv + corner.dot(v) * k)};
    }

    /** A steel pulley on the shaft, turning with it: a rim of sixteen faces and a spoked disc on each side. */
    private static void pulley(LegacyBuffer buffer, TextureAtlasSprite shaft, TextureAtlasSprite face, Vec3 center, Vec3 a,
                               Vec3 u, Vec3 v, double angle, int sky, int block) {
        Vec3 near = center.subtract(a.scale(PW / 2)), far = center.add(a.scale(PW / 2));
        Vec3[] rim = new Vec3[PULLEY_SIDES];
        float[][] tex = new float[PULLEY_SIDES][];
        for (int i = 0; i < PULLEY_SIDES; i++) {
            double phi = -i * 2 * Math.PI / PULLEY_SIDES;
            rim[i] = u.scale(Math.cos(phi + angle) * RP).add(v.scale(Math.sin(phi + angle) * RP));
            // the texture turns with the pulley: its position comes from the corner before turning
            tex[i] = new float[] {(float) (8 + Math.cos(phi) * 7.6), (float) (8 + Math.sin(phi) * 7.6)};
        }
        float[] hub = {8, 8};
        for (int i = 0; i < PULLEY_SIDES; i++) {
            int j = (i + 1) % PULLEY_SIDES;
            quad(buffer, shaft, near.add(rim[i]), far.add(rim[i]), far.add(rim[j]), near.add(rim[j]), 7, 10, 10, 13,
                    shade(rim[i].add(rim[j])), sky, block);
            for (Vec3 plane : new Vec3[] {near, far}) {
                twoSided(buffer, face, plane.add(rim[i]), plane.add(rim[j]), plane, plane, tex[i], tex[j], hub, hub,
                        shade(plane == near ? a.scale(-1) : a), sky, block);
            }
        }
    }

    /**
     * The belt round two pulleys of the same size: the top run from the first pulley to the second, half round the
     * second, the bottom run back and half round the first. {@code travel} is how far the rims have turned, in blocks;
     * the leather moves with them.
     */
    private static void belt(LegacyBuffer buffer, TextureAtlasSprite sprite, Vec3 c1, Vec3 c2, Vec3 a, double travel,
                             int sky, int block) {
        Vec3 span = c2.subtract(c1), dir = span.normalize(), side = a.cross(span).normalize();
        double r = RP + 0.01;
        List<Vec3> points = new ArrayList<>(), normals = new ArrayList<>();
        points.add(c1.add(side.scale(r)));
        normals.add(side);
        for (int k = 0; k <= ARC; k++) {
            double t = k * Math.PI / ARC;
            Vec3 n = side.scale(Math.cos(t)).add(dir.scale(Math.sin(t)));
            points.add(c2.add(n.scale(r)));
            normals.add(n);
        }
        for (int k = 0; k <= ARC; k++) {
            double t = k * Math.PI / ARC;
            Vec3 n = side.scale(-Math.cos(t)).subtract(dir.scale(Math.sin(t)));
            points.add(c1.add(n.scale(r)));
            normals.add(n);
        }
        Vec3 half = a.scale(BW / 2);
        // The top run's leather moves from the second pulley to the first (the way the rims turn), so a mark at
        // distance s along the path now was at s + travel at the start: the texture is read at s + travel.
        double s = travel;
        for (int i = 0; i < points.size(); i++) {
            Vec3 p0 = points.get(i), p1 = points.get((i + 1) % points.size());
            Vec3 n0 = normals.get(i), n1 = normals.get((i + 1) % points.size());
            double len = p1.subtract(p0).length();
            double from = 0;
            while (from < len - 1e-6) {
                // pieces end where the texture repeats, so no piece wraps round its sprite
                double tile = Math.floor(s + from);
                double to = Math.min(len, tile + 1 - s);
                if (to <= from + 1e-6) {
                    to = Math.min(len, from + 1);
                }
                double f0 = from / len, f1 = to / len;
                Vec3 q0 = lerp(p0, p1, f0), q1 = lerp(p0, p1, f1);
                Vec3 m0 = lerp(n0, n1, f0).normalize(), m1 = lerp(n0, n1, f1).normalize();
                float u0 = (float) ((s + from - tile) * 16), u1 = (float) ((s + to - tile) * 16);
                Vec3 o0 = q0.add(m0.scale(BT)), o1 = q1.add(m1.scale(BT));
                float out = shade(m0.add(m1)), in = shade(m0.add(m1).scale(-1));
                // the leather face outside and inside, and the two cut edges
                both(buffer, sprite, o0.subtract(half), o1.subtract(half), o1.add(half), o0.add(half), u0, u1, 2, 14, out, sky, block);
                both(buffer, sprite, q0.subtract(half), q1.subtract(half), q1.add(half), q0.add(half), u0, u1, 2, 14, in, sky, block);
                both(buffer, sprite, q0.subtract(half), q1.subtract(half), o1.subtract(half), o0.subtract(half), u0, u1, 0, 1,
                        shade(a.scale(-1)), sky, block);
                both(buffer, sprite, q0.add(half), q1.add(half), o1.add(half), o0.add(half), u0, u1, 0, 1, shade(a), sky, block);
                from = to;
            }
            s += len;
        }
    }

    private static Vec3 lerp(Vec3 p, Vec3 q, double f) {
        return p.add(q.subtract(p).scale(f));
    }

    /** A flat textured quad, drawn from both sides. */
    private static void both(LegacyBuffer buffer, TextureAtlasSprite sprite, Vec3 p1, Vec3 p2, Vec3 p3, Vec3 p4,
                             float u1, float u2, float v1, float v2, float shade, int sky, int block) {
        quad(buffer, sprite, p1, p2, p3, p4, u1, u2, v1, v2, shade, sky, block);
        quad(buffer, sprite, p4, p3, p2, p1, u1, u2, v2, v1, shade, sky, block);
    }

    private static Vec3 axisVector(Direction.Axis axis) {
        return axis == Direction.Axis.X ? new Vec3(1, 0, 0) : axis == Direction.Axis.Y ? new Vec3(0, 1, 0) : new Vec3(0, 0, 1);
    }

    /** A quad with its own texture position at each corner, drawn from both sides. */
    private static void twoSided(LegacyBuffer buffer, TextureAtlasSprite sprite, Vec3 p1, Vec3 p2, Vec3 p3, Vec3 p4,
                                 float[] t1, float[] t2, float[] t3, float[] t4, float shade, int sky, int block) {
        vertexQuad(buffer, sprite, p1, p2, p3, p4, t1, t2, t3, t4, shade, sky, block);
        vertexQuad(buffer, sprite, p4, p3, p2, p1, t4, t3, t2, t1, shade, sky, block);
    }

    private static void vertexQuad(LegacyBuffer buffer, TextureAtlasSprite sprite, Vec3 p1, Vec3 p2, Vec3 p3, Vec3 p4,
                                   float[] t1, float[] t2, float[] t3, float[] t4, float shade, int sky, int block) {
        int c = (int) (255 * shade);
        for (Object[] pt : new Object[][] {{p1, t1}, {p2, t2}, {p3, t3}, {p4, t4}}) {
            Vec3 p = (Vec3) pt[0];
            float[] t = (float[]) pt[1];
            buffer.pos(p.x, p.y, p.z).color(c, c, c, 255).tex(sprite.getU(t[0]), sprite.getV(t[1])).lightmap(sky, block).endVertex();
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
