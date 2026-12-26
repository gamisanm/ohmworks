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
import net.minecraft.init.SoundEvents;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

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

    /** The nets of each world, to ask whether a cable is live. Forgotten with their sources. */
    private static final Map<World, Set<EnergyNet>> NETS = new java.util.WeakHashMap<>();

    /** The class a cable carried in the last few ticks, or null if it is dead. */
    @javax.annotation.Nullable
    public static PowerClass liveClass(World world, BlockPos cable) {
        Set<EnergyNet> nets = NETS.get(world);
        if (nets == null) {
            return null;
        }
        long now = world.getTotalWorldTime();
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
    public static int linkLoss(World world, BlockPos a, BlockPos b, PowerClass sent) {
        double factor = 1;
        if (mods.ohmworks.tile.TileCooler.chills(world, a)) {
            factor *= mods.ohmworks.tile.TileCooler.LINE_FACTOR;
        }
        if (mods.ohmworks.tile.TileCooler.chills(world, b)) {
            factor *= mods.ohmworks.tile.TileCooler.LINE_FACTOR;
        }
        return (int) Math.round(lineLoss(Math.sqrt(a.distanceSq(b)), sent) * factor);
    }

    public static int lineLoss(double length, PowerClass sent) {
        int[] per10 = {50, 20, 5, 2, 1};
        return (int) Math.round(length * per10[sent.ordinal()] / 10);
    }

    public static void topologyChanged(World world) {
        if (!world.isRemote) {
            topologyVersion++;
        }
    }

    /** @return how much of {@code amount} was delivered */
    public int distribute(World world, TileSource source, int amount) {
        if (amount <= 0) {
            return 0;
        }
        long now = world.getTotalWorldTime();
        if (builtVersion != topologyVersion || now >= rebuildAt || now < rebuildAt - REFRESH_TICKS) {
            NETS.computeIfAbsent(world, w -> java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>())).add(this);
            rebuild(world, source);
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
            left -= give(world, node, (left + count - i - 1) / (count - i), sent);
        }
        // Whatever full receivers refused is offered to the others.
        for (int i = 0; i < count && left > 0; i++) {
            left -= give(world, receivers.get((next + i) % count), left, sent);
        }
        if (left < amount) {
            lastCarried = now;
            lastClass = sent;
        }
        return amount - left;
    }

    /** Tells everything this net feeds that the grid sags until then. */
    public void sag(World world, long until) {
        for (Node node : receivers) {
            if (!world.isBlockLoaded(node.pos)) {
                continue;
            }
            TileEntity tile = world.getTileEntity(node.pos);
            if (tile instanceof mods.ohmworks.tile.TilePort) {
                tile = ((mods.ohmworks.tile.TilePort) tile).getController();
            }
            if (tile instanceof mods.ohmworks.tile.TileEnergy) {
                ((mods.ohmworks.tile.TileEnergy) tile).sag(until);
            }
        }
    }

    /** @return what the source spends: the energy delivered plus what the cables lost on the way */
    private static int give(World world, Node node, int amount, PowerClass sent) {
        int offer = Math.min(amount, node.limit - node.sent);
        if (offer <= 0 || !world.isBlockLoaded(node.pos)) {
            return 0;
        }
        if (node.weakest != null && sent.above(node.weakestClass)) {
            if (ModSettings.cablesBurn) {
                burn(world, node.weakest);
            }
            return 0;
        }
        TileEntity tile = world.getTileEntity(node.pos);
        if (!(tile instanceof IEuHandler)) {
            return 0;
        }
        int loss = ModSettings.cableLoss ? node.loss : 0;
        double exactLost = offer * loss / 1000.0 + node.lostCarry;
        int lost = Math.min(offer, (int) exactLost);
        int accepted = ((IEuHandler) tile).receiveEu(offer - lost, sent);
        if (accepted <= 0) {
            return 0;
        }
        // Losses are only paid on energy that actually went through.
        int paidLoss = accepted == offer - lost ? lost : (int) Math.round((double) lost * accepted / (offer - lost));
        node.lostCarry = accepted == offer - lost ? exactLost - lost : node.lostCarry;
        node.sent += accepted + paidLoss;
        return accepted + paidLoss;
    }

    /** A cable that carried a class too high for it: gone in a puff of smoke. */
    private static void burn(World world, BlockPos pos) {
        if (!(world.getBlockState(pos).getBlock() instanceof BlockCable)) {
            return;
        }
        world.setBlockToAir(pos);
        world.playSound(null, pos, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, 1F, 1.2F);
        if (world instanceof WorldServer) {
            ((WorldServer) world).spawnParticle(EnumParticleTypes.SMOKE_LARGE, pos.getX() + 0.5, pos.getY() + 0.5,
                    pos.getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.02);
        }
        topologyChanged(world);
    }

    /** Visits cables widest route first, so every receiver is found through the best cable available. */
    private void rebuild(World world, TileSource source) {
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
        Node start = new Node(source.getPos(), Integer.MAX_VALUE, null, PowerClass.V, 0);
        for (BlockPos outlet : source.outlets()) {
            for (EnumFacing side : EnumFacing.VALUES) {
                if (source.emitsFrom(outlet, side)) {
                    visit(world, outlet.offset(side), side, start, 0, best, found, queue);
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
            for (EnumFacing side : EnumFacing.VALUES) {
                visit(world, cable.pos.offset(side), side, cable, 0, best, found, queue);
            }
            // A pylon also reaches along its wires.
            TileEntity tile = world.getTileEntity(cable.pos);
            if (tile instanceof mods.ohmworks.line.TilePylon) {
                for (BlockPos far : ((mods.ohmworks.line.TilePylon) tile).getLinks()) {
                    if (world.isBlockLoaded(far)
                            && world.getBlockState(far).getBlock() instanceof mods.ohmworks.line.BlockPylon) {
                        visit(world, far, EnumFacing.UP, cable,
                                linkLoss(world, cable.pos, far, source.outputClass()), best, found, queue);
                    }
                }
            }
        }
        cables = new HashSet<>(best.keySet());
        building = null;
    }

    private void visit(World world, BlockPos pos, EnumFacing travel, Node from, int lineLoss,
                       Map<BlockPos, Integer> best, Set<BlockPos> found, PriorityQueue<Node> queue) {
        if (!world.isBlockLoaded(pos)) {
            return;
        }
        net.minecraft.block.Block block = world.getBlockState(pos).getBlock();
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
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof mods.ohmworks.tile.TilePort && ((mods.ohmworks.tile.TilePort) tile).getController() == building) {
            return; // a board does not feed itself through its own input
        }
        if (tile instanceof IEuHandler && ((IEuHandler) tile).acceptsFrom(travel.getOpposite()) && found.add(pos)) {
            receivers.add(new Node(pos, from.limit, from.weakest, from.weakestClass, from.loss));
        }
    }
}
