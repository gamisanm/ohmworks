package mods.ohmworks.world;

import mods.ohmworks.Ohmworks;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;

import mods.ohmworks.ModContent;
import mods.ohmworks.ModSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.TickEvent;

/**
 * Chemical waste in the level. A pool of it poisons the soil around it and kills the plants; a machine broken with
 * waste in its tanks lets it out. Poisoned soil stays so until it is cleaned with sorbent or by a remediation station.
 */
@Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID)
public final class Contamination {

    /** How far a pool reaches, sideways. */
    public static final int REACH = 3;

    private static final class Spill {
        final Level level;
        final BlockPos pos;
        final int sources;

        Spill(Level level, BlockPos pos, int sources) {
            this.level = level;
            this.pos = pos;
            this.sources = sources;
        }
    }

    private static final List<Spill> PENDING = new ArrayList<>();

    private Contamination() {}

    public static boolean isSoil(BlockState state) {
        Block b = state.getBlock();
        return b == Blocks.GRASS_BLOCK || b == Blocks.DIRT || b == Blocks.COARSE_DIRT || b == Blocks.ROOTED_DIRT || b == Blocks.PODZOL
                || b == Blocks.FARMLAND || b == Blocks.MYCELIUM || b == Blocks.DIRT_PATH;
    }

    /** A random tick of a pool: a few blocks around it are poisoned. */
    public static void spread(Level level, BlockPos pos, RandomSource random) {
        if (!ModSettings.wasteSpreads) {
            return;
        }
        for (int i = 0; i < 3; i++) {
            BlockPos at = pos.offset(random.nextInt(2 * REACH + 1) - REACH, random.nextInt(4) - 2, random.nextInt(2 * REACH + 1) - REACH);
            if (level.isLoaded(at)) {
                poisonBlock(level, at);
            }
        }
    }

    /** Soil turns poisoned and what grows on it dies; a plant dies where it stands. @return whether anything changed */
    public static boolean poisonBlock(Level level, BlockPos at) {
        BlockState state = level.getBlockState(at);
        if (isSoil(state)) {
            level.setBlock(at, ModContent.CONTAMINATED_SOIL.defaultBlockState(), 3);
            killPlant(level, at.above());
            return true;
        }
        return killPlant(level, at);
    }

    private static boolean killPlant(Level level, BlockPos at) {
        Block b = level.getBlockState(at).getBlock();
        if (b instanceof BushBlock && b != Blocks.DEAD_BUSH) {
            level.removeBlock(at, false);
            return true;
        }
        return false;
    }

    /** Poisons a living thing, unless it is undead or already poisoned for a while. @return whether it took it */
    public static boolean poison(LivingEntity living, int ticks, int amplifier) {
        if (living.getMobType() == net.minecraft.world.entity.MobType.UNDEAD) {
            return false;
        }
        MobEffectInstance present0 = living.getEffect(MobEffects.POISON);
        if ((present0 == null || present0.getDuration() <= 30) && Hazards.stopped(living)) {
            return false;
        }
        MobEffectInstance present = living.getEffect(MobEffects.POISON);
        if (present != null && present.getDuration() > 30) {
            return false;
        }
        living.addEffect(new MobEffectInstance(MobEffects.POISON, ticks, amplifier));
        return true;
    }

    /**
     * A machine broken with waste in its tanks: a pool block for each 1000 mB (rounded), at most 9, on the spot and around
     * it. Poured on the next tick, when the machine is gone from its place.
     */
    public static void spill(Level level, BlockPos pos, int mb) {
        int sources = Math.min(9, (mb + 500) / 1000);
        if (!level.isClientSide && sources > 0 && ModContent.WASTE_BLOCK != null) {
            PENDING.add(new Spill(level, pos.immutable(), sources));
        }
    }

    /** Places that many pool blocks at and around a spot, where there is room. @return how many it placed */
    public static int pour(Level level, BlockPos pos, int sources) {
        List<BlockPos> spots = new ArrayList<>();
        spots.add(pos);
        for (Direction f : Direction.Plane.HORIZONTAL) spots.add(pos.relative(f));
        spots.add(pos.below());
        for (Direction f : Direction.Plane.HORIZONTAL) spots.add(pos.relative(f).relative(f.getClockWise()));
        int placed = 0;
        for (BlockPos at : spots) {
            if (placed >= sources) {
                break;
            }
            BlockState state = level.getBlockState(at);
            boolean pool = state.getBlock() == ModContent.WASTE_BLOCK;
            if (level.isEmptyBlock(at) || pool || state.canBeReplaced() && state.getFluidState().isEmpty()) {
                if (pool && state.getValue(net.minecraft.world.level.block.LiquidBlock.LEVEL) == 0) {
                    continue; // already a full pool
                }
                level.setBlock(at, ModContent.WASTE_BLOCK.defaultBlockState(), 3);
                placed++;
            }
        }
        return placed;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) {
            return;
        }
        PENDING.removeIf(spill -> {
            if (spill.level != event.level) {
                return false;
            }
            pour(spill.level, spill.pos, spill.sources);
            return true;
        });
    }
}
