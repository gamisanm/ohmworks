package mods.ohmworks.test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;

import mods.ohmworks.Ohmworks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.ModListScreen;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Dev only, never shipped: when {@code run/modlist.txt} exists, the dev client opens the Mods screen, selects
 * Ohmworks so its logo shows, takes {@code modlist.png} and quits.
 */
@Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID, value = Dist.CLIENT)
public final class ModListShot {

    private static int ticks = -1;

    private ModListShot() {}

    @SubscribeEvent
    public static void onTitle(ScreenEvent.Init.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (ticks >= 0 || !(event.getScreen() instanceof TitleScreen)
                || !Files.exists(mc.gameDirectory.toPath().resolve("modlist.txt"))) {
            return;
        }
        ticks = 0;
        mc.getWindow().setWindowed(1280, 720);
        mc.setScreen(new ModListScreen(event.getScreen()));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || ticks < 0) {
            return;
        }
        ticks++;
        if (ticks == 20 && mc.screen instanceof ModListScreen screen) {
            try {
                Field listField = ModListScreen.class.getDeclaredField("modList");
                listField.setAccessible(true);
                Object list = listField.get(screen);
                for (Object entry : ((net.minecraft.client.gui.components.AbstractSelectionList<?>) list).children()) {
                    Method info = entry.getClass().getDeclaredMethod("getInfo");
                    info.setAccessible(true);
                    Object modInfo = info.invoke(entry);
                    if (Ohmworks.MOD_ID.equals(((net.minecraftforge.forgespi.language.IModInfo) modInfo).getModId())) {
                        for (Method m : ModListScreen.class.getDeclaredMethods()) {
                            if (m.getName().equals("setSelected") && m.getParameterCount() == 1) {
                                m.setAccessible(true);
                                m.invoke(screen, entry);
                            }
                        }
                    }
                }
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        }
        if (ticks == 40) {
            Screenshot.grab(mc.gameDirectory, "modlist.png", mc.getMainRenderTarget(), m -> { });
        }
        if (ticks == 50) {
            mc.stop();
        }
    }
}
