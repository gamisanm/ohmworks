package mods.ohmworks.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import javax.annotation.Nullable;

import mods.ohmworks.ModContent;
import mods.ohmworks.ModSettings;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.block.state.pattern.BlockMatcher;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Ore deposits: rare, rich lenses of two ores that belong together (copper with tin, lead with silver...), on top of
 * the usual scattered veins. The world is cut into regions of 4x4 chunks; each region holds at most one deposit, and
 * where it lies follows from the world seed alone, so the seismic scanner can tell where deposits are without
 * reading a single block.
 */
public final class Deposits {

    /** Region side in blocks. */
    public static final int REGION = 64;
    /** Share of stone in a deposit that is ore. */
    private static final double DENSITY = 0.3;

    public enum Type {
        COPPER_TIN(6, 25, 60, 18, 4, 0.3),
        LEAD_SILVER(4, 10, 35, 14, 3, 0.25),
        NICKEL_COPPER(3, 12, 40, 14, 3, 0.3),
        TUNGSTEN_TIN(2, 8, 25, 12, 3, 0.35),
        BAUXITE(3, 50, 75, 20, 3, 0),
        SALT_SHALE(3, 25, 55, 22, 3, 0.4),
        MINERAL_SANDS(2, 15, 40, 14, 3, 0.3),
        URANIUM_LEAD(1, 6, 20, 10, 3, 0.4);

        final int weight, minY, maxY, radius, halfThickness;
        final double secondaryShare;

        Type(int weight, int minY, int maxY, int radius, int halfThickness, double secondaryShare) {
            this.weight = weight;
            this.minY = minY;
            this.maxY = maxY;
            this.radius = radius;
            this.halfThickness = halfThickness;
            this.secondaryShare = secondaryShare;
        }

        public Block primary() {
            switch (this) {
                case COPPER_TIN: return ModContent.COPPER_ORE;
                case LEAD_SILVER: return ModContent.LEAD_ORE;
                case NICKEL_COPPER: return ModContent.NICKEL_ORE;
                case TUNGSTEN_TIN: return ModContent.TUNGSTEN_ORE;
                case BAUXITE: return ModContent.BAUXITE_ORE;
                case SALT_SHALE: return ModContent.SALT_ORE;
                case MINERAL_SANDS: return ModContent.RUTILE_ORE;
                default: return ModContent.URANIUM_ORE;
            }
        }

        @Nullable
        public Block secondary() {
            switch (this) {
                case COPPER_TIN: return ModContent.TIN_ORE;
                case LEAD_SILVER: return ModContent.SILVER_ORE;
                case NICKEL_COPPER: return ModContent.COPPER_ORE;
                case TUNGSTEN_TIN: return ModContent.TIN_ORE;
                case SALT_SHALE: return ModContent.OIL_SHALE_ORE;
                case MINERAL_SANDS: return ModContent.MONAZITE_ORE;
                case URANIUM_LEAD: return ModContent.LEAD_ORE;
                default: return null;
            }
        }

        public String translationKey() {
            return "deposit.ohmworks." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final class Deposit {
        public final Type type;
        public final BlockPos center;
        public final int radius, halfThickness;
        final double phase, tiltX, tiltZ;
        final long seed;

        Deposit(Type type, BlockPos center, int radius, int halfThickness, double phase, double tiltX, double tiltZ, long seed) {
            this.type = type;
            this.center = center;
            this.radius = radius;
            this.halfThickness = halfThickness;
            this.phase = phase;
            this.tiltX = tiltX;
            this.tiltZ = tiltZ;
            this.seed = seed;
        }

        /** The edge wobbles with the direction, so a deposit is not a perfect disc. */
        double edge(double dx, double dz) {
            double angle = Math.atan2(dz, dx);
            return radius * (0.8 + 0.2 * Math.sin(3 * angle + phase));
        }

        /** Whether this column lies over the deposit. */
        public boolean covers(int x, int z) {
            double dx = x - center.getX(), dz = z - center.getZ();
            return Math.sqrt(dx * dx + dz * dz) < edge(dx, dz);
        }

        /** Ore the deep part of the deposit holds for an ore drill, before any is taken. */
        public int reserve() {
            return (int) Math.max(1, Math.round(radius * radius * halfThickness * 3 * ModSettings.depositReserve));
        }

        /** The secondary ore's share of what an ore drill brings up. */
        public double secondaryShare() {
            return type.secondary() == null ? 0 : type.secondaryShare;
        }

        long key() {
            return ((long) Math.floorDiv(center.getX(), REGION) << 32) ^ (Math.floorDiv(center.getZ(), REGION) & 0xFFFFFFFFL);
        }

        /** Half the thickness over this column, 0 outside the deposit. */
        double half(double dx, double dz) {
            double edge = edge(dx, dz);
            double d = Math.sqrt(dx * dx + dz * dz) / edge;
            return d >= 1 ? 0 : halfThickness * (1 - d * d) + 0.5;
        }

        /** The middle of the lens over this column: it leans a little. */
        double middle(double dx, double dz) {
            return center.getY() + tiltX * dx + tiltZ * dz;
        }

        /** Whether the ore at this spot is the secondary one, and whether there is ore at all; decided by the spot. */
        int roll(int x, int y, int z) {
            long h = seed ^ (x * 3129871L) ^ (z * 116129781L) ^ (y * 0x2545F491L);
            h = h * 6364136223846793005L + 1442695040888963407L;
            double r = ((h >>> 11) & ((1L << 53) - 1)) / (double) (1L << 53);
            if (r >= DENSITY) {
                return 0;
            }
            return r < DENSITY * type.secondaryShare && type.secondary() != null ? 2 : 1;
        }
    }

    private Deposits() {}

    /** The deposit of a region, if it has one. */
    @Nullable
    public static Deposit of(long worldSeed, int regionX, int regionZ) {
        long seed = worldSeed ^ (regionX * 341873128712L) ^ (regionZ * 132897987541L) ^ 0x5EED_DE90L;
        Random random = new Random(seed);
        if (random.nextDouble() >= ModSettings.depositChance) {
            return null;
        }
        int total = 0;
        for (Type t : Type.values()) {
            total += t.weight;
        }
        int pick = random.nextInt(total);
        Type type = Type.values()[0];
        for (Type t : Type.values()) {
            if (pick < t.weight) {
                type = t;
                break;
            }
            pick -= t.weight;
        }
        int x = regionX * REGION + 12 + random.nextInt(REGION - 24);
        int z = regionZ * REGION + 12 + random.nextInt(REGION - 24);
        int y = type.minY + random.nextInt(type.maxY - type.minY + 1);
        int radius = (int) Math.round(type.radius * (0.8 + 0.4 * random.nextDouble()));
        return new Deposit(type, new BlockPos(x, y, z), radius, type.halfThickness, random.nextDouble() * Math.PI * 2,
                (random.nextDouble() - 0.5) * 0.3, (random.nextDouble() - 0.5) * 0.3, random.nextLong());
    }

    /** The deposit under a spot, if there is one. */
    @Nullable
    public static Deposit at(long worldSeed, int x, int z) {
        for (Deposit d : near(worldSeed, x, z, 32)) {
            if (d.covers(x, z)) {
                return d;
            }
        }
        return null;
    }

    /** Ore left in a deposit's deep reserve. */
    public static int remaining(World world, Deposit d) {
        return Math.max(0, d.reserve() - Reserves.get(world).taken.getOrDefault(d.key(), 0));
    }

    /** Takes ore from the deep reserve; @return how much it gave */
    public static int take(World world, Deposit d, int amount) {
        Reserves data = Reserves.get(world);
        int left = Math.max(0, d.reserve() - data.taken.getOrDefault(d.key(), 0));
        int taken = Math.min(left, amount);
        if (taken > 0) {
            data.taken.merge(d.key(), taken, Integer::sum);
            data.markDirty();
        }
        return taken;
    }

    /** For tests: sets how much of a deposit's reserve has been taken. */
    public static void setTaken(World world, Deposit d, int taken) {
        Reserves data = Reserves.get(world);
        data.taken.put(d.key(), taken);
        data.markDirty();
    }

    /** What ore drills have taken from each deposit, kept with the overworld. */
    public static final class Reserves extends net.minecraft.world.storage.WorldSavedData {

        static final String NAME = mods.ohmworks.Tags.MOD_ID + "_deposit_reserves";
        final java.util.Map<Long, Integer> taken = new java.util.HashMap<>();

        public Reserves(String name) {
            super(name);
        }

        static Reserves get(World world) {
            net.minecraft.world.storage.MapStorage storage = world.getMapStorage();
            return mods.ohmworks.world.Migration.load(storage, Reserves.class, NAME, Reserves::new);
        }

        @Override
        public void readFromNBT(net.minecraft.nbt.NBTTagCompound tag) {
            taken.clear();
            for (String key : tag.getKeySet()) {
                taken.put(Long.parseLong(key), tag.getInteger(key));
            }
        }

        @Override
        public net.minecraft.nbt.NBTTagCompound writeToNBT(net.minecraft.nbt.NBTTagCompound tag) {
            taken.forEach((key, value) -> tag.setInteger(Long.toString(key), value));
            return tag;
        }
    }

    /** Deposits whose middle is within this many blocks of a spot, horizontally. */
    public static List<Deposit> near(long worldSeed, int x, int z, int range) {
        List<Deposit> found = new ArrayList<>();
        for (int rx = Math.floorDiv(x - range, REGION); rx <= Math.floorDiv(x + range, REGION); rx++) {
            for (int rz = Math.floorDiv(z - range, REGION); rz <= Math.floorDiv(z + range, REGION); rz++) {
                Deposit d = of(worldSeed, rx, rz);
                if (d != null) {
                    double dx = d.center.getX() - x, dz = d.center.getZ() - z;
                    if (dx * dx + dz * dz <= (double) range * range) {
                        found.add(d);
                    }
                }
            }
        }
        return found;
    }

    /** Puts into this chunk its part of every deposit that reaches it. Only the chunk itself is written. */
    public static void generate(World world, int chunkX, int chunkZ) {
        if (ModSettings.depositChance <= 0) {
            return;
        }
        int x0 = chunkX * 16, z0 = chunkZ * 16;
        int reach = 32; // the widest deposit reaches this far from its region's edge
        BlockMatcher stone = BlockMatcher.forBlock(Blocks.STONE);
        for (int rx = Math.floorDiv(x0 - reach, REGION); rx <= Math.floorDiv(x0 + 15 + reach, REGION); rx++) {
            for (int rz = Math.floorDiv(z0 - reach, REGION); rz <= Math.floorDiv(z0 + 15 + reach, REGION); rz++) {
                Deposit d = of(world.getSeed(), rx, rz);
                if (d == null) {
                    continue;
                }
                for (int x = x0; x < x0 + 16; x++) {
                    for (int z = z0; z < z0 + 16; z++) {
                        double dx = x - d.center.getX(), dz = z - d.center.getZ();
                        double half = d.half(dx, dz);
                        if (half <= 0) {
                            continue;
                        }
                        double mid = d.middle(dx, dz);
                        for (int y = (int) Math.floor(mid - half); y <= (int) Math.ceil(mid + half); y++) {
                            if (y < 1 || y > 250) {
                                continue;
                            }
                            int roll = d.roll(x, y, z);
                            if (roll == 0) {
                                continue;
                            }
                            BlockPos at = new BlockPos(x, y, z);
                            IBlockState state = world.getBlockState(at);
                            if (state.getBlock().isReplaceableOreGen(state, world, at, stone)) {
                                Block ore = roll == 2 ? d.type.secondary() : d.type.primary();
                                world.setBlockState(at, ore.getDefaultState(), 2);
                            }
                        }
                    }
                }
            }
        }
    }

    /** Ore of the deposit's kinds found in a few columns round its middle; -1 if that part of the world is not loaded. */
    public static int confirm(World world, Deposit d) {
        int found = 0;
        int[][] columns = {{0, 0}, {3, 0}, {-3, 0}, {0, 3}, {0, -3}};
        for (int[] c : columns) {
            BlockPos column = d.center.add(c[0], 0, c[1]);
            if (!world.isBlockLoaded(column)) {
                return -1;
            }
            double mid = d.middle(c[0], c[1]);
            for (int y = (int) mid - d.halfThickness - 1; y <= (int) mid + d.halfThickness + 1; y++) {
                Block block = world.getBlockState(new BlockPos(column.getX(), y, column.getZ())).getBlock();
                if (block == d.type.primary() || block == d.type.secondary()) {
                    found++;
                }
            }
        }
        return found;
    }
}
