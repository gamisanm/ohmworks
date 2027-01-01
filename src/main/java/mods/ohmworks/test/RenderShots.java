package mods.ohmworks.test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import mods.ohmworks.ModContent;
import mods.ohmworks.Ohmworks;
import mods.ohmworks.block.BlockMachine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Dev only, never shipped: when {@code run/shot.txt} exists, the dev client makes a flat creative world, builds a
 * row of machines, takes screenshots into {@code run/screenshots} and quits. For checking renderers by eye.
 */
@Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID, value = Dist.CLIENT)
public final class RenderShots {

    private static final String WORLD = "ohm_shot";
    private static boolean started;
    private static int ticks = -1;

    private RenderShots() {
    }

    private static boolean wanted() {
        return Files.exists(Minecraft.getInstance().gameDirectory.toPath().resolve("shot.txt"));
    }

    @SubscribeEvent
    public static void onTitle(ScreenEvent.Init.Post event) {
        if (started || !(event.getScreen() instanceof TitleScreen) || !wanted()) {
            return;
        }
        started = true;
        Minecraft mc = Minecraft.getInstance();
        Path dir = mc.gameDirectory.toPath().resolve("saves").resolve(WORLD);
        if (Files.exists(dir)) {
            try (Stream<Path> walk = Files.walk(dir)) {
                for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(p);
                }
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(1L, false, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                        .value().createWorldDimensions());
        ticks = 0;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || ticks < 0 || mc.player == null || mc.level == null) {
            return;
        }
        ticks++;
        MinecraftServer server = mc.getSingleplayerServer();
        if (ticks == 40 && server != null) {
            server.execute(() -> build(server));
        }
        if (ticks == 60 && server != null) {
            server.execute(() -> look(server, 0.5, -57.0, 10.5, 180F, 8F));
        }
        if (ticks == 280) {
            Screenshot.grab(mc.gameDirectory, "shot_front.png", mc.getMainRenderTarget(), m -> { });
            server.execute(() -> look(server, -10.5, -56.5, 5.5, 225F, 10F));
        }
        if (ticks == 340) {
            Screenshot.grab(mc.gameDirectory, "shot_side.png", mc.getMainRenderTarget(), m -> { });
            server.execute(() -> openMachine(server));
        }
        if (ticks == 370) {
            mc.getToasts().clear();
            for (String line : mods.ohmworks.client.GuiHandbook.audit()) {
                System.out.println("HANDBOOK AUDIT: " + line);
            }
            mods.ohmworks.client.GuiHandbook.show("topic:calc_power", 0, "");
        }
        if (ticks == 420) {
            Screenshot.grab(mc.gameDirectory, "shot_gui.png", mc.getMainRenderTarget(), m -> { });
            mods.ohmworks.client.GuiHandbook.show("topic:calc_steam", 0, "");
        }
        if (ticks == 435) {
            Screenshot.grab(mc.gameDirectory, "shot_back.png", mc.getMainRenderTarget(), m -> { });
            mods.ohmworks.client.GuiHandbook.showFor(new net.minecraft.world.item.ItemStack(ModContent.TOKAMAK), null);
        }
        if (ticks == 445) {
            Screenshot.grab(mc.gameDirectory, "shot_machine.png", mc.getMainRenderTarget(), m -> { });
        }
        if (ticks == 460) {
            mc.stop();
        }
    }

    /** Two tokamaks facing south (+z), towards the camera: the left one burning, the right one standing. */
    private static void build(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.setDayTime(6000);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        mods.ohmworks.tile.Pattern pattern = mods.ohmworks.tile.Pattern.tokamak();
        for (int left = 0; left < 2; left++) {
            BlockPos controller = new BlockPos(left == 0 ? -4 : 5, -59, 0);
            for (mods.ohmworks.tile.Pattern.Entry e : pattern.place(controller, Direction.SOUTH)) {
                if (e.kind != mods.ohmworks.tile.Pattern.CONTROLLER) {
                    level.setBlock(e.pos, pattern.expected(e.kind), 3);
                }
            }
            level.setBlock(controller, ModContent.TOKAMAK.defaultBlockState().setValue(BlockMachine.FACING, Direction.SOUTH), 3);
            if (left == 0 && level.getBlockEntity(controller) instanceof mods.ohmworks.tile.TileFusion t) {
                t.tanks.fill(new net.minecraftforge.fluids.FluidStack(mods.ohmworks.fluid.ModFluids.liquidHelium, 8000),
                        net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                t.setPlasma(150, 0.5);
            }
        }
        // the new blocks in a row in front
        List<Block> row = List.of(ModContent.HELIUM_LIQUEFIER, ModContent.FIRST_WALL, ModContent.BREEDING_BLANKET,
                ModContent.SUPERCONDUCTING_COIL, ModContent.CRYOSTAT_CASING);
        for (int i = 0; i < row.size(); i++) {
            BlockState state = row.get(i).defaultBlockState();
            if (state.hasProperty(BlockMachine.FACING)) {
                state = state.setValue(BlockMachine.FACING, Direction.SOUTH).setValue(BlockMachine.ACTIVE, true);
            }
            level.setBlock(new BlockPos(-4 + 2 * i, -60, 5), state, 3);
        }
    }

    /** Items whose art is being checked, laid into the player's inventory. */
    private static final String[] ITEMS = {"breeder_pebbles", "spare_divertor", "tokamak", "helium_liquefier", "plate_tin",
            "plate_bronze", "plate_lead", "plate_titanium", "plate_tungsten", "mold_plate", "mold_rod", "mold_gear",
            "mold_bulb", "injection_mold_panel", "injection_mold_gear", "injection_mold_grate", "injection_mold_board",
            "extrusion_die_sheet", "extrusion_die_tube", "extrusion_die_coating", "upgrade_base", "upgrade_speed",
            "upgrade_efficiency", "upgrade_capacity", "upgrade_ejector"};

    /** A tokamak controller by the player, opened as a right click would. */
    private static void openMachine(MinecraftServer server) {
        look(server, -3.5, -58.0, 3.5, 180F, 10F);
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        for (int i = 0; i < ITEMS.length; i++) {
            net.minecraft.world.item.Item item = net.minecraftforge.registries.ForgeRegistries.ITEMS
                    .getValue(new net.minecraft.resources.ResourceLocation(Ohmworks.MOD_ID, ITEMS[i]));
            player.getInventory().setItem(2 + i, new net.minecraft.world.item.ItemStack(item));
        }
        for (String a : new String[] {"forge_hammer", "bronze", "boiler"}) {
            var adv = server.getAdvancements().getAdvancement(new net.minecraft.resources.ResourceLocation(Ohmworks.MOD_ID, a));
            if (adv != null) {
                for (String c : player.getAdvancements().getOrStartProgress(adv).getRemainingCriteria()) {
                    player.getAdvancements().award(adv, c);
                }
            }
        }
        net.minecraft.core.BlockPos at = new net.minecraft.core.BlockPos(5, -59, 0);
        player.getInventory().selected = 0;
        player.getInventory().setItem(0, net.minecraft.world.item.ItemStack.EMPTY);
        look(server, 5.5, -58.0, 3.5, 180F, 10F);
        if (level.getBlockEntity(at) instanceof mods.ohmworks.tile.TileEnergy tile) {
            mods.ohmworks.gui.Menus.open(player, tile);
        }
    }

    private static void look(MinecraftServer server, double x, double y, double z, float yaw, float pitch) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.teleportTo(server.overworld(), x, y, z, yaw, pitch);
    }
}
