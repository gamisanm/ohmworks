package mods.ohmworks;

import net.minecraftforge.common.config.Config;

@Config(modid = Tags.MOD_ID)
public class ModSettings {

    @Config.Comment("Copper veins per chunk (0 disables generation)")
    @Config.RangeInt(min = 0, max = 64)
    public static int copperVeins = 10;

    @Config.Comment("Tin veins per chunk (0 disables generation)")
    @Config.RangeInt(min = 0, max = 64)
    public static int tinVeins = 8;

    @Config.Comment("Lead veins per chunk (0 disables generation)")
    @Config.RangeInt(min = 0, max = 64)
    public static int leadVeins = 5;

    @Config.Comment("Silver veins per chunk (0 disables generation)")
    @Config.RangeInt(min = 0, max = 64)
    public static int silverVeins = 3;

    @Config.Comment("Nickel veins per chunk (0 disables generation)")
    @Config.RangeInt(min = 0, max = 64)
    public static int nickelVeins = 4;

    @Config.Comment("Tungsten veins per chunk, deep down (0 disables generation)")
    @Config.RangeInt(min = 0, max = 64)
    public static int tungstenVeins = 2;

    @Config.Comment("Bauxite veins per chunk, near the surface (0 disables generation)")
    @Config.RangeInt(min = 0, max = 64)
    public static int bauxiteVeins = 3;

    @Config.Comment("Rock salt veins per chunk (0 disables generation)")
    @Config.RangeInt(min = 0, max = 64)
    public static int saltVeins = 2;

    @Config.Comment("Oil shale veins per chunk (0 disables generation)")
    @Config.RangeInt(min = 0, max = 64)
    public static int oilShaleVeins = 3;

    @Config.Comment("Uranium veins per chunk, deep down (0 disables generation)")
    @Config.RangeInt(min = 0, max = 64)
    public static int uraniumVeins = 1;

    @Config.Comment("Rutile veins per chunk (0 disables generation)")
    @Config.RangeInt(min = 0, max = 64)
    public static int rutileVeins = 2;

    @Config.Comment("Monazite veins per chunk, the rare earths (0 disables generation)")
    @Config.RangeInt(min = 0, max = 64)
    public static int monaziteVeins = 1;

    @Config.Comment("Fluorite veins per chunk, for hydrofluoric acid and fluoroplastic (0 disables generation)")
    @Config.RangeInt(min = 0, max = 64)
    public static int fluoriteVeins = 1;

    @Config.Comment("Whether pools of chemical waste poison the soil around them and kill the plants")
    public static boolean wasteSpreads = true;

    @Config.Comment("Share of the scattered veins above that is generated (0.5: half). Most ore now lies in deposits")
    @Config.RangeDouble(min = 0, max = 1)
    public static double oreScatter = 0.5;

    @Config.Comment("Chance that a region of 4x4 chunks holds an ore deposit, a rich lens of two ores (0 disables deposits)")
    @Config.RangeDouble(min = 0, max = 1)
    public static double depositChance = 0.35;

    @Config.Comment("How far a resonating tower feeds machines without cables, in blocks")
    @Config.RangeInt(min = 8, max = 256)
    public static int towerRange = 64;

    @Config.Comment("A resonating tower keeps its own chunk loaded, so receivers in other places still get energy")
    public static boolean towerChunkLoading = true;

    @Config.Comment("Resonating towers even out their charge between them, paying the loss of sending through the air")
    public static boolean towerNetwork = true;

    @Config.Comment("A resonating tower throws a harmless bolt of lightning from its top now and then")
    public static boolean towerLightning = true;

    @Config.Comment("New players get the engineer's handbook once")
    public static boolean giveHandbook = true;

    @Config.Comment("Bare cables under load shock whoever touches them (insulated ones never do)")
    public static boolean cableShock = true;

    @Config.Comment("A working reactor irradiates whoever stands within 5 blocks, and spent fuel rods whoever carries them (the protective suit stops it)")
    public static boolean radiation = true;

    @Config.Comment("Machines fed by a higher voltage class than their own wear out and break (false: they just refuse it)")
    public static boolean machineWear = true;

    @Config.Comment("How fast machine parts wear out with work (1 = a part lasts about 80 minutes of work, 0 = never)")
    @Config.RangeDouble(min = 0, max = 10)
    public static double workWear = 1;

    @Config.Comment("Cables carrying a higher voltage class than their own burn out")
    public static boolean cablesBurn = true;

    @Config.Comment("Forge Energy (FE) per EU in the power converter")
    @Config.RangeInt(min = 1, max = 64)
    public static int feRatio = 4;

    @Config.Comment("Cables lose a little energy on every block")
    public static boolean cableLoss = true;

    @Config.Comment("Chance that a region of 128x128 blocks holds an oil field deep underground (0 disables them)")
    @Config.RangeDouble(min = 0, max = 1)
    public static double oilFieldChance = 0.4;

    @Config.Comment("Scales how much oil each field holds (1 = 1 to 4 million mB)")
    @Config.RangeDouble(min = 0.01, max = 100)
    public static double oilFieldSize = 1;

    @Config.Comment("Lakes of crude oil on the surface: about one in this many chunks, three times as often in dry and sandy biomes (0 disables them)")
    @Config.RangeInt(min = 0, max = 10000)
    public static int oilLakeRarity = 90;

    @Config.Comment("Scales the deep reserve of ore an ore drill can take from a deposit (1 = about 1500 to 4000 ores)")
    @Config.RangeDouble(min = 0.01, max = 100)
    public static double depositReserve = 1;

    @Config.Comment("Largest side of the area a quarry digs, in blocks")
    @Config.RangeInt(min = 3, max = 128)
    public static int quarryMaxSize = 64;

    @Config.Comment("Working machines make sounds (client only)")
    public static boolean machineSounds = true;

    @Config.Comment("Loudness of machine sounds (client only); 1 is as loud as the game's own block sounds")
    @Config.RangeDouble(min = 0, max = 1)
    public static double machineSoundLoudness = 1.0;
}
