package mods.ohmworks.client;

import java.util.Locale;

import mods.ohmworks.Tags;
import mods.ohmworks.tile.SideMode;
import mods.ohmworks.tile.TileEnergy;
import mods.ohmworks.tile.TilePort;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.model.animation.FastTESR;

/** Marks the sides of machines and ports whose mode was changed. */
public class SideRenderer<T extends TileEntity> extends FastTESR<T> {

    /** Indexed by {@link SideMode}. */
    static final ResourceLocation[] MARKS = new ResourceLocation[SideMode.values().length];

    static {
        for (SideMode mode : SideMode.values()) {
            MARKS[mode.ordinal()] =
                    new ResourceLocation(Tags.MOD_ID, "blocks/mark_" + mode.name().toLowerCase(Locale.ROOT));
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
                                     float partial, BufferBuilder buffer) {
        TileEnergy machine = te instanceof TilePort ? ((TilePort) te).getOwner()
                : te instanceof TileEnergy ? (TileEnergy) te : null;
        if (machine == null || te instanceof TilePort && ((TilePort) te).hatch() != mods.ohmworks.tile.Hatch.PORT) {
            return; // hatches do one thing whatever the controller's sides say
        }
        for (EnumFacing side : EnumFacing.VALUES) {
            if (!machine.isSideChanged(side)) {
                continue;
            }
            BlockPos outside = te.getPos().offset(side);
            if (getWorld().getBlockState(outside).isOpaqueCube()) {
                continue;
            }
            TextureAtlasSprite sprite = Minecraft.getMinecraft().getTextureMapBlocks()
                    .getAtlasSprite(MARKS[machine.getMode(side).ordinal()].toString());
            int light = getWorld().getCombinedLight(outside, 0);
            float shade = side == EnumFacing.UP ? 1F : side == EnumFacing.DOWN ? 0.6F : 0.85F;
            int[][] corners = CORNERS[side.getIndex()];
            for (int i = 0; i < 4; i++) {
                buffer.pos(x + corners[i][0] + side.getXOffset() * GAP, y + corners[i][1] + side.getYOffset() * GAP,
                                z + corners[i][2] + side.getZOffset() * GAP)
                        .color(shade, shade, shade, 1F)
                        .tex(i < 2 ? sprite.getMinU() : sprite.getMaxU(),
                                i == 0 || i == 3 ? sprite.getMinV() : sprite.getMaxV())
                        .lightmap(light >> 16 & 0xFFFF, light & 0xFFFF)
                        .endVertex();
            }
        }
    }
}
