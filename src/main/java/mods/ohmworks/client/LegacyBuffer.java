package mods.ohmworks.client;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * The old chained vertex calls, {@code pos().color().tex().lightmap().endVertex()}, over a {@link VertexConsumer}:
 * each call only notes its value, and {@link #endVertex()} sends them in the order the consumer's format wants.
 * Positions go through the pose, so the renderers keep drawing relative to their block.
 */
public final class LegacyBuffer {

    private final VertexConsumer out;
    private final Matrix4f matrix;
    private final Matrix3f normal;
    /** Whether the format has texture, light and normal, as block layers do; otherwise only position and colour. */
    private final boolean textured;
    private float x, y, z, u, v;
    private int r = 255, g = 255, b = 255, a = 255, light = 0xF000F0;

    public LegacyBuffer(PoseStack.Pose pose, VertexConsumer out, boolean textured) {
        this.out = out;
        this.matrix = pose.pose();
        this.normal = pose.normal();
        this.textured = textured;
    }

    public LegacyBuffer pos(double x, double y, double z) {
        this.x = (float) x;
        this.y = (float) y;
        this.z = (float) z;
        return this;
    }

    public LegacyBuffer color(int r, int g, int b, int a) {
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
        return this;
    }

    public LegacyBuffer color(float r, float g, float b, float a) {
        return color((int) (r * 255), (int) (g * 255), (int) (b * 255), (int) (a * 255));
    }

    public LegacyBuffer tex(double u, double v) {
        this.u = (float) u;
        this.v = (float) v;
        return this;
    }

    /** The two halves of a packed light value: sky in the high one, block in the low one. */
    public LegacyBuffer lightmap(int sky, int block) {
        this.light = sky << 16 | block & 0xFFFF;
        return this;
    }

    public void endVertex() {
        out.vertex(matrix, x, y, z).color(r, g, b, a);
        if (textured) {
            out.uv(u, v).uv2(light).normal(normal, 0, 1, 0);
        }
        out.endVertex();
    }
}
