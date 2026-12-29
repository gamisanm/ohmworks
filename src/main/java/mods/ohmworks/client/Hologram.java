package mods.ohmworks.client;

import java.util.OptionalDouble;

import javax.annotation.Nullable;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import mods.ohmworks.Ohmworks;
import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.tile.MultiblockFrame;
import mods.ohmworks.tile.Pattern;
import mods.ohmworks.tile.TileEnergy;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The building preview of a multiblock: blocks still missing are drawn as see-through ghosts, wrong blocks get a red
 * frame. Shown after sneak-clicking a controller with an empty hand, until that is done again or a minute passes.
 */
@Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID, value = Dist.CLIENT)
public final class Hologram {

    private static final long DURATION = 20 * 60;
    private static final float GHOST_ALPHA = 0.45F;

    @Nullable
    private static BlockPos controller;
    @Nullable
    private static ResourceKey<Level> dimension;
    private static long until;

    private Hologram() {
    }

    /** Client side. */
    public static void toggle(Level level, BlockPos pos) {
        boolean same = pos.equals(controller) && level.dimension().equals(dimension);
        controller = same ? null : pos;
        dimension = level.dimension();
        until = level.getGameTime() + DURATION;
        Minecraft.getInstance().player.displayClientMessage(Component.translatable(
                same ? "message.ohmworks.hologram_off" : "message.ohmworks.hologram_on"), true);
    }

    @Nullable
    public static BlockPos shown() {
        return controller;
    }

    private static boolean occupied(Level level, BlockPos pos) {
        return !level.isEmptyBlock(pos) && !level.getBlockState(pos).canBeReplaced();
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (controller == null || level == null) {
            return;
        }
        BlockEntity tile = level.getBlockEntity(controller);
        if (!level.dimension().equals(dimension) || level.getGameTime() > until
                || !(tile instanceof TileEnergy) || ((TileEnergy) tile).frame == null) {
            controller = null;
            return;
        }
        Pattern pattern = ((TileEnergy) tile).frame.pattern;
        BlockState state = level.getBlockState(controller);
        if (!(state.getBlock() instanceof BlockMachine)) {
            return;
        }
        float t = event.getPartialTick();
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);

        // Missing blocks: shrunken, pulsing, see-through ghosts.
        VertexConsumer ghosts = buffers.getBuffer(RenderType.translucent());
        RandomSource random = RandomSource.create();
        float pulse = 0.85F + 0.15F * (float) Math.sin(level.getGameTime() * 0.15 + t * 0.15);
        for (Pattern.Entry entry : pattern.place(controller, state)) {
            if (entry.kind == Pattern.CONTROLLER || entry.kind == Pattern.AIR) {
                continue;
            }
            if (MultiblockFrame.check(level, pattern, entry) == null || occupied(level, entry.pos)) {
                continue; // right, or wrong and framed in red below
            }
            BlockState ghost = pattern.expected(entry.kind);
            BakedModel model = mc.getBlockRenderer().getBlockModel(ghost);
            pose.pushPose();
            pose.translate(entry.pos.getX() + 0.5, entry.pos.getY() + 0.5, entry.pos.getZ() + 0.5);
            pose.scale(0.8F, 0.8F, 0.8F);
            pose.translate(-0.5, -0.5, -0.5);
            for (Direction side : SIDES) {
                random.setSeed(42L);
                for (var quad : model.getQuads(ghost, side, random, ModelData.EMPTY, null)) {
                    ghosts.putBulkData(pose.last(), quad, pulse, 1F, 1F, GHOST_ALPHA,
                            LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, true);
                }
            }
            pose.popPose();
        }
        buffers.endBatch(RenderType.translucent());

        // Wrong blocks: a red frame, seen through walls.
        VertexConsumer lines = buffers.getBuffer(Xray.LINES);
        for (Pattern.Entry entry : pattern.place(controller, state)) {
            if (entry.kind == Pattern.CONTROLLER) {
                continue;
            }
            BlockPos wrong = null;
            if (MultiblockFrame.check(level, pattern, entry) != null) {
                if (entry.kind == Pattern.AIR || occupied(level, entry.pos)) {
                    wrong = entry.pos;
                }
            } else if (entry.kind == Pattern.CHIMNEY && !MultiblockFrame.chimneyClear(level, entry.pos)) {
                wrong = entry.pos.above();
            }
            if (wrong != null) {
                LevelRenderer.renderLineBox(pose, lines, new AABB(wrong).inflate(0.01), 1F, 0.15F, 0.1F, 1F);
            }
        }
        buffers.endBatch(Xray.LINES);
        pose.popPose();
    }

    private static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH,
            Direction.WEST, Direction.EAST};

    /** Thick lines drawn over everything, depth ignored. A subclass only to reach the render state pieces. */
    private abstract static class Xray extends RenderType {

        static final RenderType LINES = create(Ohmworks.MOD_ID + ":xray_lines", DefaultVertexFormat.POSITION_COLOR_NORMAL,
                VertexFormat.Mode.LINES, 256, false, false, CompositeState.builder()
                        .setShaderState(RENDERTYPE_LINES_SHADER)
                        .setLineState(new LineStateShard(OptionalDouble.of(3)))
                        .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setWriteMaskState(COLOR_WRITE)
                        .setCullState(NO_CULL)
                        .setDepthTestState(NO_DEPTH_TEST)
                        .createCompositeState(false));

        private Xray(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort,
                     Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }
    }
}
