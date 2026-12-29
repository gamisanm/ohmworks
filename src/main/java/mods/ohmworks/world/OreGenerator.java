package mods.ohmworks.world;

import java.util.List;

import mods.ohmworks.ModContent;
import mods.ohmworks.ModSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.LakeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import net.minecraftforge.common.Tags;

/**
 * The scattered veins of every ore, fewer than before, the rich deposits of {@link Deposits} and the lakes of crude
 * oil. One feature, run once for each chunk of the overworld (placed feature {@code ohmworks:ores}, added by the biome
 * modifier {@code ohmworks:ores}), so the counts still come from the config.
 * <p>
 * Heights: the 1.12 ranges are stretched over the deeper world, y' = 1.5 y - 60, so the deep ores lie in deepslate.
 * Copper is the game's own now and is left to the game.
 */
public class OreGenerator extends Feature<NoneFeatureConfiguration> {

    public OreGenerator() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        if (level.getLevel().dimension() != Level.OVERWORLD) {
            return false;
        }
        RandomSource random = context.random();
        ChunkGenerator generator = context.chunkGenerator();
        ChunkPos chunk = new ChunkPos(context.origin());
        ore(level, generator, random, chunk, ModContent.TIN_ORE, ModSettings.tinVeins, 7, 10, 64);
        ore(level, generator, random, chunk, ModContent.LEAD_ORE, ModSettings.leadVeins, 6, 5, 40);
        ore(level, generator, random, chunk, ModContent.SILVER_ORE, ModSettings.silverVeins, 6, 5, 32);
        ore(level, generator, random, chunk, ModContent.NICKEL_ORE, ModSettings.nickelVeins, 6, 5, 48);
        ore(level, generator, random, chunk, ModContent.TUNGSTEN_ORE, ModSettings.tungstenVeins, 5, 5, 28);
        ore(level, generator, random, chunk, ModContent.BAUXITE_ORE, ModSettings.bauxiteVeins, 9, 45, 90);
        ore(level, generator, random, chunk, ModContent.SALT_ORE, ModSettings.saltVeins, 10, 20, 60);
        ore(level, generator, random, chunk, ModContent.OIL_SHALE_ORE, ModSettings.oilShaleVeins, 12, 25, 70);
        ore(level, generator, random, chunk, ModContent.URANIUM_ORE, ModSettings.uraniumVeins, 4, 5, 24);
        ore(level, generator, random, chunk, ModContent.RUTILE_ORE, ModSettings.rutileVeins, 6, 10, 50);
        ore(level, generator, random, chunk, ModContent.MONAZITE_ORE, ModSettings.monaziteVeins, 5, 8, 36);
        ore(level, generator, random, chunk, ModContent.FLUORITE_ORE, ModSettings.fluoriteVeins, 6, 10, 48);
        Deposits.generate(level, level.getSeed(), chunk.x, chunk.z);
        oilLake(level, generator, random, chunk);
        return true;
    }

    /** A 1.12 height in the deeper world. */
    static int height(int y) {
        return (int) Math.round(1.5 * y - 60);
    }

    /** Now and then a lake of crude oil on the surface, more often where the land is dry. */
    private static void oilLake(WorldGenLevel level, ChunkGenerator generator, RandomSource random, ChunkPos chunk) {
        if (ModSettings.oilLakeRarity <= 0 || ModContent.CRUDE_OIL_BLOCK == null) {
            return;
        }
        int x = chunk.getMinBlockX() + random.nextInt(16), z = chunk.getMinBlockZ() + random.nextInt(16);
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        Holder<Biome> biome = level.getBiome(new BlockPos(x, y, z));
        boolean dry = biome.is(Tags.Biomes.IS_SANDY) || biome.is(Tags.Biomes.IS_DRY);
        if (random.nextInt(ModSettings.oilLakeRarity) >= (dry ? 3 : 1)) {
            return;
        }
        if (y < 50 || y > 120) {
            return;
        }
        // The lake reaches 8 blocks to each side: it stays within the neighbouring chunks the region may write.
        Feature.LAKE.place(new LakeFeature.Configuration(
                        BlockStateProvider.simple(ModContent.CRUDE_OIL_BLOCK.defaultBlockState()),
                        BlockStateProvider.simple(Blocks.STONE.defaultBlockState())),
                level, generator, random, new BlockPos(x, y, z));
    }

    private static void ore(WorldGenLevel level, ChunkGenerator generator, RandomSource random, ChunkPos chunk,
                            Block ore, int veins, int size, int minY, int maxY) {
        OreConfiguration vein = new OreConfiguration(List.of(
                OreConfiguration.target(new TagMatchTest(BlockTags.STONE_ORE_REPLACEABLES), ore.defaultBlockState()),
                OreConfiguration.target(new TagMatchTest(BlockTags.DEEPSLATE_ORE_REPLACEABLES),
                        ModContent.deepslate(ore).defaultBlockState())), size);
        double scaled = veins * ModSettings.oreScatter;
        int count = (int) scaled + (random.nextDouble() < scaled - (int) scaled ? 1 : 0);
        int low = height(minY), high = height(maxY);
        for (int i = 0; i < count; i++) {
            Feature.ORE.place(vein, level, generator, random, new BlockPos(chunk.getMinBlockX() + random.nextInt(16),
                    low + random.nextInt(high - low), chunk.getMinBlockZ() + random.nextInt(16)));
        }
    }
}
