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

    // ---------------------------------------------------------------- planning: a building not started yet

    /** The multiblock being planned from its JEI page, or null. */
    @Nullable
    private static net.minecraft.world.level.block.Block planBlock;
    @Nullable
    private static Pattern planPattern;
    private static long planUntil;
    /** Where the planned controller goes now and which way its front looks; null while the player looks at no block. */
    @Nullable
    private static BlockPos planAt;
    private static Direction planFront = Direction.NORTH;

    /**
     * Client side, from the JEI page: the whole building follows the player's look, its front row on the block looked
     * at and facing the player. Placing the controller there turns this into the usual preview of that controller.
     */
    public static void plan(net.minecraft.world.level.block.Block block, Pattern pattern) {
        Minecraft mc = Minecraft.getInstance();
        boolean same = block == planBlock;
        planBlock = same ? null : block;
        planPattern = same ? null : pattern;
        planAt = null;
        if (mc.level != null) {
            planUntil = mc.level.getGameTime() + DURATION;
        }
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.translatable(same ? "message.ohmworks.hologram_off"
                    : "message.ohmworks.hologram_plan"), true);
        }
    }

    @SubscribeEvent
    public static void tick(net.minecraftforge.event.TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END || planBlock == null) {
            return;
        }
        if (mc.level == null || mc.player == null || mc.level.getGameTime() > planUntil) {
            planBlock = null;
            planPattern = null;
            return;
        }
        // the controller went in where it was planned: from now on the usual preview checks the real building
        if (planAt != null && mc.level.getBlockState(planAt).getBlock() == planBlock) {
            BlockPos at = planAt;
            planBlock = null;
            planPattern = null;
            planAt = null;
            controller = null;
            toggle(mc.level, at);
            return;
        }
        planAt = null;
        if (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
                && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            BlockPos base = hit.getBlockPos();
            if (!mc.level.getBlockState(base).canBeReplaced()) {
                base = base.relative(hit.getDirection());
            }
            planFront = mc.player.getDirection().getOpposite();
            int lowest = 0;
            for (Pattern.Entry e : planPattern.place(BlockPos.ZERO, planFront)) {
                lowest = Math.min(lowest, e.pos.getY());
            }
            planAt = base.above(-lowest); // the bottom layer stands where the player looks
        }
    }

    private static void renderPlan(RenderLevelStageEvent event, Minecraft mc, Level level) {
        if (planAt == null || planPattern == null) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        VertexConsumer ghosts = buffers.getBuffer(RenderType.translucent());
        RandomSource random = RandomSource.create();
        float pulse = 0.85F + 0.15F * (float) Math.sin(level.getGameTime() * 0.15 + event.getPartialTick() * 0.15);
        for (Pattern.Entry entry : planPattern.place(planAt, planFront)) {
            if (entry.kind == Pattern.AIR) {
                continue;
            }
            boolean isController = entry.kind == Pattern.CONTROLLER;
            BlockState ghost = isController && planBlock.defaultBlockState().hasProperty(BlockMachine.FACING)
                    ? planBlock.defaultBlockState().setValue(BlockMachine.FACING, planFront) : isController ? planBlock.defaultBlockState()
                    : planPattern.expected(entry.kind);
            BakedModel model = mc.getBlockRenderer().getBlockModel(ghost);
            pose.pushPose();
            pose.translate(entry.pos.getX() + 0.5, entry.pos.getY() + 0.5, entry.pos.getZ() + 0.5);
            pose.scale(0.8F, 0.8F, 0.8F);
            pose.translate(-0.5, -0.5, -0.5);
            for (Direction side : SIDES) {
                random.setSeed(42L);
                for (var quad : model.getQuads(ghost, side, random, ModelData.EMPTY, null)) {
                    // the controller in green: it goes in first, right here
                    ghosts.putBulkData(pose.last(), quad, isController ? 0.5F : pulse, isController ? 1F : pulse,
                            isController ? 0.5F : 1F, GHOST_ALPHA, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, true);
                }
            }
            pose.popPose();
        }
        buffers.endBatch(RenderType.translucent());
        VertexConsumer lines = buffers.getBuffer(Xray.LINES);
        LevelRenderer.renderLineBox(pose, lines, new AABB(planAt).inflate(0.01), 0.3F, 1F, 0.3F, 1F);
        buffers.endBatch(Xray.LINES);
        pose.popPose();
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
        if (level != null && planBlock != null) {
            renderPlan(event, mc, level);
        }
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
