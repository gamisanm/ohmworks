package mods.ohmworks;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import mods.ohmworks.tile.TileEnergy;
import mods.ohmworks.tile.TileGenerator;
import mods.ohmworks.tile.TileGeothermal;
import mods.ohmworks.tile.TilePort;
import mods.ohmworks.tile.TileProcessor;
import mods.ohmworks.tile.TileSolar;
import mods.ohmworks.tile.TileWind;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.oredict.OreDictionary;

/** All blocks and items of the mod, and their registration. tools/gen_assets.py mirrors these lists. */
@Mod.EventBusSubscriber(modid = Tags.MOD_ID)
public final class ModContent {

    /** Metals this mod adds as ore. */
    public static final String[] ORES = {"copper", "tin", "lead", "silver", "nickel", "tungsten", "uranium"};

    public static final List<Block> BLOCKS = new ArrayList<>();

    /** Every hatch, the universal port not included. */

    public static final List<Block> HATCHES = new ArrayList<>();
    public static final Map<String, Item> ITEMS = new LinkedHashMap<>();
    private static final Map<String, Class<? extends TileEntity>> TILES = new LinkedHashMap<>();

    public static final Block COPPER_ORE = ore("copper_ore", 1);
    public static final Block TIN_ORE = ore("tin_ore", 1);
    public static final Block LEAD_ORE = ore("lead_ore", 2);
    public static final Block SILVER_ORE = ore("silver_ore", 2);
    public static final Block NICKEL_ORE = ore("nickel_ore", 2);
    public static final Block TUNGSTEN_ORE = ore("tungsten_ore", 2);
    public static final Block URANIUM_ORE = ore("uranium_ore", 2);
    /** Rocks that are not a metal's ore: crushed and worked chemically. */
    public static final String[] MINERALS = {"bauxite", "salt", "oil_shale", "rutile", "monazite", "fluorite"};
    public static final Block BAUXITE_ORE = ore("bauxite_ore", 1);
    public static final Block SALT_ORE = ore("salt_ore", 1);
    public static final Block OIL_SHALE_ORE = ore("oil_shale_ore", 1);
    public static final Block RUTILE_ORE = ore("rutile_ore", 2);
    public static final Block MONAZITE_ORE = ore("monazite_ore", 2);
    public static final Block FLUORITE_ORE = ore("fluorite_ore", 2);

    static {
        for (mods.ohmworks.material.Material material : Materials.all()) {
            if (material.forms.contains(Form.BLOCK)) {
                metalBlock(Form.BLOCK.registryName(material.name));
            }
        }
    }

    public static final Block MACHINE_CASING = casing("machine_casing");
    public static final Block STEEL_CASING = casing("steel_casing");
    public static final Block HEAT_CASING = casing("heat_casing");
    public static final Block BRONZE_CASING = casing("bronze_casing");
    public static final Block FIREBRICK_CASING = casing("firebrick_casing");
    public static final Block MACHINE_PORT = block("machine_port", new BlockPort(mods.ohmworks.tile.Hatch.PORT), 3F, 0);
    static {
        for (mods.ohmworks.tile.Hatch hatch : mods.ohmworks.tile.Hatch.values()) {
            if (hatch != mods.ohmworks.tile.Hatch.PORT) {
                HATCHES.add(block(hatch.block, new BlockPort(hatch), 3F, 0));
            }
        }
    }
    public static final Block CHIMNEY = block("chimney", new mods.ohmworks.block.BlockChimney(), 3F, 0);

    public static final Block COPPER_CABLE = block("copper_cable", new BlockCable(32, 4), 0.5F, 0);
    public static final Block GOLD_CABLE = block("gold_cable", new BlockCable(128, 2), 0.5F, 0);
    public static final Block ELECTRUM_CABLE = block("electrum_cable", new BlockCable(512, 1), 0.5F, 0);
    public static final Block INSULATED_COPPER_CABLE = block("insulated_copper_cable", new BlockCable(32, 2, true), 0.5F, 0);
    public static final Block INSULATED_GOLD_CABLE = block("insulated_gold_cable", new BlockCable(128, 1, true), 0.5F, 0);

    public static final Block ITEM_PIPE = block("item_pipe", new BlockPipe(TileItemPipe::new), 1F, 0);
    public static final Block FLUID_PIPE = block("fluid_pipe", new BlockPipe(TileFluidPipe::new), 1F, 0);
    public static final Block GAS_PIPE = block("gas_pipe", new BlockPipe(mods.ohmworks.pipe.TileGasPipe::new), 1F, 0);

    public static final Block GENERATOR = machine("generator", TileGenerator.class, TileGenerator::new);
    public static final Block GEOTHERMAL_GENERATOR =
            machine("geothermal_generator", TileGeothermal.class, TileGeothermal::new);
    public static final Block WIND_TURBINE = machine("wind_turbine", TileWind.class, TileWind::new);
    public static final Block RIVER_TURBINE = shapedMachine("river_turbine", mods.ohmworks.tile.TileRiver.class, mods.ohmworks.tile.TileRiver::new);
    public static final Block SOLAR_PANEL = machine("solar_panel", TileSolar.class, TileSolar::new);
    public static final Block ADVANCED_SOLAR_PANEL =
            machine("advanced_solar_panel", TileSolar.Advanced.class, TileSolar.Advanced::new);
    public static final Block BATTERY_BOX = machine("battery_box", TileBattery.class, TileBattery::new);
    public static final Block ENERGY_CELL =
            machine("energy_cell", TileBattery.EnergyCell.class, TileBattery.EnergyCell::new);
    public static final Block SMALL_TRANSFORMER = machine("small_transformer",
            mods.ohmworks.tile.TileTransformer.Small.class, mods.ohmworks.tile.TileTransformer.Small::new);
    public static final Block MEDIUM_TRANSFORMER = machine("medium_transformer",
            mods.ohmworks.tile.TileTransformer.Medium.class, mods.ohmworks.tile.TileTransformer.Medium::new);

    public static final Block POWER_CONVERTER = machine("power_converter",
            mods.ohmworks.tile.TileConverter.class, mods.ohmworks.tile.TileConverter::new);
    public static final Block CRUSHER = machine("crusher", TileProcessor.Crusher.class, TileProcessor.Crusher::new);
    public static final Block ORE_WASHER =
            machine("ore_washer", TileProcessor.OreWasher.class, TileProcessor.OreWasher::new);
    public static final Block CENTRIFUGE =
            machine("centrifuge", TileProcessor.Centrifuge.class, TileProcessor.Centrifuge::new);
    public static final Block ELECTRIC_FURNACE =
            machine("electric_furnace", TileProcessor.ElectricFurnace.class, TileProcessor.ElectricFurnace::new);
    public static final Block PRESS = machine("press", TileProcessor.Press.class, TileProcessor.Press::new);
    public static final Block WIRE_MILL =
            machine("wire_mill", TileProcessor.WireMill.class, TileProcessor.WireMill::new);
    public static final Block ALLOY_SMELTER =
            machine("alloy_smelter", TileProcessor.AlloySmelter.class, TileProcessor.AlloySmelter::new);

    public static final Block ELECTROLYZER =
            machine("electrolyzer", TileProcessor.Electrolyzer.class, TileProcessor.Electrolyzer::new);
    public static final Block BLAST_FURNACE =
            machine("blast_furnace", TileProcessor.BlastFurnace.class, TileProcessor.BlastFurnace::new);
    public static final Block INDUSTRIAL_CRUSHER =
            machine("industrial_crusher", TileProcessor.IndustrialCrusher.class, TileProcessor.IndustrialCrusher::new);
    public static final Block INDUSTRIAL_FURNACE =
            machine("industrial_furnace", TileProcessor.IndustrialFurnace.class, TileProcessor.IndustrialFurnace::new);
    public static final Block LARGE_GENERATOR =
            machine("large_generator", TileGenerator.Large.class, TileGenerator.Large::new);

    // The workshop: steam, shafts and the machines on them
    public static final Block SHAFT = block("shaft", new mods.ohmworks.shaft.BlockShaft(), 2F, 0);
    public static final Block GEARBOX = block("gearbox", new mods.ohmworks.shaft.BlockGearbox(), 2F, 0);
    public static final Block BOILER = machine("boiler", mods.ohmworks.tile.TileBoiler.class, mods.ohmworks.tile.TileBoiler::new);
    public static final Block STEAM_ENGINE =
            machine("steam_engine", mods.ohmworks.tile.TileSteamEngine.class, mods.ohmworks.tile.TileSteamEngine::new);
    public static final Block MILLSTONE = machine("millstone",
            mods.ohmworks.tile.TileShaftProcessor.Millstone.class, mods.ohmworks.tile.TileShaftProcessor.Millstone::new);
    public static final Block CRANK_PRESS = machine("crank_press",
            mods.ohmworks.tile.TileShaftProcessor.CrankPress.class, mods.ohmworks.tile.TileShaftProcessor.CrankPress::new);
    public static final Block LATHE = machine("lathe",
            mods.ohmworks.tile.TileShaftProcessor.Lathe.class, mods.ohmworks.tile.TileShaftProcessor.Lathe::new);
    public static final Block POWER_HAMMER = machine("power_hammer",
            mods.ohmworks.tile.TileShaftProcessor.PowerHammer.class, mods.ohmworks.tile.TileShaftProcessor.PowerHammer::new);
    public static final Block CRUCIBLE = machine("crucible", TileProcessor.Crucible.class, TileProcessor.Crucible::new);
    public static final Block DYNAMO = machine("dynamo", mods.ohmworks.tile.TileDynamo.class, mods.ohmworks.tile.TileDynamo::new);

    // Stage 2: the shop
    public static final Block INDUCTION_COIL = metalBlock("induction_coil");
    public static final Block FITTER_BENCH = block("fitter_bench", new mods.ohmworks.block.BlockFitterBench(), 2.5F, 0);
    public static final Block CUTTER = machine("cutter", TileProcessor.Cutter.class, TileProcessor.Cutter::new);
    public static final Block BENDER = machine("bender", TileProcessor.Bender.class, TileProcessor.Bender::new);
    public static final Block MIXER = machine("mixer", TileProcessor.Mixer.class, TileProcessor.Mixer::new);
    public static final Block CASTER = machine("caster", TileProcessor.Caster.class, TileProcessor.Caster::new);
    public static final Block VACUUM_PUMP = machine("vacuum_pump", TileProcessor.VacuumPump.class, TileProcessor.VacuumPump::new);
    public static final Block ASSEMBLER = machine("assembler", TileProcessor.Assembler.class, TileProcessor.Assembler::new);
    public static final Block INDUCTION_FURNACE = machine("induction_furnace",
            TileProcessor.InductionFurnace.class, TileProcessor.InductionFurnace::new);
    public static final Block DISTRIBUTION_BOARD = machine("distribution_board",
            mods.ohmworks.tile.TileBoard.class, mods.ohmworks.tile.TileBoard::new);

    // Stage 3: the substation, power lines, oil and chemistry
    public static final Block TRANSFORMER_CORE = metalBlock("transformer_core");
    public static final Block RADIATOR = metalBlock("radiator");
    public static final Block PYLON = block("pylon", new mods.ohmworks.line.BlockPylon(), 3F, 0);
    /** The block of crude oil in lakes; another mod's, if it gave our oil a block first. */
    public static Block CRUDE_OIL_BLOCK;
    /** 1.12: chemical waste let out into the world. */
    public static Block WASTE_BLOCK;
    public static final Block LATTICE_MAST = block("lattice_mast", new mods.ohmworks.line.BlockMast(), 3F, 0);
    public static final Block REFINERY = machine("refinery", TileProcessor.Refinery.class, TileProcessor.Refinery::new);
    // 1.6: oil
    public static final Block OIL_DERRICK = machine("oil_derrick", mods.ohmworks.tile.TileDerrick.class, mods.ohmworks.tile.TileDerrick::new);
    public static final Block DISTILLATION_COLUMN = machine("distillation_column", mods.ohmworks.tile.TileColumn.class, mods.ohmworks.tile.TileColumn::new);
    public static final Block CRACKER = machine("cracker", TileProcessor.Cracker.class, TileProcessor.Cracker::new);
    // 1.11: polymers
    public static final Block POLYMERIZER = machine("polymerizer", TileProcessor.Polymerizer.class, TileProcessor.Polymerizer::new);
    // 1.13: forming plastics
    public static final Block EXTRUDER = machine("extruder", TileProcessor.Extruder.class, TileProcessor.Extruder::new);
    public static final Block INJECTION_MOLDER =
            machine("injection_molder", TileProcessor.InjectionMolder.class, TileProcessor.InjectionMolder::new);
    // 1.14: plastic products
    public static final String[] DYES = {"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "silver", "cyan", "purple", "blue", "brown", "green", "red", "black"};
    public static final Block[] PLASTIC_PANELS = plasticPanels();
    public static final Block POLYCARBONATE_GLASS = block("polycarbonate_glass", new mods.ohmworks.block.BlockSeeThrough(true), 1.5F, 0)
            .setResistance(1200F);
    public static final Block PLASTIC_GRATING = block("plastic_grating", new mods.ohmworks.block.BlockSeeThrough(false), 1.5F, 0);
    public static final Block PLASTIC_LADDER = block("plastic_ladder", new mods.ohmworks.block.BlockPlasticLadder(), 0.4F, 0);

    private static Block[] plasticPanels() {
        Block[] panels = new Block[DYES.length];
        for (int i = 0; i < DYES.length; i++) {
            panels[i] = block("plastic_panel_" + DYES[i], new SimpleBlock(Material.ROCK, SoundType.STONE), 1.5F, 0);
        }
        return panels;
    }
    // 1.12: contamination
    public static final Block CONTAMINATED_SOIL = block("contaminated_soil", new mods.ohmworks.block.BlockContaminatedSoil(), 0.6F, 0);
    public static final Block CONVEYOR_BELT = block("conveyor_belt", new mods.ohmworks.block.BlockConveyor(), 1.5F, 0);
    public static final Block CONVEYOR_DRIVE = machine("conveyor_drive", mods.ohmworks.tile.TileConveyorDrive.class,
            mods.ohmworks.tile.TileConveyorDrive::new);
    public static final Block TRANSFER_ARM = shapedMachine("transfer_arm", mods.ohmworks.tile.TileTransferArm.class,
            mods.ohmworks.tile.TileTransferArm::new);
    public static final Block ITEM_SORTER = machine("item_sorter", mods.ohmworks.tile.TileSorter.class,
            mods.ohmworks.tile.TileSorter::new);
    public static final Block CONTROLLER = registerController();
    // 1.17: sun and hydrogen
    // 1.18: agro
    public static final Block GREENHOUSE = machine("greenhouse", mods.ohmworks.tile.TileGreenhouse.class,
            mods.ohmworks.tile.TileGreenhouse::new);
    public static final Block HYDROPONICS = machine("hydroponics", TileProcessor.Hydroponics.class, TileProcessor.Hydroponics::new);
    public static final Block GAS_HOLDER = machine("gas_holder", mods.ohmworks.tile.TileGasHolder.class,
            mods.ohmworks.tile.TileGasHolder::new);
    public static final Block FUEL_CELL = machine("fuel_cell", mods.ohmworks.tile.TileFuelCell.class,
            mods.ohmworks.tile.TileFuelCell::new);
    public static final Block WASTE_OUTLET = block("waste_outlet", new mods.ohmworks.block.BlockOutlet(), 3F, 0);
    public static final Block REMEDIATION_STATION =
            machine("remediation_station", mods.ohmworks.tile.TileRemediation.class, mods.ohmworks.tile.TileRemediation::new);
    public static final Block DIESEL_GENERATOR = machine("diesel_generator", mods.ohmworks.tile.TileDiesel.class, mods.ohmworks.tile.TileDiesel::new);
    // 1.7: mining
    public static final Block QUARRY = machine("quarry", mods.ohmworks.tile.TileQuarry.class, mods.ohmworks.tile.TileQuarry::new);
    public static final Block QUARRY_MARKER = block("quarry_marker", new mods.ohmworks.mining.BlockMarker(), 0.5F, 0);
    /** Put up only by a quarry: kept out of the creative tab and JEI. */
    public static final Block QUARRY_FRAME = block("quarry_frame", new mods.ohmworks.mining.BlockQuarryFrame(), 3F, 0)
            .setCreativeTab(null);
    public static final Block ORE_DRILL = machine("ore_drill", mods.ohmworks.tile.TileOreDrill.class, mods.ohmworks.tile.TileOreDrill::new);
    public static final Block DRILL_HEAD = metalBlock("drill_head");
    public static final Block CHEMICAL_REACTOR =
            machine("chemical_reactor", TileProcessor.ChemicalReactor.class, TileProcessor.ChemicalReactor::new);
    public static final Block ELECTROLYTIC_BATH =
            machine("electrolytic_bath", TileProcessor.ElectrolyticBath.class, TileProcessor.ElectrolyticBath::new);
    public static final Block SUBSTATION = machine("substation",
            mods.ohmworks.tile.TileSubstation.class, mods.ohmworks.tile.TileSubstation::new);
    public static final Block REPAIR_MANIPULATOR = machine("repair_manipulator",
            mods.ohmworks.tile.TileManipulator.class, mods.ohmworks.tile.TileManipulator::new);

    // Stage 4: the power plant
    public static final Block ASPHALT = block("asphalt", new mods.ohmworks.block.BlockAsphalt(false), 2F, 0);
    public static final Block MARKED_ASPHALT = block("marked_asphalt", new mods.ohmworks.block.BlockAsphalt(true), 2F, 0);
    public static final Block FLUE_SCRUBBER = machine("flue_scrubber", mods.ohmworks.tile.TileScrubber.class, mods.ohmworks.tile.TileScrubber::new);
    public static final Block CRYO_COOLER = machine("cryo_cooler", mods.ohmworks.tile.TileCooler.class, mods.ohmworks.tile.TileCooler::new);
    public static final Block CONCRETE = block("concrete", new mods.ohmworks.block.BlockCasing(Material.ROCK, SoundType.STONE), 5F, 1);
    public static final Block BOILER_TUBES = metalBlock("boiler_tubes");
    public static final Block TURBINE_CASING = casing("turbine_casing");
    public static final Block TURBINE_ROTOR = metalBlock("turbine_rotor");
    public static final Block WATER_TURBINE = metalBlock("water_turbine");
    public static final Block REACTOR_CORE = metalBlock("reactor_core");
    public static final Block CLEANROOM_PANEL = casing("cleanroom_panel");
    public static final Block CLEANROOM_FILTER = metalBlock("cleanroom_filter");
    public static final Block INSULATED_ALUMINIUM_CABLE =
            block("insulated_aluminium_cable", new BlockCable(4096, 1, true), 0.5F, 0);
    public static final Block HIGH_PRESSURE_BOILER = machine("high_pressure_boiler",
            mods.ohmworks.tile.TileHpBoiler.class, mods.ohmworks.tile.TileHpBoiler::new);
    public static final Block STEAM_TURBINE = machine("steam_turbine",
            mods.ohmworks.tile.TileTurbine.Steam.class, mods.ohmworks.tile.TileTurbine.Steam::new);
    public static final Block HYDRO_TURBINE = machine("hydro_turbine",
            mods.ohmworks.tile.TileHydro.class, mods.ohmworks.tile.TileHydro::new);
    public static final Block RIVER_DAM = machine("river_dam", mods.ohmworks.tile.TileDam.class, mods.ohmworks.tile.TileDam::new);
    public static final Block NUCLEAR_REACTOR = machine("nuclear_reactor",
            mods.ohmworks.tile.TileReactor.class, mods.ohmworks.tile.TileReactor::new);
    public static final Block HEAT_EXCHANGER = machine("heat_exchanger",
            mods.ohmworks.tile.TileExchanger.class, mods.ohmworks.tile.TileExchanger::new);
    public static final Block COOLING_TOWER = machine("cooling_tower",
            mods.ohmworks.tile.TileCoolingTower.class, mods.ohmworks.tile.TileCoolingTower::new);
    public static final Block PUMPED_STORAGE = machine("pumped_storage",
            mods.ohmworks.tile.TileStorage.Pumped.class, mods.ohmworks.tile.TileStorage.Pumped::new);
    public static final Block PHOTOLITHOGRAPH = machine("photolithograph",
            TileProcessor.Photolithograph.class, TileProcessor.Photolithograph::new);

    // The finale: the resonance tower
    public static final Block TOWER_FRAME = casing("tower_frame");
    public static final Block INSULATOR_STACK = block("insulator_stack",
            new mods.ohmworks.block.BlockShaped(Material.ROCK, SoundType.GLASS), 3F, 0);
    public static final Block RESONANCE_COIL = metalBlock("resonance_coil");
    public static final Block RESONATOR = block("resonator",
            new mods.ohmworks.block.BlockShaped(Material.IRON, SoundType.METAL), 4F, 0).setLightLevel(0.7F);
    public static final Block RESONANCE_TOWER = machine("resonance_tower",
            mods.ohmworks.tile.TileTower.class, mods.ohmworks.tile.TileTower::new);
    public static final Block RESONANCE_RECEIVER = shapedMachine("resonance_receiver",
            mods.ohmworks.tile.TileReceiver.class, mods.ohmworks.tile.TileReceiver::new);

    // Stage 5: the grid
    public static final Block CRYOSTAT_CASING = casing("cryostat_casing");
    public static final Block COLD_BOX = metalBlock("cold_box");
    public static final Block BATTERY_MODULE = metalBlock("battery_module");
    public static final Block SUPERCONDUCTING_COIL = metalBlock("superconducting_coil");
    public static final Block DISPATCH_SCREEN = metalBlock("dispatch_screen");
    /** Class V without loss: the superconducting trunk line. */
    public static final Block SUPERCONDUCTING_CABLE =
            block("superconducting_cable", new BlockCable(32768, 0, true, 4), 0.5F, 0);
    public static final Block CRYOGENIC_PLANT = machine("cryogenic_plant",
            mods.ohmworks.tile.TileCryo.class, mods.ohmworks.tile.TileCryo::new);
    public static final Block BATTERY_ARRAY = machine("battery_array",
            mods.ohmworks.tile.TileStorage.Array.class, mods.ohmworks.tile.TileStorage.Array::new);
    public static final Block SUPERCONDUCTING_STORE = machine("superconducting_store",
            mods.ohmworks.tile.TileStorage.Superconducting.class, mods.ohmworks.tile.TileStorage.Superconducting::new);
    public static final Block DISPATCHER = machine("dispatcher",
            mods.ohmworks.tile.TileDispatcher.class, mods.ohmworks.tile.TileDispatcher::new);

    static {
        TILES.put("machine_port", TilePort.class);
        TILES.put("shaft", mods.ohmworks.shaft.TileShaft.class);
        TILES.put("item_pipe", TileItemPipe.class);
        TILES.put("fluid_pipe", TileFluidPipe.class);
        TILES.put("gas_pipe", mods.ohmworks.pipe.TileGasPipe.class);
        TILES.put("pylon", mods.ohmworks.line.TilePylon.class);

        for (mods.ohmworks.material.Material material : Materials.all()) {
            for (Form form : material.forms) {
                if (form != Form.BLOCK) {
                    item(form.registryName(material.name), new Item());
                }
            }
        }
        items("", new String[] {"silicon", "coil", "heating_coil", "motor", "circuit", "advanced_circuit",
                "upgrade_base"});
        for (ItemUpgrade.Type type : ItemUpgrade.Type.values()) {
            item("upgrade_" + type.name().toLowerCase(java.util.Locale.ROOT), new ItemUpgrade(type));
        }
        item("battery", new ItemElectric(10000));
        item("electric_drill", ItemElectricTool.drill());
        item("chainsaw", ItemElectricTool.chainsaw());
        item("advanced_drill", ItemElectricTool.advancedDrill());
        item("battery_pack", new mods.ohmworks.item.ItemBatteryPack(net.minecraftforge.common.util.EnumHelper.addArmorMaterial(
                "OHMWORKS_BATTERY_PACK", Tags.MOD_ID + ":battery_pack", 0, new int[] {0, 0, 0, 0}, 0,
                net.minecraft.init.SoundEvents.ITEM_ARMOR_EQUIP_IRON, 0F)));
        net.minecraft.item.ItemArmor.ArmorMaterial protective = net.minecraftforge.common.util.EnumHelper.addArmorMaterial(
                "OHMWORKS_PROTECTIVE", Tags.MOD_ID + ":protective", 12, new int[] {1, 2, 3, 1}, 8,
                net.minecraft.init.SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, 0F);
        item("protective_mask", new mods.ohmworks.item.ItemProtective(protective, net.minecraft.inventory.EntityEquipmentSlot.HEAD));
        item("protective_jacket", new mods.ohmworks.item.ItemProtective(protective, net.minecraft.inventory.EntityEquipmentSlot.CHEST));
        item("protective_trousers", new mods.ohmworks.item.ItemProtective(protective, net.minecraft.inventory.EntityEquipmentSlot.LEGS));
        item("protective_boots", new mods.ohmworks.item.ItemProtective(protective, net.minecraft.inventory.EntityEquipmentSlot.FEET));
        item("seismic_scanner", new mods.ohmworks.item.ItemScanner());
        item("wrench", new ItemWrench());
        item("handbook", new mods.ohmworks.guide.ItemHandbook());
        item("programmed_circuit", new mods.ohmworks.item.ItemCircuit());
        item("fluid_cell", new mods.ohmworks.item.ItemFluidCell());
        item("forge_hammer", new mods.ohmworks.item.ItemCraftingTool(64));
        item("mortar", new mods.ohmworks.item.ItemCraftingTool(64));
        item("belt", new mods.ohmworks.shaft.ItemBelt());
        item("firebrick", new Item());
        for (String plain : new String[] {"relay", "glass_bulb", "unsealed_tube", "vacuum_tube", "raw_rubber", "rubber"}) {
            item(plain, new Item());
        }
        item("fuse", new mods.ohmworks.item.ItemFuse(mods.ohmworks.energy.PowerClass.I));
        item("heavy_fuse", new mods.ohmworks.item.ItemFuse(mods.ohmworks.energy.PowerClass.II));
        for (int i : mods.ohmworks.item.ItemMold.numbers()) {
            item(mods.ohmworks.item.ItemMold.name(i), new mods.ohmworks.item.ItemMold(i));
        }
        item("steel_die", new mods.ohmworks.item.ItemDie(mods.ohmworks.item.ItemDie.STEEL, 256));
        item("diamond_die", new mods.ohmworks.item.ItemDie(mods.ohmworks.item.ItemDie.DIAMOND, 1536));
        String[] repair = {"wireCopper", "stickIron", "wireCopper", "stickCopper", "plateCopper"};
        for (mods.ohmworks.tile.Part part : mods.ohmworks.tile.Part.values()) {
            if (part.ordinal() >= repair.length) {
                continue; // the power plant's parts are registered with it
            }
            item(part.spare(), new mods.ohmworks.item.ItemSparePart(part, 0, repair[part.ordinal()]));
        }
        // Better alloys: the workshop of stage 2
        item("spare_winding_insulated", new mods.ohmworks.item.ItemSparePart(mods.ohmworks.tile.Part.WINDING, 1, "itemRubber"));
        item("spare_drive_steel", new mods.ohmworks.item.ItemSparePart(mods.ohmworks.tile.Part.DRIVE, 1, "stickSteel"));
        item("spare_heater_nichrome", new mods.ohmworks.item.ItemSparePart(mods.ohmworks.tile.Part.HEATER, 1, "wireNichrome"));
        // The substation era
        for (String plain : new String[] {"caustic_soda", "porcelain_blend", "porcelain_insulator", "plastic_sheet",
                "pure_silicon", "silicon_wafer", "doped_wafer", "transistor", "plastic_board",
                "transistor_circuit"}) {
            item(plain, new Item());
        }
        item("power_fuse", new mods.ohmworks.item.ItemFuse(mods.ohmworks.energy.PowerClass.III));
        item("line_wire", new mods.ohmworks.line.ItemLineWire());
        item("bitumen", new mods.ohmworks.item.ItemFuel(3200));
        // The power plant era
        for (String plain : new String[] {"ash", "fuel_pellet", "depleted_fuel_rod", "chip_die", "microcircuit", "soot"}) {
            item(plain, new Item());
        }
        // 1.11: polymers
        for (String plain : new String[] {"polyethylene_pellets", "pvc_pellets", "fluoroplastic_pellets", "epoxy_board"}) {
            item(plain, new Item());
        }
        item("sorbent", new mods.ohmworks.item.ItemSorbent());
        item("panel_brush", new mods.ohmworks.item.ItemPanelBrush());
        item("fertilizer", new mods.ohmworks.item.ItemFertilizer());
        for (String plain : new String[] {"plastic_tube", "plastic_gear", "multilayer_board"}) {
            item(plain, new Item());
        }
        item("spare_drive_plastic", new mods.ohmworks.item.ItemSparePart(mods.ohmworks.tile.Part.DRIVE, 2, "gearPlastic"));
        item("spare_winding_fluoroplastic", new mods.ohmworks.item.ItemSparePart(mods.ohmworks.tile.Part.WINDING, 2, "itemFluoroplastic"));
        // The finale: the fifth generation of circuits
        for (String plain : new String[] {"resonance_crystal", "resonant_circuit"}) {
            item(plain, new Item());
        }
        item("fuel_rod", new mods.ohmworks.item.ItemFuelRod());
        item("spare_blades", new mods.ohmworks.item.ItemSparePart(mods.ohmworks.tile.Part.BLADES, 0, "plateTitanium"));
        item("spare_vessel", new mods.ohmworks.item.ItemSparePart(mods.ohmworks.tile.Part.VESSEL, 0, "plateZirconium"));
        item("spare_filters", new mods.ohmworks.item.ItemSparePart(mods.ohmworks.tile.Part.FILTERS, 0, "plateAluminium"));
        MetalTools.create("bronze", MetalTools.BRONZE, ModContent::item);
        MetalTools.create("steel", MetalTools.STEEL, ModContent::item);
    }

    private ModContent() {}

    public static ItemStack stack(String item, int count) {
        return new ItemStack(ITEMS.get(item), count);
    }

    /** Ore dictionary name of a material item: ingot_copper -> ingotCopper, purified_tin -> crushedPurifiedTin. */
    public static String oreName(String item) {
        int split = item.indexOf('_');
        String form = item.substring(0, split);
        return (form.equals("purified") ? "crushedPurified" : form)
                + mods.ohmworks.material.Material.camel(item.substring(split + 1));
    }

    private static class SimpleBlock extends Block {
        SimpleBlock(Material material, SoundType sound) {
            super(material);
            setSoundType(sound);
        }
    }

    /** Drawn as the game's own stone with the mineral laid over it, hence the cutout layer. */
    private static class OreBlock extends SimpleBlock {
        OreBlock() {
            super(Material.ROCK, SoundType.STONE);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public BlockRenderLayer getRenderLayer() {
            return BlockRenderLayer.CUTOUT_MIPPED;
        }
    }

    private static Block ore(String name, int harvestLevel) {
        return block(name, new OreBlock(), 3F, harvestLevel);
    }

    /** A casing that joins its neighbours into one panel while its multiblock is formed. */
    private static Block casing(String name) {
        return block(name, new mods.ohmworks.block.BlockCasing(Material.IRON, SoundType.METAL), 4F, 0);
    }

    private static Block metalBlock(String name) {
        return block(name, new SimpleBlock(Material.IRON, SoundType.METAL), 4F, 0);
    }

    private static <T extends TileEnergy> Block machine(String name, Class<T> type, Supplier<T> tile) {
        TILES.put(name, type);
        return block(name, new BlockMachine(tile::get), 3F, 0);
    }

    private static Block registerController() {
        TILES.put("controller", mods.ohmworks.tile.TileController.class);
        return block("controller", new mods.ohmworks.block.BlockController(mods.ohmworks.tile.TileController::new), 3F, 0);
    }

    /** A machine drawn by a model of its own, not a cube. */
    private static <T extends TileEnergy> Block shapedMachine(String name, Class<T> type, Supplier<T> tile) {
        TILES.put(name, type);
        return block(name, new mods.ohmworks.block.BlockMachine.Shaped(tile::get), 3F, 0);
    }

    private static Block block(String name, Block block, float hardness, int harvestLevel) {
        block.setRegistryName(Tags.MOD_ID, name);
        block.setTranslationKey(Tags.MOD_ID + "." + name);
        block.setHardness(hardness);
        block.setResistance(hardness * 2F);
        block.setCreativeTab(Ohmworks.TAB);
        block.setHarvestLevel("pickaxe", harvestLevel);
        BLOCKS.add(block);
        return block;
    }

    private static void items(String prefix, String[]... groups) {
        for (String[] group : groups) {
            for (String name : group) {
                item(prefix + name, new Item());
            }
        }
    }

    private static void item(String name, Item item) {
        item.setRegistryName(Tags.MOD_ID, name);
        item.setTranslationKey(Tags.MOD_ID + "." + name);
        item.setCreativeTab(Ohmworks.TAB);
        ITEMS.put(name, item);
    }

    @SubscribeEvent
    public static void registerBlocks(RegistryEvent.Register<Block> event) {
        BLOCKS.forEach(event.getRegistry()::register);
        if (mods.ohmworks.fluid.ModFluids.crudeOil.getBlock() == null) {
            CRUDE_OIL_BLOCK = new mods.ohmworks.fluid.BlockCrudeOil(mods.ohmworks.fluid.ModFluids.crudeOil);
            event.getRegistry().register(CRUDE_OIL_BLOCK);
        } else {
            CRUDE_OIL_BLOCK = mods.ohmworks.fluid.ModFluids.crudeOil.getBlock();
        }
        if (mods.ohmworks.fluid.ModFluids.chemicalWaste.getBlock() == null) {
            WASTE_BLOCK = new mods.ohmworks.fluid.BlockWaste(mods.ohmworks.fluid.ModFluids.chemicalWaste);
            event.getRegistry().register(WASTE_BLOCK);
        } else {
            WASTE_BLOCK = mods.ohmworks.fluid.ModFluids.chemicalWaste.getBlock();
        }
        CONTAMINATED_SOIL.setHarvestLevel("shovel", 0);
        GameRegistry.registerTileEntity(mods.ohmworks.tile.TileOutlet.class, new ResourceLocation(Tags.MOD_ID, "waste_outlet"));
        TILES.forEach((name, type) ->
                GameRegistry.registerTileEntity(type, new ResourceLocation(Tags.MOD_ID, name)));
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        for (Block block : BLOCKS) {
            event.getRegistry().register(new ItemBlock(block).setRegistryName(block.getRegistryName()));
        }
        ITEMS.values().forEach(event.getRegistry()::register);

        for (String metal : ORES) {
            OreDictionary.registerOre(oreName("ore_" + metal), Block.getBlockFromName(Tags.MOD_ID + ":" + metal + "_ore"));
        }
        for (mods.ohmworks.material.Material material : Materials.all()) {
            for (Form form : material.forms) {
                Item item = form == Form.BLOCK ? Item.getByNameOrId(Tags.MOD_ID + ":" + form.registryName(material.name))
                        : ITEMS.get(form.registryName(material.name));
                OreDictionary.registerOre(material.oreName(form), item);
            }
        }
        Materials.registerVanillaOres();
        for (String mineral : MINERALS) {
            OreDictionary.registerOre("ore" + mods.ohmworks.material.Material.camel(mineral),
                    Block.getBlockFromName(Tags.MOD_ID + ":" + mineral + "_ore"));
        }
        // The American spelling, which most other mods use.
        for (Form form : new Form[] {Form.INGOT, Form.DUST, Form.PLATE, Form.WIRE, Form.NUGGET}) {
            OreDictionary.registerOre(form.oreName + "Aluminum", ITEMS.get(form.registryName("aluminium")));
        }
        OreDictionary.registerOre("itemSilicon", ITEMS.get("silicon"));
        OreDictionary.registerOre("itemRubber", ITEMS.get("rubber"));
        OreDictionary.registerOre("gearPlastic", ITEMS.get("plastic_gear"));
        for (Block panel : PLASTIC_PANELS) {
            OreDictionary.registerOre("blockPlasticPanel", panel);
        }
        OreDictionary.registerOre("itemFluoroplastic", ITEMS.get("fluoroplastic_pellets"));
        MetalTools.setRepairItems(stack("ingot_bronze", 1), stack("ingot_steel", 1));
    }

    static void registerShopSmelting() {
        GameRegistry.addSmelting(ITEMS.get("raw_rubber"), stack("rubber", 1), 0.2F);
        GameRegistry.addSmelting(ITEMS.get("porcelain_blend"), stack("porcelain_insulator", 1), 0.3F);
    }

    /** Hottest melting point, in kelvin, that a furnace reaches. */
    public static final int FURNACE_HEAT = 2000;
    /** Melt below that heat, but only in the induction furnace: alloyed evenly, or kept clean of air. */
    private static final java.util.Set<String> INDUCTION_ONLY = new java.util.HashSet<>(
            java.util.Arrays.asList("nichrome", "titanium", "stainless_steel", "uranium", "superconductor"));

    private static boolean furnaceMelts(mods.ohmworks.material.Material material) {
        return material.melting <= FURNACE_HEAT && !INDUCTION_ONLY.contains(material.name);
    }

    static void registerSmelting() {
        for (String metal : ORES) {
            if (!furnaceMelts(Materials.get(metal))) {
                continue;
            }
            GameRegistry.addSmelting(Block.getBlockFromName(Tags.MOD_ID + ":" + metal + "_ore"),
                    Materials.stack(metal, Form.INGOT, 1), metal.equals("silver") || metal.equals("nickel") ? 0.9F : 0.7F);
        }
        for (mods.ohmworks.material.Material material : Materials.all()) {
            if (!material.has(Form.INGOT) || !furnaceMelts(material)) {
                continue; // tungsten and chrome melt only in the induction furnace, where nichrome is also alloyed evenly
            }
            for (Form form : new Form[] {Form.CRUSHED, Form.PURIFIED, Form.DUST}) {
                if (material.forms.contains(form)) {
                    GameRegistry.addSmelting(ITEMS.get(form.registryName(material.name)),
                            material.stack(Form.INGOT, 1), 0.3F);
                }
            }
        }
    }
}
