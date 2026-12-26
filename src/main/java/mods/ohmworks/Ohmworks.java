package mods.ohmworks;

import mods.ohmworks.gui.GuiHandler;
import java.io.File;

import mods.ohmworks.recipe.RecipeLoader;
import mods.ohmworks.world.OreGenerator;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.registry.GameRegistry;

@Mod(modid = Tags.MOD_ID, name = Tags.MOD_NAME, version = Tags.VERSION,
        dependencies = "after:mekanism;after:appliedenergistics2;after:waila")
public class Ohmworks {

    @Mod.Instance(Tags.MOD_ID)
    public static Ohmworks instance;

    public static final CreativeTabs TAB = new CreativeTabs(Tags.MOD_ID) {
        @Override
        public ItemStack createIcon() {
            return new ItemStack(ModContent.CRUSHER);
        }
    };

    private File configDir;

    static {
        net.minecraftforge.fluids.FluidRegistry.enableUniversalBucket();
        mods.ohmworks.world.Migration.copyOldConfig(); // before the settings load
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        configDir = event.getModConfigurationDirectory();
        mods.ohmworks.world.Migration.registerFixes();
        mods.ohmworks.fluid.ModFluids.register();
        mods.ohmworks.compat.Compat.registerGases();
        mods.ohmworks.guide.FormedTrigger.register();
        net.minecraftforge.common.ForgeChunkManager.setForcedChunkLoadingCallback(this, mods.ohmworks.tile.TileTower::reclaim);
        GameRegistry.registerWorldGenerator(new OreGenerator(), 0);
        NetworkRegistry.INSTANCE.registerGuiHandler(this, new GuiHandler());
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ModContent.registerSmelting();
        ModContent.registerShopSmelting();
    }

    /** Machine recipes load last, when every mod has filled the ore dictionary. */
    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        RecipeLoader.loadAll(configDir);
        mods.ohmworks.recipe.RecipeTweaks.apply();
    }
}
