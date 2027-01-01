package mods.ohmworks.compat;

import mods.ohmworks.Ohmworks;
import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.tile.TileEnergy;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/**
 * What Jade shows over a machine: its progress, the state of its most worn part, its class, and whether its
 * multiblock is complete. Jade shows the energy itself, from the machine's Forge Energy. Loaded only with Jade.
 */
@WailaPlugin
public class JadePlugin implements IWailaPlugin {

    private static final ResourceLocation UID = new ResourceLocation(Ohmworks.MOD_ID, "machine");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Machine.INSTANCE, TileEnergy.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Machine.INSTANCE, BlockMachine.class);
    }

    enum Machine implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof TileEnergy te)) {
                return;
            }
            if (te.getProgressMax() > 0) {
                data.putInt("Progress", te.getProgress() * 100 / te.getProgressMax());
            }
            if (te.parts().length > 0) {
                data.putInt("Integrity", te.getIntegrity());
                data.putBoolean("Broken", te.isBroken());
            }
            if (te.frame != null) {
                data.putBoolean("Formed", te.frame.isFormed());
            }
            if (te.usesEu()) {
                data.putString("Class", te.powerClass().translationKey());
            }
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (data.contains("Formed") && !data.getBoolean("Formed")) {
                tooltip.add(Component.translatable("jade.ohmworks.not_formed").withStyle(ChatFormatting.RED));
            }
            if (data.getBoolean("Broken")) {
                tooltip.add(Component.translatable("gui.ohmworks.broken").withStyle(ChatFormatting.RED));
            } else if (data.contains("Integrity")) {
                int percent = data.getInt("Integrity") * 100 / TileEnergy.INTEGRITY;
                tooltip.add(Component.translatable("jade.ohmworks.integrity", percent)
                        .withStyle(percent < 25 ? ChatFormatting.GOLD : ChatFormatting.GRAY));
            }
            if (data.contains("Progress") && data.getInt("Progress") > 0) {
                tooltip.add(Component.translatable("jade.ohmworks.progress", data.getInt("Progress")));
            }
            if (data.contains("Class")) {
                tooltip.add(Component.translatable("gui.ohmworks.class", Component.translatable(data.getString("Class")))
                        .withStyle(ChatFormatting.GRAY));
            }
            if (!mods.ohmworks.client.HandbookKey.KEY.isUnbound()) {
                tooltip.add(Component.translatable("jade.ohmworks.handbook_key", mods.ohmworks.client.HandbookKey.KEY.getTranslatedKeyMessage())
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }
}
