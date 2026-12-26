package mods.ohmworks;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** The looping sounds of working machines, and which machine makes which. */
@Mod.EventBusSubscriber(modid = Tags.MOD_ID)
public final class ModSounds {

    /** Loops, then the one-shots: the transfer arm's swing and the sorter's flap. */
    public static final String[] KINDS = {"motor", "burner", "bubble", "hum", "turbine", "pump", "cryo", "geiger", "belt",
            "servo", "click"};
    public static final Map<String, SoundEvent> EVENTS = new LinkedHashMap<>();
    /** Machine registry path to sound kind. Machines that only store or pass energy quietly are left out. */
    public static final Map<String, String> MACHINES = new LinkedHashMap<>();

    static {
        for (String kind : KINDS) {
            ResourceLocation id = new ResourceLocation(Tags.MOD_ID, "machine." + kind);
            EVENTS.put(kind, new SoundEvent(id).setRegistryName(id));
        }
        map("motor", "crusher", "ore_washer", "centrifuge", "press", "wire_mill", "industrial_crusher", "millstone",
                "crank_press", "lathe", "power_hammer", "cutter", "bender", "mixer", "assembler", "chemical_reactor",
                "repair_manipulator", "photolithograph", "oil_derrick", "quarry", "ore_drill", "extruder", "injection_molder");
        map("burner", "electric_furnace", "alloy_smelter", "blast_furnace", "industrial_furnace", "crucible", "caster",
                "induction_furnace", "refinery", "boiler", "high_pressure_boiler", "heat_exchanger", "distillation_column",
                "cracker");
        map("bubble", "electrolyzer", "electrolytic_bath", "polymerizer");
        map("hum", "small_transformer", "medium_transformer", "power_converter", "distribution_board", "substation");
        map("turbine", "generator", "geothermal_generator", "large_generator", "dynamo", "steam_turbine",
                "hydro_turbine", "wind_turbine", "pumped_storage", "diesel_generator", "river_turbine", "river_dam");
        map("pump", "vacuum_pump", "cryogenic_plant", "steam_engine", "flue_scrubber", "remediation_station");
        map("cryo", "cryo_cooler", "superconducting_store");
        map("geiger", "nuclear_reactor");
        map("belt", "conveyor_drive");
    }

    private ModSounds() {}

    private static void map(String kind, String... machines) {
        for (String machine : machines) {
            MACHINES.put(machine, kind);
        }
    }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<SoundEvent> event) {
        EVENTS.values().forEach(event.getRegistry()::register);
    }

    /** Settings changed in the mod list take effect at once. */
    @SubscribeEvent
    public static void configChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (Tags.MOD_ID.equals(event.getModID())) {
            ConfigManager.sync(Tags.MOD_ID, Config.Type.INSTANCE);
        }
    }
}
