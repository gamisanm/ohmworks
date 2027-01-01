package mods.ohmworks.client;

import java.lang.reflect.Field;
import java.util.Map;

import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.resources.ResourceLocation;

/**
 * What the player has done, as the guides of the handbook see it: the progress of advancements, which the server
 * already sends to the client for the advancements screen. The game keeps that map private, so it is found once by
 * its type, the only map among the fields, which holds under any mapping.
 */
public final class GuideProgress {

    private static Field progress;
    private static boolean searched;

    private GuideProgress() {}

    /** Whether the advancement is done; false when it is unknown or not yet sent. */
    public static boolean done(ResourceLocation id) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null) {
            return false;
        }
        ClientAdvancements advancements = connection.getAdvancements();
        Advancement advancement = advancements.getAdvancements().get(id);
        Map<?, ?> map = map(advancements);
        if (advancement == null || map == null) {
            return false;
        }
        Object p = map.get(advancement);
        return p instanceof AdvancementProgress && ((AdvancementProgress) p).isDone();
    }

    private static Map<?, ?> map(ClientAdvancements advancements) {
        if (!searched) {
            searched = true;
            for (Field f : ClientAdvancements.class.getDeclaredFields()) {
                if (Map.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    progress = f;
                    break;
                }
            }
        }
        try {
            return progress == null ? null : (Map<?, ?>) progress.get(advancements);
        } catch (IllegalAccessException e) {
            return null;
        }
    }
}
