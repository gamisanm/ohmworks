package mods.ohmworks.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import javax.annotation.Nullable;

import mods.ohmworks.ModSettings;
import mods.ohmworks.Tags;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;

/**
 * Oil fields: pockets of crude oil deep under the ground, invisible from above. Like ore deposits they follow from the
 * world seed alone, one at most in each region of 128 blocks, so the seismic scanner can find them. How much each has
 * given is kept with the world; a field never quite runs dry, it only slows to a trickle.
 */
public final class OilFields {

    public static final int REGION = 128;
    /** The least and most a field holds, in mB, before the setting scales it. */
    public static final int MIN_AMOUNT = 1_000_000, MAX_AMOUNT = 4_000_000;

    public static final class Field {
        public final int regionX, regionZ;
        public final BlockPos center;
        public final int radius;
        public final int amount;

        Field(int regionX, int regionZ, BlockPos center, int radius, int amount) {
            this.regionX = regionX;
            this.regionZ = regionZ;
            this.center = center;
            this.radius = radius;
            this.amount = amount;
        }

        public boolean covers(int x, int z) {
            double dx = x - center.getX(), dz = z - center.getZ();
            return dx * dx + dz * dz <= (double) radius * radius;
        }

        long key() {
            return ((long) regionX << 32) ^ (regionZ & 0xFFFFFFFFL);
        }
    }

    private OilFields() {}

    /** The field of a region, if it has one. */
    @Nullable
    public static Field of(long worldSeed, int regionX, int regionZ) {
        long seed = worldSeed ^ (regionX * 0x2F0B3C1DL) ^ (regionZ * 0x6A09E667L) ^ 0x0011_F1E1DL;
        Random random = new Random(seed);
        if (random.nextDouble() >= ModSettings.oilFieldChance) {
            return null;
        }
        int x = regionX * REGION + 20 + random.nextInt(REGION - 40);
        int z = regionZ * REGION + 20 + random.nextInt(REGION - 40);
        int y = 12 + random.nextInt(24);
        int radius = 10 + random.nextInt(9);
        int amount = (int) Math.min(Integer.MAX_VALUE / 2,
                (MIN_AMOUNT + random.nextInt(MAX_AMOUNT - MIN_AMOUNT + 1)) * ModSettings.oilFieldSize);
        return new Field(regionX, regionZ, new BlockPos(x, y, z), radius, Math.max(1, amount));
    }

    /** The field under a spot, if there is one. */
    @Nullable
    public static Field at(long worldSeed, int x, int z) {
        for (int rx = Math.floorDiv(x - 20, REGION); rx <= Math.floorDiv(x + 20, REGION); rx++) {
            for (int rz = Math.floorDiv(z - 20, REGION); rz <= Math.floorDiv(z + 20, REGION); rz++) {
                Field f = of(worldSeed, rx, rz);
                if (f != null && f.covers(x, z)) {
                    return f;
                }
            }
        }
        return null;
    }

    /** Fields whose middle is within this many blocks of a spot, horizontally. */
    public static List<Field> near(long worldSeed, int x, int z, int range) {
        List<Field> found = new ArrayList<>();
        for (int rx = Math.floorDiv(x - range, REGION); rx <= Math.floorDiv(x + range, REGION); rx++) {
            for (int rz = Math.floorDiv(z - range, REGION); rz <= Math.floorDiv(z + range, REGION); rz++) {
                Field f = of(worldSeed, rx, rz);
                if (f != null) {
                    double dx = f.center.getX() - x, dz = f.center.getZ() - z;
                    if (dx * dx + dz * dz <= (double) range * range) {
                        found.add(f);
                    }
                }
            }
        }
        return found;
    }

    /** What is left in a field, in mB. */
    public static int remaining(World world, Field field) {
        return Math.max(0, field.amount - Data.get(world).drained.getOrDefault(field.key(), 0));
    }

    /** Takes oil out of a field; @return how much it gave */
    public static int drain(World world, Field field, int amount) {
        Data data = Data.get(world);
        int left = Math.max(0, field.amount - data.drained.getOrDefault(field.key(), 0));
        int taken = Math.min(left, amount);
        if (taken > 0) {
            data.drained.merge(field.key(), taken, Integer::sum);
            data.markDirty();
        }
        return taken;
    }

    /** For tests: forgets what was pumped from a field. */
    public static void refill(World world, Field field) {
        Data data = Data.get(world);
        data.drained.remove(field.key());
        data.markDirty();
    }

    /** How much each field has given, kept with the overworld. */
    public static final class Data extends WorldSavedData {

        static final String NAME = Tags.MOD_ID + "_oil_fields";
        final Map<Long, Integer> drained = new HashMap<>();

        public Data(String name) {
            super(name);
        }

        static Data get(World world) {
            MapStorage storage = world.getMapStorage();
            return Migration.load(storage, Data.class, NAME, Data::new);
        }

        @Override
        public void readFromNBT(NBTTagCompound tag) {
            drained.clear();
            for (String key : tag.getKeySet()) {
                drained.put(Long.parseLong(key), tag.getInteger(key));
            }
        }

        @Override
        public NBTTagCompound writeToNBT(NBTTagCompound tag) {
            drained.forEach((key, value) -> tag.setInteger(Long.toString(key), value));
            return tag;
        }
    }
}
