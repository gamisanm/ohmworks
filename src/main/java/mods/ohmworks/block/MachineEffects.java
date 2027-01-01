package mods.ohmworks.block;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Client-side particles of a working machine, for looks only. They are kept apart from the signals the server sends:
 * dark smoke over the top means a worn or broken part or an overload, so nothing here puts dark smoke on top.
 */
public final class MachineEffects {
    /** Fire at the front, with a wisp of smoke, as a furnace has. */
    public static final int FIRE = 1;
    /** White steam puffs over the top. */
    public static final int STEAM = 2;
    /** Electric sparks at the front. */
    public static final int SPARKS = 4;
    /** Splashes over the top. */
    public static final int SPLASH = 8;
    /** Exhaust out of the back. */
    public static final int EXHAUST = 16;

    private static final Map<String, Integer> KINDS = new HashMap<>();

    static {
        put(FIRE, Set.of("generator", "large_generator", "boiler", "high_pressure_boiler", "crucible", "blast_furnace",
                "coke_oven", "large_blast_furnace", "hot_stove", "oxygen_converter",
                "geothermal_generator"));
        put(STEAM, Set.of("boiler", "high_pressure_boiler", "steam_engine", "steam_turbine", "heat_exchanger"));
        put(SPARKS, Set.of("cutter", "power_hammer", "electrolyzer", "electrolytic_bath", "induction_furnace", "arc_furnace"));
        put(SPLASH, Set.of("ore_washer"));
        put(EXHAUST, Set.of("diesel_generator", "petrol_generator", "gas_turbine"));
    }

    private MachineEffects() {}

    private static void put(int kind, Set<String> names) {
        for (String name : names) {
            KINDS.merge(name, kind, (a, b) -> a | b);
        }
    }

    /** Every machine with effects, for the test. */
    public static Set<String> names() {
        return KINDS.keySet();
    }

    /** The effects of a machine by its block name; 0 for none. */
    public static int kind(String name) {
        return KINDS.getOrDefault(name, 0);
    }

    static void animate(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.hasProperty(BlockMachine.ACTIVE) || !state.getValue(BlockMachine.ACTIVE)) {
            return;
        }
        var key = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        int kind = key == null ? 0 : kind(key.getPath());
        if (kind == 0) {
            return;
        }
        Direction front = state.getValue(BlockMachine.FACING);
        double x = pos.getX() + 0.5, y = pos.getY(), z = pos.getZ() + 0.5;
        if ((kind & FIRE) != 0 && random.nextInt(3) == 0) {
            double side = random.nextDouble() * 0.5 - 0.25;
            double fx = x + front.getStepX() * 0.52 + front.getStepZ() * side;
            double fz = z + front.getStepZ() * 0.52 + front.getStepX() * side;
            double fy = y + 0.15 + random.nextDouble() * 0.3;
            level.addParticle(ParticleTypes.FLAME, fx, fy, fz, 0, 0, 0);
            level.addParticle(ParticleTypes.SMOKE, fx, fy + 0.1, fz, 0, 0, 0);
        }
        if ((kind & STEAM) != 0 && random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.CLOUD, x + random.nextDouble() * 0.6 - 0.3, y + 1.05,
                    z + random.nextDouble() * 0.6 - 0.3, 0, 0.04, 0);
        }
        if ((kind & SPARKS) != 0 && random.nextInt(4) == 0) {
            double side = random.nextDouble() * 0.6 - 0.3;
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, x + front.getStepX() * 0.55 + front.getStepZ() * side,
                    y + 0.3 + random.nextDouble() * 0.4, z + front.getStepZ() * 0.55 + front.getStepX() * side,
                    front.getStepX() * 0.05, 0.02, front.getStepZ() * 0.05);
        }
        if ((kind & SPLASH) != 0 && random.nextInt(2) == 0) {
            level.addParticle(ParticleTypes.SPLASH, x + random.nextDouble() * 0.6 - 0.3, y + 1.02,
                    z + random.nextDouble() * 0.6 - 0.3, 0, 0.1, 0);
        }
        if ((kind & EXHAUST) != 0 && random.nextInt(3) == 0) {
            Direction back = front.getOpposite();
            level.addParticle(ParticleTypes.SMOKE, x + back.getStepX() * 0.55, y + 0.75, z + back.getStepZ() * 0.55,
                    back.getStepX() * 0.03, 0.03, back.getStepZ() * 0.03);
        }
    }
}
