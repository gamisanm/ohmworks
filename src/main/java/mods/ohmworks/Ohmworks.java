package mods.ohmworks;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Ohmworks.MOD_ID)
public class Ohmworks {

    public static final String MOD_ID = "ohmworks";
    public static final String MOD_NAME = "Ohmworks";

    public Ohmworks() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, ModSettings.SPEC, MOD_ID + ".toml");
        ModSounds.REGISTER.register(bus);
        mods.ohmworks.gui.Menus.REGISTER.register(bus);
        mods.ohmworks.compat.Compat.registerGases(bus);
        bus.addListener(this::setup);
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            mods.ohmworks.guide.FormedTrigger.register();
            net.minecraftforge.common.world.ForgeChunkManager.setForcedChunkLoadingCallback(MOD_ID,
                    mods.ohmworks.tile.TileTower::validate);
        });
    }
}
