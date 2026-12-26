package mods.ohmworks.fluid;

import java.util.ArrayList;
import java.util.List;

import mods.ohmworks.Tags;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

/**
 * Gases of the mod. Each is registered only if no other mod has one of that name, so packs share one steam.
 * They have no blocks: gases live in tanks, cells and gas pipes.
 */
public final class ModFluids {

    public static final ResourceLocation GAS_STILL = new ResourceLocation(Tags.MOD_ID, "blocks/fluid/gas_still");
    public static final ResourceLocation GAS_FLOW = new ResourceLocation(Tags.MOD_ID, "blocks/fluid/gas_flow");
    public static final ResourceLocation OIL_STILL = new ResourceLocation(Tags.MOD_ID, "blocks/fluid/oil_still");
    public static final ResourceLocation OIL_FLOW = new ResourceLocation(Tags.MOD_ID, "blocks/fluid/oil_flow");

    /** The ones this mod registered itself (their textures are ours). */
    public static final List<Fluid> OWN = new ArrayList<>();

    public static Fluid steam;
    public static Fluid hydrogen;
    public static Fluid oxygen;
    /** Pressed from seeds; the lubricant of the workshop. Always ours: other mods' plant oils differ. */
    public static Fluid plantOil;
    // Stage 3: oil and chemistry. Ours alone, under our own names: other mods' crude oils differ.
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
    // 1.4: the sodium loop of the reactor
    public static Fluid liquidSodium;
    public static Fluid hotSodium;
    // 1.6: oil fields and refining
    public static Fluid refineryGas;
    public static Fluid naphtha;
    public static Fluid diesel;
    public static Fluid fuelOil;
    public static Fluid tar;
    public static Fluid ethylene;
    // 1.11: polymers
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
    /** 1.18: hydrogen joined with nitrogen from the air. */
    public static Fluid ammonia;

    private ModFluids() {}

    public static void register() {
        steam = gas("steam", 0xFFEDEDED, 373);
        hydrogen = gas("hydrogen", 0xFFB5C9FF, 300);
        oxygen = gas("oxygen", 0xFF9ED8F0, 300);
        plantOil = FluidRegistry.getFluid("ohmworks_plant_oil");
        if (plantOil == null) {
            plantOil = new Fluid("ohmworks_plant_oil", OIL_STILL, OIL_FLOW, 0xFFD9B23A)
                    .setDensity(900).setViscosity(3000).setUnlocalizedName(Tags.MOD_ID + ".plant_oil");
            FluidRegistry.registerFluid(plantOil);
        }
        crudeOil = liquid("crude_oil", 0xFF2A2420, 1300, 8000);
        transformerOil = liquid("transformer_oil", 0xFFE8D070, 880, 2000);
        sulfuricAcid = liquid("sulfuric_acid", 0xFFE0D25A, 1830, 2500);
        hydrochloricAcid = liquid("hydrochloric_acid", 0xFFB8E0C8, 1180, 1100);
        chlorine = gas("chlorine", 0xFFC8E85A, 300);
        superheatedSteam = gas("superheated_steam", 0xFFFFF4E8, 800);
        heavyWater = liquid("heavy_water", 0xFF8FB4E8, 1110, 1250);
        titaniumTetrachloride = liquid("titanium_tetrachloride", 0xFFE0DCC0, 1730, 830);
        photoresist = liquid("photoresist", 0xFFC0405A, 1050, 4000);
        liquidNitrogen = liquid("liquid_nitrogen", 0xFFCFEFFF, 808, 160);
        liquidNitrogen.setTemperature(77);
        liquidSodium = liquid("liquid_sodium", 0xFFC8C8B4, 927, 700);
        liquidSodium.setTemperature(400);
        hotSodium = liquid("hot_sodium", 0xFFFF8A2A, 880, 500);
        hotSodium.setTemperature(800).setLuminosity(10);
        refineryGas = gas("refinery_gas", 0xFFD8D0A8, 300);
        naphtha = liquid("naphtha", 0xFFE8D8A0, 720, 600);
        diesel = liquid("diesel", 0xFFC89A3A, 840, 2500);
        fuelOil = liquid("fuel_oil", 0xFF5A3A22, 980, 20000);
        tar = liquid("tar", 0xFF141210, 1100, 60000);
        ethylene = gas("ethylene", 0xFFE0F0E8, 300);
        vinylChloride = gas("vinyl_chloride", 0xFFE8F0D0, 300);
        benzene = liquid("benzene", 0xFFF0E6B0, 876, 650);
        phenol = liquid("phenol", 0xFFF2D6C8, 1070, 4000);
        epichlorohydrin = liquid("epichlorohydrin", 0xFFD8E8C8, 1180, 1100);
        epoxyResin = liquid("epoxy_resin", 0xFFE8B850, 1160, 12000);
        hydrofluoricAcid = liquid("hydrofluoric_acid", 0xFFD0F0E8, 1150, 1000);
        chloroform = liquid("chloroform", 0xFFE0E8F0, 1480, 560);
        tetrafluoroethylene = gas("tetrafluoroethylene", 0xFFF0F0FF, 300);
        chemicalWaste = liquid("chemical_waste", 0xFF5A6B2A, 1200, 3000);
        ammonia = gas("ammonia", 0xFFDCE8C8, 300);
        // Crude oil comes in buckets, from the lakes
        FluidRegistry.addBucketForFluid(crudeOil);
        FluidRegistry.addBucketForFluid(chemicalWaste);
    }

    /** A liquid of the mod, drawn with the oil texture in its own color. Always named ohmworks_*. */
    private static Fluid liquid(String name, int color, int density, int viscosity) {
        String id = "ohmworks_" + name;
        Fluid present = FluidRegistry.getFluid(id);
        if (present != null) {
            return present;
        }
        Fluid fluid = new Fluid(id, OIL_STILL, OIL_FLOW, color)
                .setDensity(density).setViscosity(viscosity).setUnlocalizedName(Tags.MOD_ID + "." + name);
        FluidRegistry.registerFluid(fluid);
        return fluid;
    }

    private static Fluid gas(String name, int color, int temperature) {
        Fluid present = FluidRegistry.getFluid(name);
        if (present != null) {
            return present;
        }
        Fluid fluid = new Fluid(name, GAS_STILL, GAS_FLOW, color)
                .setGaseous(true).setDensity(-100).setViscosity(200).setTemperature(temperature)
                .setUnlocalizedName(Tags.MOD_ID + "." + name);
        FluidRegistry.registerFluid(fluid);
        OWN.add(fluid);
        return fluid;
    }
}
