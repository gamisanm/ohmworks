package mods.ohmworks;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;

/**
 * The settings, as static fields so the rest of the mod reads them as plain values. They are filled from
 * config/ohmworks.toml when it loads or changes.
 */
@Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModSettings {

    public static int tinVeins = 8;
    public static int leadVeins = 5;
    public static int silverVeins = 3;
    public static int nickelVeins = 4;
    public static int tungstenVeins = 2;
    public static int bauxiteVeins = 3;
    public static int saltVeins = 2;
    public static int oilShaleVeins = 3;
    public static int uraniumVeins = 1;
    public static int rutileVeins = 2;
    public static int monaziteVeins = 1;
    public static int fluoriteVeins = 1;
    public static boolean wasteSpreads = true;
    public static double oreScatter = 0.5;
    public static double depositChance = 0.35;
    public static int towerRange = 64;
    public static boolean towerChunkLoading = true;
    public static boolean towerNetwork = true;
    public static boolean towerLightning = true;
    public static boolean giveHandbook = true;
    public static boolean cableShock = true;
    public static boolean radiation = true;
    public static boolean machineWear = true;
    public static double workWear = 1;
    public static boolean cablesBurn = true;
    public static boolean cableLoss = true;
    public static double oilFieldChance = 0.4;
    public static double oilFieldSize = 1;
    public static int oilLakeRarity = 90;
    public static double depositReserve = 1;
    public static int quarryMaxSize = 64;
    public static boolean machineSounds = true;
    public static double machineSoundLoudness = 1.0;

    /** Forge Energy per unit of the mod's own energy. Everything players see is in FE. */
    public static final int FE_PER_UNIT = 4;

    public static final ForgeConfigSpec SPEC;
    private static final List<Runnable> APPLY = new ArrayList<>();

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("ores");
        intValue(b, "tinVeins", "Tin veins per chunk (0 disables generation)", 8, 0, 64, v -> tinVeins = v);
        intValue(b, "leadVeins", "Lead veins per chunk (0 disables generation)", 5, 0, 64, v -> leadVeins = v);
        intValue(b, "silverVeins", "Silver veins per chunk (0 disables generation)", 3, 0, 64, v -> silverVeins = v);
        intValue(b, "nickelVeins", "Nickel veins per chunk (0 disables generation)", 4, 0, 64, v -> nickelVeins = v);
        intValue(b, "tungstenVeins", "Tungsten veins per chunk, deep down (0 disables generation)", 2, 0, 64, v -> tungstenVeins = v);
        intValue(b, "bauxiteVeins", "Bauxite veins per chunk, near the surface (0 disables generation)", 3, 0, 64, v -> bauxiteVeins = v);
        intValue(b, "saltVeins", "Rock salt veins per chunk (0 disables generation)", 2, 0, 64, v -> saltVeins = v);
        intValue(b, "oilShaleVeins", "Oil shale veins per chunk (0 disables generation)", 3, 0, 64, v -> oilShaleVeins = v);
        intValue(b, "uraniumVeins", "Uranium veins per chunk, deep down (0 disables generation)", 1, 0, 64, v -> uraniumVeins = v);
        intValue(b, "rutileVeins", "Rutile veins per chunk (0 disables generation)", 2, 0, 64, v -> rutileVeins = v);
        intValue(b, "monaziteVeins", "Monazite veins per chunk, the rare earths (0 disables generation)", 1, 0, 64, v -> monaziteVeins = v);
        intValue(b, "fluoriteVeins", "Fluorite veins per chunk, for hydrofluoric acid and fluoroplastic (0 disables generation)", 1, 0, 64, v -> fluoriteVeins = v);
        doubleValue(b, "oreScatter", "Share of the scattered veins above that is generated (0.5: half). Most ore now lies in deposits", 0.5, 0, 1, v -> oreScatter = v);
        doubleValue(b, "depositChance", "Chance that a region of 4x4 chunks holds an ore deposit, a rich lens of two ores (0 disables deposits)", 0.35, 0, 1, v -> depositChance = v);
        doubleValue(b, "depositReserve", "Scales the deep reserve of ore an ore drill can take from a deposit (1 = about 1500 to 4000 ores)", 1, 0.01, 100, v -> depositReserve = v);
        intValue(b, "quarryMaxSize", "Largest side of the area a quarry digs, in blocks", 64, 3, 128, v -> quarryMaxSize = v);
        b.pop().push("oil");
        doubleValue(b, "oilFieldChance", "Chance that a region of 128x128 blocks holds an oil field deep underground (0 disables them)", 0.4, 0, 1, v -> oilFieldChance = v);
        doubleValue(b, "oilFieldSize", "Scales how much oil each field holds (1 = 1 to 4 million mB)", 1, 0.01, 100, v -> oilFieldSize = v);
        intValue(b, "oilLakeRarity", "Lakes of crude oil on the surface: about one in this many chunks, three times as often in dry and sandy biomes (0 disables them)", 90, 0, 10000, v -> oilLakeRarity = v);
        boolValue(b, "wasteSpreads", "Whether pools of chemical waste poison the soil around them and kill the plants", true, v -> wasteSpreads = v);
        b.pop().push("grid");
        boolValue(b, "cableShock", "Bare cables under load shock whoever touches them (insulated ones never do)", true, v -> cableShock = v);
        boolValue(b, "cablesBurn", "Cables carrying a higher voltage class than their own burn out", true, v -> cablesBurn = v);
        boolValue(b, "cableLoss", "Cables lose a little energy on every block", true, v -> cableLoss = v);
        boolValue(b, "machineWear", "Machines fed by a higher voltage class than their own wear out and break (false: they just refuse it)", true, v -> machineWear = v);
        doubleValue(b, "workWear", "How fast machine parts wear out with work (1 = a part lasts about 80 minutes of work, 0 = never)", 1, 0, 10, v -> workWear = v);
        boolValue(b, "radiation", "A working reactor irradiates whoever stands within 5 blocks, and spent fuel rods whoever carries them (the protective suit stops it)", true, v -> radiation = v);
        b.pop().push("tower");
        intValue(b, "towerRange", "How far a resonating tower feeds machines without cables, in blocks", 64, 8, 256, v -> towerRange = v);
        boolValue(b, "towerChunkLoading", "A resonating tower keeps its own chunk loaded, so receivers in other places still get energy", true, v -> towerChunkLoading = v);
        boolValue(b, "towerNetwork", "Resonating towers even out their charge between them, paying the loss of sending through the air", true, v -> towerNetwork = v);
        boolValue(b, "towerLightning", "A resonating tower throws a harmless bolt of lightning from its top now and then", true, v -> towerLightning = v);
        b.pop().push("misc");
        boolValue(b, "giveHandbook", "New players get the engineer's handbook once", true, v -> giveHandbook = v);
        boolValue(b, "machineSounds", "Working machines make sounds (client only)", true, v -> machineSounds = v);
        doubleValue(b, "machineSoundLoudness", "Loudness of machine sounds (client only); 1 is as loud as the game's own block sounds", 1.0, 0, 1, v -> machineSoundLoudness = v);
        b.pop();
        SPEC = b.build();
    }

    private ModSettings() {}

    private static void intValue(ForgeConfigSpec.Builder b, String name, String comment, int def, int min, int max, Consumer<Integer> set) {
        ForgeConfigSpec.IntValue value = b.comment(comment).defineInRange(name, def, min, max);
        APPLY.add(() -> set.accept(value.get()));
    }

    private static void doubleValue(ForgeConfigSpec.Builder b, String name, String comment, double def, double min, double max, Consumer<Double> set) {
        ForgeConfigSpec.DoubleValue value = b.comment(comment).defineInRange(name, def, min, max);
        APPLY.add(() -> set.accept(value.get()));
    }

    private static void boolValue(ForgeConfigSpec.Builder b, String name, String comment, boolean def, Consumer<Boolean> set) {
        ForgeConfigSpec.BooleanValue value = b.comment(comment).define(name, def);
        APPLY.add(() -> set.accept(value.get()));
    }

    @SubscribeEvent
    public static void loaded(ModConfigEvent event) {
        if (event.getConfig().getSpec() == SPEC) {
            APPLY.forEach(Runnable::run);
        }
    }

    /** Energy as players see it: the mod's own units times {@link #FE_PER_UNIT}. */
    public static long fe(double units) {
        return Math.round(units * FE_PER_UNIT);
    }
}
