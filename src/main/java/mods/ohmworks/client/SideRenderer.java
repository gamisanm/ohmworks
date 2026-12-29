package mods.ohmworks.client;

import mods.ohmworks.Ohmworks;

import java.util.Locale;

import mods.ohmworks.tile.SideMode;
import mods.ohmworks.tile.TileEnergy;
import mods.ohmworks.tile.TilePort;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;

/** Marks the sides of machines and ports whose mode was changed. */
public class SideRenderer<T extends BlockEntity> extends FastRenderer<T> {

    /** Indexed by {@link SideMode}. */
    static final ResourceLocation[] MARKS = new ResourceLocation[SideMode.values().length];

    static {
        for (SideMode mode : SideMode.values()) {
            MARKS[mode.ordinal()] =
                    new ResourceLocation(Ohmworks.MOD_ID, "block/mark_" + mode.name().toLowerCase(Locale.ROOT));
        }
    }

    /** Corners of each side seen from outside: top left, bottom left, bottom right, top right. */
    private static final int[][][] CORNERS = {
            {{0, 0, 1}, {0, 0, 0}, {1, 0, 0}, {1, 0, 1}},
            {{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}},
            {{1, 1, 0}, {1, 0, 0}, {0, 0, 0}, {0, 1, 0}},
            {{0, 1, 1}, {0, 0, 1}, {1, 0, 1}, {1, 1, 1}},
            {{0, 1, 0}, {0, 0, 0}, {0, 0, 1}, {0, 1, 1}},
            {{1, 1, 1}, {1, 0, 1}, {1, 0, 0}, {1, 1, 0}},
    };
    private static final double GAP = 0.002;

    @Override
    public void renderTileEntityFast(T te, double x, double y, double z, float partialTicks, int destroyStage,
                                     float partial, LegacyBuffer buffer) {
        TileEnergy machine = te instanceof TilePort ? ((TilePort) te).getOwner()
                : te instanceof TileEnergy ? (TileEnergy) te : null;
        if (machine == null || te instanceof TilePort && ((TilePort) te).hatch() != mods.ohmworks.tile.Hatch.PORT) {
            return; // hatches do one thing whatever the controller's sides say
        }
        for (Direction side : Direction.values()) {
            if (!machine.isSideChanged(side)) {
                continue;
            }
            BlockPos outside = te.getBlockPos().relative(side);
            if (getLevel().getBlockState(outside).isSolidRender(getLevel(), outside)) {
                continue;
            }
            TextureAtlasSprite sprite = atlas(MARKS[machine.getMode(side).ordinal()].toString());
            int light = light(getLevel(), outside);
            float shade = side == Direction.UP ? 1F : side == Direction.DOWN ? 0.6F : 0.85F;
            int[][] corners = CORNERS[side.get3DDataValue()];
            for (int i = 0; i < 4; i++) {
                buffer.pos(x + corners[i][0] + side.getStepX() * GAP, y + corners[i][1] + side.getStepY() * GAP,
                                z + corners[i][2] + side.getStepZ() * GAP)
                        .color(shade, shade, shade, 1F)
                        .tex(i < 2 ? sprite.getU0() : sprite.getU1(),
                                i == 0 || i == 3 ? sprite.getV0() : sprite.getV1())
                        .lightmap(light >> 16 & 0xFFFF, light & 0xFFFF)
                        .endVertex();
            }
        }
    }
}
