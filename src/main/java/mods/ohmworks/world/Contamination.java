package mods.ohmworks.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import mods.ohmworks.ModContent;
import mods.ohmworks.ModSettings;
import mods.ohmworks.Tags;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Chemical waste in the world. A pool of it poisons the soil around it and kills the plants; a machine broken with
 * waste in its tanks lets it out. Poisoned soil stays so until it is cleaned with sorbent or by a remediation station.
 */
@Mod.EventBusSubscriber(modid = Tags.MOD_ID)
public final class Contamination {

    /** How far a pool reaches, sideways. */
    public static final int REACH = 3;

    private static final class Spill {
        final World world;
        final BlockPos pos;
        final int sources;

        Spill(World world, BlockPos pos, int sources) {
            this.world = world;
            this.pos = pos;
            this.sources = sources;
        }
    }

    private static final List<Spill> PENDING = new ArrayList<>();

    private Contamination() {}

    public static boolean isSoil(IBlockState state) {
        Block b = state.getBlock();
        return b == Blocks.GRASS || b == Blocks.DIRT || b == Blocks.FARMLAND || b == Blocks.MYCELIUM || b == Blocks.GRASS_PATH;
    }

    /** A random tick of a pool: a few blocks around it are poisoned. */
    public static void spread(World world, BlockPos pos, Random random) {
        if (!ModSettings.wasteSpreads) {
            return;
        }
        for (int i = 0; i < 3; i++) {
            BlockPos at = pos.add(random.nextInt(2 * REACH + 1) - REACH, random.nextInt(4) - 2, random.nextInt(2 * REACH + 1) - REACH);
            if (world.isBlockLoaded(at)) {
                poisonBlock(world, at);
            }
        }
    }

    /** Soil turns poisoned and what grows on it dies; a plant dies where it stands. @return whether anything changed */
    public static boolean poisonBlock(World world, BlockPos at) {
        IBlockState state = world.getBlockState(at);
        if (isSoil(state)) {
            world.setBlockState(at, ModContent.CONTAMINATED_SOIL.getDefaultState());
            killPlant(world, at.up());
            return true;
        }
        return killPlant(world, at);
    }

    private static boolean killPlant(World world, BlockPos at) {
        Block b = world.getBlockState(at).getBlock();
        if (b instanceof BlockBush && b != Blocks.DEADBUSH) {
            world.setBlockToAir(at);
            return true;
        }
        return false;
    }

    /** Poisons a living thing, unless it is undead or already poisoned for a while. @return whether it took it */
    public static boolean poison(EntityLivingBase living, int ticks, int amplifier) {
        if (living.isEntityUndead()) {
            return false;
        }
        PotionEffect present0 = living.getActivePotionEffect(MobEffects.POISON);
        if ((present0 == null || present0.getDuration() <= 30) && Hazards.stopped(living)) {
            return false;
        }
        PotionEffect present = living.getActivePotionEffect(MobEffects.POISON);
        if (present != null && present.getDuration() > 30) {
            return false;
        }
        living.addPotionEffect(new PotionEffect(MobEffects.POISON, ticks, amplifier));
        return true;
    }

    /**
     * A machine broken with waste in its tanks: a pool block for each 1000 mB (rounded), at most 9, on the spot and around
     * it. Poured on the next tick, when the machine is gone from its place.
     */
    public static void spill(World world, BlockPos pos, int mb) {
        int sources = Math.min(9, (mb + 500) / 1000);
        if (!world.isRemote && sources > 0 && ModContent.WASTE_BLOCK != null) {
            PENDING.add(new Spill(world, pos.toImmutable(), sources));
        }
    }

    /** Places that many pool blocks at and around a spot, where there is room. @return how many it placed */
    public static int pour(World world, BlockPos pos, int sources) {
        List<BlockPos> spots = new ArrayList<>();
        spots.add(pos);
        for (EnumFacing f : EnumFacing.HORIZONTALS) spots.add(pos.offset(f));
        spots.add(pos.down());
        for (EnumFacing f : EnumFacing.HORIZONTALS) spots.add(pos.offset(f).offset(f.rotateY()));
        int placed = 0;
        for (BlockPos at : spots) {
            if (placed >= sources) {
                break;
            }
            IBlockState state = world.getBlockState(at);
            boolean pool = state.getBlock() == ModContent.WASTE_BLOCK;
            if (world.isAirBlock(at) || pool || state.getBlock().isReplaceable(world, at) && !state.getMaterial().isLiquid()) {
                if (pool && state.getBlock().getMetaFromState(state) == 0) {
                    continue; // already a full pool
                }
                world.setBlockState(at, ModContent.WASTE_BLOCK.getDefaultState(), 3);
                placed++;
            }
        }
        return placed;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) {
            return;
        }
        PENDING.removeIf(spill -> {
            if (spill.world != event.world) {
                return false;
            }
            pour(spill.world, spill.pos, spill.sources);
            return true;
        });
    }
}
