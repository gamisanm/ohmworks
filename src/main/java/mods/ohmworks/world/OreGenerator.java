package mods.ohmworks.world;

import java.util.Random;

import mods.ohmworks.ModContent;
import mods.ohmworks.ModSettings;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.feature.WorldGenMinable;
import net.minecraftforge.fml.common.IWorldGenerator;

/** The scattered veins of every ore, fewer than before, and the rich deposits of {@link Deposits}. */
public class OreGenerator implements IWorldGenerator {

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world, IChunkGenerator generator,
                         IChunkProvider provider) {
        if (world.provider.getDimension() != 0) {
            return;
        }
        ore(random, chunkX, chunkZ, world, ModContent.COPPER_ORE, ModSettings.copperVeins, 8, 20, 80);
        ore(random, chunkX, chunkZ, world, ModContent.TIN_ORE, ModSettings.tinVeins, 7, 10, 64);
        ore(random, chunkX, chunkZ, world, ModContent.LEAD_ORE, ModSettings.leadVeins, 6, 5, 40);
        ore(random, chunkX, chunkZ, world, ModContent.SILVER_ORE, ModSettings.silverVeins, 6, 5, 32);
        ore(random, chunkX, chunkZ, world, ModContent.NICKEL_ORE, ModSettings.nickelVeins, 6, 5, 48);
        ore(random, chunkX, chunkZ, world, ModContent.TUNGSTEN_ORE, ModSettings.tungstenVeins, 5, 5, 28);
        ore(random, chunkX, chunkZ, world, ModContent.BAUXITE_ORE, ModSettings.bauxiteVeins, 9, 45, 90);
        ore(random, chunkX, chunkZ, world, ModContent.SALT_ORE, ModSettings.saltVeins, 10, 20, 60);
        ore(random, chunkX, chunkZ, world, ModContent.OIL_SHALE_ORE, ModSettings.oilShaleVeins, 12, 25, 70);
        ore(random, chunkX, chunkZ, world, ModContent.URANIUM_ORE, ModSettings.uraniumVeins, 4, 5, 24);
        ore(random, chunkX, chunkZ, world, ModContent.RUTILE_ORE, ModSettings.rutileVeins, 6, 10, 50);
        ore(random, chunkX, chunkZ, world, ModContent.MONAZITE_ORE, ModSettings.monaziteVeins, 5, 8, 36);
        ore(random, chunkX, chunkZ, world, ModContent.FLUORITE_ORE, ModSettings.fluoriteVeins, 6, 10, 48);
        Deposits.generate(world, chunkX, chunkZ);
        oilLake(random, chunkX, chunkZ, world);
    }

    /** Now and then a lake of crude oil on the surface, more often where the land is dry. */
    private static void oilLake(Random random, int chunkX, int chunkZ, World world) {
        if (ModSettings.oilLakeRarity <= 0 || mods.ohmworks.ModContent.CRUDE_OIL_BLOCK == null) {
            return;
        }
        int x = chunkX * 16 + 8 + random.nextInt(16), z = chunkZ * 16 + 8 + random.nextInt(16);
        net.minecraft.world.biome.Biome biome = world.getBiome(new BlockPos(x, 64, z));
        boolean dry = net.minecraftforge.common.BiomeDictionary.hasType(biome, net.minecraftforge.common.BiomeDictionary.Type.SANDY)
                || net.minecraftforge.common.BiomeDictionary.hasType(biome, net.minecraftforge.common.BiomeDictionary.Type.DRY);
        if (random.nextInt(ModSettings.oilLakeRarity) >= (dry ? 3 : 1)) {
            return;
        }
        int y = world.getHeight(x, z);
        if (y < 50 || y > 120) {
            return;
        }
        // WorldGenLakes works 8 blocks to each side of the spot: with the +8 above it stays in the chunks being decorated.
        new net.minecraft.world.gen.feature.WorldGenLakes(mods.ohmworks.ModContent.CRUDE_OIL_BLOCK)
                .generate(world, random, new BlockPos(x, y, z));
    }

    private static void ore(Random random, int chunkX, int chunkZ, World world, Block ore, int veins, int size,
                            int minY, int maxY) {
        WorldGenMinable vein = new WorldGenMinable(ore.getDefaultState(), size);
        double scaled = veins * ModSettings.oreScatter;
        int count = (int) scaled + (random.nextDouble() < scaled - (int) scaled ? 1 : 0);
        for (int i = 0; i < count; i++) {
            // WorldGenMinable shifts by +8 itself, so this does not cascade into neighbouring chunks.
            vein.generate(world, random, new BlockPos(chunkX * 16 + random.nextInt(16),
                    minY + random.nextInt(maxY - minY), chunkZ * 16 + random.nextInt(16)));
        }
    }
}
