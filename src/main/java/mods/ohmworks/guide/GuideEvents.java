package mods.ohmworks.guide;

import mods.ohmworks.ModContent;
import mods.ohmworks.ModSettings;
import mods.ohmworks.Tags;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;

/** A new player gets the handbook once, and a word on where to look. */
@Mod.EventBusSubscriber(modid = Tags.MOD_ID)
public final class GuideEvents {

    private static final String GIVEN = Tags.MOD_ID + ":handbook";

    private GuideEvents() {}

    @SubscribeEvent
    public static void loggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        EntityPlayer player = event.player;
        if (!ModSettings.giveHandbook || player.world.isRemote) {
            return;
        }
        NBTTagCompound data = player.getEntityData();
        NBTTagCompound kept = data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        if (kept.getBoolean(GIVEN) || oldHandbook(kept)) {
            return;
        }
        kept.setBoolean(GIVEN, true);
        data.setTag(EntityPlayer.PERSISTED_NBT_TAG, kept);
        if (!player.inventory.addItemStackToInventory(ModContent.stack("handbook", 1))) {
            player.dropItem(ModContent.stack("handbook", 1), false);
        }
        player.sendMessage(new TextComponentTranslation("message.ohmworks.welcome"));
    }

    /** A handbook already given under one of the mod's old names. */
    private static boolean oldHandbook(NBTTagCompound kept) {
        for (String old : mods.ohmworks.world.Migration.OLD) {
            if (kept.getBoolean(old + ":handbook")) {
                return true;
            }
        }
        return false;
    }
}
