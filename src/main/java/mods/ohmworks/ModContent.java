package mods.ohmworks;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

import mods.ohmworks.block.BlockCable;
import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.block.BlockPipe;
import mods.ohmworks.block.BlockPort;
import mods.ohmworks.item.ItemElectric;
import mods.ohmworks.item.ItemElectricTool;
import mods.ohmworks.item.ItemUpgrade;
import mods.ohmworks.item.ItemWrench;
import mods.ohmworks.item.MetalTools;
import mods.ohmworks.material.Form;
import mods.ohmworks.material.Materials;
import mods.ohmworks.pipe.TileFluidPipe;
import mods.ohmworks.pipe.TileItemPipe;
import mods.ohmworks.tile.TileBattery;
import mods.ohmworks.tile.TileGenerator;
import mods.ohmworks.tile.TileGeothermal;
import mods.ohmworks.tile.TilePort;
import mods.ohmworks.tile.TileProcessor;
import mods.ohmworks.tile.TileSolar;
import mods.ohmworks.tile.TileWind;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

/**
 * All blocks and items of the mod, and their registration. The fields are filled while the game registers
 * blocks and items (1.20 allows no blocks to be made earlier); everything that reads them runs later.
 * The names match the 1.12.2 version, whose generator writes the textures and models.
 */
@Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModContent {

    /** Metals this mod adds as ore; copper comes from the game since 1.17. */
    public static final String[] ORES = {"tin", "lead", "silver", "nickel", "tungsten", "uranium"};
    /** Rocks that are not a metal's ore: crushed and worked chemically. */
    public static final String[] MINERALS = {"bauxite", "salt", "oil_shale", "rutile", "monazite", "fluorite"};
    public static final String[] DYES = {"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "silver", "cyan", "purple", "blue", "brown", "green", "red", "black"};

    public static final List<Block> BLOCKS = new ArrayList<>();
    /** Every hatch, the universal port not included. */
    public static final List<Block> HATCHES = new ArrayList<>();
    public static final Map<String, Block> BLOCK_BY_NAME = new LinkedHashMap<>();
    public static final Map<String, Item> ITEMS = new LinkedHashMap<>();
    /** Blocks without an item of their own (the frame a quarry puts up shows nowhere). */
    private static final List<Block> HIDDEN = new ArrayList<>();
    private static final Map<String, BlockEntityType.BlockEntitySupplier<? extends BlockEntity>> TILE_FACTORIES = new LinkedHashMap<>();
    private static final Map<String, List<String>> TILE_BLOCKS = new LinkedHashMap<>();
    /** The block entity type of each block that has one. */
    private static final Map<Block, BlockEntityType<?>> TYPE_OF = new IdentityHashMap<>();
    public static final Map<String, BlockEntityType<?>> TYPES = new LinkedHashMap<>();

    public static Block TIN_ORE, LEAD_ORE, SILVER_ORE, NICKEL_ORE, TUNGSTEN_ORE, URANIUM_ORE;
    public static Block BAUXITE_ORE, SALT_ORE, OIL_SHALE_ORE, RUTILE_ORE, MONAZITE_ORE, FLUORITE_ORE;
    public static Block MACHINE_CASING, STEEL_CASING, HEAT_CASING, BRONZE_CASING, FIREBRICK_CASING, MACHINE_PORT, CHIMNEY;
    public static Block COPPER_CABLE, GOLD_CABLE, ELECTRUM_CABLE, INSULATED_COPPER_CABLE, INSULATED_GOLD_CABLE;
    public static Block ITEM_PIPE, FLUID_PIPE, GAS_PIPE;
    public static Block GENERATOR, GEOTHERMAL_GENERATOR, WIND_TURBINE, RIVER_TURBINE, SOLAR_PANEL, ADVANCED_SOLAR_PANEL;
    public static Block BATTERY_BOX, ENERGY_CELL, SMALL_TRANSFORMER, MEDIUM_TRANSFORMER;
    public static Block CRUSHER, ORE_WASHER, CENTRIFUGE, ELECTRIC_FURNACE, PRESS, WIRE_MILL, ALLOY_SMELTER;
    public static Block ELECTROLYZER, BLAST_FURNACE, INDUSTRIAL_CRUSHER, INDUSTRIAL_FURNACE, LARGE_GENERATOR;
    public static Block SHAFT, GEARBOX, BOILER, STEAM_ENGINE, MILLSTONE, CRANK_PRESS, LATHE, POWER_HAMMER, CRUCIBLE, DYNAMO;
    public static Block INDUCTION_COIL, FITTER_BENCH, CUTTER, BENDER, MIXER, CASTER, VACUUM_PUMP, ASSEMBLER,
            INDUCTION_FURNACE, DISTRIBUTION_BOARD;
    public static Block TRANSFORMER_CORE, RADIATOR, PYLON, LATTICE_MAST, REFINERY, OIL_DERRICK, DISTILLATION_COLUMN, CRACKER;
    /** The block of crude oil in lakes, and of chemical waste let out into the world. */
    public static Block CRUDE_OIL_BLOCK, WASTE_BLOCK;
    public static Block POLYMERIZER, EXTRUDER, INJECTION_MOLDER;
    /** 3.0 refining: grades of crude, gas, lubricants, coke, brine. */
    public static Block DESALTER, EVAPORATOR, HYDROTREATER, GAS_SEPARATOR, COKER, VACUUM_DISTILLER, PETROL_GENERATOR, GAS_TURBINE, FLARE_STACK;
    public static Block COKE_OVEN, LARGE_BLAST_FURNACE, HOT_STOVE, OXYGEN_CONVERTER, ARC_FURNACE, CONTINUOUS_CASTER, ROLLING_MILL, PIPE_MILL, CAPACITOR_CELL, CAPACITOR_BANK;
    /** 3.0 fusion. */
    public static Block HELIUM_LIQUEFIER, FIRST_WALL, BREEDING_BLANKET, TOKAMAK;
    public static Block TANK_WALL, TANK_VALVE, TRUNK_PIPE, PUMPING_STATION, PIPELINE_TERMINAL;
    public static Block[] PLASTIC_PANELS = new Block[DYES.length];
    public static Block POLYCARBONATE_GLASS, PLASTIC_GRATING, PLASTIC_LADDER;
    public static Block CONTAMINATED_SOIL, CONVEYOR_BELT, CONVEYOR_DRIVE, TRANSFER_ARM, ITEM_SORTER, CONTROLLER;
    public static Block GREENHOUSE, HYDROPONICS, GAS_HOLDER, FUEL_CELL, WASTE_OUTLET, REMEDIATION_STATION, DIESEL_GENERATOR;
    public static Block QUARRY, QUARRY_MARKER, QUARRY_FRAME, ORE_DRILL, DRILL_HEAD, CHEMICAL_REACTOR, ELECTROLYTIC_BATH,
            SUBSTATION, REPAIR_MANIPULATOR;
    public static Block ASPHALT, MARKED_ASPHALT, FLUE_SCRUBBER, CRYO_COOLER, CONCRETE, BOILER_TUBES, TURBINE_CASING,
            TURBINE_ROTOR, WATER_TURBINE, REACTOR_CORE, CLEANROOM_PANEL, CLEANROOM_FILTER, INSULATED_ALUMINIUM_CABLE;
    public static Block HIGH_PRESSURE_BOILER, STEAM_TURBINE, HYDRO_TURBINE, RIVER_DAM, NUCLEAR_REACTOR, HEAT_EXCHANGER,
            COOLING_TOWER, PUMPED_STORAGE, PHOTOLITHOGRAPH;
    public static Block TOWER_FRAME, INSULATOR_STACK, RESONANCE_COIL, RESONATOR, RESONANCE_TOWER, RESONANCE_RECEIVER;
    public static Block CRYOSTAT_CASING, COLD_BOX, BATTERY_MODULE, SUPERCONDUCTING_COIL, DISPATCH_SCREEN,
            SUPERCONDUCTING_CABLE, CRYOGENIC_PLANT, BATTERY_ARRAY, SUPERCONDUCTING_STORE, DISPATCHER;

    public static CreativeModeTab TAB;

    private ModContent() {}

    // ------------------------------------------------------------------ registration

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        if (event.getRegistryKey().equals(Registries.BLOCK)) {
            mods.ohmworks.fluid.ModFluids.registerBlocks(ModContent::hiddenBlock);
            CRUDE_OIL_BLOCK = BLOCK_BY_NAME.get("crude_oil");
            WASTE_BLOCK = BLOCK_BY_NAME.get("chemical_waste");
            createBlocks();
            event.register(Registries.BLOCK, helper -> BLOCK_BY_NAME.forEach((name, block) ->
                    helper.register(new ResourceLocation(Ohmworks.MOD_ID, name), block)));
        } else if (event.getRegistryKey().equals(Registries.ITEM)) {
            createItems();
            event.register(Registries.ITEM, helper -> {
                for (Map.Entry<String, Block> entry : BLOCK_BY_NAME.entrySet()) {
                    if (!HIDDEN.contains(entry.getValue())) {
                        helper.register(new ResourceLocation(Ohmworks.MOD_ID, entry.getKey()),
                                new BlockItem(entry.getValue(), new Item.Properties()));
                    }
                }
                ITEMS.forEach((name, item) -> helper.register(new ResourceLocation(Ohmworks.MOD_ID, name), item));
            });
        } else if (event.getRegistryKey().equals(Registries.BLOCK_ENTITY_TYPE)) {
            event.register(Registries.BLOCK_ENTITY_TYPE, helper -> TILE_FACTORIES.forEach((name, factory) -> {
                Block[] valid = TILE_BLOCKS.get(name).stream().map(BLOCK_BY_NAME::get).toArray(Block[]::new);
                @SuppressWarnings("ConstantConditions")
                BlockEntityType<?> type = BlockEntityType.Builder.of(factory, valid).build(null);
                helper.register(new ResourceLocation(Ohmworks.MOD_ID, name), type);
                TYPES.put(name, type);
                for (Block block : valid) {
                    TYPE_OF.put(block, type);
                }
            }));
        } else if (event.getRegistryKey().equals(Registries.RECIPE_TYPE)) {
            event.register(Registries.RECIPE_TYPE, helper -> mods.ohmworks.recipe.RecipeMap.ALL.values().forEach(map -> {
                if (map.type != null) {
                    helper.register(new ResourceLocation(Ohmworks.MOD_ID, map.name), map.type);
                }
            }));
        } else if (event.getRegistryKey().equals(Registries.RECIPE_SERIALIZER)) {
            event.register(Registries.RECIPE_SERIALIZER, helper -> mods.ohmworks.recipe.RecipeMap.ALL.values().forEach(map -> {
                if (map.serializer != null) {
                    helper.register(new ResourceLocation(Ohmworks.MOD_ID, map.name), map.serializer);
                }
            }));
        } else if (event.getRegistryKey().equals(Registries.FEATURE)) {
            event.register(Registries.FEATURE, helper -> helper.register(new ResourceLocation(Ohmworks.MOD_ID, "ores"),
                    new mods.ohmworks.world.OreGenerator()));
        } else if (event.getRegistryKey().equals(Registries.CREATIVE_MODE_TAB)) {
            event.register(Registries.CREATIVE_MODE_TAB, helper -> {
                TAB = CreativeModeTab.builder()
                        .title(Component.translatable("itemGroup.ohmworks"))
                        .icon(() -> new ItemStack(CRUSHER))
                        .displayItems((params, output) -> {
                            for (Block block : BLOCKS) {
                                if (!HIDDEN.contains(block)) {
                                    output.accept(block);
                                }
                            }
                            for (Item item : ITEMS.values()) {
                                if (item instanceof mods.ohmworks.item.TabFiller filler) {
                                    filler.fillTab(output::accept);
                                } else {
                                    output.accept(item);
                                }
                            }
                            mods.ohmworks.fluid.ModFluids.buckets().forEach(output::accept);
                        })
                        .build();
                helper.register(new ResourceLocation(Ohmworks.MOD_ID, "main"), TAB);
            });
        }
    }

    /** The block entity type a block makes; machines pass it on from their state. */
    public static BlockEntityType<?> typeFor(BlockState state) {
        BlockEntityType<?> type = TYPE_OF.get(state.getBlock());
        if (type == null) {
            throw new IllegalStateException("No block entity for " + state);
        }
        return type;
    }

    @SuppressWarnings("unchecked")
    public static <T extends BlockEntity> BlockEntityType<T> type(String name) {
        return (BlockEntityType<T>) TYPES.get(name);
    }

    /** The block's registry path, such as {@code bronze_casing}. */
    public static String name(Block block) {
        return net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(block).getPath();
    }

    /** A machine of the named kind standing nowhere: the client asks it its class to pick a renderer. */
    public static BlockEntity sample(String name) {
        Block block = BLOCK_BY_NAME.get(TILE_BLOCKS.get(name).get(0));
        return TILE_FACTORIES.get(name).create(net.minecraft.core.BlockPos.ZERO, block.defaultBlockState());
    }

    private static void createBlocks() {
        TIN_ORE = ore("tin_ore");
        LEAD_ORE = ore("lead_ore");
        SILVER_ORE = ore("silver_ore");
        NICKEL_ORE = ore("nickel_ore");
        TUNGSTEN_ORE = ore("tungsten_ore");
        URANIUM_ORE = ore("uranium_ore");
        BAUXITE_ORE = ore("bauxite_ore");
        SALT_ORE = ore("salt_ore");
        OIL_SHALE_ORE = ore("oil_shale_ore");
        RUTILE_ORE = ore("rutile_ore");
        MONAZITE_ORE = ore("monazite_ore");
        FLUORITE_ORE = ore("fluorite_ore");
        for (String metal : ORES) {
            deepslateOre("deepslate_" + metal + "_ore");
        }
        for (String mineral : MINERALS) {
            deepslateOre("deepslate_" + mineral + "_ore");
        }
        for (mods.ohmworks.material.Material material : Materials.all()) {
            if (material.forms.contains(Form.BLOCK)) {
                metalBlock(Form.BLOCK.registryName(material.name));
            }
        }

        MACHINE_CASING = casing("machine_casing");
        STEEL_CASING = casing("steel_casing");
        HEAT_CASING = casing("heat_casing");
        BRONZE_CASING = casing("bronze_casing");
        FIREBRICK_CASING = casing("firebrick_casing");
        MACHINE_PORT = block("machine_port", p -> new BlockPort(p, mods.ohmworks.tile.Hatch.PORT), metal(3F));
        tile("machine_port", TilePort::new, "machine_port");
        for (mods.ohmworks.tile.Hatch hatch : mods.ohmworks.tile.Hatch.values()) {
            if (hatch != mods.ohmworks.tile.Hatch.PORT) {
                HATCHES.add(block(hatch.block, p -> new BlockPort(p, hatch), metal(3F)));
                TILE_BLOCKS.get("machine_port").add(hatch.block);
            }
        }
        CHIMNEY = block("chimney", mods.ohmworks.block.BlockChimney::new, metal(3F));

        COPPER_CABLE = block("copper_cable", p -> new BlockCable(p, 32, 4), cable());
        GOLD_CABLE = block("gold_cable", p -> new BlockCable(p, 128, 2), cable());
        ELECTRUM_CABLE = block("electrum_cable", p -> new BlockCable(p, 512, 1), cable());
        INSULATED_COPPER_CABLE = block("insulated_copper_cable", p -> new BlockCable(p, 32, 2, true), cable());
        INSULATED_GOLD_CABLE = block("insulated_gold_cable", p -> new BlockCable(p, 128, 1, true), cable());

        ITEM_PIPE = block("item_pipe", p -> new BlockPipe(p, "item_pipe"), metal(1F).noOcclusion());
        FLUID_PIPE = block("fluid_pipe", p -> new BlockPipe(p, "fluid_pipe"), metal(1F).noOcclusion());
        GAS_PIPE = block("gas_pipe", p -> new BlockPipe(p, "gas_pipe"), metal(1F).noOcclusion());
        tile("item_pipe", TileItemPipe::new, "item_pipe");
        tile("fluid_pipe", TileFluidPipe::new, "fluid_pipe");
        tile("gas_pipe", mods.ohmworks.pipe.TileGasPipe::new, "gas_pipe");

        GENERATOR = machine("generator", TileGenerator::new);
        GEOTHERMAL_GENERATOR = machine("geothermal_generator", TileGeothermal::new);
        WIND_TURBINE = shapedMachine("wind_turbine", TileWind::new);
        RIVER_TURBINE = shapedMachine("river_turbine", mods.ohmworks.tile.TileRiver::new);
        SOLAR_PANEL = machine("solar_panel", TileSolar::new);
        ADVANCED_SOLAR_PANEL = machine("advanced_solar_panel", TileSolar.Advanced::new);
        BATTERY_BOX = machine("battery_box", TileBattery::new);
        ENERGY_CELL = machine("energy_cell", TileBattery.EnergyCell::new);
        SMALL_TRANSFORMER = shapedMachine("small_transformer", mods.ohmworks.tile.TileTransformer.Small::new);
        MEDIUM_TRANSFORMER = shapedMachine("medium_transformer", mods.ohmworks.tile.TileTransformer.Medium::new);

        CRUSHER = machine("crusher", TileProcessor.Crusher::new);
        ORE_WASHER = machine("ore_washer", TileProcessor.OreWasher::new);
        CENTRIFUGE = machine("centrifuge", TileProcessor.Centrifuge::new);
        ELECTRIC_FURNACE = machine("electric_furnace", TileProcessor.ElectricFurnace::new);
        PRESS = machine("press", TileProcessor.Press::new);
        WIRE_MILL = machine("wire_mill", TileProcessor.WireMill::new);
        ALLOY_SMELTER = machine("alloy_smelter", TileProcessor.AlloySmelter::new);
        ELECTROLYZER = shapedMachine("electrolyzer", TileProcessor.Electrolyzer::new);
        BLAST_FURNACE = machine("blast_furnace", TileProcessor.BlastFurnace::new);
        INDUSTRIAL_CRUSHER = machine("industrial_crusher", TileProcessor.IndustrialCrusher::new);
        INDUSTRIAL_FURNACE = machine("industrial_furnace", TileProcessor.IndustrialFurnace::new);
        LARGE_GENERATOR = machine("large_generator", TileGenerator.Large::new);

        // The workshop: steam, shafts and the machines on them
        SHAFT = block("shaft", mods.ohmworks.shaft.BlockShaft::new, metal(2F).noOcclusion());
        tile("shaft", mods.ohmworks.shaft.TileShaft::new, "shaft");
        GEARBOX = block("gearbox", mods.ohmworks.shaft.BlockGearbox::new, metal(2F));
        BOILER = machine("boiler", mods.ohmworks.tile.TileBoiler::new);
        STEAM_ENGINE = machine("steam_engine", mods.ohmworks.tile.TileSteamEngine::new);
        MILLSTONE = machine("millstone", mods.ohmworks.tile.TileShaftProcessor.Millstone::new);
        CRANK_PRESS = machine("crank_press", mods.ohmworks.tile.TileShaftProcessor.CrankPress::new);
        LATHE = machine("lathe", mods.ohmworks.tile.TileShaftProcessor.Lathe::new);
        POWER_HAMMER = machine("power_hammer", mods.ohmworks.tile.TileShaftProcessor.PowerHammer::new);
        CRUCIBLE = machine("crucible", TileProcessor.Crucible::new);
        DYNAMO = machine("dynamo", mods.ohmworks.tile.TileDynamo::new);

        // Stage 2: the shop
        INDUCTION_COIL = metalBlock("induction_coil");
        FITTER_BENCH = block("fitter_bench", mods.ohmworks.block.BlockFitterBench::new, metal(2.5F));
        CUTTER = machine("cutter", TileProcessor.Cutter::new);
        BENDER = machine("bender", TileProcessor.Bender::new);
        MIXER = machine("mixer", TileProcessor.Mixer::new);
        CASTER = machine("caster", TileProcessor.Caster::new);
        VACUUM_PUMP = machine("vacuum_pump", TileProcessor.VacuumPump::new);
        ASSEMBLER = machine("assembler", TileProcessor.Assembler::new);
        INDUCTION_FURNACE = machine("induction_furnace", TileProcessor.InductionFurnace::new);
        DISTRIBUTION_BOARD = machine("distribution_board", mods.ohmworks.tile.TileBoard::new);

        // Stage 3: the substation, power lines, oil and chemistry
        TRANSFORMER_CORE = metalBlock("transformer_core");
        RADIATOR = metalBlock("radiator");
        PYLON = block("pylon", mods.ohmworks.line.BlockPylon::new, metal(3F).noOcclusion());
        tile("pylon", mods.ohmworks.line.TilePylon::new, "pylon");
        LATTICE_MAST = block("lattice_mast", mods.ohmworks.line.BlockMast::new, metal(3F).noOcclusion());
        REFINERY = machine("refinery", TileProcessor.Refinery::new);
        OIL_DERRICK = machine("oil_derrick", mods.ohmworks.tile.TileDerrick::new);
        DISTILLATION_COLUMN = machine("distillation_column", mods.ohmworks.tile.TileColumn::new);
        CRACKER = machine("cracker", TileProcessor.Cracker::new);
        DESALTER = machine("desalter", TileProcessor.Desalter::new);
        EVAPORATOR = machine("evaporator", TileProcessor.Evaporator::new);
        HYDROTREATER = machine("hydrotreater", TileProcessor.Hydrotreater::new);
        GAS_SEPARATOR = machine("gas_separator", TileProcessor.GasSeparator::new);
        COKER = machine("coker", TileProcessor.Coker::new);
        VACUUM_DISTILLER = machine("vacuum_distiller", TileProcessor.VacuumDistiller::new);
        PETROL_GENERATOR = machine("petrol_generator", mods.ohmworks.tile.TileDiesel.Petrol::new);
        GAS_TURBINE = machine("gas_turbine", mods.ohmworks.tile.TileTurbine.Gas::new);
        FLARE_STACK = machine("flare_stack", mods.ohmworks.tile.TileFlare::new);
        TANK_WALL = block("tank_wall", Block::new, metal(3F));
        TANK_VALVE = block("tank_valve", mods.ohmworks.block.BlockTankValve::new, metal(3F));
        tile("tank_valve", mods.ohmworks.tile.TileTankValve::new, "tank_valve");
        TRUNK_PIPE = block("trunk_pipe", mods.ohmworks.block.BlockTrunk::new, metal(2F).noOcclusion());
        PUMPING_STATION = machine("pumping_station", mods.ohmworks.tile.TilePipeline.Station::new);
        PIPELINE_TERMINAL = machine("pipeline_terminal", mods.ohmworks.tile.TilePipeline.Terminal::new);
        COKE_OVEN = machine("coke_oven", TileProcessor.CokeOven::new);
        LARGE_BLAST_FURNACE = machine("large_blast_furnace", TileProcessor.LargeBlastFurnace::new);
        HOT_STOVE = machine("hot_stove", TileProcessor.HotStove::new);
        OXYGEN_CONVERTER = machine("oxygen_converter", TileProcessor.OxygenConverter::new);
        ARC_FURNACE = machine("arc_furnace", TileProcessor.ArcFurnace::new);
        CONTINUOUS_CASTER = machine("continuous_caster", TileProcessor.ContinuousCaster::new);
        ROLLING_MILL = machine("rolling_mill", TileProcessor.RollingMill::new);
        PIPE_MILL = machine("pipe_mill", TileProcessor.PipeMill::new);
        CAPACITOR_CELL = block("capacitor_cell", Block::new, metal(3F));
        CAPACITOR_BANK = machine("capacitor_bank", mods.ohmworks.tile.TileCapacitorBank::new);
        HELIUM_LIQUEFIER = machine("helium_liquefier", TileProcessor.HeliumLiquefier::new);
        FIRST_WALL = metalBlock("first_wall");
        BREEDING_BLANKET = metalBlock("breeding_blanket");
        TOKAMAK = machine("tokamak", mods.ohmworks.tile.TileFusion::new);
        POLYMERIZER = machine("polymerizer", TileProcessor.Polymerizer::new);
        EXTRUDER = machine("extruder", TileProcessor.Extruder::new);
        INJECTION_MOLDER = machine("injection_molder", TileProcessor.InjectionMolder::new);
        for (int i = 0; i < DYES.length; i++) {
            PLASTIC_PANELS[i] = block("plastic_panel_" + DYES[i], Block::new, stone(1.5F));
        }
        POLYCARBONATE_GLASS = block("polycarbonate_glass", p -> new mods.ohmworks.block.BlockSeeThrough(p, true),
                BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(1.5F, 1200F).sound(SoundType.GLASS).noOcclusion()
                        .requiresCorrectToolForDrops().isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false));
        PLASTIC_GRATING = block("plastic_grating", p -> new mods.ohmworks.block.BlockSeeThrough(p, false), stone(1.5F).noOcclusion());
        PLASTIC_LADDER = block("plastic_ladder", mods.ohmworks.block.BlockPlasticLadder::new, stone(0.4F).noOcclusion());
        CONTAMINATED_SOIL = block("contaminated_soil", mods.ohmworks.block.BlockContaminatedSoil::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.6F).sound(SoundType.GRAVEL).randomTicks());
        CONVEYOR_BELT = block("conveyor_belt", mods.ohmworks.block.BlockConveyor::new, metal(1.5F).noOcclusion());
        CONVEYOR_DRIVE = machine("conveyor_drive", mods.ohmworks.tile.TileConveyorDrive::new);
        TRANSFER_ARM = shapedMachine("transfer_arm", mods.ohmworks.tile.TileTransferArm::new);
        ITEM_SORTER = machine("item_sorter", mods.ohmworks.tile.TileSorter::new);
        CONTROLLER = block("controller", mods.ohmworks.block.BlockController::new, metal(3F));
        tile("controller", mods.ohmworks.tile.TileController::new, "controller");
        GREENHOUSE = machine("greenhouse", mods.ohmworks.tile.TileGreenhouse::new);
        HYDROPONICS = machine("hydroponics", TileProcessor.Hydroponics::new);
        GAS_HOLDER = shapedMachine("gas_holder", mods.ohmworks.tile.TileGasHolder::new);
        FUEL_CELL = machine("fuel_cell", mods.ohmworks.tile.TileFuelCell::new);
        WASTE_OUTLET = block("waste_outlet", mods.ohmworks.block.BlockOutlet::new, metal(3F));
        tile("waste_outlet", mods.ohmworks.tile.TileOutlet::new, "waste_outlet");
        REMEDIATION_STATION = machine("remediation_station", mods.ohmworks.tile.TileRemediation::new);
        DIESEL_GENERATOR = shapedMachine("diesel_generator", mods.ohmworks.tile.TileDiesel::new);
        QUARRY = machine("quarry", mods.ohmworks.tile.TileQuarry::new);
        QUARRY_MARKER = block("quarry_marker", mods.ohmworks.mining.BlockMarker::new, metal(0.5F).noOcclusion());
        QUARRY_FRAME = block("quarry_frame", mods.ohmworks.mining.BlockQuarryFrame::new, metal(3F).noOcclusion());
        HIDDEN.add(QUARRY_FRAME);
        ORE_DRILL = machine("ore_drill", mods.ohmworks.tile.TileOreDrill::new);
        DRILL_HEAD = metalBlock("drill_head");
        CHEMICAL_REACTOR = machine("chemical_reactor", TileProcessor.ChemicalReactor::new);
        ELECTROLYTIC_BATH = machine("electrolytic_bath", TileProcessor.ElectrolyticBath::new);
        SUBSTATION = machine("substation", mods.ohmworks.tile.TileSubstation::new);
        REPAIR_MANIPULATOR = machine("repair_manipulator", mods.ohmworks.tile.TileManipulator::new);

        // Stage 4: the power plant
        ASPHALT = block("asphalt", p -> new mods.ohmworks.block.BlockAsphalt(p, false), stone(2F).mapColor(MapColor.COLOR_BLACK));
        MARKED_ASPHALT = block("marked_asphalt", p -> new mods.ohmworks.block.BlockAsphalt(p, true), stone(2F).mapColor(MapColor.COLOR_BLACK));
        FLUE_SCRUBBER = machine("flue_scrubber", mods.ohmworks.tile.TileScrubber::new);
        CRYO_COOLER = machine("cryo_cooler", mods.ohmworks.tile.TileCooler::new);
        CONCRETE = block("concrete", mods.ohmworks.block.BlockCasing::new, stone(5F));
        BOILER_TUBES = metalBlock("boiler_tubes");
        TURBINE_CASING = casing("turbine_casing");
        TURBINE_ROTOR = metalBlock("turbine_rotor");
        WATER_TURBINE = metalBlock("water_turbine");
        REACTOR_CORE = metalBlock("reactor_core");
        CLEANROOM_PANEL = casing("cleanroom_panel");
        CLEANROOM_FILTER = metalBlock("cleanroom_filter");
        INSULATED_ALUMINIUM_CABLE = block("insulated_aluminium_cable", p -> new BlockCable(p, 4096, 1, true), cable());
        HIGH_PRESSURE_BOILER = machine("high_pressure_boiler", mods.ohmworks.tile.TileHpBoiler::new);
        STEAM_TURBINE = shapedMachine("steam_turbine", mods.ohmworks.tile.TileTurbine.Steam::new);
        HYDRO_TURBINE = machine("hydro_turbine", mods.ohmworks.tile.TileHydro::new);
        RIVER_DAM = machine("river_dam", mods.ohmworks.tile.TileDam::new);
        NUCLEAR_REACTOR = shapedMachine("nuclear_reactor", mods.ohmworks.tile.TileReactor::new);
        HEAT_EXCHANGER = machine("heat_exchanger", mods.ohmworks.tile.TileExchanger::new);
        COOLING_TOWER = machine("cooling_tower", mods.ohmworks.tile.TileCoolingTower::new);
        PUMPED_STORAGE = machine("pumped_storage", mods.ohmworks.tile.TileStorage.Pumped::new);
        PHOTOLITHOGRAPH = machine("photolithograph", TileProcessor.Photolithograph::new);

        // The finale: the resonance tower
        TOWER_FRAME = casing("tower_frame");
        INSULATOR_STACK = block("insulator_stack", mods.ohmworks.block.BlockShaped::new,
                BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(3F, 6F).sound(SoundType.GLASS).noOcclusion().requiresCorrectToolForDrops());
        RESONANCE_COIL = metalBlock("resonance_coil");
        RESONATOR = block("resonator", mods.ohmworks.block.BlockShaped::new, metal(4F).noOcclusion().lightLevel(s -> 11));
        RESONANCE_TOWER = machine("resonance_tower", mods.ohmworks.tile.TileTower::new);
        RESONANCE_RECEIVER = shapedMachine("resonance_receiver", mods.ohmworks.tile.TileReceiver::new);

        // Stage 5: the grid
        CRYOSTAT_CASING = casing("cryostat_casing");
        COLD_BOX = metalBlock("cold_box");
        BATTERY_MODULE = metalBlock("battery_module");
        SUPERCONDUCTING_COIL = metalBlock("superconducting_coil");
        DISPATCH_SCREEN = metalBlock("dispatch_screen");
        SUPERCONDUCTING_CABLE = block("superconducting_cable", p -> new BlockCable(p, 32768, 0, true, 4), cable());
        CRYOGENIC_PLANT = machine("cryogenic_plant", mods.ohmworks.tile.TileCryo::new);
        BATTERY_ARRAY = machine("battery_array", mods.ohmworks.tile.TileStorage.Array::new);
        SUPERCONDUCTING_STORE = machine("superconducting_store", mods.ohmworks.tile.TileStorage.Superconducting::new);
        DISPATCHER = machine("dispatcher", mods.ohmworks.tile.TileDispatcher::new);
    }

    private static void createItems() {
        for (mods.ohmworks.material.Material material : Materials.all()) {
            for (Form form : material.forms) {
                if (form != Form.BLOCK) {
                    item(form.registryName(material.name), new Item(new Item.Properties()));
                }
            }
        }
        plain("silicon", "coil", "heating_coil", "motor", "circuit", "advanced_circuit", "upgrade_base");
        for (ItemUpgrade.Type type : ItemUpgrade.Type.values()) {
            item("upgrade_" + type.name().toLowerCase(java.util.Locale.ROOT), new ItemUpgrade(type));
        }
        item("battery", new ItemElectric(10000));
        item("electric_drill", ItemElectricTool.drill());
        item("chainsaw", ItemElectricTool.chainsaw());
        item("advanced_drill", ItemElectricTool.advancedDrill());
        item("battery_pack", new mods.ohmworks.item.ItemBatteryPack());
        item("protective_mask", new mods.ohmworks.item.ItemProtective(net.minecraft.world.item.ArmorItem.Type.HELMET));
        item("protective_jacket", new mods.ohmworks.item.ItemProtective(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE));
        item("protective_trousers", new mods.ohmworks.item.ItemProtective(net.minecraft.world.item.ArmorItem.Type.LEGGINGS));
        item("protective_boots", new mods.ohmworks.item.ItemProtective(net.minecraft.world.item.ArmorItem.Type.BOOTS));
        item("seismic_scanner", new mods.ohmworks.item.ItemScanner());
        item("wrench", new ItemWrench());
        item("handbook", new mods.ohmworks.guide.ItemHandbook());
        item("programmed_circuit", new mods.ohmworks.item.ItemCircuit());
        item("fluid_cell", new mods.ohmworks.item.ItemFluidCell());
        item("forge_hammer", new mods.ohmworks.item.ItemCraftingTool(64));
        item("mortar", new mods.ohmworks.item.ItemCraftingTool(64));
        item("belt", new mods.ohmworks.shaft.ItemBelt());
        plain("firebrick", "relay", "glass_bulb", "unsealed_tube", "vacuum_tube", "raw_rubber", "rubber");
        item("fuse", new mods.ohmworks.item.ItemFuse(mods.ohmworks.energy.PowerClass.I));
        item("heavy_fuse", new mods.ohmworks.item.ItemFuse(mods.ohmworks.energy.PowerClass.II));
        for (int i : mods.ohmworks.item.ItemMold.numbers()) {
            item(mods.ohmworks.item.ItemMold.name(i), new mods.ohmworks.item.ItemMold(i));
        }
        item("steel_die", new mods.ohmworks.item.ItemDie(mods.ohmworks.item.ItemDie.STEEL, 256));
        item("diamond_die", new mods.ohmworks.item.ItemDie(mods.ohmworks.item.ItemDie.DIAMOND, 1536));
        String[] repair = {"wires/copper", "rods/iron", "wires/copper", "rods/copper", "plates/copper"};
        for (mods.ohmworks.tile.Part part : mods.ohmworks.tile.Part.values()) {
            if (part.ordinal() >= repair.length) {
                continue; // the power plant's parts are registered with it
            }
            item(part.spare(), new mods.ohmworks.item.ItemSparePart(part, 0, repair[part.ordinal()]));
        }
        // Better alloys: the workshop of stage 2
        item("spare_winding_insulated", new mods.ohmworks.item.ItemSparePart(mods.ohmworks.tile.Part.WINDING, 1, "rubber"));
        item("spare_drive_steel", new mods.ohmworks.item.ItemSparePart(mods.ohmworks.tile.Part.DRIVE, 1, "rods/steel"));
        item("spare_heater_nichrome", new mods.ohmworks.item.ItemSparePart(mods.ohmworks.tile.Part.HEATER, 1, "wires/nichrome"));
        // The substation era
        plain("caustic_soda", "porcelain_blend", "porcelain_insulator", "plastic_sheet", "pure_silicon", "silicon_wafer",
                "doped_wafer", "transistor", "plastic_board", "transistor_circuit");
        item("power_fuse", new mods.ohmworks.item.ItemFuse(mods.ohmworks.energy.PowerClass.III));
        item("line_wire", new mods.ohmworks.line.ItemLineWire());
        item("bitumen", new mods.ohmworks.item.ItemFuel(3200));
        // The power plant era
        plain("ash", "fuel_pellet", "depleted_fuel_rod", "chip_die", "microcircuit", "soot");
        plain("polyethylene_pellets", "pvc_pellets", "fluoroplastic_pellets", "epoxy_board");
        // 3.0 refining
        plain("polypropylene_pellets", "paraffin", "lithium_carbonate");
        item("petroleum_coke", new mods.ohmworks.item.ItemFuel(3200));
        item("coke", new mods.ohmworks.item.ItemFuel(3200));
        plain("pig_iron", "slag", "scrap", "graphite_rod");
        plain("steel_slab", "steel_bloom", "steel_billet", "steel_coil", "steel_beam", "steel_rail", "wire_rod");
        plain("breeder_pebbles");
        item("spare_divertor", new mods.ohmworks.item.ItemSparePart(mods.ohmworks.tile.Part.DIVERTOR, 0, "plates/tungsten"));
        item("sorbent", new mods.ohmworks.item.ItemSorbent());
        item("panel_brush", new mods.ohmworks.item.ItemPanelBrush());
        item("fertilizer", new mods.ohmworks.item.ItemFertilizer());
        plain("plastic_tube", "plastic_gear", "multilayer_board");
        item("spare_drive_plastic", new mods.ohmworks.item.ItemSparePart(mods.ohmworks.tile.Part.DRIVE, 2, "gears/plastic"));
        item("spare_winding_fluoroplastic", new mods.ohmworks.item.ItemSparePart(mods.ohmworks.tile.Part.WINDING, 2, "fluoroplastic"));
        // The finale: the fifth generation of circuits
        plain("resonance_crystal", "resonant_circuit");
        item("fuel_rod", new mods.ohmworks.item.ItemFuelRod());
        item("spare_blades", new mods.ohmworks.item.ItemSparePart(mods.ohmworks.tile.Part.BLADES, 0, "plates/titanium"));
        item("spare_vessel", new mods.ohmworks.item.ItemSparePart(mods.ohmworks.tile.Part.VESSEL, 0, "plates/zirconium"));
        item("spare_filters", new mods.ohmworks.item.ItemSparePart(mods.ohmworks.tile.Part.FILTERS, 0, "plates/aluminium"));
        MetalTools.create("bronze", MetalTools.BRONZE, ModContent::item);
        MetalTools.create("steel", MetalTools.STEEL, ModContent::item);
        mods.ohmworks.fluid.ModFluids.registerBuckets(ModContent::item);
    }

    public static ItemStack stack(String item, int count) {
        Item found = ITEMS.get(item);
        if (found == null) {
            Block block = BLOCK_BY_NAME.get(item);
            if (block == null) {
                throw new IllegalArgumentException("Unknown item " + item);
            }
            return new ItemStack(block, count);
        }
        return new ItemStack(found, count);
    }

    // ------------------------------------------------------------------ helpers

    // forceSolidOn: thin blocks such as pipes, cables and belts are not washed away by water or lava, as in 1.12.
    private static BlockBehaviour.Properties metal(float hardness) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(hardness, hardness * 2F)
                .sound(SoundType.METAL).requiresCorrectToolForDrops().forceSolidOn();
    }

    private static BlockBehaviour.Properties stone(float hardness) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(hardness, hardness * 2F)
                .sound(SoundType.STONE).requiresCorrectToolForDrops().forceSolidOn();
    }

    private static BlockBehaviour.Properties cable() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).strength(0.5F, 1F).sound(SoundType.WOOL).noOcclusion().forceSolidOn();
    }

    /** Drawn as the game's own stone with the mineral laid over it. */
    private static Block ore(String name) {
        return block(name, Block::new, stone(3F));
    }

    /** The deepslate kind of an ore, the ore itself if it has none. */
    public static Block deepslate(Block ore) {
        if (ore == net.minecraft.world.level.block.Blocks.COPPER_ORE) {
            return net.minecraft.world.level.block.Blocks.DEEPSLATE_COPPER_ORE;
        }
        ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(ore);
        Block deep = id == null ? null : net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(
                new ResourceLocation(id.getNamespace(), "deepslate_" + id.getPath()));
        return deep == null || deep == net.minecraft.world.level.block.Blocks.AIR ? ore : deep;
    }

    private static Block deepslateOre(String name) {
        return block(name, Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(4.5F, 3F)
                .sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops());
    }

    /** A casing that joins its neighbours into one panel while its multiblock is formed. */
    private static Block casing(String name) {
        return block(name, mods.ohmworks.block.BlockCasing::new, metal(4F));
    }

    private static Block metalBlock(String name) {
        return block(name, Block::new, metal(4F));
    }

    private static Block machine(String name, BlockEntityType.BlockEntitySupplier<? extends BlockEntity> tile) {
        Block block = block(name, BlockMachine::new, metal(3F));
        tile(name, tile, name);
        return block;
    }

    /** A machine drawn by a model of its own, not a cube. */
    private static Block shapedMachine(String name, BlockEntityType.BlockEntitySupplier<? extends BlockEntity> tile) {
        Block block = block(name, BlockMachine.Shaped::new, metal(3F).noOcclusion());
        tile(name, tile, name);
        return block;
    }

    private static void tile(String name, BlockEntityType.BlockEntitySupplier<? extends BlockEntity> factory, String block) {
        TILE_FACTORIES.put(name, factory);
        TILE_BLOCKS.computeIfAbsent(name, n -> new ArrayList<>()).add(block);
    }

    private static Block block(String name, Function<BlockBehaviour.Properties, Block> make, BlockBehaviour.Properties props) {
        Block block = make.apply(props);
        BLOCKS.add(block);
        BLOCK_BY_NAME.put(name, block);
        return block;
    }

    /** Blocks of fluids: registered with the others, without an item. */
    private static Block hiddenBlock(String name, Supplier<Block> make) {
        Block block = make.get();
        BLOCK_BY_NAME.put(name, block);
        HIDDEN.add(block);
        return block;
    }

    private static void plain(String... names) {
        for (String name : names) {
            item(name, new Item(new Item.Properties()));
        }
    }

    private static void item(String name, Item item) {
        ITEMS.put(name, item);
    }

    /** Where a machine's own block entity sits, for code that only knows the position. */
    public static boolean isMachine(Block block) {
        return TYPE_OF.containsKey(block);
    }

    /** Hottest melting point, in kelvin, that a furnace reaches; the smelting recipes in data follow it. */
    public static final int FURNACE_HEAT = 2000;
    /** Melt below that heat, but only in the induction furnace: alloyed evenly, or kept clean of air. */
    public static final java.util.Set<String> INDUCTION_ONLY = java.util.Set.of(
            "nichrome", "titanium", "stainless_steel", "uranium", "superconductor");

    public static boolean furnaceMelts(mods.ohmworks.material.Material material) {
        return material.melting <= FURNACE_HEAT && !INDUCTION_ONLY.contains(material.name);
    }
}
