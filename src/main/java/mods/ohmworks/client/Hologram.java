package mods.ohmworks.client;

import javax.annotation.Nullable;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import mods.ohmworks.Tags;
import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.tile.MultiblockFrame;
import mods.ohmworks.tile.Pattern;
import mods.ohmworks.tile.TileEnergy;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

/**
 * The building preview of a multiblock: blocks still missing are drawn as see-through ghosts, wrong blocks get a red
 * frame. Shown after sneak-clicking a controller with an empty hand, until that is done again or a minute passes.
 */
@Mod.EventBusSubscriber(modid = Tags.MOD_ID, value = Side.CLIENT)
public final class Hologram {

    private static final long DURATION = 20 * 60;

    @Nullable
    private static BlockPos controller;
    private static int dimension;
    private static long until;

    private Hologram() {
    }

    /** Client side. */
    public static void toggle(World world, BlockPos pos) {
        boolean same = pos.equals(controller) && dimension == world.provider.getDimension();
        controller = same ? null : pos;
        dimension = world.provider.getDimension();
        until = world.getTotalWorldTime() + DURATION;
        Minecraft.getMinecraft().player.sendStatusMessage(new TextComponentTranslation(
                same ? "message.ohmworks.hologram_off" : "message.ohmworks.hologram_on"), true);
    }

    @Nullable
    public static BlockPos shown() {
        return controller;
    }

    @SubscribeEvent
    public static void render(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        World world = mc.world;
        if (controller == null || world == null) {
            return;
        }
        TileEntity tile = world.getTileEntity(controller);
        if (world.provider.getDimension() != dimension || world.getTotalWorldTime() > until
                || !(tile instanceof TileEnergy) || ((TileEnergy) tile).frame == null) {
            controller = null;
            return;
        }
        Pattern pattern = ((TileEnergy) tile).frame.pattern;
        IBlockState state = world.getBlockState(controller);
        if (!(state.getBlock() instanceof BlockMachine)) {
            return;
        }
        Entity eye = mc.getRenderViewEntity();
        if (eye == null) {
            return;
        }
        float t = event.getPartialTicks();
        double cx = eye.lastTickPosX + (eye.posX - eye.lastTickPosX) * t;
        double cy = eye.lastTickPosY + (eye.posY - eye.lastTickPosY) * t;
        double cz = eye.lastTickPosZ + (eye.posZ - eye.lastTickPosZ) * t;

        BlockRendererDispatcher blocks = mc.getBlockRendererDispatcher();
        GlStateManager.pushMatrix();
        GlStateManager.translate(-cx, -cy, -cz);
        mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_CONSTANT_ALPHA, GL11.GL_ONE_MINUS_CONSTANT_ALPHA);
        GL14.glBlendColor(1F, 1F, 1F, 0.45F);
        GlStateManager.disableLighting();
        float pulse = 0.85F + 0.15F * (float) Math.sin(world.getTotalWorldTime() * 0.15 + t * 0.15);
        for (Pattern.Entry entry : pattern.place(controller, state)) {
            if (entry.kind == Pattern.CONTROLLER || entry.kind == Pattern.AIR) {
                continue;
            }
            if (MultiblockFrame.check(world, pattern, entry) == null
                    || !world.isAirBlock(entry.pos) && !world.getBlockState(entry.pos).getMaterial().isReplaceable()) {
                continue; // right, or wrong and framed in red below
            }
            IBlockState ghost = pattern.expected(entry.kind);
            GlStateManager.pushMatrix();
            GlStateManager.translate(entry.pos.getX() + 0.5, entry.pos.getY() + 0.5, entry.pos.getZ() + 0.5);
            GlStateManager.scale(0.8, 0.8, 0.8);
            GlStateManager.translate(-0.5, -0.5, -0.5);
            blocks.getBlockModelRenderer().renderModelBrightnessColor(ghost, blocks.getModelForState(ghost), pulse, 1F, 1F, 1F);
            GlStateManager.popMatrix();
        }
        GL14.glBlendColor(1F, 1F, 1F, 1F);
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);

        // Wrong blocks: a red frame, seen through walls.
        GlStateManager.disableTexture2D();
        GlStateManager.disableDepth();
        GlStateManager.glLineWidth(3F);
        for (Pattern.Entry entry : pattern.place(controller, state)) {
            if (entry.kind == Pattern.CONTROLLER) {
                continue;
            }
            BlockPos wrong = null;
            if (MultiblockFrame.check(world, pattern, entry) != null) {
                if (entry.kind == Pattern.AIR || !world.isAirBlock(entry.pos) && !world.getBlockState(entry.pos).getMaterial().isReplaceable()) {
                    wrong = entry.pos;
                }
            } else if (entry.kind == Pattern.CHIMNEY && !mods.ohmworks.tile.MultiblockFrame.chimneyClear(world, entry.pos)) {
                wrong = entry.pos.up();
            }
            if (wrong != null) {
                RenderGlobal.drawSelectionBoundingBox(new AxisAlignedBB(wrong).grow(0.01), 1F, 0.15F, 0.1F, 1F);
            }
        }
        GlStateManager.enableDepth();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }
}
