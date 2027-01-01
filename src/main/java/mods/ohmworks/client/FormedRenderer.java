package mods.ohmworks.client;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;

import mods.ohmworks.block.BlockCasing;
import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.tile.TileReactor;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * What an assembled steam turbine or reactor shows of its inside, so a formed structure looks unlike a pile of
 * casings. The turbine gets sight glasses along both sides, with the blade rows streaming past, and a porthole at the
 * back with the rotor turning in it; it spins up and coasts down with the machine. The reactor gets portholes on the
 * top, the sides and the back of the core, which glow blue while it runs. Nothing is drawn on a casing face that
 * another block covers, nor while the structure is not formed.
 */
public class FormedRenderer extends SideRenderer<BlockEntity> {

    private static final double GAP = 0.003;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    /** Radians per tick at full speed, and the ticks from rest to full speed (and back). */
    private static final double SPIN = 0.45, SPIN_UP = 100;

    /** Per turbine: speed 0..1, angle, and the time of the last frame. */
    private final Map<BlockPos, double[]> spin = new HashMap<>();

    @Override
    public boolean shouldRenderOffScreen(BlockEntity te) {
        return true; // the windows are up to three blocks from the controller
    }

    @Override
    public void render(BlockEntity te, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        super.render(te, partialTicks, pose, buffers, light, overlay);
        Level level = te.getLevel();
        BlockState state = te.getBlockState();
        if (level == null || !(state.getBlock() instanceof BlockMachine)) {
            return;
        }
        Direction front = state.getValue(BlockMachine.FACING);
        if (front.getAxis() == Direction.Axis.Y) {
            return;
        }
        boolean active = state.getValue(BlockMachine.ACTIVE);
        double time = level.getGameTime() + partialTicks;
        LegacyBuffer solid = new LegacyBuffer(pose.last(), buffers.getBuffer(RenderType.cutout()), true);
        if (te instanceof mods.ohmworks.tile.TileFusion) {
            tokamak(te.getBlockPos(), level, front, active, time, solid, false);
            if (active) {
                tokamak(te.getBlockPos(), level, front, true, time,
                        new LegacyBuffer(pose.last(), buffers.getBuffer(RenderType.lightning()), false), true);
            }
            return;
        }
        if (te instanceof TileReactor) {
            boolean[] shown = reactor(te.getBlockPos(), level, front, active, time, solid);
            if (active) {
                glow(te.getBlockPos(), level, front, time, shown,
                        new LegacyBuffer(pose.last(), buffers.getBuffer(RenderType.lightning()), false));
            }
        } else {
            turbine(te.getBlockPos(), level, front, active, time, solid);
        }
    }

    // ---- the steam turbine ----

    private void turbine(BlockPos at, Level level, Direction front, boolean active, double time, LegacyBuffer buffer) {
        Vec3 back = step(front.getOpposite()), right = step(front.getCounterClockWise());
        double[] s = spin.computeIfAbsent(at.immutable(), k -> new double[] {0, (k.hashCode() & 15) * 0.4, time});
        double dt = Math.max(0, Math.min(5, time - s[2]));
        s[2] = time;
        s[0] = active ? Math.min(1, s[0] + dt / SPIN_UP) : Math.max(0, s[0] - dt / (SPIN_UP * 2));
        s[1] = (s[1] + s[0] * SPIN * dt) % (Math.PI * 2000);
        double angle = s[1];
        TextureAtlasSprite steel = sprite("shape/steel"), rotor = sprite("turbine_rotor");

        // Sight glasses on both sides, over the two rotor blocks
        for (int hand = -1; hand <= 1; hand += 2) {
            Vec3 n = right.scale(hand);
            BlockPos a = at.offset(vec(right.scale(hand).add(back))), b = a.offset(vec(back));
            if (!shows(level, a, n) || !shows(level, b, n)) {
                continue;
            }
            Vec3 c = new Vec3(0.5, 0.5, 0.5).add(n.scale(1.5 + GAP)).add(back.scale(1.5));
            Vec3 u = UP.cross(n), v = UP;
            int[] l = lightAt(level, a.offset(vec(n)));
            float shade = 0.85F;
            double hu = 0.8, hv = 0.26;
            rect(buffer, rotor, c, u, v, -hu, hu, -hv, hv, 0.18F * shade, l);
            // Blade rows streaming past: two blades per row, moving up as the rotor turns
            Vec3 cb = c.add(n.scale(GAP));
            int rows = 9;
            for (int r = 0; r < rows; r++) {
                double x = -hu + (r + 0.5) * (2 * hu / rows);
                for (int k = 0; k < 3; k++) {
                    double y = ((angle * 0.35 * hand + r * 0.29 + k / 3.0) % 1 + 1) % 1; // 0..1 up the glass
                    double y1 = -hv + y * 2 * hv - 0.06, y2 = y1 + 0.12;
                    y1 = Math.max(-hv, y1);
                    y2 = Math.min(hv, y2);
                    if (y2 > y1) {
                        rect(buffer, rotor, cb, u, v, x - 0.035, x + 0.035, y1, y2, 0.95F * shade, l);
                    }
                }
            }
            frame(buffer, steel, c.add(n.scale(GAP * 2)), u, v, hu, hv, 0.06, shade, l);
            // a bar between the two blocks' glasses
            rect(buffer, steel, c.add(n.scale(GAP * 2)), u, v, -0.03, 0.03, -hv, hv, shade * 0.9F, l);
        }

        // The porthole at the back, the rotor turning in it
        BlockPos end = at.offset(vec(back.scale(3)));
        if (shows(level, end, back)) {
            Vec3 c = new Vec3(0.5, 0.5, 0.5).add(back.scale(3.5 + GAP));
            Vec3 u = UP.cross(back), v = UP;
            int[] l = lightAt(level, end.offset(vec(back)));
            float shade = 0.85F;
            double h = 0.36;
            rect(buffer, rotor, c, u, v, -h, h, -h, h, 0.18F * shade, l);
            Vec3 cb = c.add(back.scale(GAP));
            for (int k = 0; k < 10; k++) {
                double a = angle + k * Math.PI / 5;
                blade(buffer, rotor, cb, u, v, a, 0.07, h - 0.02, 0.05, 0.03, 0.95F * shade, l);
            }
            Vec3 ch = cb.add(back.scale(GAP));
            rect(buffer, steel, ch, u, v, -0.09, 0.09, -0.09, 0.09, shade, l);
            frame(buffer, steel, ch, u, v, h, h, 0.07, shade, l);
        }
    }

    /** A blade from radius r1 to r2, wide w1 at the hub and w2 at the tip, turned to {@code angle} in the face. */
    private static void blade(LegacyBuffer buffer, TextureAtlasSprite sprite, Vec3 c, Vec3 u, Vec3 v, double angle,
                              double r1, double r2, double w1, double w2, float shade, int[] l) {
        Vec3 d = u.scale(Math.cos(angle)).add(v.scale(Math.sin(angle)));
        Vec3 p = v.scale(Math.cos(angle)).subtract(u.scale(Math.sin(angle)));
        quad(buffer, sprite, c.add(d.scale(r1)).subtract(p.scale(w1)), c.add(d.scale(r2)).subtract(p.scale(w2)),
                c.add(d.scale(r2)).add(p.scale(w2)), c.add(d.scale(r1)).add(p.scale(w1)), 4, 12, 4, 12, shade, l, 255);
    }

    // ---- the tokamak ----

    /** The blankets of the plasma layer, as rows back from the front and columns from the left; their faces look out. */
    private static final int[][] BLANKETS = {{0, 1}, {0, 3}, {1, 0}, {1, 4}, {3, 0}, {3, 4}, {4, 1}, {4, 3}};

    /**
     * Windows in the outer face of each breeding blanket of the plasma layer: dark first wall while the tokamak
     * stands, the pink ring of plasma streaming past while it burns.
     */
    private static void tokamak(BlockPos at, Level level, Direction front, boolean active, double time,
                                LegacyBuffer buffer, boolean glowPass) {
        Vec3 back = step(front.getOpposite()), right = step(front.getCounterClockWise());
        TextureAtlasSprite steel = sprite("shape/steel"), wall = sprite("first_wall"), plasma = sprite("plasma");
        float pulse = pulse(at, time);
        for (int[] b : BLANKETS) {
            int row = b[0], col = b[1];
            Vec3 n = row == 0 ? back.scale(-1) : row == 4 ? back : col == 0 ? right.scale(-1) : right;
            BlockPos pos = at.above().offset(vec(back.scale(row).add(right.scale(col - 2))));
            if (level.getBlockState(pos).getBlock() != mods.ohmworks.ModContent.BREEDING_BLANKET) {
                continue;
            }
            BlockPos outside = pos.offset(vec(n));
            if (level.getBlockState(outside).isSolidRender(level, outside)) {
                continue;
            }
            Vec3 c = new Vec3(0.5, 1.5, 0.5).add(back.scale(row)).add(right.scale(col - 2)).add(n.scale(0.5 + GAP));
            Vec3 v = UP, u = v.cross(n);
            int[] l = lightAt(level, outside);
            double hu = 0.3, hv = 0.3;
            if (glowPass) { // a soft pink halo over the window, drawn additively
                halo(buffer, c.add(n.scale(GAP * 6)), u, v, 0.4, 0xFF4FD8, (int) (45 + 35 * pulse));
                halo(buffer, c.add(n.scale(GAP * 8)), u, v, 0.62, 0xB040FF, (int) (15 + 12 * pulse));
                continue;
            }
            if (active) {
                int[] bright = {15, 15};
                quadTinted(buffer, plasma, c, u, v, hv, bright, 255, (int) (120 + 50 * pulse), 230);
            } else {
                rect(buffer, wall, c, u, v, -hu, hu, -hv, hv, 0.35F, l);
            }
            Vec3 cf = c.add(n.scale(GAP));
            frame(buffer, steel, cf, u, v, hu, hv, 0.06, 0.85F, l);
            rect(buffer, steel, cf, u, v, -0.025, 0.025, -hv, hv, 0.75F, l);
        }
    }

    // ---- the reactor ----

    /** The portholes; @return which of top, left, right, back are shown, for the glow. */
    private boolean[] reactor(BlockPos at, Level level, Direction front, boolean active, double time, LegacyBuffer buffer) {
        Vec3 back = step(front.getOpposite()), right = step(front.getCounterClockWise());
        TextureAtlasSprite steel = sprite("shape/steel"), core = sprite("reactor_core");
        float pulse = pulse(at, time);
        boolean[] shown = new boolean[4];
        Vec3[] normals = normals(back, right);
        for (int i = 0; i < 4; i++) {
            Vec3 n = normals[i];
            BlockPos casing = at.offset(vec(back.add(n)));
            if (!shows(level, casing, n)) {
                continue;
            }
            shown[i] = true;
            Vec3 c = new Vec3(0.5, 0.5, 0.5).add(back).add(n.scale(1.5 + GAP));
            Vec3 v = i == 0 ? back.scale(-1) : UP, u = v.cross(n);
            int[] l = lightAt(level, casing.offset(vec(n)));
            float shade = i == 0 ? 1F : 0.85F;
            double h = 0.3;
            if (active) {
                // The core seen through the glass, lit by itself and tinted by the blue glow
                int[] bright = {15, 15};
                quadTinted(buffer, core, c, u, v, h, bright, (int) (150 + 60 * pulse), (int) (205 + 40 * pulse), 255);
            } else {
                rect(buffer, core, c, u, v, -h, h, -h, h, 0.45F * shade, l);
            }
            Vec3 cf = c.add(n.scale(GAP));
            frame(buffer, steel, cf, u, v, h, h, 0.07, shade, l);
            rect(buffer, steel, cf, u, v, -h, h, -0.025, 0.025, shade * 0.9F, l); // the glass's cross bars
            rect(buffer, steel, cf, u, v, -0.025, 0.025, -h, h, shade * 0.9F, l);
        }
        return shown;
    }

    /** A soft blue halo over each porthole of a running reactor, drawn additively. */
    private static void glow(BlockPos at, Level level, Direction front, double time, boolean[] shown, LegacyBuffer buffer) {
        Vec3 back = step(front.getOpposite()), right = step(front.getCounterClockWise());
        float pulse = pulse(at, time);
        Vec3[] normals = normals(back, right);
        for (int i = 0; i < 4; i++) {
            if (!shown[i]) {
                continue;
            }
            Vec3 n = normals[i];
            Vec3 v = i == 0 ? back.scale(-1) : UP, u = v.cross(n);
            Vec3 c = new Vec3(0.5, 0.5, 0.5).add(back).add(n.scale(1.5 + GAP * 6));
            int alpha = (int) (40 + 40 * pulse);
            halo(buffer, c, u, v, 0.36, 0x3C9BFF, alpha);
            halo(buffer, c.add(n.scale(0.03)), u, v, 0.55, 0x2060FF, alpha / 3);
        }
    }

    private static void halo(LegacyBuffer buffer, Vec3 c, Vec3 u, Vec3 v, double h, int rgb, int alpha) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        Vec3[] p = {c.add(u.scale(-h)).add(v.scale(-h)), c.add(u.scale(h)).add(v.scale(-h)),
                c.add(u.scale(h)).add(v.scale(h)), c.add(u.scale(-h)).add(v.scale(h))};
        for (Vec3 q : p) {
            buffer.pos(q.x, q.y, q.z).color(r, g, b, alpha).endVertex();
        }
    }

    /** A slow breathing of the core's glow, 0..1, its own phase per reactor. */
    private static float pulse(BlockPos at, double time) {
        return (float) (0.5 + 0.5 * Math.sin(time * 0.12 + (at.hashCode() & 31)));
    }

    /** Outward directions of the core's four portholes: top, left, right, back. */
    private static Vec3[] normals(Vec3 back, Vec3 right) {
        return new Vec3[] {UP, right.scale(-1), right, back};
    }

    // ---- shared ----

    /** Whether a formed casing sits here with its face towards {@code n} open to the air. */
    private static boolean shows(Level level, BlockPos pos, Vec3 n) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BlockCasing) || !state.getValue(BlockCasing.FORMED)) {
            return false;
        }
        BlockPos outside = pos.offset(vec(n));
        return !level.getBlockState(outside).isSolidRender(level, outside);
    }

    private static int[] lightAt(Level level, BlockPos pos) {
        int light = light(level, pos);
        return new int[] {light >> 16 & 0xFFFF, light & 0xFFFF};
    }

    private static Vec3 step(Direction d) {
        return new Vec3(d.getStepX(), d.getStepY(), d.getStepZ());
    }

    private static BlockPos vec(Vec3 v) {
        return new BlockPos((int) Math.round(v.x), (int) Math.round(v.y), (int) Math.round(v.z));
    }

    /** A rim of width {@code w} just inside a window of half sizes hu by hv. */
    private static void frame(LegacyBuffer buffer, TextureAtlasSprite sprite, Vec3 c, Vec3 u, Vec3 v, double hu, double hv,
                              double w, float shade, int[] l) {
        rect(buffer, sprite, c, u, v, -hu - w, hu + w, hv, hv + w, shade, l);
        rect(buffer, sprite, c, u, v, -hu - w, hu + w, -hv - w, -hv, shade, l);
        rect(buffer, sprite, c, u, v, -hu - w, -hu, -hv, hv, shade, l);
        rect(buffer, sprite, c, u, v, hu, hu + w, -hv, hv, shade, l);
    }

    /** A rectangle in the face through {@code c}, spanned by u and v; u × v points out of the face. */
    private static void rect(LegacyBuffer buffer, TextureAtlasSprite sprite, Vec3 c, Vec3 u, Vec3 v,
                             double u1, double u2, double v1, double v2, float shade, int[] l) {
        float tu1 = (float) (8 + u1 * 16) % 16, tv1 = (float) (8 + v1 * 16) % 16;
        float tu2 = (float) Math.min(16, tu1 + (u2 - u1) * 16), tv2 = (float) Math.min(16, tv1 + (v2 - v1) * 16);
        if (tu1 < 0) {
            tu1 = 0;
        }
        if (tv1 < 0) {
            tv1 = 0;
        }
        quad(buffer, sprite, c.add(u.scale(u1)).add(v.scale(v1)), c.add(u.scale(u2)).add(v.scale(v1)),
                c.add(u.scale(u2)).add(v.scale(v2)), c.add(u.scale(u1)).add(v.scale(v2)), tu1, tu2, tv1, tv2, shade, l, 255);
    }

    /** A full-bright square of the sprite, tinted. */
    private static void quadTinted(LegacyBuffer buffer, TextureAtlasSprite sprite, Vec3 c, Vec3 u, Vec3 v, double h,
                                   int[] l, int r, int g, int b) {
        Vec3[] p = {c.add(u.scale(-h)).add(v.scale(-h)), c.add(u.scale(h)).add(v.scale(-h)),
                c.add(u.scale(h)).add(v.scale(h)), c.add(u.scale(-h)).add(v.scale(h))};
        float[][] t = {{3, 13}, {13, 13}, {13, 3}, {3, 3}};
        for (int i = 0; i < 4; i++) {
            buffer.pos(p[i].x, p[i].y, p[i].z).color(r, g, b, 255).tex(sprite.getU(t[i][0]), sprite.getV(t[i][1]))
                    .lightmap(l[0] << 4, l[1] << 4).endVertex();
        }
    }

    private static void quad(LegacyBuffer buffer, TextureAtlasSprite sprite, Vec3 p1, Vec3 p2, Vec3 p3, Vec3 p4,
                             float u1, float u2, float v1, float v2, float shade, int[] l, int alpha) {
        int c = (int) (255 * Math.min(1F, shade));
        double minU = sprite.getU(u1), maxU = sprite.getU(u2);
        // texture v runs down, the face's v runs up
        double minV = sprite.getV(16 - v2), maxV = sprite.getV(16 - v1);
        buffer.pos(p1.x, p1.y, p1.z).color(c, c, c, alpha).tex(minU, maxV).lightmap(l[0], l[1]).endVertex();
        buffer.pos(p2.x, p2.y, p2.z).color(c, c, c, alpha).tex(maxU, maxV).lightmap(l[0], l[1]).endVertex();
        buffer.pos(p3.x, p3.y, p3.z).color(c, c, c, alpha).tex(maxU, minV).lightmap(l[0], l[1]).endVertex();
        buffer.pos(p4.x, p4.y, p4.z).color(c, c, c, alpha).tex(minU, minV).lightmap(l[0], l[1]).endVertex();
    }
}
