package mods.ohmworks.test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import mods.ohmworks.ModContent;
import mods.ohmworks.Ohmworks;
import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.recipe.Recipe;
import mods.ohmworks.recipe.RecipeMap;
import mods.ohmworks.tile.Hatch;
import mods.ohmworks.tile.Pattern;
import mods.ohmworks.tile.TileEnergy;
import mods.ohmworks.tile.TileProcessor;
import mods.ohmworks.tile.TileSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Dev only, never shipped: when {@code run/testworld.txt} exists, the dev client makes a flat creative world with every
 * machine of the mod placed, powered from Mekanism creative energy cubes and filled for a recipe, every multiblock
 * built and formed, and a steam line turning shafts and a belt; then it saves and quits. The world needs nothing of
 * this class to keep running, so it can be copied into a player's instance.
 */
@Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID, value = Dist.CLIENT)
public final class TestWorld {

    private static final String WORLD = "Ohmworks Test World";
    private static final int Y = -60; // the first air layer of the default flat world
    private static boolean started;
    private static int ticks = -1;
    private static final List<String> LOG = new ArrayList<>();

    private TestWorld() {
    }

    private static Path flag() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("testworld.txt");
    }

    @SubscribeEvent
    public static void onTitle(ScreenEvent.Init.Post event) {
        if (started || !(event.getScreen() instanceof TitleScreen) || !Files.exists(flag())) {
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
        GameRules rules = new GameRules();
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                rules, WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(7L, false, false),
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
        if (server == null) {
            return;
        }
        if (ticks == 40) {
            server.execute(() -> {
                try {
                    build(server);
                } catch (Throwable t) {
                    log("BUILD FAILED " + t);
                    for (StackTraceElement e : t.getStackTrace()) {
                        log("  at " + e);
                    }
                }
                writeLog(mc);
            });
        }
        if (ticks == 400) {
            server.execute(() -> {
                report(server);
                writeLog(mc);
            });
        }
        if (ticks == 420) {
            net.minecraft.client.Screenshot.grab(mc.gameDirectory, "testworld.png", mc.getMainRenderTarget(), m -> { });
        }
        // a look at the resonance tower, then back to the spawn before saving
        if (ticks == 440 && TOWER != null) {
            server.execute(() -> {
                net.minecraft.server.level.ServerPlayer p = server.getPlayerList().getPlayers().get(0);
                p.getAbilities().flying = true; // hold still in the air for the shots
                p.onUpdateAbilities();
            });
            server.execute(() -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(),
                    TOWER.getX() + 0.5, TOWER.getY() + 3, TOWER.getZ() - 9.5, 0F, -12F));
        }
        if (ticks == 500) {
            net.minecraft.client.Screenshot.grab(mc.gameDirectory, "testworld_tower.png", mc.getMainRenderTarget(), m -> { });
        }
        // steam for the turbine until its shot, which burns 16 buckets in seconds at full speed
        if (ticks >= 440 && ticks <= 540 && ticks % 5 == 0 && TURBINE != null) {
            server.execute(() -> {
                if (server.overworld().getBlockEntity(TURBINE) instanceof mods.ohmworks.tile.TileTurbine.Steam t) {
                    t.tanks.view(true, false).fill(new FluidStack(mods.ohmworks.fluid.ModFluids.superheatedSteam, 16000),
                            IFluidHandler.FluidAction.EXECUTE);
                }
            });
        }
        // the formed steam turbine and reactor from behind a corner: sight glasses, portholes
        if (ticks == 505 && TURBINE != null) {
            server.execute(() -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(),
                    TURBINE.getX() + 3.4, TURBINE.getY() - 0.2, TURBINE.getZ() - 5.6, 40F, 14F));
        }
        if (ticks == 540) {
            net.minecraft.client.Screenshot.grab(mc.gameDirectory, "testworld_turbine.png", mc.getMainRenderTarget(), m -> { });
        }
        if (ticks == 537) {
            net.minecraft.client.Screenshot.grab(mc.gameDirectory, "testworld_turbine_b.png", mc.getMainRenderTarget(), m -> { });
        }
        if (ticks == 545 && REACTOR != null) {
            server.execute(() -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(),
                    REACTOR.getX() + 2.9, REACTOR.getY() + 0.8, REACTOR.getZ() - 4.4, 40F, 32F));
        }
        if (ticks == 580) {
            net.minecraft.client.Screenshot.grab(mc.gameDirectory, "testworld_reactor.png", mc.getMainRenderTarget(), m -> { });
        }
        if (ticks == 590) {
            server.execute(() -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(),
                    20.5, Y, -8.5, 0F, 20F));
        }
        if (ticks == 620) {
            mc.stop();
        }
    }

    private static void log(String line) {
        LOG.add(line);
        System.out.println("[testworld] " + line);
    }

    private static void writeLog(Minecraft mc) {
        try {
            Files.write(mc.gameDirectory.toPath().resolve("testworld_log.txt"), LOG);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    // ------------------------------------------------------------------ building

    private static final List<BlockPos> CHECK = new ArrayList<>();
    private static BlockPos TOWER, TURBINE, REACTOR;

    private static void build(MinecraftServer server) {
        ServerLevel w = server.overworld();
        w.setDayTime(6000);
        w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        w.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
        w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);

        List<Block> singles = new ArrayList<>();
        List<Block> sources = new ArrayList<>();
        List<Block> multis = new ArrayList<>();
        for (Block block : ForgeRegistries.BLOCKS.getValues()) {
            ResourceLocation id = ForgeRegistries.BLOCKS.getKey(block);
            if (!id.getNamespace().equals(Ohmworks.MOD_ID) || !(block instanceof EntityBlock entity)) {
                continue;
            }
            BlockEntity sample;
            try {
                sample = entity.newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
            } catch (Throwable t) {
                continue;
            }
            if (!(sample instanceof TileEnergy te)) {
                continue;
            }
            if (te.frame != null) {
                multis.add(block);
            } else if (te instanceof mods.ohmworks.tile.TileShaftProcessor || te instanceof mods.ohmworks.tile.TileWind
                    || te instanceof mods.ohmworks.tile.TileRiver) {
                continue; // these stand in the steam line and on their own spots
            } else if (te instanceof TileSource || !te.usesEu()) {
                sources.add(block);
            } else {
                singles.add(block);
            }
        }
        log("singles " + singles.size() + ", sources " + sources.size() + ", multiblocks " + multis.size());

        // a stone floor under everything, so it reads as a hall
        fill(w, new BlockPos(-40, Y - 1, -20), new BlockPos(130, Y - 1, 120), Blocks.SMOOTH_STONE.defaultBlockState());

        // 1. machines on the grid: each with a creative cube behind it, rows of 16 along x
        int i = 0;
        for (Block block : singles) {
            BlockPos p = new BlockPos((i % 16) * 3, Y, (i / 16) * 5);
            i++;
            TileEnergy te = put(w, p, block, Direction.NORTH);
            creativeCube(w, p.south());
            if (te instanceof TileProcessor processor) {
                feed(processor);
            }
            CHECK.add(p);
        }
        int z = ((singles.size() + 15) / 16) * 5 + 4;

        // 2. generators, storages, transformers and the like: on their own row, given fuel where they burn some
        i = 0;
        for (Block block : sources) {
            BlockPos p = new BlockPos((i % 16) * 3, Y, z + (i / 16) * 4);
            i++;
            TileEnergy te = put(w, p, block, Direction.NORTH);
            if (te instanceof TileProcessor processor) {
                feed(processor);
            } else if (te != null && te.slots.inputs > 0) {
                ItemStack coal = new ItemStack(Items.COAL, 64);
                if (te.getInventory().isItemValid(0, coal)) {
                    te.getInventory().setStackInSlot(0, coal);
                }
            }
            if (te instanceof mods.ohmworks.tile.TileBattery) {
                creativeCube(w, p.south()); // a battery takes on every side but its front
            }
            if (te instanceof mods.ohmworks.tile.TileTransformer) {
                creativeCube(w, p.north()); // a step-down transformer takes on its front
            }
            if (te instanceof mods.ohmworks.tile.TileDiesel) {
                tank(te, new FluidStack(mods.ohmworks.fluid.ModFluids.diesel, 16000));
            }
            if (te instanceof mods.ohmworks.tile.TileGeothermal) {
                tank(te, new FluidStack(Fluids.LAVA, 16000));
            }
            if (te instanceof mods.ohmworks.tile.TileFuelCell) {
                tank(te, new FluidStack(mods.ohmworks.fluid.ModFluids.hydrogen, 16000));
                tank(te, new FluidStack(mods.ohmworks.fluid.ModFluids.oxygen, 16000));
            }
            CHECK.add(p);
        }
        z += ((sources.size() + 15) / 16) * 4 + 6;

        // the wind turbine high on a lattice mast (it wants height), the river turbine at a run of flowing water
        BlockPos mast = new BlockPos(-8, Y, -8);
        for (int y = Y; y < 100; y++) {
            w.setBlock(new BlockPos(mast.getX(), y, mast.getZ()), ModContent.LATTICE_MAST.defaultBlockState(), 2);
        }
        BlockPos windPos = new BlockPos(mast.getX(), 100, mast.getZ());
        put(w, windPos, ModContent.WIND_TURBINE, Direction.SOUTH);
        CHECK.add(windPos);
        BlockPos river = new BlockPos(-14, Y, -8);
        put(w, river, ModContent.RIVER_TURBINE, Direction.SOUTH);
        fill(w, river.offset(1, 0, -1), river.offset(5, 0, -1), Blocks.STONE_BRICKS.defaultBlockState());
        fill(w, river.offset(1, 0, 1), river.offset(5, 0, 1), Blocks.STONE_BRICKS.defaultBlockState());
        w.setBlock(river.east(5), Blocks.STONE_BRICKS.defaultBlockState(), 3);
        w.setBlock(river.east(4), Blocks.WATER.defaultBlockState(), 3);
        CHECK.add(river);

        // 3. the steam line: boiler -> engine -> shafts -> gearbox with millstone, crank press, power hammer; a belt to a lathe
        // the engine's controller is in its upper layer: the line stands on a platform one block high
        fill(w, new BlockPos(-36, Y, -4), new BlockPos(-16, Y, 9), Blocks.POLISHED_ANDESITE.defaultBlockState());
        steamLine(w, new BlockPos(-25, Y + 1, 6));

        // 4. every multiblock, built and formed, along rows
        int x = 0;
        int rowDepth = 0;
        for (Block block : multis) {
            TileEnergy sample = (TileEnergy) ((EntityBlock) block).newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
            Pattern pattern = sample.frame.pattern;
            int minX = 0, maxX = 0, minZ = 0, maxZ = 0, minY = 0;
            for (Pattern.Entry e : pattern.place(BlockPos.ZERO, Direction.SOUTH)) {
                minX = Math.min(minX, e.pos.getX());
                maxX = Math.max(maxX, e.pos.getX());
                minZ = Math.min(minZ, e.pos.getZ());
                minY = Math.min(minY, e.pos.getY());
                maxZ = Math.max(maxZ, e.pos.getZ());
            }
            int width = maxX - minX + 1;
            if (x + width > 120) {
                x = 0;
                z += rowDepth + 5;
                rowDepth = 0;
            }
            // room behind for the cube, the controller's face to the south
            // the bottom layer stands on the floor, wherever the controller sits in the pattern
            BlockPos controller = new BlockPos(x - minX, Y - minY, z + 2 - minZ);
            rowDepth = Math.max(rowDepth, maxZ - minZ + 3);
            x += width + 4;
            multiblock(w, controller, block, pattern);
            if (block == ModContent.RESONANCE_TOWER) {
                TOWER = controller;
            }
            if (sample instanceof mods.ohmworks.tile.TileTurbine.Steam) {
                TURBINE = controller;
            }
            if (sample instanceof mods.ohmworks.tile.TileReactor) {
                REACTOR = controller;
            }
        }
        log("done, depth to z " + (z + rowDepth));

        // the player: at the front of the hall, looking along it
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        w.setDefaultSpawnPos(new BlockPos(20, Y, -8), 0F);
        player.teleportTo(w, 20.5, Y, -8.5, 0F, 20F);
        player.getInventory().setItem(0, ModContent.stack("wrench", 1));
        player.getInventory().setItem(1, ModContent.stack("belt", 16));
    }

    private static TileEnergy put(ServerLevel w, BlockPos p, Block block, Direction facing) {
        BlockState s = block.defaultBlockState();
        if (s.hasProperty(BlockMachine.FACING)) {
            s = s.setValue(BlockMachine.FACING, facing);
        }
        w.setBlock(p, s, 3);
        return w.getBlockEntity(p) instanceof TileEnergy te ? te : null;
    }

    private static void fill(ServerLevel w, BlockPos a, BlockPos b, BlockState s) {
        for (BlockPos p : BlockPos.betweenClosed(a, b)) {
            w.setBlock(p, s, 2);
        }
    }

    /** A Mekanism creative energy cube that pushes energy out of every side, never running dry. */
    private static void creativeCube(ServerLevel w, BlockPos p) {
        w.setBlock(p, mekanism.common.registries.MekanismBlocks.CREATIVE_ENERGY_CUBE.getBlock().defaultBlockState(), 3);
        if (!(w.getBlockEntity(p) instanceof mekanism.common.tile.TileEntityEnergyCube cube)) {
            log("no creative cube at " + p.toShortString());
            return;
        }
        var config = cube.configComponent.getConfig(mekanism.common.lib.transmitter.TransmissionType.ENERGY);
        config.fill(mekanism.common.tile.component.config.DataType.OUTPUT);
        config.setEjecting(true);
        for (mekanism.api.RelativeSide side : mekanism.api.RelativeSide.values()) {
            cube.configComponent.sideChanged(mekanism.common.lib.transmitter.TransmissionType.ENERGY, side);
        }
        cube.getEnergyContainer().setEnergy(cube.getEnergyContainer().getMaxEnergy());
        cube.setChanged();
    }

    /** Fills a machine with the inputs of its first plain recipe, four batches' worth. */
    private static void feed(TileProcessor te) {
        RecipeMap map = te.map;
        Recipe chosen = null;
        for (Recipe r : map.list()) {
            if (r.inputs.size() > te.slots.inputs || r.outputs.isEmpty() && r.fluidOutputs.isEmpty() && !map.fuel) {
                continue;
            }
            boolean ok = true;
            for (Recipe.Input in : r.inputs) {
                ok &= in.ingredient.getItems().length > 0;
            }
            if (!ok) {
                continue;
            }
            if (chosen == null || chosen.circuit != 0 && r.circuit == 0) {
                chosen = r;
            }
            if (r.circuit == 0) {
                break;
            }
        }
        if (chosen == null) {
            if (map == RecipeMap.ELECTRIC_FURNACE) {
                te.getInventory().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 64)); // it smelts what a furnace does
            } else {
                log("no recipe to feed " + map.name + " at " + te.getBlockPos().toShortString());
            }
            return;
        }
        for (int i = 0; i < chosen.inputs.size(); i++) {
            ItemStack s = chosen.inputs.get(i).ingredient.getItems()[0].copy();
            s.setCount(s.getMaxStackSize());
            te.getInventory().setStackInSlot(i, s);
        }
        IFluidHandler tanks = te.tanks.view(true, false);
        for (FluidStack fl : chosen.fluidInputs) {
            FluidStack big = fl.copy();
            big.setAmount(fl.getAmount() * 16);
            tanks.fill(big, IFluidHandler.FluidAction.EXECUTE);
        }
        if (chosen.circuit > 0 && te.slots.circuit > 0) {
            te.getInventory().setStackInSlot(te.slots.circuitSlot(), map.circuitItem(chosen.circuit));
        }
        te.setChanged();
    }

    private static void tank(TileEnergy te, FluidStack fluid) {
        int put = te.tanks.view(true, false).fill(fluid, IFluidHandler.FluidAction.EXECUTE);
        if (put == 0) {
            put = te.tanks.view(true, true).fill(fluid, IFluidHandler.FluidAction.EXECUTE);
        }
        if (put == 0) {
            log("no room for " + fluid.getFluid() + " in " + ModContent.name(te.getBlockState().getBlock()));
        }
        te.setChanged();
    }

    private static void multiblock(ServerLevel w, BlockPos controller, Block block, Pattern pattern) {
        List<Pattern.Entry> entries = pattern.place(controller, Direction.SOUTH);
        Set<BlockPos> taken = new HashSet<>();
        for (Pattern.Entry e : entries) {
            taken.add(e.pos);
            if (e.kind != Pattern.CONTROLLER) {
                w.setBlock(e.pos, pattern.expected(e.kind), 3);
            }
        }
        TileEnergy te = put(w, controller, block, Direction.SOUTH);
        String name = ModContent.name(block);
        if (te == null) {
            log("multiblock " + name + ": no tile");
            return;
        }
        // a consumer gets an energy hatch in its back wall, with a creative cube behind it
        if (!(te instanceof TileSource) && te.usesEu()) {
            BlockPos best = null;
            for (Pattern.Entry e : entries) {
                if (e.kind != Pattern.CASING || taken.contains(e.pos.north())) {
                    continue;
                }
                if (best == null || e.pos.getZ() < best.getZ()
                        || e.pos.getZ() == best.getZ() && Math.abs(e.pos.getY() - Y) < Math.abs(best.getY() - Y)) {
                    best = e.pos;
                }
            }
            if (best != null) {
                w.setBlock(best, ForgeRegistries.BLOCKS.getValue(new ResourceLocation(Ohmworks.MOD_ID,
                        Hatch.ENERGY_V.block)).defaultBlockState(), 3);
                creativeCube(w, best.north());
            } else {
                log("multiblock " + name + ": no casing for an energy hatch");
            }
        }
        te.frame.validate(w, controller);
        // the steam turbine and the reactor run, to show their windows lit and turning
        if (te instanceof mods.ohmworks.tile.TileTurbine.Steam) {
            tank(te, new FluidStack(mods.ohmworks.fluid.ModFluids.superheatedSteam, 16000));
        }
        if (te instanceof mods.ohmworks.tile.TileReactor) {
            net.minecraft.world.item.Item rod = ForgeRegistries.ITEMS.getValue(new ResourceLocation(Ohmworks.MOD_ID, "fuel_rod"));
            for (int i = 0; i < 2; i++) {
                te.getInventory().insertItem(i, new net.minecraft.world.item.ItemStack(rod), false);
            }
            tank(te, new FluidStack(mods.ohmworks.fluid.ModFluids.heavyWater, 16000));
            tank(te, new FluidStack(Fluids.WATER, 16000));
        }
        if (!te.frame.isFormed()) {
            log("multiblock " + name + " NOT FORMED: " + te.frame.getProblem() + " needs " + te.frame.getProblemNeed());
        }
        if (te instanceof TileProcessor processor) {
            feed(processor);
        }
        CHECK.add(controller);
    }

    private static void shaft(ServerLevel w, BlockPos p, Direction.Axis axis) {
        w.setBlock(p, ModContent.SHAFT.defaultBlockState().setValue(mods.ohmworks.shaft.BlockShaft.AXIS, axis), 3);
    }

    private static Block block(String name) {
        return ForgeRegistries.BLOCKS.getValue(new ResourceLocation(Ohmworks.MOD_ID, name));
    }

    private static void steamLine(ServerLevel w, BlockPos a) {
        Pattern pattern = ((TileEnergy) ((EntityBlock) ModContent.STEAM_ENGINE).newBlockEntity(BlockPos.ZERO,
                ModContent.STEAM_ENGINE.defaultBlockState())).frame.pattern;
        for (Pattern.Entry e : pattern.place(a, Direction.SOUTH)) {
            if (e.kind != Pattern.CONTROLLER) {
                w.setBlock(e.pos, pattern.expected(e.kind), 3);
            }
        }
        TileEnergy engine = put(w, a, ModContent.STEAM_ENGINE, Direction.SOUTH);
        w.setBlock(a.north(3), block(Hatch.SHAFT.block).defaultBlockState(), 3);
        w.setBlock(a.west().north(), block(Hatch.FLUID_IN.block).defaultBlockState(), 3);

        // the boiler, its water from a pool through a pipe, coal in it and more beside it
        BlockPos boilerPos = a.west(2).north();
        mods.ohmworks.tile.TileBoiler boiler = (mods.ohmworks.tile.TileBoiler) put(w, boilerPos, ModContent.BOILER, Direction.SOUTH);
        boiler.setHeat(mods.ohmworks.tile.TileBoiler.HOT);
        boiler.getInventory().setStackInSlot(0, new ItemStack(Items.COAL, 64));
        boiler.tanks.get(0).fill(new FluidStack(Fluids.WATER, 8000), IFluidHandler.FluidAction.EXECUTE);
        BlockPos pool = boilerPos.west(4);
        fill(w, pool.offset(-1, -1, -1), pool.offset(1, -1, 1), Blocks.STONE_BRICKS.defaultBlockState());
        fill(w, pool.offset(-2, 0, -2), pool.offset(2, 0, 2), Blocks.STONE_BRICKS.defaultBlockState());
        fill(w, pool.offset(-1, 0, -1), pool.offset(1, 0, 1), Blocks.WATER.defaultBlockState());
        for (int i = 2; i <= 3; i++) {
            w.setBlock(pool.east(i), ModContent.FLUID_PIPE.defaultBlockState(), 3);
        }
        if (w.getBlockEntity(pool.east(2)) instanceof mods.ohmworks.pipe.TilePipe pipe) {
            pipe.setMode(Direction.WEST, mods.ohmworks.pipe.TilePipe.Mode.EXTRACT);
        }
        w.setBlock(boilerPos.south(), Blocks.CHEST.defaultBlockState(), 3);
        if (w.getBlockEntity(boilerPos.south()) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
            for (int i = 0; i < 27; i++) {
                chest.setItem(i, new ItemStack(Items.COAL, 64));
            }
        }
        engine.frame.validate(w, a);
        if (!engine.frame.isFormed()) {
            log("steam engine NOT FORMED: " + engine.frame.getProblem() + " needs " + engine.frame.getProblemNeed());
        }
        CHECK.add(a);
        CHECK.add(boilerPos);

        // shafts out of the hatch, a gearbox with three shaft machines on it
        shaft(w, a.north(4), Direction.Axis.Z);
        shaft(w, a.north(5), Direction.Axis.Z);
        w.setBlock(a.north(6), ModContent.GEARBOX.defaultBlockState(), 3);
        machineOnShaft(w, a.north(7), ModContent.MILLSTONE, Direction.NORTH);
        machineOnShaft(w, a.north(6).west(), ModContent.CRANK_PRESS, Direction.WEST);
        machineOnShaft(w, a.north(6).east(), ModContent.POWER_HAMMER, Direction.EAST);

        // a belt from the first shaft to one three blocks east, driving a lathe
        BlockPos b1 = a.north(4);
        BlockPos b2 = b1.east(3);
        shaft(w, b2, Direction.Axis.Z);
        machineOnShaft(w, b2.north(), ModContent.LATHE, Direction.NORTH);
        String why = mods.ohmworks.shaft.ItemBelt.check(w, b1, b2);
        if (why == null) {
            ((mods.ohmworks.shaft.TileShaft) w.getBlockEntity(b1)).setLink(b2);
            ((mods.ohmworks.shaft.TileShaft) w.getBlockEntity(b2)).setLink(b1);
        } else {
            log("belt refused: " + why);
        }
    }

    private static void machineOnShaft(ServerLevel w, BlockPos p, Block block, Direction facing) {
        TileEnergy te = put(w, p, block, facing);
        if (te instanceof TileProcessor processor) {
            feed(processor);
        }
        CHECK.add(p);
    }

    // ------------------------------------------------------------------ the report

    private static void report(MinecraftServer server) {
        ServerLevel w = server.overworld();
        int working = 0;
        for (BlockPos p : CHECK) {
            if (!(w.getBlockEntity(p) instanceof TileEnergy te)) {
                log("MISSING at " + p.toShortString());
                continue;
            }
            String name = ModContent.name(w.getBlockState(p).getBlock());
            boolean active = w.getBlockState(p).hasProperty(BlockMachine.ACTIVE) && w.getBlockState(p).getValue(BlockMachine.ACTIVE);
            working += active ? 1 : 0;
            log((active ? "ON   " : "off  ") + name + (active ? "" : " [" + te.idle() + (te.neededFluid() != null ? " " + te.neededFluid().getFluidType().getDescriptionId() : "") + "]") + " at " + p.toShortString() + " energy " + te.getEnergy() + "/"
                    + te.getCapacity() + " progress " + te.getProgress() + "/" + te.getProgressMax()
                    + (te.frame != null ? " formed " + te.frame.isFormed() + (te.frame.isFormed() ? "" : " problem " + te.frame.getProblem() + " needs " + te.frame.getProblemNeed() + " found " + w.getBlockState(te.frame.getProblem() == null ? p : te.frame.getProblem()).getBlock()) : ""));
            if (te instanceof mods.ohmworks.tile.TileBattery || te instanceof mods.ohmworks.tile.TileTransformer) {
                var fe = te.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, Direction.SOUTH)
                        .orElse(null);
                log("     back FE " + (fe == null ? "none" : "canReceive " + fe.canReceive() + " sim " + fe.receiveEnergy(1000, true))
                        + "; mode " + te.getMode(Direction.SOUTH) + "; behind " + w.getBlockState(p.south()).getBlock()
                        + (w.getBlockEntity(p.south()) instanceof mekanism.common.tile.TileEntityEnergyCube cube
                        ? " cube " + cube.getEnergyContainer().getEnergy() + " ejecting " + cube.configComponent.getConfig(
                        mekanism.common.lib.transmitter.TransmissionType.ENERGY).isEjecting() : ""));
            }
            if (!active && te instanceof TileProcessor proc && proc.getRecipe() == null) {
                StringBuilder inv = new StringBuilder();
                for (int s = 0; s < te.getInventory().getSlots(); s++) {
                    if (!te.getInventory().getStackInSlot(s).isEmpty()) {
                        inv.append(' ').append(s).append('=').append(te.getInventory().getStackInSlot(s));
                    }
                }
                log("     no recipe; slots" + inv + "; fluids " + te.tanks.inputContents() + "; circuit " + proc.circuit()
                        + "; class " + te.powerClass());
            }
        }
        log("active " + working + " of " + CHECK.size());
    }
}
