package mods.ohmworks.client;

import mods.ohmworks.ModContent;
import mods.ohmworks.Tags;
import mods.ohmworks.fluid.ModFluids;
import mods.ohmworks.item.ItemCircuit;
import mods.ohmworks.item.ItemFluidCell;
import mods.ohmworks.tile.TileEnergy;
import mods.ohmworks.tile.TilePort;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ColorHandlerEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = Tags.MOD_ID, value = Side.CLIENT)
public final class ClientEvents {

    private ClientEvents() {}

    @SubscribeEvent
    public static void registerModels(ModelRegistryEvent event) {
        if (ModContent.CRUDE_OIL_BLOCK instanceof mods.ohmworks.fluid.BlockCrudeOil) {
            ModelLoader.setCustomStateMapper(ModContent.CRUDE_OIL_BLOCK, new net.minecraft.client.renderer.block.statemap.StateMapperBase() {
                @Override
                protected ModelResourceLocation getModelResourceLocation(net.minecraft.block.state.IBlockState state) {
                    return new ModelResourceLocation(new ResourceLocation(Tags.MOD_ID, "crude_oil"), "fluid");
                }
            });
        }
        if (ModContent.WASTE_BLOCK instanceof mods.ohmworks.fluid.BlockWaste) {
            ModelLoader.setCustomStateMapper(ModContent.WASTE_BLOCK, new net.minecraft.client.renderer.block.statemap.StateMapperBase() {
                @Override
                protected ModelResourceLocation getModelResourceLocation(net.minecraft.block.state.IBlockState state) {
                    return new ModelResourceLocation(new ResourceLocation(Tags.MOD_ID, "chemical_waste"), "fluid");
                }
            });
        }
        for (Block block : ModContent.BLOCKS) {
            model(Item.getItemFromBlock(block));
        }
        ModContent.ITEMS.values().forEach(ClientEvents::model);
        ClientRegistry.bindTileEntitySpecialRenderer(TileEnergy.class, new SideRenderer<>());
        ClientRegistry.bindTileEntitySpecialRenderer(TilePort.class, new SideRenderer<>());
        ClientRegistry.bindTileEntitySpecialRenderer(mods.ohmworks.shaft.TileShaft.class, new ShaftRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(mods.ohmworks.line.TilePylon.class, new LineRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(mods.ohmworks.tile.TileTower.class, new TowerRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(mods.ohmworks.tile.TileRiver.class, new WheelRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(mods.ohmworks.tile.TileTransferArm.class, new ArmRenderer());
    }

    @SubscribeEvent
    public static void registerSprites(TextureStitchEvent.Pre event) {
        if (event.getMap() == Minecraft.getMinecraft().getTextureMapBlocks()) {
            for (ResourceLocation mark : SideRenderer.MARKS) {
                event.getMap().registerSprite(mark);
            }
            if (!ModFluids.OWN.isEmpty()) {
                event.getMap().registerSprite(ModFluids.GAS_STILL);
                event.getMap().registerSprite(ModFluids.GAS_FLOW);
            }
            event.getMap().registerSprite(ModFluids.OIL_STILL);
            event.getMap().registerSprite(ModFluids.OIL_FLOW);
            event.getMap().registerSprite(new net.minecraft.util.ResourceLocation(Tags.MOD_ID, "blocks/shaft"));
            event.getMap().registerSprite(new net.minecraft.util.ResourceLocation(Tags.MOD_ID, "blocks/bronze_block"));
            event.getMap().registerSprite(new net.minecraft.util.ResourceLocation(Tags.MOD_ID, "blocks/shape/steel"));
            event.getMap().registerSprite(new net.minecraft.util.ResourceLocation(Tags.MOD_ID, "blocks/belt"));
            event.getMap().registerSprite(new net.minecraft.util.ResourceLocation(Tags.MOD_ID, "blocks/line_wire"));
            for (Block block : ModContent.BLOCKS) {
                if (block instanceof mods.ohmworks.block.BlockCasing) {
                    for (int mask = 0; mask < 16; mask++) {
                        event.getMap().registerSprite(connected(block, mask));
                    }
                }
            }
        }
    }

    private static ResourceLocation connected(Block block, int mask) {
        return new ResourceLocation(Tags.MOD_ID, "blocks/ctm/" + block.getRegistryName().getPath() + "_" + mask);
    }

    /** Formed casings get the model that joins them into one panel. */
    @SubscribeEvent
    public static void bakeModels(net.minecraftforge.client.event.ModelBakeEvent event) {
        net.minecraft.client.renderer.texture.TextureMap map = Minecraft.getMinecraft().getTextureMapBlocks();
        for (Block block : ModContent.BLOCKS) {
            if (block instanceof mods.ohmworks.block.BlockCasing) {
                net.minecraft.client.renderer.block.model.ModelResourceLocation key =
                        new net.minecraft.client.renderer.block.model.ModelResourceLocation(block.getRegistryName(), "formed=true");
                net.minecraft.client.renderer.block.model.IBakedModel plain = event.getModelRegistry().getObject(key);
                if (plain == null) {
                    continue;
                }
                net.minecraft.client.renderer.texture.TextureAtlasSprite[] sprites = new net.minecraft.client.renderer.texture.TextureAtlasSprite[16];
                for (int mask = 0; mask < 16; mask++) {
                    sprites[mask] = map.getAtlasSprite(connected(block, mask).toString());
                }
                event.getModelRegistry().putObject(key, new ConnectedModel(plain, sprites));
            }
        }
    }

    @SubscribeEvent
    public static void registerColors(ColorHandlerEvent.Item event) {
        event.getItemColors().registerItemColorHandler((stack, tint) -> tint == 1 ? ItemFluidCell.color(stack) : -1,
                ModContent.ITEMS.get("fluid_cell"));
    }

    private static void model(Item item) {
        int last = item instanceof ItemCircuit ? ItemCircuit.MAX : 0;
        for (int meta = 0; meta <= last; meta++) {
            ModelLoader.setCustomModelResourceLocation(item, meta,
                    new ModelResourceLocation(item.getRegistryName(), "inventory"));
        }
    }
}
