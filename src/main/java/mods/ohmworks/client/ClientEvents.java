package mods.ohmworks.client;

import java.util.Map;

import mods.ohmworks.ModContent;
import mods.ohmworks.Ohmworks;
import mods.ohmworks.block.BlockCasing;
import mods.ohmworks.gui.GuiMachine;
import mods.ohmworks.gui.Menus;
import mods.ohmworks.item.ItemFluidCell;
import mods.ohmworks.line.TilePylon;
import mods.ohmworks.shaft.TileShaft;
import mods.ohmworks.tile.TileEnergy;
import mods.ohmworks.tile.TilePort;
import mods.ohmworks.tile.TileRiver;
import mods.ohmworks.tile.TileTower;
import mods.ohmworks.tile.TileTransferArm;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Client set-up on the mod bus: screens, renderers, the formed casings' model and the fluid cell's tint. */
@Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientEvents {

    private ClientEvents() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(Menus.MACHINE.get(), GuiMachine::new);
            Item cell = ModContent.ITEMS.get("fluid_cell");
            if (cell != null) {
                ItemProperties.register(cell, new ResourceLocation("filled"),
                        (stack, level, entity, seed) -> ItemFluidCell.contents(stack) == null ? 0 : 1);
            }
        });
    }

    /** Each kind of machine gets the renderer of the most specific class it is. */
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        for (Map.Entry<String, BlockEntityType<?>> entry : ModContent.TYPES.entrySet()) {
            BlockEntity sample = ModContent.sample(entry.getKey());
            BlockEntityRendererProvider<BlockEntity> provider = provider(sample);
            if (provider != null) {
                @SuppressWarnings("unchecked")
                BlockEntityType<BlockEntity> type = (BlockEntityType<BlockEntity>) entry.getValue();
                event.registerBlockEntityRenderer(type, provider);
            }
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockEntityRendererProvider<BlockEntity> provider(BlockEntity sample) {
        if (sample instanceof TileShaft) {
            return context -> (net.minecraft.client.renderer.blockentity.BlockEntityRenderer) new ShaftRenderer();
        }
        if (sample instanceof TilePylon) {
            return context -> (net.minecraft.client.renderer.blockentity.BlockEntityRenderer) new LineRenderer();
        }
        if (sample instanceof TileTower) {
            return context -> (net.minecraft.client.renderer.blockentity.BlockEntityRenderer) new TowerRenderer();
        }
        if (sample instanceof TileRiver) {
            return context -> (net.minecraft.client.renderer.blockentity.BlockEntityRenderer) new WheelRenderer();
        }
        if (sample instanceof mods.ohmworks.tile.TileWind) {
            return context -> (net.minecraft.client.renderer.blockentity.BlockEntityRenderer) new WindRenderer();
        }
        if (sample instanceof TileTransferArm) {
            return context -> (net.minecraft.client.renderer.blockentity.BlockEntityRenderer) new ArmRenderer();
        }
        if (sample instanceof mods.ohmworks.tile.TileReactor || sample instanceof mods.ohmworks.tile.TileTurbine.Steam
                || sample instanceof mods.ohmworks.tile.TileFusion) {
            return context -> new FormedRenderer();
        }
        if (sample instanceof mods.ohmworks.tile.TileTankValve) {
            return context -> (net.minecraft.client.renderer.blockentity.BlockEntityRenderer) new TankRenderer();
        }
        if (sample instanceof TileEnergy || sample instanceof TilePort) {
            return context -> new SideRenderer<BlockEntity>();
        }
        return null;
    }

    private static ResourceLocation connected(Block block, int mask) {
        return new ResourceLocation(Ohmworks.MOD_ID, "block/ctm/" + ModContent.name(block) + "_" + mask);
    }

    /** Formed casings get the model that joins them into one panel. */
    @SubscribeEvent
    public static void bakeModels(ModelEvent.ModifyBakingResult event) {
        Map<ResourceLocation, BakedModel> models = event.getModels();
        for (Block block : ModContent.BLOCKS) {
            if (block instanceof BlockCasing) {
                ModelResourceLocation key = new ModelResourceLocation(new ResourceLocation(Ohmworks.MOD_ID, ModContent.name(block)), "formed=true");
                BakedModel plain = models.get(key);
                if (plain == null) {
                    continue;
                }
                ResourceLocation[] names = new ResourceLocation[16];
                for (int mask = 0; mask < 16; mask++) {
                    names[mask] = connected(block, mask);
                }
                models.put(key, new ConnectedModel(plain, names));
            }
        }
    }

    @SubscribeEvent
    public static void registerColors(RegisterColorHandlersEvent.Item event) {
        Item cell = ModContent.ITEMS.get("fluid_cell");
        if (cell != null) {
            event.register((stack, tint) -> tint == 1 ? ItemFluidCell.color(stack) : -1, cell);
        }
    }
}
