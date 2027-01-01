package mods.ohmworks.fluid;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Supplier;

import mods.ohmworks.Ohmworks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.common.SoundActions;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;

/**
 * The fluids of the mod, gases among them. Gases have no blocks: they live in tanks, cells and gas pipes. Of the
 * liquids only crude oil (in lakes) and chemical waste (let out of an outlet) stand in the world, with buckets.
 * Other mods find ours by the forge fluid tags of the same names.
 */
@Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModFluids {

    public static final ResourceLocation GAS_STILL = new ResourceLocation(Ohmworks.MOD_ID, "block/fluid/gas_still");
    public static final ResourceLocation GAS_FLOW = new ResourceLocation(Ohmworks.MOD_ID, "block/fluid/gas_flow");
    public static final ResourceLocation OIL_STILL = new ResourceLocation(Ohmworks.MOD_ID, "block/fluid/oil_still");
    public static final ResourceLocation OIL_FLOW = new ResourceLocation(Ohmworks.MOD_ID, "block/fluid/oil_flow");

    /** One fluid: its type, made at once, and the fluids, block and bucket, made while the game registers. */
    public static final class Def {
        public final String name;
        public final boolean gas;
        public final int color;
        public final FluidType type;
        ForgeFlowingFluid.Source source;
        ForgeFlowingFluid.Flowing flowing;
        LiquidBlock block;
        Item bucket;
        /** How far it spreads in the world, for the two that stand in it. */
        final int slope;
        final BiFunction<Supplier<? extends ForgeFlowingFluid>, BlockBehaviour.Properties, LiquidBlock> makeBlock;

        Def(String name, boolean gas, int color, FluidType.Properties properties, int slope,
            BiFunction<Supplier<? extends ForgeFlowingFluid>, BlockBehaviour.Properties, LiquidBlock> makeBlock) {
            this.name = name;
            this.gas = gas;
            this.color = color;
            this.slope = slope;
            this.makeBlock = makeBlock;
            ResourceLocation still = gas ? GAS_STILL : OIL_STILL;
            ResourceLocation flow = gas ? GAS_FLOW : OIL_FLOW;
            this.type = new FluidType(properties.descriptionId("fluid_type." + Ohmworks.MOD_ID + "." + name)) {
                @Override
                public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(new IClientFluidTypeExtensions() {
                        @Override
                        public ResourceLocation getStillTexture() {
                            return still;
                        }

                        @Override
                        public ResourceLocation getFlowingTexture() {
                            return flow;
                        }

                        @Override
                        public int getTintColor() {
                            return color;
                        }
                    });
                }
            };
        }

        public Fluid source() {
            return source;
        }

        public boolean inWorld() {
            return makeBlock != null;
        }
    }

    public static final Map<String, Def> ALL = new LinkedHashMap<>();
    /** The gases, which the gas pipe carries and Mekanism takes as its own. */
    public static final List<Fluid> GASES = new ArrayList<>();

    public static Fluid steam;
    public static Fluid hydrogen;
    public static Fluid oxygen;
    /** Pressed from seeds; the lubricant of the workshop. */
    public static Fluid plantOil;
    // Stage 3: oil and chemistry
    public static Fluid crudeOil;
    public static Fluid transformerOil;
    public static Fluid sulfuricAcid;
    public static Fluid hydrochloricAcid;
    public static Fluid chlorine;
    // Stage 4: the power plant
    public static Fluid superheatedSteam;
    public static Fluid heavyWater;
    public static Fluid titaniumTetrachloride;
    public static Fluid photoresist;
    public static Fluid liquidNitrogen;
    // The sodium loop of the reactor
    public static Fluid liquidSodium;
    public static Fluid hotSodium;
    // Oil fields and refining
    public static Fluid refineryGas;
    public static Fluid naphtha;
    public static Fluid diesel;
    public static Fluid fuelOil;
    public static Fluid tar;
    public static Fluid ethylene;
    // Polymers
    public static Fluid vinylChloride;
    public static Fluid benzene;
    public static Fluid phenol;
    public static Fluid epichlorohydrin;
    public static Fluid epoxyResin;
    public static Fluid hydrofluoricAcid;
    public static Fluid chloroform;
    public static Fluid tetrafluoroethylene;
    /** What chemistry leaves behind. Neutralized in the chemical reactor. */
    public static Fluid chemicalWaste;
    /** Hydrogen joined with nitrogen from the air. */
    public static Fluid ammonia;
    // 3.0: grades of crude from the oil fields, and what the refinery makes of them
    /** Much naphtha and gas, little tar. */
    public static Fluid lightCrudeOil;
    /** Much fuel oil and tar. */
    public static Fluid heavyCrudeOil;
    /** Has to be hydrotreated into plain crude before the column takes it. */
    public static Fluid sourCrudeOil;
    public static Fluid methane;
    /** Propane and butane. */
    public static Fluid lpg;
    public static Fluid gasoline;
    public static Fluid kerosene;
    /** Lubricates machines three times as long as plant oil. */
    public static Fluid lubeOil;
    /** Salty water washed out of crude: salt and lithium. */
    public static Fluid brine;
    public static Fluid hydrogenSulfide;
    public static Fluid propylene;
    public static Fluid butadiene;
    public static Fluid cokeOvenGas, blastFurnaceGas, hotAir;
    public static Fluid moltenSteel;
    /** Fusion fuel and its ash: deuterium from heavy water, tritium bred from lithium, helium and its liquid. */
    public static Fluid deuterium, tritium, helium, liquidHelium;

    static {
        gas("steam", 0xFFEDEDED, 373);
        gas("hydrogen", 0xFFB5C9FF, 300);
        gas("oxygen", 0xFF9ED8F0, 300);
        liquid("plant_oil", 0xFFD9B23A, 900, 3000, 300);
        world("crude_oil", 0xFF2A2420, 1300, 8000, 4, BlockCrudeOil::new);
        liquid("transformer_oil", 0xFFE8D070, 880, 2000, 300);
        liquid("sulfuric_acid", 0xFFE0D25A, 1830, 2500, 300);
        liquid("hydrochloric_acid", 0xFFB8E0C8, 1180, 1100, 300);
        gas("chlorine", 0xFFC8E85A, 300);
        gas("superheated_steam", 0xFFFFF4E8, 800);
        liquid("heavy_water", 0xFF8FB4E8, 1110, 1250, 300);
        liquid("titanium_tetrachloride", 0xFFE0DCC0, 1730, 830, 300);
        liquid("photoresist", 0xFFC0405A, 1050, 4000, 300);
        liquid("liquid_nitrogen", 0xFFCFEFFF, 808, 160, 77);
        liquid("liquid_sodium", 0xFFC8C8B4, 927, 700, 400);
        add("hot_sodium", false, 0xFFFF8A2A, FluidType.Properties.create().density(880).viscosity(500).temperature(800)
                .lightLevel(10), 0, null);
        gas("refinery_gas", 0xFFD8D0A8, 300);
        liquid("naphtha", 0xFFE8D8A0, 720, 600, 300);
        liquid("diesel", 0xFFC89A3A, 840, 2500, 300);
        liquid("fuel_oil", 0xFF5A3A22, 980, 20000, 300);
        liquid("tar", 0xFF141210, 1100, 60000, 300);
        gas("ethylene", 0xFFE0F0E8, 300);
        gas("vinyl_chloride", 0xFFE8F0D0, 300);
        liquid("benzene", 0xFFF0E6B0, 876, 650, 300);
        liquid("phenol", 0xFFF2D6C8, 1070, 4000, 300);
        liquid("epichlorohydrin", 0xFFD8E8C8, 1180, 1100, 300);
        liquid("epoxy_resin", 0xFFE8B850, 1160, 12000, 300);
        liquid("hydrofluoric_acid", 0xFFD0F0E8, 1150, 1000, 300);
        liquid("chloroform", 0xFFE0E8F0, 1480, 560, 300);
        gas("tetrafluoroethylene", 0xFFF0F0FF, 300);
        world("chemical_waste", 0xFF5A6B2A, 1200, 3000, 2, BlockWaste::new);
        gas("ammonia", 0xFFDCE8C8, 300);
        liquid("light_crude_oil", 0xFF5A4A2E, 820, 3000, 300);
        liquid("heavy_crude_oil", 0xFF1A1410, 980, 30000, 300);
        liquid("sour_crude_oil", 0xFF3A3A1C, 900, 10000, 300);
        gas("methane", 0xFFE8ECF4, 300);
        gas("lpg", 0xFFF4ECD8, 300);
        liquid("gasoline", 0xFFF0D870, 740, 500, 300);
        liquid("kerosene", 0xFFE8E0C0, 800, 1500, 300);
        liquid("lube_oil", 0xFFB8862A, 870, 8000, 300);
        liquid("brine", 0xFFA8C8D0, 1200, 1100, 300);
        gas("hydrogen_sulfide", 0xFFD8D890, 300);
        gas("propylene", 0xFFE8F4F0, 300);
        gas("butadiene", 0xFFF0E8E0, 300);
        gas("coke_oven_gas", 0xFFD0C8B8, 300);
        gas("blast_furnace_gas", 0xFFB8B0A0, 300);
        gas("hot_air", 0xFFFFE0C0, 1200);
        liquid("molten_steel", 0xFFFF8A2A, 7000, 6000, 1800);
        gas("deuterium", 0xFFC8D8FF, 300);
        gas("tritium", 0xFFB8F0C8, 300);
        gas("helium", 0xFFF4E8FF, 300);
        liquid("liquid_helium", 0xFFE8F0FF, 125, 30, 4);
    }

    private ModFluids() {}

    private static void liquid(String name, int color, int density, int viscosity, int temperature) {
        add(name, false, color, FluidType.Properties.create().density(density).viscosity(viscosity).temperature(temperature),
                0, null);
    }

    private static void world(String name, int color, int density, int viscosity, int slope,
                              BiFunction<Supplier<? extends ForgeFlowingFluid>, BlockBehaviour.Properties, LiquidBlock> block) {
        add(name, false, color, FluidType.Properties.create().density(density).viscosity(viscosity)
                .canSwim(false).canDrown(true).canExtinguish(false)
                .sound(SoundActions.BUCKET_FILL, net.minecraft.sounds.SoundEvents.BUCKET_FILL)
                .sound(SoundActions.BUCKET_EMPTY, net.minecraft.sounds.SoundEvents.BUCKET_EMPTY), slope, block);
    }

    private static void gas(String name, int color, int temperature) {
        add(name, true, color, FluidType.Properties.create().density(-100).viscosity(200).temperature(temperature), 0, null);
    }

    private static void add(String name, boolean gas, int color, FluidType.Properties properties, int slope,
                            BiFunction<Supplier<? extends ForgeFlowingFluid>, BlockBehaviour.Properties, LiquidBlock> block) {
        ALL.put(name, new Def(name, gas, color, properties, slope, block));
    }

    public static Def def(String name) {
        return ALL.get(name);
    }

    public static boolean isGas(Fluid fluid) {
        return fluid.getFluidType().isLighterThanAir();
    }

    /** Called by {@link mods.ohmworks.ModContent} while it registers the blocks. */
    public static void registerBlocks(BiFunction<String, Supplier<Block>, Block> register) {
        for (Def def : ALL.values()) {
            if (def.inWorld()) {
                def.block = (LiquidBlock) register.apply(def.name, () -> def.makeBlock.apply(() -> def.source,
                        BlockBehaviour.Properties.of().mapColor(MapColor.WATER).replaceable().noCollission()
                                .strength(100F).pushReaction(PushReaction.DESTROY).noLootTable().liquid()));
            }
        }
    }

    /** Called by {@link mods.ohmworks.ModContent} while it registers the items. */
    public static void registerBuckets(BiConsumer<String, Item> register) {
        for (Def def : ALL.values()) {
            if (def.inWorld()) {
                def.bucket = new BucketItem(() -> def.source,
                        new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1));
                register.accept(def.name + "_bucket", def.bucket);
            }
        }
    }

    public static List<Item> buckets() {
        List<Item> buckets = new ArrayList<>();
        for (Def def : ALL.values()) {
            if (def.bucket != null) {
                buckets.add(def.bucket);
            }
        }
        return buckets;
    }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(ForgeRegistries.Keys.FLUID_TYPES, helper -> ALL.values().forEach(def ->
                helper.register(new ResourceLocation(Ohmworks.MOD_ID, def.name), def.type)));
        event.register(ForgeRegistries.Keys.FLUIDS, helper -> {
            for (Def def : ALL.values()) {
                ForgeFlowingFluid.Properties properties = new ForgeFlowingFluid.Properties(() -> def.type,
                        () -> def.source, () -> def.flowing);
                if (def.inWorld()) {
                    properties.block(() -> def.block).bucket(() -> def.bucket).slopeFindDistance(def.slope)
                            .levelDecreasePerBlock(8 / Math.max(1, def.slope)).tickRate(def.slope > 2 ? 20 : 10);
                }
                def.source = new ForgeFlowingFluid.Source(properties);
                def.flowing = new ForgeFlowingFluid.Flowing(properties);
                helper.register(new ResourceLocation(Ohmworks.MOD_ID, def.name), def.source);
                helper.register(new ResourceLocation(Ohmworks.MOD_ID, "flowing_" + def.name), def.flowing);
                if (def.gas) {
                    GASES.add(def.source);
                }
            }
            steam = source("steam");
            hydrogen = source("hydrogen");
            oxygen = source("oxygen");
            plantOil = source("plant_oil");
            crudeOil = source("crude_oil");
            transformerOil = source("transformer_oil");
            sulfuricAcid = source("sulfuric_acid");
            hydrochloricAcid = source("hydrochloric_acid");
            chlorine = source("chlorine");
            superheatedSteam = source("superheated_steam");
            heavyWater = source("heavy_water");
            titaniumTetrachloride = source("titanium_tetrachloride");
            photoresist = source("photoresist");
            liquidNitrogen = source("liquid_nitrogen");
            liquidSodium = source("liquid_sodium");
            hotSodium = source("hot_sodium");
            refineryGas = source("refinery_gas");
            naphtha = source("naphtha");
            diesel = source("diesel");
            fuelOil = source("fuel_oil");
            tar = source("tar");
            ethylene = source("ethylene");
            vinylChloride = source("vinyl_chloride");
            benzene = source("benzene");
            phenol = source("phenol");
            epichlorohydrin = source("epichlorohydrin");
            epoxyResin = source("epoxy_resin");
            hydrofluoricAcid = source("hydrofluoric_acid");
            chloroform = source("chloroform");
            tetrafluoroethylene = source("tetrafluoroethylene");
            chemicalWaste = source("chemical_waste");
            ammonia = source("ammonia");
            lightCrudeOil = source("light_crude_oil");
            heavyCrudeOil = source("heavy_crude_oil");
            sourCrudeOil = source("sour_crude_oil");
            methane = source("methane");
            lpg = source("lpg");
            gasoline = source("gasoline");
            kerosene = source("kerosene");
            lubeOil = source("lube_oil");
            brine = source("brine");
            hydrogenSulfide = source("hydrogen_sulfide");
            propylene = source("propylene");
            butadiene = source("butadiene");
            cokeOvenGas = source("coke_oven_gas");
            blastFurnaceGas = source("blast_furnace_gas");
            hotAir = source("hot_air");
            moltenSteel = source("molten_steel");
            deuterium = source("deuterium");
            tritium = source("tritium");
            helium = source("helium");
            liquidHelium = source("liquid_helium");
        });
    }

    private static Fluid source(String name) {
        return ALL.get(name).source;
    }
}
