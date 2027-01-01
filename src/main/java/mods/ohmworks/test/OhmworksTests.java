package mods.ohmworks.test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import mods.ohmworks.Caps;
import mods.ohmworks.ModContent;
import mods.ohmworks.Ohmworks;
import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.recipe.Recipe;
import mods.ohmworks.recipe.RecipeLoader;
import mods.ohmworks.recipe.RecipeMap;
import mods.ohmworks.tile.Pattern;
import mods.ohmworks.tile.TileEnergy;
import mods.ohmworks.tile.TileProcessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * GameTests, run by ./gw.sh runGameTestServer. Development only: the jar task leaves this package out.
 * Templates: data/ohmworks/structures/test (air only, made by tools/empty_structure.py).
 */
@GameTestHolder(Ohmworks.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OhmworksTests {

    private static final String EMPTY = "test/empty", BIG = "test/big";
    private static final int BIG_SIZE = 16;

    private OhmworksTests() {}

    private static <T extends BlockEntity> T machine(GameTestHelper helper, BlockPos at, Block block, Direction facing) {
        BlockStateHolder.set(helper, at, block, facing);
        BlockEntity te = helper.getBlockEntity(at);
        if (te == null) {
            helper.fail("no block entity for " + block, at);
        }
        @SuppressWarnings("unchecked")
        T cast = (T) te;
        return cast;
    }

    private static final class BlockStateHolder {
        static void set(GameTestHelper helper, BlockPos at, Block block, Direction facing) {
            var state = block.defaultBlockState();
            if (state.hasProperty(BlockMachine.FACING)) {
                state = state.setValue(BlockMachine.FACING, facing);
            }
            helper.setBlock(at, state);
        }
    }

    // ------------------------------------------------------------------ data

    @GameTest(template = EMPTY)
    public static void recipesLoaded(GameTestHelper helper) {
        int total = 0;
        for (RecipeMap map : RecipeMap.ALL.values()) {
            total += map.size();
        }
        if (total < 100) {
            helper.fail("only " + total + " machine recipes loaded");
        }
        if (!RecipeLoader.problems.isEmpty()) {
            helper.fail("recipe problems: " + RecipeLoader.problems);
        }
        helper.succeed();
    }

    /** The electric furnace smelts our ore into an ingot by the game's smelting recipes. */
    @GameTest(template = EMPTY, timeoutTicks = 600)
    public static void electricFurnaceSmelts(GameTestHelper helper) {
        TileEnergy furnace = machine(helper, new BlockPos(2, 1, 2), ModContent.ELECTRIC_FURNACE, Direction.NORTH);
        furnace.getInventory().setStackInSlot(0, new ItemStack(ModContent.TIN_ORE, 4));
        helper.onEachTick(() -> furnace.receiveEu(1000));
        ItemStack ingot = mods.ohmworks.material.Materials.get("tin").stack(mods.ohmworks.material.Form.INGOT, 1);
        helper.succeedWhen(() -> {
            for (int slot = furnace.slots.inputs; slot < furnace.slots.inputs + furnace.slots.outputs; slot++) {
                if (furnace.getInventory().getStackInSlot(slot).is(ingot.getItem())) {
                    return;
                }
            }
            helper.fail("no tin ingot yet");
        });
    }

    /** "energy" in a recipe is FE for an electric machine and plain RU for a shaft machine. */
    @GameTest(template = EMPTY)
    public static void recipeEnergyUnits(GameTestHelper helper) {
        String body = "{\"ingredients\":[{\"item\":\"minecraft:diamond\",\"count\":1}],"
                + "\"results\":[{\"item\":\"minecraft:emerald\",\"count\":1}],\"energy\":40}";
        var json = com.google.gson.JsonParser.parseString(body).getAsJsonObject();
        var id = new net.minecraft.resources.ResourceLocation("test", "units");
        int crusher = ((mods.ohmworks.recipe.MachineRecipe) RecipeMap.CRUSHER.serializer.fromJson(id, json)).recipe().eut;
        int mill = ((mods.ohmworks.recipe.MachineRecipe) RecipeMap.MILLSTONE.serializer.fromJson(id, json)).recipe().eut;
        helper.assertTrue(crusher == 10, "40 FE made " + crusher + " units");
        helper.assertTrue(mill == 40, "40 RU made " + mill);
        helper.succeed();
    }

    // ------------------------------------------------------------------ energy

    /** FE in through the capability: 4 FE make one internal unit. */
    @GameTest(template = EMPTY)
    public static void feCapability(GameTestHelper helper) {
        TileEnergy crusher = machine(helper, new BlockPos(2, 1, 2), ModContent.CRUSHER, Direction.NORTH);
        IEnergyStorage fe = Caps.get(crusher, ForgeCapabilities.ENERGY, Direction.UP);
        if (fe == null) {
            helper.fail("crusher has no FE capability");
            return;
        }
        int before = crusher.getEnergy();
        int took = fe.receiveEnergy(400, false);
        int gained = crusher.getEnergy() - before;
        helper.assertTrue(took > 0, "crusher took no FE");
        helper.assertTrue(gained * 4 == took, "took " + took + " FE but gained " + gained + " units");
        // A battery box gives FE from its output side only, and takes none there.
        TileEnergy box = machine(helper, new BlockPos(5, 1, 2), ModContent.BATTERY_BOX, Direction.EAST);
        box.receiveEu(1000);
        IEnergyStorage out = Caps.get(box, ForgeCapabilities.ENERGY, Direction.EAST);
        helper.assertTrue(out != null && out.canExtract() && !out.canReceive(), "battery box output side is not an FE source");
        int units = box.getEnergy();
        int given = out.extractEnergy(400, false);
        helper.assertTrue(given == 400 && box.getEnergy() == units - 100, "battery box gave " + given + " FE");
        helper.succeed();
    }

    /** A battery takes and gives FE, four to a unit of its own charge. */
    @GameTest(template = EMPTY)
    public static void itemFe(GameTestHelper helper) {
        ItemStack battery = new ItemStack(ModContent.ITEMS.get("battery"));
        IEnergyStorage fe = battery.getCapability(ForgeCapabilities.ENERGY).orElse(null);
        helper.assertTrue(fe != null, "battery has no FE capability");
        int took = fe.receiveEnergy(1000, false);
        helper.assertTrue(took == 1000 && mods.ohmworks.item.ItemElectric.getEnergy(battery) == 250,
                "battery took " + took + " FE, holds " + mods.ohmworks.item.ItemElectric.getEnergy(battery));
        helper.assertTrue(fe.extractEnergy(400, false) == 400 && fe.getEnergyStored() == 600, "battery gave wrong FE");
        helper.succeed();
    }

    /** A charged battery box feeds a crusher through copper cable. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void cableNetwork(GameTestHelper helper) {
        TileEnergy box = machine(helper, new BlockPos(1, 1, 4), ModContent.BATTERY_BOX, Direction.EAST);
        box.receiveEu(40000);
        for (int x = 2; x <= 6; x++) {
            helper.setBlock(new BlockPos(x, 1, 4), ModContent.COPPER_CABLE.defaultBlockState());
        }
        BlockPos at = new BlockPos(6, 2, 4);
        TileEnergy crusher = machine(helper, at, ModContent.CRUSHER, Direction.NORTH);
        helper.succeedWhen(() -> helper.assertTrue(crusher.getEnergy() > 0, "no energy reached the crusher"));
    }

    /** A generator burns coal into energy. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void generatorBurns(GameTestHelper helper) {
        TileEnergy gen = machine(helper, new BlockPos(2, 1, 2), ModContent.GENERATOR, Direction.NORTH);
        gen.getInventory().setStackInSlot(0, new ItemStack(net.minecraft.world.item.Items.COAL, 4));
        helper.succeedWhen(() -> helper.assertTrue(gen.getEnergy() >= 100
                && gen.getInventory().getStackInSlot(0).getCount() == 3, "generator holds " + gen.getEnergy()));
    }

    /** A solar panel under the open noon sky makes energy. Optional: the test server often has no sky light computed. */
    @GameTest(template = EMPTY, timeoutTicks = 200, required = false)
    public static void solarDaylight(GameTestHelper helper) {
        helper.getLevel().setDayTime(6000);
        helper.getLevel().setWeatherParameters(6000, 0, false, false);
        TileEnergy panel = machine(helper, new BlockPos(2, 1, 2), ModContent.SOLAR_PANEL, Direction.NORTH);
        helper.succeedWhen(() -> helper.assertTrue(panel.getEnergy() > 0, "solar panel made nothing; status "
                + java.util.Arrays.toString(panel.guiExtra()) + ", sky " + helper.getLevel().canSeeSky(helper.absolutePos(new BlockPos(2, 2, 2)))
                + ", time " + helper.getLevel().getDayTime()));
    }

    /**
     * A small transformer stepping down feeds a class I crusher behind it unharmed; switched to step up it sends
     * class II out of its front, and the class I crusher there refuses it and wears out.
     */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void transformerClasses(GameTestHelper helper) {
        mods.ohmworks.tile.TileTransformer tr = machine(helper, new BlockPos(2, 1, 2), ModContent.SMALL_TRANSFORMER,
                Direction.NORTH);
        TileEnergy crusher = machine(helper, new BlockPos(2, 1, 3), ModContent.CRUSHER, Direction.NORTH);
        TileEnergy front = machine(helper, new BlockPos(2, 1, 1), ModContent.CRUSHER, Direction.NORTH);
        helper.assertTrue(tr.outputClass() == mods.ohmworks.energy.PowerClass.I, "steps down to " + tr.outputClass());
        helper.onEachTick(() -> tr.receiveEu(200));
        int[] phase = {0};
        helper.succeedWhen(() -> {
            if (phase[0] == 0) {
                helper.assertTrue(crusher.getEnergy() > 0, "no class I energy reached the crusher");
                helper.assertTrue(crusher.condition(mods.ohmworks.tile.Part.WINDING) == TileEnergy.INTEGRITY,
                        "class I wore the crusher");
                tr.toggle();
                phase[0] = 1;
                helper.fail("now stepping up");
            }
            helper.assertTrue(tr.outputClass() == mods.ohmworks.energy.PowerClass.II, "steps up to " + tr.outputClass());
            helper.assertTrue(front.condition(mods.ohmworks.tile.Part.WINDING) < TileEnergy.INTEGRITY,
                    "class II did not wear the class I crusher at the front");
        });
    }

    /** A hot boiler with fuel and water makes steam. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void boilerMakesSteam(GameTestHelper helper) {
        mods.ohmworks.tile.TileBoiler boiler = machine(helper, new BlockPos(2, 1, 2), ModContent.BOILER, Direction.NORTH);
        boiler.getInventory().setStackInSlot(0, new ItemStack(net.minecraft.world.item.Items.COAL, 4));
        boiler.tanks.get(0).fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 4000),
                IFluidHandler.FluidAction.EXECUTE);
        boiler.setHeat(mods.ohmworks.tile.TileBoiler.HOT);
        helper.succeedWhen(() -> helper.assertTrue(boiler.tanks.get(1).getFluidAmount() > 0, "no steam"));
    }

    /** The fluid blocks are bound, and a waste outlet pours chemical waste into a pit below it. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void outletPoursWaste(GameTestHelper helper) {
        helper.assertTrue(ModContent.CRUDE_OIL_BLOCK != null, "CRUDE_OIL_BLOCK not bound");
        helper.assertTrue(ModContent.WASTE_BLOCK != null, "WASTE_BLOCK not bound");
        for (int x = 1; x <= 3; x++) {
            for (int z = 1; z <= 3; z++) {
                helper.setBlock(new BlockPos(x, 0, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                if (x != 2 || z != 2) {
                    helper.setBlock(new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                }
            }
        }
        BlockPos at = new BlockPos(2, 2, 2);
        helper.setBlock(at, ModContent.WASTE_OUTLET.defaultBlockState());
        mods.ohmworks.tile.TileOutlet outlet = (mods.ohmworks.tile.TileOutlet) helper.getBlockEntity(at);
        outlet.getTank().fill(new FluidStack(mods.ohmworks.fluid.ModFluids.chemicalWaste, 1000), IFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> helper.assertBlockPresent(ModContent.WASTE_BLOCK, new BlockPos(2, 1, 2)));
    }

    /** A tower whose controller block is already gone still answers where its top is, instead of crashing the renderer. */
    @GameTest(template = EMPTY)
    public static void brokenTowerTop(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(2, 1, 2));
        mods.ohmworks.tile.TileTower tower = new mods.ohmworks.tile.TileTower(at, ModContent.RESONANCE_TOWER.defaultBlockState());
        tower.setLevel(helper.getLevel());
        helper.assertTrue(helper.getLevel().getBlockState(at).isAir(), "the spot should be air");
        helper.assertTrue(at.above(9).equals(tower.arcSource()), "top of a gone tower " + tower.arcSource());
        helper.succeed();
    }

    /** Every machine named for particles exists and is a machine block, which has the active state they need. */
    @GameTest(template = EMPTY)
    public static void effectsNameMachines(GameTestHelper helper) {
        for (String name : mods.ohmworks.block.MachineEffects.names()) {
            net.minecraft.world.level.block.Block block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(
                    new net.minecraft.resources.ResourceLocation(Ohmworks.MOD_ID, name));
            helper.assertTrue(block instanceof mods.ohmworks.block.BlockMachine, "not a machine block: " + name);
        }
        helper.succeed();
    }

    /** Writes run/machine_classes.txt: each machine's class, for tools/graphics.py (the class stripe on its sides). */
    @GameTest(template = EMPTY)
    public static void dumpMachineClasses(GameTestHelper helper) {
        List<String> lines = new ArrayList<>();
        for (net.minecraft.world.level.block.Block block : net.minecraftforge.registries.ForgeRegistries.BLOCKS) {
            net.minecraft.resources.ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(block);
            if (!Ohmworks.MOD_ID.equals(id.getNamespace()) || !(block instanceof net.minecraft.world.level.block.EntityBlock entity)) {
                continue;
            }
            net.minecraft.world.level.block.entity.BlockEntity te;
            try {
                te = entity.newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
            } catch (RuntimeException e) {
                continue;
            }
            if (!(te instanceof mods.ohmworks.tile.TileEnergy tile)) {
                continue;
            }
            RecipeMap map = RecipeMap.ALL.get(id.getPath());
            String kind;
            if (tile instanceof mods.ohmworks.tile.TileSource source) {
                String c;
                try {
                    c = source.outputClass().name();
                } catch (RuntimeException e) {
                    c = "?";
                }
                kind = "source " + c;
            } else if (map != null && map.unit != RecipeMap.Unit.EU) {
                kind = "steam -";
            } else if (!tile.usesEu()) {
                kind = "none -";
            } else {
                kind = (tile.frame != null ? "multi " : "machine ") + tile.baseClass().name();
            }
            lines.add(id.getPath() + " " + kind);
        }
        try {
            java.nio.file.Files.write(java.nio.file.Paths.get("machine_classes.txt"), lines);
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        helper.succeed();
    }

    /** A fluid pipe draws a water source block into a boiler. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void pipeCarriesWater(GameTestHelper helper) {
        // Walled in, so the water cannot run off into the tests next door.
        for (BlockPos wall : List.of(new BlockPos(1, 0, 4), new BlockPos(0, 1, 4), new BlockPos(1, 1, 3), new BlockPos(1, 1, 5),
                new BlockPos(1, 2, 4))) {
            helper.setBlock(wall, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        }
        helper.setBlock(new BlockPos(1, 1, 4), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
        for (int x = 2; x <= 4; x++) {
            helper.setBlock(new BlockPos(x, 1, 4), ModContent.FLUID_PIPE.defaultBlockState());
        }
        mods.ohmworks.pipe.TilePipe first = (mods.ohmworks.pipe.TilePipe) helper.getBlockEntity(new BlockPos(2, 1, 4));
        first.setMode(Direction.WEST, mods.ohmworks.pipe.TilePipe.Mode.EXTRACT);
        mods.ohmworks.tile.TileBoiler boiler = machine(helper, new BlockPos(5, 1, 4), ModContent.BOILER, Direction.NORTH);
        helper.succeedWhen(() -> helper.assertTrue(boiler.tanks.get(0).getFluidAmount() > 0, "no water in the boiler; source "
                + helper.getBlockState(new BlockPos(1, 1, 4)) + ", pipe west " + first.getMode(Direction.WEST)
                + ", boiler takes from west " + (Caps.get(boiler, ForgeCapabilities.FLUID_HANDLER, Direction.WEST) != null)
                + ", same pipe " + (helper.getBlockEntity(new BlockPos(2, 1, 4)) == first)));
    }

    /** A formed steam engine turns a shaft through its hatch, and the millstone on it grinds. */
    @GameTest(template = BIG, timeoutTicks = 1200)
    public static void steamTurnsMillstone(GameTestHelper helper) {
        Direction front = Direction.NORTH;
        BlockPos controller = new BlockPos(4, 2, 2);
        Pattern pattern = Pattern.steamEngine();
        BlockPos hatch = controller.relative(front.getOpposite(), 3);
        for (Pattern.Entry e : pattern.place(controller, front)) {
            if (e.kind != Pattern.CONTROLLER) {
                helper.setBlock(e.pos, pattern.expected(e.kind));
            }
        }
        Block hatchBlock = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(
                new net.minecraft.resources.ResourceLocation(Ohmworks.MOD_ID, "shaft_output"));
        helper.setBlock(hatch, hatchBlock.defaultBlockState());
        helper.setBlock(hatch.south(), ModContent.SHAFT.defaultBlockState()
                .setValue(mods.ohmworks.shaft.BlockShaft.AXIS, Direction.Axis.Z));
        TileProcessor mill = machine(helper, hatch.south(2), ModContent.MILLSTONE, Direction.NORTH);
        TileEnergy engine = machine(helper, controller, ModContent.STEAM_ENGINE, front);
        engine.frame.validate(helper.getLevel(), helper.absolutePos(controller));
        Recipe recipe = mill.map.list().stream().filter(r -> r.circuit == 0 && !r.outputs.isEmpty()).findFirst().orElse(null);
        if (recipe == null) {
            helper.fail("the millstone has no recipes");
            return;
        }
        mill.getInventory().setStackInSlot(0, recipe.inputs.get(0).ingredient.getItems()[0].copyWithCount(16));
        helper.onEachTick(() -> {
            if (!engine.frame.isFormed()) {
                engine.frame.validate(helper.getLevel(), helper.absolutePos(controller));
            }
            engine.tanks.get(0).fill(new FluidStack(mods.ohmworks.fluid.ModFluids.steam, 1000), IFluidHandler.FluidAction.EXECUTE);
        });
        ItemStack wanted = recipe.outputs.get(0).stack;
        helper.succeedWhen(() -> {
            for (int slot = mill.slots.inputs; slot < mill.slots.inputs + mill.slots.outputs; slot++) {
                if (mill.getInventory().getStackInSlot(slot).is(wanted.getItem())) {
                    return;
                }
            }
            helper.fail("millstone has not made " + wanted + "; formed " + engine.frame.isFormed() + ", problem "
                    + engine.frame.getProblem() + ", energy " + mill.getEnergy());
        });
    }

    /** A running conveyor carries an item along its length. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void conveyorCarries(GameTestHelper helper) {
        var belt = ModContent.CONVEYOR_BELT.defaultBlockState()
                .setValue(mods.ohmworks.block.BlockConveyor.FACING, Direction.EAST)
                .setValue(mods.ohmworks.block.BlockConveyor.RUNNING, true);
        for (int x = 1; x <= 6; x++) {
            helper.setBlock(new BlockPos(x, 1, 4), belt);
        }
        var item = helper.spawnItem(net.minecraft.world.item.Items.IRON_INGOT, 1.5F, 1.2F, 4.5F);
        double start = item.getX();
        helper.succeedWhen(() -> helper.assertTrue(item.isAlive() && item.getX() > start + 2,
                "item moved " + (item.getX() - start)));
    }

    /** The ore feature is added to overworld biomes by the biome modifier. */
    @GameTest(template = EMPTY)
    public static void oresInBiomes(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.PLACED_FEATURE,
                new net.minecraft.resources.ResourceLocation(Ohmworks.MOD_ID, "ores"));
        var placed = access.registryOrThrow(net.minecraft.core.registries.Registries.PLACED_FEATURE).getHolder(key);
        helper.assertTrue(placed.isPresent(), "no placed feature ohmworks:ores");
        for (var biome : List.of(net.minecraft.world.level.biome.Biomes.PLAINS, net.minecraft.world.level.biome.Biomes.DESERT)) {
            var settings = access.registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getHolderOrThrow(biome)
                    .value().getGenerationSettings();
            boolean found = settings.features().stream().anyMatch(set -> set.stream().anyMatch(h -> h.is(key)));
            helper.assertTrue(found, biome.location() + " has no ohmworks ores");
        }
        var nether = access.registryOrThrow(net.minecraft.core.registries.Registries.BIOME)
                .getHolderOrThrow(net.minecraft.world.level.biome.Biomes.NETHER_WASTES).value().getGenerationSettings();
        helper.assertFalse(nether.features().stream().anyMatch(set -> set.stream().anyMatch(h -> h.is(key))),
                "ohmworks ores in the nether");
        helper.succeed();
    }

    /** An energy input hatch takes FE for its multiblock's controller. */
    @GameTest(template = BIG, timeoutTicks = 100)
    public static void hatchTakesFe(GameTestHelper helper) {
        Direction front = Direction.NORTH;
        BlockPos controller = new BlockPos(4, 2, 2);
        Pattern pattern = ((TileEnergy) ModContent.sample("industrial_crusher")).frame.pattern;
        BlockPos hatch = null;
        for (Pattern.Entry e : pattern.place(controller, front)) {
            if (e.kind == Pattern.CONTROLLER) {
                continue;
            }
            helper.setBlock(e.pos, pattern.expected(e.kind));
            if (e.kind == Pattern.CASING && hatch == null && e.pos.getY() == controller.getY() && !e.pos.equals(controller)) {
                hatch = e.pos;
            }
        }
        Block input = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(
                new net.minecraft.resources.ResourceLocation(Ohmworks.MOD_ID, "energy_input_ii"));
        helper.setBlock(hatch, input.defaultBlockState());
        TileEnergy te = machine(helper, controller, ModContent.INDUSTRIAL_CRUSHER, front);
        BlockPos at = hatch;
        helper.succeedWhen(() -> {
            te.frame.validate(helper.getLevel(), helper.absolutePos(controller));
            helper.assertTrue(te.frame.isFormed(), "not formed: " + te.frame.getProblem());
            IEnergyStorage fe = Caps.get(helper.getBlockEntity(at), ForgeCapabilities.ENERGY, Direction.UP);
            helper.assertTrue(fe != null && fe.canReceive(), "the energy input takes no FE");
            int before = te.getEnergy();
            int took = fe.receiveEnergy(400, false);
            helper.assertTrue(took == 400 && te.getEnergy() == before + 100, "took " + took + " FE, controller "
                    + before + " -> " + te.getEnergy());
        });
    }

    /** A battery box feeds a crusher ten blocks away over a power line between two pylons. */
    @GameTest(template = BIG, timeoutTicks = 200)
    public static void powerLine(GameTestHelper helper) {
        TileEnergy box = machine(helper, new BlockPos(1, 1, 2), ModContent.BATTERY_BOX, Direction.EAST);
        box.receiveEu(40000);
        helper.setBlock(new BlockPos(2, 1, 2), ModContent.PYLON.defaultBlockState());
        helper.setBlock(new BlockPos(12, 1, 2), ModContent.PYLON.defaultBlockState());
        mods.ohmworks.line.ItemLineWire.link(helper.getLevel(), helper.absolutePos(new BlockPos(2, 1, 2)),
                helper.absolutePos(new BlockPos(12, 1, 2)));
        TileEnergy crusher = machine(helper, new BlockPos(13, 1, 2), ModContent.CRUSHER, Direction.NORTH);
        helper.succeedWhen(() -> helper.assertTrue(crusher.getEnergy() > 0, "no energy came over the line"));
    }

    /** A charged, cold resonance tower on a class V input feeds a machine nearby without a cable. */
    @GameTest(template = BIG, timeoutTicks = 200)
    public static void towerFeeds(GameTestHelper helper) {
        Direction front = Direction.NORTH;
        BlockPos controller = new BlockPos(4, 2, 1);
        Pattern pattern = mods.ohmworks.tile.Pattern.resonanceTower();
        BlockPos hatch = null;
        for (Pattern.Entry e : pattern.place(controller, front)) {
            if (e.kind == Pattern.CONTROLLER) {
                continue;
            }
            helper.setBlock(e.pos, pattern.expected(e.kind));
            if (e.kind == Pattern.CASING && hatch == null && e.pos.getY() == controller.getY()) {
                hatch = e.pos;
            }
        }
        Block input = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(
                new net.minecraft.resources.ResourceLocation(Ohmworks.MOD_ID, "energy_input_v"));
        helper.setBlock(hatch, input.defaultBlockState());
        mods.ohmworks.tile.TileTower tower = machine(helper, controller, ModContent.RESONANCE_TOWER, front);
        TileEnergy crusher = machine(helper, new BlockPos(12, 1, 12), ModContent.CRUSHER, Direction.NORTH);
        boolean[] charged = {false};
        helper.onEachTick(() -> {
            if (!tower.frame.isFormed()) {
                tower.frame.validate(helper.getLevel(), helper.absolutePos(controller));
            } else if (!charged[0]) {
                tower.receiveEu(mods.ohmworks.tile.TileTower.START + 1_000_000);
                charged[0] = true;
            }
            tower.tanks.get(0).fill(new FluidStack(mods.ohmworks.fluid.ModFluids.liquidNitrogen, 1000),
                    IFluidHandler.FluidAction.EXECUTE);
        });
        helper.succeedWhen(() -> helper.assertTrue(tower.isResonating() && crusher.getEnergy() > 0,
                "resonating " + tower.isResonating() + ", formed " + tower.frame.isFormed() + ", class "
                        + tower.powerClass() + ", energy " + tower.getEnergy() + ", crusher " + crusher.getEnergy()));
    }

    /** The greenhouse grows wheat on its bed and harvests it into its outputs. */
    @GameTest(template = BIG, timeoutTicks = 1200)
    public static void greenhouseHarvests(GameTestHelper helper) {
        Direction front = Direction.NORTH;
        BlockPos controller = new BlockPos(4, 1, 1);
        Pattern pattern = Pattern.greenhouse();
        for (Pattern.Entry e : pattern.place(controller, front)) {
            if (e.kind != Pattern.CONTROLLER) {
                helper.setBlock(e.pos, pattern.expected(e.kind));
            }
        }
        mods.ohmworks.tile.TileGreenhouse house = machine(helper, controller, ModContent.GREENHOUSE, front);
        var wheat = (net.minecraft.world.level.block.CropBlock) net.minecraft.world.level.block.Blocks.WHEAT;
        // Lamps over the bed: the test server has no sky light, and wheat in the dark falls off.
        for (int i : new int[] {0, 4, 12, 20, 24}) {
            helper.getLevel().setBlock(house.bed().get(i).above(2), net.minecraft.world.level.block.Blocks.GLOWSTONE.defaultBlockState(), 3);
        }
        for (BlockPos floor : house.bed()) {
            helper.getLevel().setBlock(floor, net.minecraft.world.level.block.Blocks.FARMLAND.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE, 7), 3);
            // Without neighbour updates: the test server has no light, and a crop in the dark pops off when touched.
            helper.getLevel().setBlock(floor.above(), wheat.getStateForAge(wheat.getMaxAge() - 1), 2 | 16);
        }
        BlockPos spot = house.bed().get(0).above();
        helper.assertTrue(helper.getLevel().getBlockState(spot).is(wheat), "wheat not planted: " + helper.getLevel().getBlockState(spot));
        house.tanks.get(0).fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 8000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.onEachTick(() -> {
            house.receiveEu(1000);
            if (!house.frame.isFormed()) {
                house.frame.validate(helper.getLevel(), helper.absolutePos(controller));
            }
        });
        helper.succeedWhen(() -> {
            for (int slot = house.slots.inputs; slot < house.slots.inputs + house.slots.outputs; slot++) {
                if (house.getInventory().getStackInSlot(slot).is(net.minecraft.world.item.Items.WHEAT)) {
                    return;
                }
            }
            helper.fail("no wheat; formed " + house.frame.isFormed() + " problem " + house.frame.getProblem()
                    + ", plants " + house.getPlants() + ", harvested " + house.getHarvested() + ", over the bed "
                    + helper.getLevel().getBlockState(spot) + ", light sky " + helper.getLevel().getBrightness(net.minecraft.world.level.LightLayer.SKY, spot)
                    + " block " + helper.getLevel().getBrightness(net.minecraft.world.level.LightLayer.BLOCK, spot) + ", soil "
                    + helper.getLevel().getBlockState(spot.below()));
        });
    }

    /** The drill digs fast and harvests ore only while charged, and each block costs it energy. */
    @GameTest(template = EMPTY)
    public static void drillNeedsCharge(GameTestHelper helper) {
        ItemStack drill = new ItemStack(ModContent.ITEMS.get("electric_drill"));
        var tool = (mods.ohmworks.item.ItemElectricTool) drill.getItem();
        var ore = net.minecraft.world.level.block.Blocks.IRON_ORE.defaultBlockState();
        helper.assertTrue(tool.getDestroySpeed(drill, ore) == 1F && !tool.isCorrectToolForDrops(drill, ore),
                "an empty drill still digs");
        mods.ohmworks.item.ItemElectric.charge(drill, 10000);
        helper.assertTrue(tool.getDestroySpeed(drill, ore) > 1F && tool.isCorrectToolForDrops(drill, ore),
                "a charged drill does not dig iron ore");
        BlockPos at = new BlockPos(2, 1, 2);
        helper.setBlock(at, ore);
        int before = mods.ohmworks.item.ItemElectric.getEnergy(drill);
        tool.mineBlock(drill, helper.getLevel(), ore, helper.absolutePos(at), helper.makeMockPlayer());
        helper.assertTrue(mods.ohmworks.item.ItemElectric.getEnergy(drill) == before - tool.cost(), "digging cost nothing");
        helper.succeed();
    }

    /** The chainsaw fells every log of a tree from one cut. */
    @GameTest(template = EMPTY)
    public static void chainsawFellsTree(GameTestHelper helper) {
        for (int y = 1; y <= 5; y++) {
            helper.setBlock(new BlockPos(4, y, 4), net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState());
        }
        helper.setBlock(new BlockPos(5, 4, 4), net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState());
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        ItemStack saw = new ItemStack(ModContent.ITEMS.get("chainsaw"));
        mods.ohmworks.item.ItemElectric.charge(saw, 30000);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, saw);
        player.setShiftKeyDown(false);
        player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(4, 1, 4)));
        for (int y = 1; y <= 5; y++) {
            helper.assertBlockNotPresent(net.minecraft.world.level.block.Blocks.OAK_LOG, new BlockPos(4, y, 4));
        }
        helper.assertBlockNotPresent(net.minecraft.world.level.block.Blocks.OAK_LOG, new BlockPos(5, 4, 4));
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.succeed();
    }

    // ------------------------------------------------------------------ machines

    /** Each simple electric machine runs the first plain recipe it has. */
    @GameTestGenerator
    public static Collection<TestFunction> machinesRun() {
        List<TestFunction> tests = new ArrayList<>();
        for (Map.Entry<String, BlockEntityType<?>> entry : ModContent.TYPES.entrySet()) {
            BlockEntity sample = ModContent.sample(entry.getKey());
            if (!(sample instanceof TileProcessor processor) || processor.frame != null) {
                continue;
            }
            RecipeMap map = processor.map;
            if (map.unit != RecipeMap.Unit.EU || map.fuel) {
                continue;
            }
            String name = entry.getKey();
            tests.add(new TestFunction("ohmworks", "ohmworkstests.machine_" + name, Ohmworks.MOD_ID + ":" + EMPTY,
                    2400, 0, true, helper -> runMachine(helper, name, map)));
        }
        return tests;
    }

    private static void runMachine(GameTestHelper helper, String name, RecipeMap map) {
        Recipe recipe = null;
        for (Recipe r : map.list()) {
            if (r.circuit == 0 && r.tier <= 1 && !r.outputs.isEmpty()) {
                recipe = r;
                break;
            }
        }
        if (recipe == null) {
            helper.succeed(); // nothing plain to try
            return;
        }
        Block block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(
                new net.minecraft.resources.ResourceLocation(Ohmworks.MOD_ID, name));
        TileEnergy te = machine(helper, new BlockPos(4, 1, 4), block, Direction.NORTH);
        for (int i = 0; i < recipe.inputs.size(); i++) {
            Recipe.Input input = recipe.inputs.get(i);
            ItemStack[] items = input.ingredient.getItems();
            if (items.length == 0) {
                helper.fail("recipe " + recipe.id + " input " + i + " matches nothing");
                return;
            }
            te.getInventory().setStackInSlot(i, items[0].copyWithCount(Math.min(64, input.count * 4)));
        }
        IFluidHandler tanks = te.tanks.view(true, false);
        for (FluidStack fluid : recipe.fluidInputs) {
            FluidStack big = fluid.copy();
            big.setAmount(fluid.getAmount() * 4);
            tanks.fill(big, IFluidHandler.FluidAction.EXECUTE);
        }
        helper.onEachTick(() -> te.receiveEu(Math.max(1000, te.getCapacity())));
        ItemStack wanted = recipe.outputs.get(0).stack;
        String id = recipe.id;
        int first = te.slots.inputs;
        int last = first + te.slots.outputs;
        helper.succeedWhen(() -> {
            for (int slot = first; slot < last; slot++) {
                if (te.getInventory().getStackInSlot(slot).is(wanted.getItem())) {
                    return;
                }
            }
            helper.fail(name + " has not made " + wanted + " by " + id + " (progress " + te.getProgress() + "/"
                    + te.getProgressMax() + ", energy " + te.getEnergy() + ")");
        });
    }

    /** Each simple machine whose first plain recipe makes only fluids fills its output tank with the first one. */
    @GameTestGenerator
    public static Collection<TestFunction> fluidMachinesRun() {
        List<TestFunction> tests = new ArrayList<>();
        for (Map.Entry<String, BlockEntityType<?>> entry : ModContent.TYPES.entrySet()) {
            BlockEntity sample = ModContent.sample(entry.getKey());
            if (!(sample instanceof TileProcessor processor) || processor.frame != null) {
                continue;
            }
            RecipeMap map = processor.map;
            if (map.unit != RecipeMap.Unit.EU || map.fuel || map.fluidOutputs == 0) {
                continue;
            }
            for (Recipe r : map.list()) {
                if (r.circuit == 0 && r.tier <= 1 && r.inputs.isEmpty() && r.outputs.isEmpty()
                        && !r.fluidOutputs.isEmpty()) {
                    String name = entry.getKey();
                    Recipe recipe = r;
                    tests.add(new TestFunction("ohmworks", "ohmworkstests.fluid_machine_" + name,
                            Ohmworks.MOD_ID + ":" + EMPTY, 2400, 0, true, helper -> runFluidMachine(helper, name, recipe)));
                    break;
                }
            }
        }
        return tests;
    }

    private static void runFluidMachine(GameTestHelper helper, String name, Recipe recipe) {
        Block block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(
                new net.minecraft.resources.ResourceLocation(Ohmworks.MOD_ID, name));
        TileEnergy te = machine(helper, new BlockPos(4, 1, 4), block, Direction.NORTH);
        IFluidHandler in = te.tanks.view(true, false);
        for (FluidStack fluid : recipe.fluidInputs) {
            FluidStack big = fluid.copy();
            big.setAmount(Math.min(mods.ohmworks.tile.Tanks.SIZE, fluid.getAmount() * 4));
            in.fill(big, IFluidHandler.FluidAction.EXECUTE);
        }
        helper.onEachTick(() -> te.receiveEu(Math.max(1000, te.getCapacity())));
        FluidStack wanted = recipe.fluidOutputs.get(0);
        helper.succeedWhen(() -> {
            IFluidHandler out = te.tanks.view(false, true);
            if (out == null || out.drain(new FluidStack(wanted, 1), IFluidHandler.FluidAction.SIMULATE).isEmpty()) {
                helper.fail(name + " has not made " + wanted.getDisplayName().getString() + " by " + recipe.id
                        + " (progress " + te.getProgress() + "/" + te.getProgressMax() + ")");
            }
        });
    }

    /** Fields come in four grades of crude; the derrick's tank takes only crude. */
    @GameTest(template = EMPTY)
    public static void oilGrades(GameTestHelper helper) {
        java.util.Set<net.minecraft.world.level.material.Fluid> seen = new java.util.HashSet<>();
        for (int g = 0; g < 4; g++) {
            var fluid = mods.ohmworks.world.OilFields.grade(g);
            helper.assertTrue(mods.ohmworks.world.OilFields.isCrude(fluid), "grade " + g + " is not crude");
            seen.add(fluid);
        }
        helper.assertTrue(seen.size() == 4, "grades share a fluid: " + seen);
        helper.assertFalse(mods.ohmworks.world.OilFields.isCrude(mods.ohmworks.fluid.ModFluids.diesel), "diesel is crude");
        helper.assertTrue(RecipeMap.DISTILLATION.size() >= 3, "the column lacks grade recipes");
        helper.succeed();
    }

    // ------------------------------------------------------------------ multiblocks

    /** Every multiblock forms when built as its pattern says. */
    @GameTestGenerator
    public static Collection<TestFunction> multiblocksForm() {
        List<TestFunction> tests = new ArrayList<>();
        for (String name : ModContent.TYPES.keySet()) {
            BlockEntity sample = ModContent.sample(name);
            if (sample instanceof TileEnergy te && te.frame != null) {
                tests.add(new TestFunction("ohmworks", "ohmworkstests.form_" + name, Ohmworks.MOD_ID + ":" + BIG,
                        100, 0, true, helper -> form(helper, name, te.frame.pattern)));
            }
        }
        return tests;
    }

    private static void form(GameTestHelper helper, String name, Pattern pattern) {
        TileEnergy te = build(helper, name, pattern);
        if (te == null) {
            return;
        }
        helper.succeedWhen(() -> {
            if (!te.frame.isFormed()) {
                revalidate(helper, te);
                helper.fail(name + " not formed; problem at " + te.frame.getProblem() + ", needs " + te.frame.getProblemNeed());
            }
        });
    }

    private static void revalidate(GameTestHelper helper, TileEnergy te) {
        te.frame.validate(helper.getLevel(), te.getBlockPos());
    }

    /** Builds a multiblock as its pattern says, in the big test space; @return its controller, or null on failure */
    @javax.annotation.Nullable
    private static TileEnergy build(GameTestHelper helper, String name, Pattern pattern) {
        Direction front = Direction.NORTH;
        List<Pattern.Entry> entries = pattern.place(BlockPos.ZERO, front);
        int minX = 0, minY = 0, minZ = 0, maxX = 0, maxY = 0, maxZ = 0;
        for (Pattern.Entry e : entries) {
            minX = Math.min(minX, e.pos.getX());
            minY = Math.min(minY, e.pos.getY());
            minZ = Math.min(minZ, e.pos.getZ());
            maxX = Math.max(maxX, e.pos.getX());
            maxY = Math.max(maxY, e.pos.getY() + 1); // room for a chimney's clear air
            maxZ = Math.max(maxZ, e.pos.getZ());
        }
        // a free row in front for the controller's face
        BlockPos controller = new BlockPos(1 - minX, 1 - minY, 2 - minZ);
        if (maxX - minX + 2 >= BIG_SIZE || maxY - minY + 2 >= BIG_SIZE || maxZ - minZ + 3 >= BIG_SIZE) {
            helper.fail(name + " does not fit the " + BIG_SIZE + " test space");
            return null;
        }
        Block block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(
                new net.minecraft.resources.ResourceLocation(Ohmworks.MOD_ID, name));
        for (Pattern.Entry e : pattern.place(controller, front)) {
            if (e.kind == Pattern.CONTROLLER) {
                continue;
            }
            helper.setBlock(e.pos, pattern.expected(e.kind));
        }
        TileEnergy te = machine(helper, controller, block, front);
        revalidate(helper, te);
        return te;
    }

    // ------------------------------------------------------------------ oil fuels

    /** The gas turbine, formed and fed methane, spins up and makes energy. */
    @GameTest(template = BIG, timeoutTicks = 400)
    public static void gasTurbineRuns(GameTestHelper helper) {
        TileEnergy te = build(helper, "gas_turbine", Pattern.gasTurbine());
        if (te == null) {
            return;
        }
        te.tanks.view(true, false).fill(new FluidStack(mods.ohmworks.fluid.ModFluids.methane, 8000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> {
            if (!te.frame.isFormed()) {
                revalidate(helper, te);
            }
            helper.assertTrue(te.frame.isFormed(), "not formed: " + te.frame.getProblemNeed());
            helper.assertTrue(te.getEnergy() > 0 && te.tanks.get(0).getFluidAmount() < 8000,
                    "no energy yet: " + te.getEnergy());
        });
    }

    /** The flare stack burns gas and nothing else. */
    @GameTest(template = BIG, timeoutTicks = 200)
    public static void flareBurnsGas(GameTestHelper helper) {
        TileEnergy te = build(helper, "flare_stack", Pattern.flareStack());
        if (te == null) {
            return;
        }
        IFluidHandler in = te.tanks.view(true, false);
        int water = in.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000), IFluidHandler.FluidAction.SIMULATE);
        helper.assertTrue(water == 0, "the flare takes water");
        in.fill(new FluidStack(mods.ohmworks.fluid.ModFluids.refineryGas, 4000), IFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> {
            if (!te.frame.isFormed()) {
                revalidate(helper, te);
            }
            helper.assertTrue(te.tanks.get(0).isEmpty(), "gas left: " + te.tanks.get(0).getFluidAmount());
        });
    }

    /** The petrol generator burns gasoline into energy. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void petrolGeneratorRuns(GameTestHelper helper) {
        TileEnergy te = machine(helper, new BlockPos(2, 1, 2), ModContent.PETROL_GENERATOR, Direction.NORTH);
        te.tanks.view(true, false).fill(new FluidStack(mods.ohmworks.fluid.ModFluids.gasoline, 1000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> helper.assertTrue(te.getEnergy() >= 128 * 10, "energy " + te.getEnergy()));
    }

    /** A tank farm tank forms, holds 16 buckets a block inside, closes when a wall is broken and keeps its contents. */
    @GameTest(template = BIG, timeoutTicks = 100)
    public static void tankFarmHolds(GameTestHelper helper) {
        for (int x = 2; x <= 6; x++) {
            for (int y = 1; y <= 4; y++) {
                for (int z = 2; z <= 6; z++) {
                    boolean wall = x == 2 || x == 6 || y == 1 || y == 4 || z == 2 || z == 6;
                    helper.setBlock(new BlockPos(x, y, z), wall ? ModContent.TANK_WALL.defaultBlockState()
                            : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                }
            }
        }
        BlockPos at = new BlockPos(2, 2, 4);
        helper.setBlock(at, ModContent.TANK_VALVE.defaultBlockState());
        helper.setBlock(new BlockPos(6, 2, 4), ModContent.POLYCARBONATE_GLASS.defaultBlockState());
        mods.ohmworks.tile.TileTankValve valve = (mods.ohmworks.tile.TileTankValve) helper.getBlockEntity(at);
        valve.scan();
        helper.assertTrue(valve.isMaster(), "not formed: " + valve.status().getString());
        int room = 3 * 2 * 3 * mods.ohmworks.tile.TileTankValve.PER_BLOCK;
        helper.assertTrue(valve.capacity() == room, "capacity " + valve.capacity() + ", wanted " + room);
        IFluidHandler handler = valve.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER, null)
                .orElseThrow(IllegalStateException::new);
        int filled = handler.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, room + 5000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(filled == room, "filled " + filled);
        helper.setBlock(new BlockPos(4, 4, 4), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        valve.scan();
        helper.assertFalse(valve.isFormed(), "formed with a hole in the roof");
        helper.assertTrue(handler.drain(1000, IFluidHandler.FluidAction.EXECUTE).isEmpty(), "drained through a broken tank");
        helper.setBlock(new BlockPos(4, 4, 4), ModContent.TANK_WALL.defaultBlockState());
        valve.scan();
        helper.assertTrue(valve.isFormed() && valve.getStore().getFluidAmount() == room, "contents lost");
        helper.succeed();
    }

    /** A pumping station pushes fluid down a trunk pipeline into a terminal, paying power by the length. */
    @GameTest(template = BIG, timeoutTicks = 200)
    public static void pipelinePumps(GameTestHelper helper) {
        mods.ohmworks.tile.TilePipeline.Station station = machine(helper, new BlockPos(1, 1, 2),
                ModContent.PUMPING_STATION, Direction.EAST);
        for (int x = 2; x <= 12; x++) {
            helper.setBlock(new BlockPos(x, 1, 2), ModContent.TRUNK_PIPE.defaultBlockState());
        }
        mods.ohmworks.tile.TilePipeline.Terminal terminal = machine(helper, new BlockPos(13, 1, 2),
                ModContent.PIPELINE_TERMINAL, Direction.WEST);
        station.tanks.view(true, false).fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 4000),
                IFluidHandler.FluidAction.EXECUTE);
        helper.onEachTick(() -> station.receiveEu(200));
        helper.succeedWhen(() -> {
            helper.assertTrue(station.getTerminals().containsKey(terminal.getBlockPos()),
                    "terminal not found: " + station.getTerminals());
            helper.assertTrue(station.getTerminals().get(terminal.getBlockPos()) == 11,
                    "distance " + station.getTerminals().get(terminal.getBlockPos()));
            helper.assertTrue(terminal.tanks.get(0).getFluidAmount() >= 2000,
                    "terminal has " + terminal.tanks.get(0).getFluidAmount());
        });
    }

    /** A formed, charged capacitor bank catches a sag and pays for it; a broken one does not. */
    @GameTest(template = BIG, timeoutTicks = 100)
    public static void capacitorBankSteadies(GameTestHelper helper) {
        TileEnergy te = build(helper, "capacitor_bank", Pattern.capacitorBank());
        if (te == null) {
            return;
        }
        mods.ohmworks.tile.TileCapacitorBank bank = (mods.ohmworks.tile.TileCapacitorBank) te;
        helper.assertTrue(bank.frame.isFormed(), "not formed: " + bank.frame.getProblemNeed());
        helper.assertFalse(bank.steady(), "caught a sag with no charge");
        bank.receiveEu(5000);
        int before = bank.getEnergy();
        helper.assertTrue(before >= mods.ohmworks.tile.TileCapacitorBank.COST, "took no charge: " + before);
        helper.assertTrue(bank.steady(), "did not catch a sag");
        helper.assertTrue(bank.getEnergy() == before - mods.ohmworks.tile.TileCapacitorBank.COST, "paid " + (before - bank.getEnergy()));
        bank.sag(helper.getLevel().getGameTime() + 100);
        helper.assertFalse(bank.isSagging(), "the bank itself sagged");
        helper.succeed();
    }

    // ------------------------------------------------------------------ fusion

    /** A formed tokamak with fuel and cold magnets, its plasma lit at 150 MK at full density. */
    @javax.annotation.Nullable
    private static mods.ohmworks.tile.TileFusion tokamak(GameTestHelper helper, boolean pebbles) {
        TileEnergy te = build(helper, "tokamak", Pattern.tokamak());
        if (te == null) {
            return null;
        }
        mods.ohmworks.tile.TileFusion t = (mods.ohmworks.tile.TileFusion) te;
        helper.assertTrue(t.frame.isFormed(), "not formed: " + t.frame.getProblemNeed());
        t.tanks.fill(new FluidStack(mods.ohmworks.fluid.ModFluids.liquidHelium, 8000), IFluidHandler.FluidAction.EXECUTE);
        t.tanks.fill(new FluidStack(mods.ohmworks.fluid.ModFluids.deuterium, 8000), IFluidHandler.FluidAction.EXECUTE);
        t.tanks.fill(new FluidStack(mods.ohmworks.fluid.ModFluids.tritium, 100), IFluidHandler.FluidAction.EXECUTE);
        if (pebbles) {
            t.setPebbles(ModContent.stack("breeder_pebbles", 1));
        }
        t.setPlasma(150, 1);
        return t;
    }

    /** Water in and the outputs emptied every tick, as a plant with turbines would; counts the steam. */
    private static void serve(mods.ohmworks.tile.TileFusion t, int[] steam) {
        t.tanks.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE);
        for (int i = t.tanks.inputs; i < t.tanks.size(); i++) {
            FluidStack out = t.tanks.get(i).getFluid();
            if (out.getFluid() == mods.ohmworks.fluid.ModFluids.superheatedSteam) {
                steam[0] += out.getAmount();
            }
            t.tanks.get(i).setFluid(FluidStack.EMPTY);
        }
    }

    /** Left alone at full feed the plasma heats itself past the limit and disrupts; the divertor takes the hit. */
    @GameTest(template = BIG, timeoutTicks = 1000)
    public static void tokamakRunsAway(GameTestHelper helper) {
        mods.ohmworks.tile.TileFusion t = tokamak(helper, true);
        if (t == null) {
            return;
        }
        int[] steam = {0};
        helper.onEachTick(() -> serve(t, steam));
        helper.succeedWhen(() -> {
            helper.assertTrue(t.wasDisrupted(), "still burning at " + (int) t.getTemperature() + " MK");
            helper.assertFalse(t.isRunning(), "runs after a disruption");
            helper.assertTrue(t.condition(mods.ohmworks.tile.Part.DIVERTOR) <= TileEnergy.INTEGRITY
                    - mods.ohmworks.tile.TileFusion.DISRUPTION_WEAR, "divertor at " + t.condition(mods.ohmworks.tile.Part.DIVERTOR));
            helper.assertTrue(steam[0] > 100_000, "made only " + steam[0] + " mB of steam");
        });
    }

    /** A controller rule "bar above 80%, signal back" holds the plasma below the limit for a minute. */
    @GameTest(template = BIG, timeoutTicks = 1400)
    public static void tokamakHeldByController(GameTestHelper helper) {
        mods.ohmworks.tile.TileFusion t = tokamak(helper, true);
        if (t == null) {
            return;
        }
        Direction face = t.getBlockState().getValue(BlockMachine.FACING);
        BlockPos at = t.getBlockPos().relative(face);
        helper.getLevel().setBlockAndUpdate(at, ModContent.CONTROLLER.defaultBlockState().setValue(BlockMachine.FACING, face));
        mods.ohmworks.tile.TileController c = (mods.ohmworks.tile.TileController) helper.getLevel().getBlockEntity(at);
        c.setRule(0, mods.ohmworks.tile.TileController.Sensor.ENERGY, mods.ohmworks.tile.MachineSide.BACK, true, 80,
                mods.ohmworks.tile.TileController.Action.SIGNAL, mods.ohmworks.tile.MachineSide.BACK);
        int[] steam = {0};
        double[] range = {999, 0};
        int[] seen = {0, 0, -9};
        helper.onEachTick(() -> {
            c.receiveEu(10);
            seen[0] |= c.isFiring(0) ? 1 : 0;
            seen[1] = Math.max(seen[1], helper.getLevel().getBestNeighborSignal(t.getBlockPos()));
            seen[2] = Math.max(seen[2], c.getReading(0));
            serve(t, steam);
            range[0] = Math.min(range[0], t.getTemperature());
            range[1] = Math.max(range[1], t.getTemperature());
        });
        helper.runAfterDelay(1200, () -> {
            helper.assertFalse(t.wasDisrupted(), "disrupted; plasma went " + (int) range[0] + ".." + (int) range[1] + " MK; fired " + seen[0] + ", signal " + seen[1] + ", read " + seen[2] + ", energy " + c.getEnergy() + ", sensor " + mods.ohmworks.tile.TileController.sensorOf(c.guiExtra()[1]) + ", facing " + c.facing() + ", back " + c.toFacing(mods.ohmworks.tile.MachineSide.BACK) + " is " + helper.getLevel().getBlockEntity(c.getBlockPos().relative(c.toFacing(mods.ohmworks.tile.MachineSide.BACK))) + ", same " + (helper.getLevel().getBlockEntity(c.getBlockPos()) == c));
            helper.assertTrue(t.isRunning(), "went out; plasma went " + (int) range[0] + ".." + (int) range[1] + " MK");
            helper.assertTrue(range[0] > mods.ohmworks.tile.TileFusion.IGNITION, "fell to " + (int) range[0] + " MK");
            helper.assertTrue(steam[0] > 1_000_000, "made only " + steam[0] + " mB of steam");
            helper.succeed();
        });
    }

    /** The blanket turns a lithium pebble into more tritium than the burn takes, into the tokamak's own tank. */
    @GameTest(template = BIG, timeoutTicks = 400)
    public static void tokamakBreedsTritium(GameTestHelper helper) {
        mods.ohmworks.tile.TileFusion t = tokamak(helper, true);
        if (t == null) {
            return;
        }
        int[] steam = {0};
        helper.onEachTick(() -> serve(t, steam));
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(t.getPebbles().isEmpty(), "the pebble was not used");
            int tritium = t.tanks.amountOf(new FluidStack(mods.ohmworks.fluid.ModFluids.tritium, 1));
            helper.assertTrue(tritium > 100, "tritium fell to " + tritium);
            helper.succeed();
        });
    }

    /** Without liquid helium the magnets quench: the plasma is lost and the winding takes a jolt. */
    @GameTest(template = BIG, timeoutTicks = 100)
    public static void tokamakQuench(GameTestHelper helper) {
        mods.ohmworks.tile.TileFusion t = tokamak(helper, false);
        if (t == null) {
            return;
        }
        for (int i = 0; i < t.tanks.inputs; i++) {
            if (t.tanks.get(i).getFluid().getFluid() == mods.ohmworks.fluid.ModFluids.liquidHelium) {
                t.tanks.get(i).setFluid(FluidStack.EMPTY);
            }
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(t.wasDisrupted(), "no quench");
            helper.assertTrue(t.condition(mods.ohmworks.tile.Part.WINDING) < TileEnergy.INTEGRITY, "winding untouched");
        });
    }

    // ------------------------------------------------------------------ handbook guides

    /** Every step of every guide ticks by an advancement the server knows, shows an item that exists, and both languages agree. */
    @GameTest(template = EMPTY)
    public static void guidesValid(GameTestHelper helper) {
        java.util.Map<String, List<String>> byLang = new java.util.HashMap<>();
        for (String lang : new String[] {"en_us", "ru_ru"}) {
            try (java.io.InputStream in = OhmworksTests.class.getResourceAsStream("/assets/ohmworks/handbook/" + lang + ".json")) {
                helper.assertTrue(in != null, "no handbook " + lang);
                var root = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in,
                        java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                helper.assertTrue(root.has("guides"), lang + " has no guides");
                List<String> shape = new ArrayList<>();
                for (var g : root.getAsJsonArray("guides")) {
                    var guide = g.getAsJsonObject();
                    StringBuilder s = new StringBuilder(guide.get("id").getAsString());
                    for (var st : guide.getAsJsonArray("steps")) {
                        var step = st.getAsJsonObject();
                        var check = new net.minecraft.resources.ResourceLocation(step.get("check").getAsString());
                        helper.assertTrue(helper.getLevel().getServer().getAdvancements().getAdvancement(check) != null,
                                lang + ": no advancement " + check);
                        var icon = new net.minecraft.resources.ResourceLocation(step.get("icon").getAsString());
                        helper.assertTrue(net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(icon),
                                lang + ": no item " + icon);
                        s.append(' ').append(check);
                    }
                    shape.add(s.toString());
                }
                byLang.put(lang, shape);
            } catch (java.io.IOException e) {
                helper.fail(e.toString());
            }
        }
        helper.assertTrue(byLang.get("en_us").equals(byLang.get("ru_ru")), "guides differ: " + byLang);
        helper.succeed();
    }

    /** Every machine page of the handbook has its description in both languages, under the key the book reads. */
    @GameTest(template = EMPTY)
    public static void machinePagesHaveText(GameTestHelper helper) {
        for (String lang : new String[] {"en_us", "ru_ru"}) {
            try (java.io.InputStream book = OhmworksTests.class.getResourceAsStream("/assets/ohmworks/handbook/" + lang + ".json");
                 java.io.InputStream words = OhmworksTests.class.getResourceAsStream("/assets/ohmworks/lang/" + lang + ".json")) {
                helper.assertTrue(book != null && words != null, "no handbook or lang " + lang);
                var root = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(book,
                        java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                var text = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(words,
                        java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                List<String> missing = new ArrayList<>();
                for (var g : root.getAsJsonArray("machines")) {
                    for (var m : g.getAsJsonObject().getAsJsonArray("machines")) {
                        String key = "block.ohmworks." + m.getAsString() + ".desc";
                        if (!text.has(key)) {
                            missing.add(m.getAsString());
                        }
                    }
                }
                helper.assertTrue(missing.isEmpty(), lang + ": machines without a description: " + missing);
            } catch (java.io.IOException e) {
                helper.fail(e.toString());
            }
        }
        helper.succeed();
    }

    /**
     * Every reason a machine can stand still has a "why" page, and so have the other warnings the window links; every
     * icon and diagram item exists; both languages have the same pages with the same diagrams.
     */
    @GameTest(template = EMPTY)
    public static void topicsValid(GameTestHelper helper) {
        java.util.Map<String, List<String>> byLang = new java.util.HashMap<>();
        for (String lang : new String[] {"en_us", "ru_ru"}) {
            try (java.io.InputStream in = OhmworksTests.class.getResourceAsStream("/assets/ohmworks/handbook/" + lang + ".json")) {
                helper.assertTrue(in != null, "no handbook " + lang);
                var root = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in,
                        java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                helper.assertTrue(root.has("topics"), lang + " has no topics");
                List<String> shape = new ArrayList<>();
                for (var t : root.getAsJsonArray("topics")) {
                    var topic = t.getAsJsonObject();
                    StringBuilder s = new StringBuilder(topic.get("id").getAsString());
                    var icon = new net.minecraft.resources.ResourceLocation(topic.get("icon").getAsString());
                    helper.assertTrue(net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(icon), lang + ": no item " + icon);
                    for (var line : topic.getAsJsonArray("text")) {
                        String text = line.getAsString();
                        if (text.startsWith("@flow ")) {
                            for (String part : text.substring(6).split(">")) {
                                var id = new net.minecraft.resources.ResourceLocation(part.split("\\|")[0].trim());
                                helper.assertTrue(net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(id),
                                        lang + ": diagram item " + id + " in " + s);
                            }
                            s.append(' ').append(text);
                        }
                        if (text.startsWith("@calc ")) {
                            helper.assertTrue(java.util.List.of("power", "line", "steam").contains(text.substring(6).trim()),
                                    lang + ": unknown calculator " + text);
                            s.append(' ').append(text);
                        }
                    }
                    shape.add(s.toString());
                }
                java.util.Set<String> ids = new java.util.HashSet<>();
                for (String sh : shape) {
                    ids.add(sh.split(" ")[0]);
                }
                for (mods.ohmworks.tile.Idle idle : mods.ohmworks.tile.Idle.values()) {
                    if (idle != mods.ohmworks.tile.Idle.NONE) {
                        String id = "idle_" + idle.name().toLowerCase(java.util.Locale.ROOT);
                        helper.assertTrue(ids.contains(id), lang + ": no page " + id);
                    }
                }
                for (String id : new String[] {"wear", "sag", "controller"}) {
                    helper.assertTrue(ids.contains(id), lang + ": no page " + id);
                }
                byLang.put(lang, shape);
            } catch (java.io.IOException e) {
                helper.fail(e.toString());
            }
        }
        helper.assertTrue(byLang.get("en_us").equals(byLang.get("ru_ru")), "topics differ: " + byLang);
        helper.succeed();
    }
}
