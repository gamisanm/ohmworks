package mods.ohmworks.client;

import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.tile.TileWind;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The wind turbine's rotor: a hub and three long white blades in front of the nacelle (the block model), turning
 * while the turbine makes power. The blades reach well past the block, so the turbine reads from far off.
 */
public class WindRenderer extends SideRenderer<TileWind> {

    /** Radians per tick at work. */
    private static final double SPEED = 0.09;
    private static final double PX = 1 / 16D, CENTER_Y = 7.5 * PX, FRONT = 1.6 * PX;
    private static final double LENGTH = 36;

    @Override
    public boolean shouldRenderOffScreen(TileWind te) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    @Override
    public void renderTileEntityFast(TileWind te, double x, double y, double z, float partialTicks, int destroyStage,
                                     float partial, LegacyBuffer buffer) {
        super.renderTileEntityFast(te, x, y, z, partialTicks, destroyStage, partial, buffer);
        BlockState state = te.getLevel().getBlockState(te.getBlockPos());
        if (!(state.getBlock() instanceof BlockMachine)) {
            return;
        }
        Direction facing = state.getValue(BlockMachine.FACING);
        boolean active = state.getValue(BlockMachine.ACTIVE);
        int light = light(te.getLevel(), te.getBlockPos().above());
        int sky = light >> 16 & 0xFFFF, block = light & 0xFFFF;
        // each rotor starts at its own angle, so a wind farm does not turn in step
        double angle = (active ? (te.getLevel().getGameTime() % 100000 + partialTicks) * SPEED : 0)
                + (te.getBlockPos().hashCode() & 15) * Math.PI / 24;

        Vec3 a = new Vec3(facing.getStepX(), 0, facing.getStepZ());
        Vec3 up = new Vec3(0, 1, 0), side = a.cross(up);
        Vec3 center = new Vec3(x + 0.5, y + CENTER_Y, z + 0.5).add(a.scale(0.5 + FRONT));
        TextureAtlasSprite blade = sprite("shape/porcelain"), steel = sprite("shape/steel");

        // the shaft into the nose, and the hub
        WheelRenderer.box(buffer, steel, center, a, up, side, angle, -2.5, 0.5, -0.8, 0.8, -0.8, 0.8, sky, block);
        WheelRenderer.box(buffer, steel, center, a, up, side, angle, -0.5, 1.5, -2, 2, -2, 2, sky, block);
        for (int i = 0; i < 3; i++) {
            double at = angle + i * 2 * Math.PI / 3;
            // a wide root and a narrow tip, thin along the shaft
            WheelRenderer.box(buffer, blade, center, a, up, side, at, 0, 0.8, 1.8, 14, -1.8, 1.4, sky, block);
            WheelRenderer.box(buffer, blade, center, a, up, side, at, 0.1, 0.7, 14, LENGTH, -1.2, 0.8, sky, block);
        }
    }
}
