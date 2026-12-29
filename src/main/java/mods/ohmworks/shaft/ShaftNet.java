package mods.ohmworks.shaft;

import mods.ohmworks.Ohmworks;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import mods.ohmworks.tile.Hatch;
import mods.ohmworks.tile.TilePort;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.TickEvent;

/**
 * Rotation in the workshop. Shafts along their axis, gearboxes on every side, belts between parallel shafts and the
 * machines on them form a network. Every tick the network adds up what its sources can give and what its machines
 * want; when there is not enough, every machine gets the same share and runs slower.
 */
@Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID)
public final class ShaftNet {

    private static final int MAX_BLOCKS = 4096;
    private static final int REFRESH_TICKS = 40;
    private static final Map<Level, WorldNets> WORLDS = new WeakHashMap<>();

    private ShaftNet() {
    }

    private static final class WorldNets {
        final Set<BlockPos> nodes = new HashSet<>();
        final List<Network> networks = new ArrayList<>();
        boolean dirty = true;
        long rebuildAt;
    }

    public static final class Network {
        final Set<BlockPos> members = new HashSet<>();
        final List<BlockPos> consumers = new ArrayList<>();
        final List<BlockPos> sources = new ArrayList<>();
        /** Last tick: what the sources could give, what the machines wanted, what went through. */
        public int supply, demand, given;
        boolean spinning;
    }

    private static WorldNets of(Level level) {
        return WORLDS.computeIfAbsent(level, w -> new WorldNets());
    }

    /** A shaft, machine or hatch that takes part in networks has come into the level. */
    public static void add(Level level, BlockPos pos) {
        if (!level.isClientSide) {
            WorldNets nets = of(level);
            nets.nodes.add(pos.immutable());
            nets.dirty = true;
        }
    }

    public static void remove(Level level, BlockPos pos) {
        if (!level.isClientSide) {
            WorldNets nets = of(level);
            nets.nodes.remove(pos);
            nets.dirty = true;
        }
    }

    /** Something that may couple or part shafts was placed or removed. */
    public static void changed(Level level) {
        if (!level.isClientSide) {
            of(level).dirty = true;
        }
    }

    @Nullable
    public static Network find(Level level, BlockPos pos) {
        for (Network network : of(level).networks) {
            if (network.members.contains(pos)) {
                return network;
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !event.level.isClientSide) {
            tick(event.level);
        }
    }

    private static void tick(Level level) {
        WorldNets nets = WORLDS.get(level);
        if (nets == null || nets.nodes.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        if (nets.dirty || now >= nets.rebuildAt) {
            rebuild(level, nets);
            nets.dirty = false;
            nets.rebuildAt = now + REFRESH_TICKS;
        }
        for (Network network : nets.networks) {
            run(level, network);
        }
    }

    private static void run(Level level, Network network) {
        List<IShaftConsumer> consumers = new ArrayList<>();
        List<Integer> wants = new ArrayList<>();
        int demand = 0;
        for (BlockPos pos : network.consumers) {
            BlockEntity tile = level.isLoaded(pos) ? level.getBlockEntity(pos) : null;
            if (tile instanceof IShaftConsumer) {
                int want = Math.max(0, ((IShaftConsumer) tile).shaftDemand());
                consumers.add((IShaftConsumer) tile);
                wants.add(want);
                demand += want;
            }
        }
        List<IShaftSource> sources = new ArrayList<>();
        List<Integer> cans = new ArrayList<>();
        int supply = 0;
        for (BlockPos pos : network.sources) {
            BlockEntity tile = level.isLoaded(pos) ? level.getBlockEntity(pos) : null;
            if (tile instanceof IShaftSource) {
                int can = Math.max(0, ((IShaftSource) tile).shaftSupply());
                sources.add((IShaftSource) tile);
                cans.add(can);
                supply += can;
            }
        }
        int given = Math.min(supply, demand);
        network.supply = supply;
        network.demand = demand;
        network.given = given;
        share(given, wants, demand, consumers, true);
        share(given, cans, supply, sources, false);
        boolean spinning = given > 0;
        if (spinning != network.spinning) {
            network.spinning = spinning;
            for (BlockPos pos : network.members) {
                BlockEntity tile = level.isLoaded(pos) ? level.getBlockEntity(pos) : null;
                if (tile instanceof TileShaft) {
                    ((TileShaft) tile).setSpinning(spinning);
                }
            }
        }
    }

    /** Splits {@code total} in proportion to the weights; what rounding leaves goes to the first ones that have room. */
    private static void share(int total, List<Integer> weights, int sum, List<?> targets, boolean consumers) {
        if (sum <= 0) {
            for (Object target : targets) {
                apply(target, 0, consumers);
            }
            return;
        }
        int[] parts = new int[weights.size()];
        int left = total;
        for (int i = 0; i < parts.length; i++) {
            parts[i] = (int) ((long) weights.get(i) * total / sum);
            left -= parts[i];
        }
        for (int i = 0; i < parts.length && left > 0; i++) {
            if (parts[i] < weights.get(i)) {
                parts[i]++;
                left--;
            }
        }
        for (int i = 0; i < parts.length; i++) {
            apply(targets.get(i), parts[i], consumers);
        }
    }

    private static void apply(Object target, int amount, boolean consumer) {
        if (consumer) {
            ((IShaftConsumer) target).shaftReceive(amount);
        } else {
            ((IShaftSource) target).shaftUse(amount);
        }
    }

    private static void rebuild(Level level, WorldNets nets) {
        nets.networks.clear();
        Set<BlockPos> visited = new HashSet<>();
        for (BlockPos seed : new ArrayList<>(nets.nodes)) {
            if (visited.contains(seed) || !level.isLoaded(seed)) {
                continue;
            }
            Network network = new Network();
            Set<BlockPos> sources = new HashSet<>();
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            queue.add(seed);
            visited.add(seed);
            while (!queue.isEmpty() && network.members.size() < MAX_BLOCKS) {
                BlockPos pos = queue.poll();
                network.members.add(pos);
                BlockEntity tile = level.getBlockEntity(pos);
                if (tile instanceof IShaftConsumer) {
                    network.consumers.add(pos);
                }
                BlockPos source = sourceOf(tile);
                if (source != null && sources.add(source)) {
                    network.sources.add(source);
                }
                for (BlockPos next : neighbours(level, pos, tile)) {
                    if (visited.add(next)) {
                        queue.add(next);
                    }
                }
            }
            if (!network.consumers.isEmpty() || !network.sources.isEmpty() || network.members.size() > 1) {
                nets.networks.add(network);
            }
        }
    }

    /** The block whose rotation this is: a source itself, or the controller behind a shaft hatch. */
    @Nullable
    private static BlockPos sourceOf(@Nullable BlockEntity tile) {
        if (tile instanceof IShaftSource) {
            return tile.getBlockPos();
        }
        if (tile instanceof TilePort && ((TilePort) tile).hatch() == Hatch.SHAFT) {
            BlockEntity controller = ((TilePort) tile).getController();
            return controller instanceof IShaftSource ? controller.getBlockPos() : null;
        }
        return null;
    }

    private static List<BlockPos> neighbours(Level level, BlockPos pos, @Nullable BlockEntity tile) {
        List<BlockPos> found = new ArrayList<>(6);
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (level.isLoaded(next) && couples(level, pos, side) && couples(level, next, side.getOpposite())) {
                found.add(next);
            }
        }
        if (tile instanceof TileShaft) {
            BlockPos partner = ((TileShaft) tile).getLink();
            if (partner != null && level.isLoaded(partner)) {
                BlockEntity other = level.getBlockEntity(partner);
                if (other instanceof TileShaft && pos.equals(((TileShaft) other).getLink())) {
                    found.add(partner);
                }
            }
        }
        return found;
    }

    /** Whether rotation passes through this side of the block at {@code pos}. */
    public static boolean couples(Level level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof BlockShaft) {
            return state.getValue(BlockShaft.AXIS) == side.getAxis();
        }
        if (state.getBlock() instanceof BlockGearbox) {
            return true;
        }
        BlockEntity tile = level.getBlockEntity(pos);
        return tile instanceof IShaftNode && ((IShaftNode) tile).shaftConnects(side);
    }

    /** For tests: forget every level. */
    public static List<Network> networks(Level level) {
        WorldNets nets = WORLDS.get(level);
        return nets == null ? Collections.emptyList() : nets.networks;
    }
}
