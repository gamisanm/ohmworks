package mods.ohmworks.guide;

import mods.ohmworks.Ohmworks;

import mods.ohmworks.ModContent;
import mods.ohmworks.ModSettings;
import net.minecraft.world.entity.player.Player;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

/** A new player gets the handbook once, and a word on where to look. */
@Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID)
public final class GuideEvents {

    private static final String GIVEN = Ohmworks.MOD_ID + ":handbook";

    private GuideEvents() {}

    @SubscribeEvent
    public static void loggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        Player player = event.getEntity();
        if (!ModSettings.giveHandbook || player.level().isClientSide) {
            return;
        }
        CompoundTag data = player.getPersistentData();
        CompoundTag kept = data.getCompound(Player.PERSISTED_NBT_TAG);
        if (kept.getBoolean(GIVEN)) {
            return;
        }
        kept.putBoolean(GIVEN, true);
        data.put(Player.PERSISTED_NBT_TAG, kept);
        if (!player.getInventory().add(ModContent.stack("handbook", 1))) {
            player.drop(ModContent.stack("handbook", 1), false);
        }
        player.sendSystemMessage(Component.translatable("message.ohmworks.welcome"));
    }
}
