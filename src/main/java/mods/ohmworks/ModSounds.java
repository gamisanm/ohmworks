package mods.ohmworks;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** The looping sounds of working machines, and which machine makes which. */
public final class ModSounds {

    public static final DeferredRegister<SoundEvent> REGISTER = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Ohmworks.MOD_ID);

    /** Loops, then the one-shots: the transfer arm's swing and the sorter's flap. */
    public static final String[] KINDS = {"motor", "burner", "bubble", "hum", "turbine", "pump", "cryo", "geiger", "belt",
            "servo", "click"};
    private static final Map<String, RegistryObject<SoundEvent>> EVENTS = new LinkedHashMap<>();
    /** Machine registry path to sound kind. Machines that only store or pass energy quietly are left out. */
    public static final Map<String, String> MACHINES = new LinkedHashMap<>();

    static {
        for (String kind : KINDS) {
            ResourceLocation id = new ResourceLocation(Ohmworks.MOD_ID, "machine." + kind);
            EVENTS.put(kind, REGISTER.register("machine." + kind, () -> SoundEvent.createVariableRangeEvent(id)));
        }
        map("motor", "crusher", "ore_washer", "centrifuge", "press", "wire_mill", "industrial_crusher", "millstone",
                "crank_press", "lathe", "power_hammer", "cutter", "bender", "mixer", "assembler", "chemical_reactor",
                "repair_manipulator", "photolithograph", "oil_derrick", "quarry", "ore_drill", "extruder", "injection_molder",
                "gas_separator", "rolling_mill", "pipe_mill");
        map("burner", "electric_furnace", "alloy_smelter", "blast_furnace", "industrial_furnace", "crucible", "caster",
                "induction_furnace", "refinery", "boiler", "high_pressure_boiler", "heat_exchanger", "distillation_column",
                "evaporator", "hydrotreater", "coker", "vacuum_distiller", "flare_stack", "coke_oven",
                "large_blast_furnace", "hot_stove", "oxygen_converter", "continuous_caster",
                "cracker");
        map("bubble", "electrolyzer", "electrolytic_bath", "polymerizer", "desalter");
        map("hum", "arc_furnace", "capacitor_bank", "tokamak", "small_transformer", "medium_transformer", "distribution_board", "substation");
        map("turbine", "generator", "geothermal_generator", "large_generator", "dynamo", "steam_turbine",
                "hydro_turbine", "wind_turbine", "pumped_storage", "diesel_generator", "river_turbine", "river_dam",
                "petrol_generator", "gas_turbine");
        map("pump", "vacuum_pump", "cryogenic_plant", "steam_engine", "flue_scrubber", "remediation_station");
        map("cryo", "cryo_cooler", "superconducting_store", "helium_liquefier");
        map("geiger", "nuclear_reactor");
        map("belt", "conveyor_drive");
    }

    private ModSounds() {}

    private static void map(String kind, String... machines) {
        for (String machine : machines) {
            MACHINES.put(machine, kind);
        }
    }

    public static SoundEvent get(String kind) {
        return EVENTS.get(kind).get();
    }
}
