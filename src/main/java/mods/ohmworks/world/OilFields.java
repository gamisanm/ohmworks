package mods.ohmworks.world;

import mods.ohmworks.Ohmworks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import javax.annotation.Nullable;

import mods.ohmworks.ModSettings;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import net.minecraft.world.level.saveddata.SavedData;

/**
 * Oil fields: pockets of crude oil deep under the ground, invisible from above. Like ore deposits they follow from the
 * level seed alone, one at most in each region of 128 blocks, so the seismic scanner can find them. How much each has
 * given is kept with the level; a field never quite runs dry, it only slows to a trickle.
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
        /** 0 plain crude, 1 light, 2 heavy, 3 sour. */
        public final int grade;

        Field(int regionX, int regionZ, BlockPos center, int radius, int amount, int grade) {
            this.regionX = regionX;
            this.regionZ = regionZ;
            this.center = center;
            this.radius = radius;
            this.amount = amount;
            this.grade = grade;
        }

        /** The crude this field gives. */
        public net.minecraft.world.level.material.Fluid fluid() {
            return OilFields.grade(grade);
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

    /** The crude of a grade: 0 plain, 1 light, 2 heavy, 3 sour. */
    public static net.minecraft.world.level.material.Fluid grade(int grade) {
        switch (grade) {
            case 1: return mods.ohmworks.fluid.ModFluids.lightCrudeOil;
            case 2: return mods.ohmworks.fluid.ModFluids.heavyCrudeOil;
            case 3: return mods.ohmworks.fluid.ModFluids.sourCrudeOil;
            default: return mods.ohmworks.fluid.ModFluids.crudeOil;
        }
    }

    /** Whether a fluid is one of the grades of crude. */
    public static boolean isCrude(net.minecraft.world.level.material.Fluid fluid) {
        for (int g = 0; g < 4; g++) {
            if (fluid == grade(g)) {
                return true;
            }
        }
        return false;
    }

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
        // drawn after everything else, so fields from before 3.0 stay where they were, as big as they were
        double g = random.nextDouble();
        int grade = g < 0.4 ? 0 : g < 0.6 ? 1 : g < 0.85 ? 2 : 3;
        return new Field(regionX, regionZ, new BlockPos(x, y, z), radius, Math.max(1, amount), grade);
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
    public static int remaining(Level level, Field field) {
        return Math.max(0, field.amount - Data.get(level).drained.getOrDefault(field.key(), 0));
    }

    /** Takes oil out of a field; @return how much it gave */
    public static int drain(Level level, Field field, int amount) {
        Data data = Data.get(level);
        int left = Math.max(0, field.amount - data.drained.getOrDefault(field.key(), 0));
        int taken = Math.min(left, amount);
        if (taken > 0) {
            data.drained.merge(field.key(), taken, Integer::sum);
            data.setDirty();
        }
        return taken;
    }

    /** For tests: forgets what was pumped from a field. */
    public static void refill(Level level, Field field) {
        Data data = Data.get(level);
        data.drained.remove(field.key());
        data.setDirty();
    }

    /** How much each field has given, kept with the overworld. */
    public static final class Data extends SavedData {

        static final String NAME = Ohmworks.MOD_ID + "_oil_fields";
        final Map<Long, Integer> drained = new HashMap<>();

        static Data get(Level level) {
            return Saved.overworld(level).computeIfAbsent(Data::load, Data::new, NAME);
        }

        static Data load(CompoundTag tag) {
            Data data = new Data();
            for (String key : tag.getAllKeys()) {
                data.drained.put(Long.parseLong(key), tag.getInt(key));
            }
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            drained.forEach((key, value) -> tag.putInt(Long.toString(key), value));
            return tag;
        }
    }
}
