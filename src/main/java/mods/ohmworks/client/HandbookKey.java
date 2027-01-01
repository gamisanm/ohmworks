package mods.ohmworks.client;

import com.mojang.blaze3d.platform.InputConstants;
import mods.ohmworks.Ohmworks;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * The handbook key (H by default): over an item in any inventory or in JEI it opens that item's page and comes back
 * to the screen on close; looking at a block in the world it opens the block's page.
 */
@Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID, value = Dist.CLIENT)
public final class HandbookKey {

    public static final KeyMapping KEY = new KeyMapping("key.ohmworks.handbook", KeyConflictContext.UNIVERSAL,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.ohmworks");

    private HandbookKey() {}

    @Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Register {
        private Register() {}

        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) {
            event.register(KEY);
        }
    }

    @SubscribeEvent
    public static void inScreen(ScreenEvent.KeyPressed.Pre event) {
        Screen screen = event.getScreen();
        if (screen instanceof GuiHandbook || screen.getFocused() instanceof EditBox
                || !KEY.isActiveAndMatches(InputConstants.getKey(event.getKeyCode(), event.getScanCode()))) {
            return;
        }
        boolean jei = ModList.get().isLoaded("jei");
        if (jei && JeiPlugin.typing()) {
            return;
        }
        ItemStack stack = ItemStack.EMPTY;
        if (screen instanceof AbstractContainerScreen<?> container && container.getSlotUnderMouse() != null) {
            stack = container.getSlotUnderMouse().getItem();
        }
        if (stack.isEmpty() && jei) {
            stack = JeiPlugin.hoveredItem();
        }
        if (!stack.isEmpty()) {
            GuiHandbook.showFor(stack, screen);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void inWorld(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getAction() != GLFW.GLFW_PRESS || mc.screen != null || mc.level == null
                || !KEY.isActiveAndMatches(InputConstants.getKey(event.getKey(), event.getScanCode()))) {
            return;
        }
        if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            ItemStack stack = mc.level.getBlockState(hit.getBlockPos()).getCloneItemStack(hit, mc.level, hit.getBlockPos(), mc.player);
            if (!stack.isEmpty()) {
                GuiHandbook.showFor(stack, null);
                return;
            }
        }
        GuiHandbook.open();
    }
}
