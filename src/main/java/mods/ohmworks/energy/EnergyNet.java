package mods.ohmworks.energy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

import mods.ohmworks.ModSettings;
import mods.ohmworks.block.BlockCable;
import mods.ohmworks.tile.TileSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;

/**
 * Delivers energy from one source to everything reachable over cables. The list of receivers is cached
 * and rebuilt only when a cable or machine changes, or periodically to notice chunks being (un)loaded.
 *
 * <p>The weakest cable on the best route limits how much one source can send to one receiver per tick.
 */
public final class EnergyNet {

    private static final int MAX_CABLES = 4096;
    private static final int REFRESH_TICKS = 40;

    /** Server thread only. Bumped each time a cable or machine is placed or removed. */
    private static int topologyVersion;

    private final List<Node> receivers = new ArrayList<>();
    /** Every cable this source reaches, and when and at what class it last carried energy: bare ones shock. */
    private Set<BlockPos> cables = new HashSet<>();
    private long lastCarried = -100;
    private PowerClass lastClass = PowerClass.I;
    private TileSource building;

    /** The nets of each level, to ask whether a cable is live. Forgotten with their sources. */
    private static final Map<Level, Set<EnergyNet>> NETS = new java.util.WeakHashMap<>();

    /** The class a cable carried in the last few ticks, or null if it is dead. */
    @javax.annotation.Nullable
    public static PowerClass liveClass(Level level, BlockPos cable) {
        Set<EnergyNet> nets = NETS.get(level);
        if (nets == null) {
            return null;
        }
        long now = level.getGameTime();
        PowerClass highest = null;
        for (EnergyNet net : nets) {
            if (now - net.lastCarried <= 5 && net.cables.contains(cable)
                    && (highest == null || net.lastClass.above(highest))) {
                highest = net.lastClass;
            }
        }
        return highest;
    }
    private int builtVersion = -1;
    private long rebuildAt;
    private int next;

    private static final class Node {
        final BlockPos pos;
        /** EU per tick the narrowest cable on the route lets through. */
        final int limit;
        /** The cable of the lowest class on the route, burnt first by a too high class; null without cables. */
        final BlockPos weakest;
        final PowerClass weakestClass;
        /** Share of the energy lost on the way, in thousandths. */
        final int loss;
        int sent;
        /** Fractions of an EU lost on the way, carried over so small flows lose their share too. */
        double lostCarry;
        /** A block of another mod that takes Forge Energy. */
        boolean fe;
        Direction feSide;

        Node(BlockPos pos, int limit, BlockPos weakest, PowerClass weakestClass, int loss) {
            this.pos = pos;
            this.limit = limit;
            this.weakest = weakest;
            this.weakestClass = weakestClass;
            this.loss = loss;
        }
    }

    /** Loss along a power line, in thousandths for a span of this length: the higher the class, the less is lost. */
    /** The loss on the wire between two pylons: a cryo cooler at either end halves it. */
    public static int linkLoss(Level level, BlockPos a, BlockPos b, PowerClass sent) {
        double factor = 1;
        if (mods.ohmworks.tile.TileCooler.chills(level, a)) {
            factor *= mods.ohmworks.tile.TileCooler.LINE_FACTOR;
        }
        if (mods.ohmworks.tile.TileCooler.chills(level, b)) {
            factor *= mods.ohmworks.tile.TileCooler.LINE_FACTOR;
        }
        return (int) Math.round(lineLoss(Math.sqrt(a.distSqr(b)), sent) * factor);
    }

    public static int lineLoss(double length, PowerClass sent) {
        int[] per10 = {50, 20, 5, 2, 1};
        return (int) Math.round(length * per10[sent.ordinal()] / 10);
    }

    public static void topologyChanged(Level level) {
        if (!level.isClientSide) {
            topologyVersion++;
        }
    }

    /** @return how much of {@code amount} was delivered */
    public int distribute(Level level, TileSource source, int amount) {
        if (amount <= 0) {
            return 0;
        }
        long now = level.getGameTime();
        if (builtVersion != topologyVersion || now >= rebuildAt || now < rebuildAt - REFRESH_TICKS) {
            NETS.computeIfAbsent(level, w -> java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>())).add(this);
            rebuild(level, source);
            builtVersion = topologyVersion;
            rebuildAt = now + REFRESH_TICKS;
        }
        int count = receivers.size();
        if (count == 0) {
            return 0;
        }
        // Even split; a different receiver goes first each tick so rounding does not favour anyone.
        next = (next + 1) % count;
        PowerClass sent = source.outputClass();
        int left = amount;
        for (int i = 0; i < count; i++) {
            Node node = receivers.get((next + i) % count);
            node.sent = 0;
            left -= give(level, node, (left + count - i - 1) / (count - i), sent);
        }
        // Whatever full receivers refused is offered to the others.
        for (int i = 0; i < count && left > 0; i++) {
            left -= give(level, receivers.get((next + i) % count), left, sent);
        }
        if (left < amount) {
            lastCarried = now;
            lastClass = sent;
        }
        return amount - left;
    }

    /** Tells everything this net feeds that the grid sags until then. */
    public void sag(Level level, long until) {
        // A charged capacitor bank on this grid catches the sag.
        for (Node node : receivers) {
            if (!level.isLoaded(node.pos)) {
                continue;
            }
            BlockEntity tile = level.getBlockEntity(node.pos);
            if (tile instanceof mods.ohmworks.tile.TilePort) {
                tile = ((mods.ohmworks.tile.TilePort) tile).getController();
            }
            if (tile instanceof mods.ohmworks.tile.TileCapacitorBank bank && bank.steady()) {
                return;
            }
        }
        for (Node node : receivers) {
            if (!level.isLoaded(node.pos)) {
                continue;
            }
            BlockEntity tile = level.getBlockEntity(node.pos);
            if (tile instanceof mods.ohmworks.tile.TilePort) {
                tile = ((mods.ohmworks.tile.TilePort) tile).getController();
            }
            if (tile instanceof mods.ohmworks.tile.TileEnergy) {
                ((mods.ohmworks.tile.TileEnergy) tile).sag(until);
            }
        }
    }

    /** @return what the source spends: the energy delivered plus what the cables lost on the way */
    private static int give(Level level, Node node, int amount, PowerClass sent) {
        int offer = Math.min(amount, node.limit - node.sent);
        if (offer <= 0 || !level.isLoaded(node.pos)) {
            return 0;
        }
        if (node.weakest != null && sent.above(node.weakestClass)) {
            if (ModSettings.cablesBurn) {
                burn(level, node.weakest);
            }
            return 0;
        }
        BlockEntity tile = level.getBlockEntity(node.pos);
        if (!(tile instanceof IEuHandler) && !node.fe || tile == null) {
            return 0;
        }
        int loss = ModSettings.cableLoss ? node.loss : 0;
        double exactLost = offer * loss / 1000.0 + node.lostCarry;
        int lost = Math.min(offer, (int) exactLost);
        int accepted = node.fe ? receiveFe(tile, node.feSide, offer - lost)
                : ((IEuHandler) tile).receiveEu(offer - lost, sent);
        if (accepted <= 0) {
            return 0;
        }
        // Losses are only paid on energy that actually went through.
        int paidLoss = accepted == offer - lost ? lost : (int) Math.round((double) lost * accepted / (offer - lost));
        node.lostCarry = accepted == offer - lost ? exactLost - lost : node.lostCarry;
        node.sent += accepted + paidLoss;
        return accepted + paidLoss;
    }

    /** Units given to a block of another mod as Forge Energy; returns the units it took. */
    private static int receiveFe(BlockEntity tile, Direction side, int units) {
        net.minecraftforge.energy.IEnergyStorage fe = tile.getCapability(
                net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, side).orElse(null);
        if (fe == null || units <= 0) {
            return 0;
        }
        long offered = Math.min(Integer.MAX_VALUE, (long) units * ModSettings.FE_PER_UNIT);
        return fe.receiveEnergy((int) offered, false) / ModSettings.FE_PER_UNIT;
    }

    /** A cable that carried a class too high for it: gone in a puff of smoke. */
    private static void burn(Level level, BlockPos pos) {
        if (!(level.getBlockState(pos).getBlock() instanceof BlockCable)) {
            return;
        }
        level.removeBlock(pos, false);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1F, 1.2F);
        if (level instanceof ServerLevel) {
            ((ServerLevel) level).sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.5,
                    pos.getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.02);
        }
        topologyChanged(level);
    }

    /** Visits cables widest route first, so every receiver is found through the best cable available. */
    private void rebuild(Level level, TileSource source) {
        receivers.clear();
        building = source;
        Map<BlockPos, Integer> best = new HashMap<>();
        Set<BlockPos> found = new HashSet<>();
        // Widest route first; of equally wide ones, the one that loses least.
        PriorityQueue<Node> queue = new PriorityQueue<>((a, b) -> a.limit != b.limit
                ? Integer.compare(b.limit, a.limit) : Integer.compare(a.loss, b.loss));
        for (BlockPos outlet : source.outlets()) {
            found.add(outlet);
        }
        Node start = new Node(source.getBlockPos(), Integer.MAX_VALUE, null, PowerClass.V, 0);
        for (BlockPos outlet : source.outlets()) {
            for (Direction side : Direction.values()) {
                if (source.emitsFrom(outlet, side)) {
                    visit(level, outlet.relative(side), side, start, 0, best, found, queue);
                }
            }
        }
        int visited = 0;
        while (!queue.isEmpty() && visited < MAX_CABLES) {
            Node cable = queue.poll();
            if (best.get(cable.pos) != cable.limit) {
                continue; // a better route was found meanwhile
            }
            visited++;
            for (Direction side : Direction.values()) {
                visit(level, cable.pos.relative(side), side, cable, 0, best, found, queue);
            }
            // A pylon also reaches along its wires.
            BlockEntity tile = level.getBlockEntity(cable.pos);
            if (tile instanceof mods.ohmworks.line.TilePylon) {
                for (BlockPos far : ((mods.ohmworks.line.TilePylon) tile).getLinks()) {
                    if (level.isLoaded(far)
                            && level.getBlockState(far).getBlock() instanceof mods.ohmworks.line.BlockPylon) {
                        visit(level, far, Direction.UP, cable,
                                linkLoss(level, cable.pos, far, source.outputClass()), best, found, queue);
                    }
                }
            }
        }
        cables = new HashSet<>(best.keySet());
        building = null;
    }

    private void visit(Level level, BlockPos pos, Direction travel, Node from, int lineLoss,
                       Map<BlockPos, Integer> best, Set<BlockPos> found, PriorityQueue<Node> queue) {
        if (!level.isLoaded(pos)) {
            return;
        }
        net.minecraft.world.level.block.Block block = level.getBlockState(pos).getBlock();
        boolean pylon = block instanceof mods.ohmworks.line.BlockPylon || block instanceof mods.ohmworks.line.BlockMast;
        if (block instanceof BlockCable || pylon) {
            int limit = pylon ? mods.ohmworks.line.BlockPylon.LIMIT : ((BlockCable) block).limit;
            PowerClass carries = pylon ? mods.ohmworks.line.BlockPylon.CLASS : ((BlockCable) block).powerClass;
            int loss = (pylon ? 0 : ((BlockCable) block).loss) + lineLoss;
            int through = Math.min(from.limit, limit);
            if (through > best.getOrDefault(pos, 0)) {
                best.put(pos, through);
                boolean weaker = from.weakest == null || from.weakestClass.above(carries);
                queue.add(new Node(pos, through, weaker ? pos : from.weakest,
                        weaker ? carries : from.weakestClass, Math.min(1000, from.loss + loss)));
            }
            return;
        }
        BlockEntity tile = level.getBlockEntity(pos);
        if (tile instanceof mods.ohmworks.tile.TilePort && ((mods.ohmworks.tile.TilePort) tile).getController() == building) {
            return; // a board does not feed itself through its own input
        }
        if (tile instanceof IEuHandler && ((IEuHandler) tile).acceptsFrom(travel.getOpposite()) && found.add(pos)) {
            receivers.add(new Node(pos, from.limit, from.weakest, from.weakestClass, from.loss));
        } else if (tile != null && !(tile instanceof IEuHandler) && !found.contains(pos)) {
            net.minecraftforge.energy.IEnergyStorage fe = tile.getCapability(
                    net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, travel.getOpposite()).orElse(null);
            if (fe != null && fe.canReceive()) {
                found.add(pos);
                Node node = new Node(pos, from.limit, from.weakest, from.weakestClass, from.loss);
                node.fe = true;
                node.feSide = travel.getOpposite();
                receivers.add(node);
            }
        }
    }
}
