package mods.ohmworks.client;

import mods.ohmworks.Ohmworks;

import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.tile.TileTransferArm;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * The transfer arm's moving part: a turret on the base, a boom and a gripper. At rest the boom points back, over
 * what the arm takes from; each swing turns it round to the front and back again. The base is the
 * block model (tools/shapes.py).
 */
public class ArmRenderer extends SideRenderer<TileTransferArm> {

    private static final double PX = 1 / 16D;

    @Override
    public void renderTileEntityFast(TileTransferArm te, double x, double y, double z, float partialTicks, int destroyStage,
                                     float partial, LegacyBuffer buffer) {
        super.renderTileEntityFast(te, x, y, z, partialTicks, destroyStage, partial, buffer);
        BlockState state = te.getLevel().getBlockState(te.getBlockPos());
        if (!(state.getBlock() instanceof BlockMachine)) {
            return;
        }
        Direction facing = state.getValue(BlockMachine.FACING);
        int light = light(te.getLevel(), te.getBlockPos().above());
        int sky = light >> 16 & 0xFFFF, block = light & 0xFFFF;
        // Turned about the upright: 0 points back, half a turn points to the front.
        double angle = Math.PI * te.swing(partialTicks);
        Vec3 back = new Vec3(-facing.getStepX(), 0, -facing.getStepZ());
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 d = back.scale(Math.cos(angle)).add(up.cross(back).scale(Math.sin(angle)));
        Vec3 s = d.cross(up);
        Vec3 pivot = new Vec3(x + 0.5, y, z + 0.5);
        TextureAtlasSprite steel = sprite("shape/steel"), dark = sprite("shape/titanium"), orange = sprite("transfer_arm_paint");

        box(buffer, dark, pivot, d, up, s, -2.5, 2.5, 6, 8, -2.5, 2.5, sky, block);     // the turret
        box(buffer, orange, pivot, d, up, s, -1, 1, 8, 13, -1, 1, sky, block);          // the upright
        box(buffer, orange, pivot, d, up, s, -1.5, 7, 12, 14, -1, 1, sky, block);       // the boom, inside the block: a neighbour is never cut into
        box(buffer, steel, pivot, d, up, s, 5.5, 7.5, 9, 12, -1.5, 1.5, sky, block);    // the wrist
        box(buffer, steel, pivot, d, up, s, 5, 7.8, 7, 9, -2, -1.2, sky, block);        // the fingers
        box(buffer, steel, pivot, d, up, s, 5, 7.8, 7, 9, 1.2, 2, sky, block);
    }


    /** A box in the arm's frame, in pixels: along the boom {@code d}, up, and across {@code s}. Drawn both ways round. */
    private static void box(LegacyBuffer buffer, TextureAtlasSprite sprite, Vec3 o, Vec3 d, Vec3 up, Vec3 s,
                            double d1, double d2, double u1, double u2, double s1, double s2, int sky, int block) {
        Vec3[] c = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            double dd = (i & 1) == 0 ? d1 : d2, du = (i & 2) == 0 ? u1 : u2, ds = (i & 4) == 0 ? s1 : s2;
            c[i] = o.add(d.scale(dd * PX)).add(up.scale(du * PX)).add(s.scale(ds * PX));
        }
        int[][] faces = {{0, 4, 6, 2}, {1, 3, 7, 5}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 2, 3, 1}, {4, 5, 7, 6}};
        float[] shades = {0.8F, 0.8F, 0.55F, 1F, 0.7F, 0.9F};
        for (int f = 0; f < faces.length; f++) {
            int[] q = faces[f];
            float w = (float) Math.min(16, Math.max(1, Math.abs(f < 2 ? s2 - s1 : d2 - d1)));
            float h = (float) Math.min(16, Math.max(1, Math.abs(f < 4 ? u2 - u1 : s2 - s1)));
            quad(buffer, sprite, c[q[0]], c[q[1]], c[q[2]], c[q[3]], w, h, shades[f], sky, block);
            quad(buffer, sprite, c[q[3]], c[q[2]], c[q[1]], c[q[0]], w, h, shades[f], sky, block);
        }
    }

    private static void quad(LegacyBuffer buffer, TextureAtlasSprite sprite, Vec3 p1, Vec3 p2, Vec3 p3, Vec3 p4,
                             float u2, float v2, float shade, int sky, int block) {
        int c = (int) (255 * shade);
        double minU = sprite.getU0(), maxU = sprite.getU(u2);
        double minV = sprite.getV0(), maxV = sprite.getV(v2);
        buffer.pos(p1.x, p1.y, p1.z).color(c, c, c, 255).tex(minU, minV).lightmap(sky, block).endVertex();
        buffer.pos(p2.x, p2.y, p2.z).color(c, c, c, 255).tex(maxU, minV).lightmap(sky, block).endVertex();
        buffer.pos(p3.x, p3.y, p3.z).color(c, c, c, 255).tex(maxU, maxV).lightmap(sky, block).endVertex();
        buffer.pos(p4.x, p4.y, p4.z).color(c, c, c, 255).tex(minU, maxV).lightmap(sky, block).endVertex();
    }
}
