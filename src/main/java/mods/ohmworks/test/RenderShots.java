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
            server.execute(() -> look(server, 0.5, -55.5, 16.5, 180F, 18F));
        }
        if (ticks == 140) {
            Screenshot.grab(mc.gameDirectory, "shot_front.png", mc.getMainRenderTarget(), m -> { });
            server.execute(() -> look(server, 6.5, -57.5, 11.5, 180F, 10F));
        }
        if (ticks == 200) {
            Screenshot.grab(mc.gameDirectory, "shot_side.png", mc.getMainRenderTarget(), m -> { });
            server.execute(() -> openMachine(server));
        }
        if (ticks == 230) {
            BlockPos pos = new BlockPos(7, -57, 2);
            mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos)
                            .add(0.5, 0, 0), Direction.EAST, pos, false));
        }
        if (ticks == 280) {
            Screenshot.grab(mc.gameDirectory, "shot_gui.png", mc.getMainRenderTarget(), m -> { });
        }
        if (ticks == 300) {
            mc.stop();
        }
    }

    /** A row along x at z = 0, every machine facing south (+z), towards the camera. */
    private static void build(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.setDayTime(6000);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        // the 3.0 oil machines in a row, facing the camera
        List<Block> row = List.of(ModContent.DESALTER, ModContent.EVAPORATOR, ModContent.HYDROTREATER,
                ModContent.GAS_SEPARATOR, ModContent.COKER, ModContent.VACUUM_DISTILLER, ModContent.PETROL_GENERATOR,
                ModContent.PUMPING_STATION, ModContent.PIPELINE_TERMINAL);
        for (int i = 0; i < row.size(); i++) {
            level.setBlock(new BlockPos(-9 + 2 * i, -60, 0), row.get(i).defaultBlockState()
                    .setValue(BlockMachine.FACING, Direction.SOUTH).setValue(BlockMachine.ACTIVE, i % 2 == 0), 3);
        }
        // a tank 5x5x5 with a glass front
        for (int x = 4; x <= 8; x++) {
            for (int y = -60; y <= -56; y++) {
                for (int z = 4; z <= 8; z++) {
                    boolean edgeX = x == 4 || x == 8, edgeY = y == -60 || y == -56, edgeZ = z == 4 || z == 8;
                    if (!(edgeX || edgeY || edgeZ)) {
                        continue;
                    }
                    Block b = z == 8 && !edgeX && !edgeY ? ModContent.POLYCARBONATE_GLASS : ModContent.TANK_WALL;
                    level.setBlock(new BlockPos(x, y, z), b.defaultBlockState(), 3);
                }
            }
        }
        BlockPos valveAt = new BlockPos(4, -59, 6);
        level.setBlock(valveAt, ModContent.TANK_VALVE.defaultBlockState(), 3);
        if (level.getBlockEntity(valveAt) instanceof mods.ohmworks.tile.TileTankValve valve) {
            valve.scan();
            valve.getStore().fill(new net.minecraftforge.fluids.FluidStack(mods.ohmworks.fluid.ModFluids.lubeOil,
                    valve.capacity() * 3 / 5), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        }
        // a trunk line with a rise: station, pipe, terminal against the valve
        level.setBlock(new BlockPos(-6, -60, 6), ModContent.PUMPING_STATION.defaultBlockState()
                .setValue(BlockMachine.FACING, Direction.EAST), 3);
        for (int x = -5; x <= -1; x++) {
            level.setBlock(new BlockPos(x, -60, 6), ModContent.TRUNK_PIPE.defaultBlockState(), 3);
        }
        for (int x = -1; x <= 2; x++) {
            level.setBlock(new BlockPos(x, -59, 6), ModContent.TRUNK_PIPE.defaultBlockState(), 3);
        }
        level.setBlock(new BlockPos(3, -59, 6), ModContent.PIPELINE_TERMINAL.defaultBlockState()
                .setValue(BlockMachine.FACING, Direction.WEST), 3);
    }

    /** Items whose art is being checked, laid into the player's inventory. */
    private static final String[] ITEMS = {"plate_iron", "plate_copper", "plate_gold", "plate_steel", "plate_tin",
            "plate_bronze", "plate_lead", "plate_titanium", "plate_tungsten", "mold_plate", "mold_rod", "mold_gear",
            "mold_bulb", "injection_mold_panel", "injection_mold_gear", "injection_mold_grate", "injection_mold_board",
            "extrusion_die_sheet", "extrusion_die_tube", "extrusion_die_coating", "upgrade_base", "upgrade_speed",
            "upgrade_efficiency", "upgrade_capacity", "upgrade_ejector"};

    /** A crusher by the player, opened as a right click would. */
    private static void openMachine(MinecraftServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        for (int i = 0; i < ITEMS.length; i++) {
            net.minecraft.world.item.Item item = net.minecraftforge.registries.ForgeRegistries.ITEMS
                    .getValue(new net.minecraft.resources.ResourceLocation(Ohmworks.MOD_ID, ITEMS[i]));
            player.getInventory().setItem(2 + i, new net.minecraft.world.item.ItemStack(item));
        }
        System.out.println("shots: opening the crusher");
        level.setBlock(new BlockPos(7, -57, 2), ModContent.CRUSHER.defaultBlockState()
                .setValue(BlockMachine.FACING, Direction.EAST), 3);
    }

    private static void look(MinecraftServer server, double x, double y, double z, float yaw, float pitch) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.teleportTo(server.overworld(), x, y, z, yaw, pitch);
    }
}
