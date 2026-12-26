package mods.ohmworks.tile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import mods.ohmworks.ModSettings;
import mods.ohmworks.energy.PowerClass;
import mods.ohmworks.fluid.ModFluids;
import mods.ohmworks.guide.FormedTrigger;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * The resonance tower: sends energy through the air. It must first be charged with {@link #START} EU at class V, which
 * only a power plant can give; then it resonates. While it resonates it feeds every machine within
 * {@link ModSettings#towerRange} blocks without a cable, at the machine's own class, and every resonance receiver,
 * in this dimension or another. Each EU sent costs a little more: a tenth more nearby, a quarter more to another
 * dimension. It keeps its coils cold with liquid nitrogen. Without nitrogen or energy the field collapses, the winding
 * takes a jolt, and the tower must be charged again from {@link #START}.
 */
public class TileTower extends TileEnergy {

    public static final int CAPACITY = 250_000_000, START = 100_000_000;
    public static final int UPKEEP = 1024, NITROGEN_PER_TICK = 5;
    public static final double LOSS_NEAR = 0.10, LOSS_FAR = 0.25;
    private static final int RESCAN = 20, SMOOTH_TICKS = 20;
    private static final Part[] PARTS = {Part.WINDING};
    /** Towers that resonate now, in any dimension. */
    private static final Set<TileTower> ACTIVE = Collections.newSetFromMap(new WeakHashMap<>());

    private boolean resonating;
    /** While it resonates the tower keeps its own chunk loaded: receivers far away still need it. */
    @Nullable
    private net.minecraftforge.common.ForgeChunkManager.Ticket ticket;
    private final List<TileEnergy> fed = new ArrayList<>();
    private int sentThisTick, receiversThisTick, receivers;
    /** What the client knows, for drawing the arcs: where they strike, and whether one goes up to receivers. */
    private List<BlockPos> arcs = new ArrayList<>();
    private boolean clientResonating, clientReceivers;
    private long syncedHash;
    public static final int MAX_ARCS = 48;
    /** Towers that resonate at once form one network and even out their charge, this much per tick at most. */
    public static final int SHARE_RATE = 8192;
    /** A gap smaller than this share of the capacity is left alone, so the towers do not trade back and forth. */
    public static final double SHARE_GAP = 0.01;
    /** How far apart two towers may stand for the arc between them to be drawn. */
    public static final int LINK_ARC_RANGE = 160;
    private int linked;
    @Nullable
    private BlockPos linkTop;
    @Nullable
    private BlockPos clientLink;
    private double averageSent;

    public TileTower() {
        super(CAPACITY, new Slots(0, 0, 0, 0), new Tanks(1, 0, f -> f == ModFluids.liquidNitrogen),
                new MultiblockFrame(Pattern.resonanceTower()));
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    public boolean isResonating() {
        return resonating;
    }

    public int getFed() {
        return fed.size();
    }

    public int getReceivers() {
        return receivers;
    }

    /** It wears only when its field collapses. */
    @Override
    protected void wearFromWork() {}

    private boolean cold() {
        return tanks.get(0).getFluidAmount() >= NITROGEN_PER_TICK;
    }

    @Override
    protected boolean work() {
        receivers = receiversThisTick;
        receiversThisTick = 0;
        averageSent += (sentThisTick - averageSent) / SMOOTH_TICKS;
        sentThisTick = 0;
        if (!resonating) {
            ACTIVE.remove(this);
            if (energy >= START && cold() && powerClass() == PowerClass.V) {
                resonating = true;
                hold();
                sync();
                world.playSound(null, pos, SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.BLOCKS, 1.5F, 1.2F);
                grant(world, new ResourceLocation(mods.ohmworks.Tags.MOD_ID, "resonance"), pos, ModSettings.towerRange);
                markDirty();
            }
            return false;
        }
        if (!cold() || energy < UPKEEP || powerClass() != PowerClass.V) {
            collapse();
            return false;
        }
        ACTIVE.add(this);
        if (ticket == null) {
            hold(); // after a reload
        }
        tanks.get(0).drainInternal(NITROGEN_PER_TICK, true);
        energy -= UPKEEP;
        if (age() % RESCAN == 0) {
            rescan();
            share();
            sync();
        }
        for (TileEnergy machine : fed) {
            if (machine.isInvalid() || machine.isBroken()) {
                continue;
            }
            int give = Math.min(machine.getCapacity() - machine.getEnergy(), machine.powerClass().limit);
            give = Math.min(give, (int) (energy / (1 + LOSS_NEAR)));
            if (give <= 0) {
                continue;
            }
            int got = machine.receiveEu(give);
            energy -= (int) Math.ceil(got * (1 + LOSS_NEAR));
            sentThisTick += got;
        }
        effects();
        return true;
    }

    /** Every machine on the grid within range, but no sources: they make energy, they do not take it. */
    private void rescan() {
        fed.clear();
        int range = ModSettings.towerRange;
        for (TileEntity tile : world.loadedTileEntityList) {
            if (!(tile instanceof TileEnergy) || tile instanceof TileSource || tile instanceof TileTower
                    || !((TileEnergy) tile).usesEu()) {
                continue;
            }
            if (covers(tile.getPos()) && nearestTo(tile.getPos()) == this) {
                fed.add((TileEnergy) tile);
            }
        }
    }

    private boolean covers(BlockPos at) {
        double dx = at.getX() - pos.getX(), dz = at.getZ() - pos.getZ();
        int range = ModSettings.towerRange;
        return dx * dx + dz * dz <= (double) range * range;
    }

    private double distanceSq(BlockPos at) {
        double dx = at.getX() - pos.getX(), dz = at.getZ() - pos.getZ();
        return dx * dx + dz * dz;
    }

    /** Where fields overlap, a machine is fed by the nearest tower only, so no machine is fed twice. */
    private TileTower nearestTo(BlockPos at) {
        TileTower best = this;
        for (TileTower other : ACTIVE) {
            if (other == this || other.world != world || other.isInvalid() || !other.resonating || !other.covers(at)) {
                continue;
            }
            double d = other.distanceSq(at), b = best.distanceSq(at);
            if (d < b || d == b && other.pos.toLong() < best.pos.toLong()) {
                best = other;
            }
        }
        return best;
    }

    /**
     * The resonance network: every tower that resonates, in any dimension. A tower draws from the fullest one in it
     * when that one holds clearly more, paying the same loss as a receiver would; so one big power plant can keep
     * several towers going.
     */
    private void share() {
        linked = 0;
        linkTop = null;
        TileTower fullest = null;
        for (TileTower other : ACTIVE) {
            if (other == this || other.isInvalid() || !other.resonating) {
                continue;
            }
            linked++;
            if (fullest == null || other.energy > fullest.energy) {
                fullest = other;
            }
        }
        if (linked > 0) {
            grant(world, new ResourceLocation(mods.ohmworks.Tags.MOD_ID, "resonance_network"), pos, ModSettings.towerRange);
        }
        if (fullest == null || !ModSettings.towerNetwork) {
            return;
        }
        long gap = (long) fullest.energy - energy;
        if (gap < CAPACITY * SHARE_GAP) {
            return;
        }
        boolean same = fullest.world == world;
        double loss = same ? LOSS_NEAR : LOSS_FAR;
        long amount = Math.min(Math.min(gap / 2, (long) SHARE_RATE * RESCAN), (long) getCapacity() - energy);
        long cost = (long) Math.ceil(amount * (1 + loss));
        if (amount <= 0 || fullest.energy - cost < START / 2) {
            return; // never pull a tower down towards a collapse
        }
        fullest.energy -= (int) cost;
        energy += (int) amount;
        fullest.world.markChunkDirty(fullest.pos, fullest);
        world.markChunkDirty(pos, this);
        if (same && fullest.pos.distanceSq(pos) <= (double) LINK_ARC_RANGE * LINK_ARC_RANGE) {
            linkTop = fullest.top();
        }
    }

    /** Whether this tower is the one that feeds that machine. */
    public boolean feeds(TileEntity machine) {
        return fed.contains(machine);
    }

    public int getLinked() {
        return linked;
    }

    private void hold() {
        if (ticket != null || !ModSettings.towerChunkLoading) {
            return;
        }
        ticket = net.minecraftforge.common.ForgeChunkManager.requestTicket(mods.ohmworks.Ohmworks.instance, world,
                net.minecraftforge.common.ForgeChunkManager.Type.NORMAL);
        if (ticket != null) {
            ticket.getModData().setLong("Tower", pos.toLong());
            net.minecraftforge.common.ForgeChunkManager.forceChunk(ticket, new net.minecraft.util.math.ChunkPos(pos));
        }
    }

    private void letGo() {
        if (ticket != null) {
            net.minecraftforge.common.ForgeChunkManager.releaseTicket(ticket);
            ticket = null;
        }
    }

    /** After a world loads: tickets of towers still standing are taken back, the rest are let go. */
    public static void reclaim(List<net.minecraftforge.common.ForgeChunkManager.Ticket> tickets, World world) {
        for (net.minecraftforge.common.ForgeChunkManager.Ticket t : tickets) {
            BlockPos at = BlockPos.fromLong(t.getModData().getLong("Tower"));
            TileEntity tile = world.getTileEntity(at);
            if (tile instanceof TileTower && ((TileTower) tile).resonating && ((TileTower) tile).ticket == null) {
                ((TileTower) tile).ticket = t;
                net.minecraftforge.common.ForgeChunkManager.forceChunk(t, new net.minecraft.util.math.ChunkPos(at));
            } else {
                net.minecraftforge.common.ForgeChunkManager.releaseTicket(t);
            }
        }
    }

    /** Tells the clients what to draw, when it changed. */
    private void sync() {
        long hash = resonating ? 1 : 0;
        hash = hash * 31 + (receivers > 0 ? 1 : 0);
        hash = hash * 31 + (linkTop == null ? 0 : linkTop.toLong());
        for (int i = 0; i < Math.min(MAX_ARCS, fed.size()); i++) {
            hash = hash * 31 + fed.get(i).getPos().toLong();
        }
        if (hash != syncedHash) {
            syncedHash = hash;
            net.minecraft.block.state.IBlockState state = world.getBlockState(pos);
            world.notifyBlockUpdate(pos, state, state, 2);
        }
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        NBTTagCompound tag = super.getUpdateTag();
        tag.setBoolean("Res", resonating);
        tag.setBoolean("Recv", receivers > 0);
        int count = Math.min(MAX_ARCS, fed.size());
        int[] targets = new int[3 * count]; // offsets from the tower
        for (int i = 0; i < count; i++) {
            BlockPos at = fed.get(i).getPos();
            targets[3 * i] = at.getX() - pos.getX();
            targets[3 * i + 1] = at.getY() - pos.getY();
            targets[3 * i + 2] = at.getZ() - pos.getZ();
        }
        tag.setIntArray("Arcs", targets);
        if (linkTop != null) {
            tag.setIntArray("Link", new int[] {linkTop.getX() - pos.getX(), linkTop.getY() - pos.getY(), linkTop.getZ() - pos.getZ()});
        }
        return tag;
    }

    @Override
    public void handleUpdateTag(NBTTagCompound tag) {
        super.handleUpdateTag(tag);
        clientResonating = tag.getBoolean("Res");
        clientReceivers = tag.getBoolean("Recv");
        List<BlockPos> list = new ArrayList<>();
        int[] targets = tag.getIntArray("Arcs");
        for (int i = 0; i + 2 < targets.length; i += 3) {
            list.add(pos.add(targets[i], targets[i + 1], targets[i + 2]));
        }
        arcs = list;
        int[] link = tag.getIntArray("Link");
        clientLink = link.length == 3 ? pos.add(link[0], link[1], link[2]) : null;
    }

    /** Client side: the top of the tower this one draws from, if it is near enough to see the arc. */
    @Nullable
    public BlockPos getLink() {
        return clientLink;
    }

    /** Client side: where the arcs strike. */
    public List<BlockPos> getArcs() {
        return arcs;
    }

    public boolean showsResonance() {
        return clientResonating;
    }

    public boolean showsReceivers() {
        return clientReceivers;
    }

    /** Client side: the resonator on top, where the arcs start. */
    public BlockPos arcSource() {
        return top();
    }

    @Override
    public net.minecraft.util.math.AxisAlignedBB getRenderBoundingBox() {
        return INFINITE_EXTENT_AABB;
    }

    /** The arcs need blending of their own, so the tower is not drawn in the fast batch. */
    @Override
    public boolean hasFastRenderer() {
        return false;
    }

    @Override
    public double getMaxRenderDistanceSquared() {
        return 160 * 160;
    }

    private void collapse() {
        resonating = false;
        letGo();
        ACTIVE.remove(this);
        fed.clear();
        linkTop = null;
        linked = 0;
        if (ModSettings.machineWear) {
            wear(Part.WINDING, 150); // the jolt of a collapsing field
        }
        world.playSound(null, pos, SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.BLOCKS, 1F, 0.6F);
        sync();
        if (world instanceof WorldServer) {
            ((WorldServer) world).spawnParticle(EnumParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 9, pos.getZ() + 2.5,
                    40, 1, 3, 1, 0.05);
        }
        markDirty();
    }

    /** The top of the tower: the resonator, nine blocks above the controller and two behind it. */
    private BlockPos top() {
        for (Pattern.Entry entry : frame.pattern.place(pos, world.getBlockState(pos))) {
            if (entry.kind == 'E') {
                return entry.pos;
            }
        }
        return pos.up(9);
    }

    private void effects() {
        if (!(world instanceof WorldServer)) {
            return;
        }
        BlockPos top = top();
        if (age() % 10 == 0) {
            ((WorldServer) world).spawnParticle(EnumParticleTypes.END_ROD, top.getX() + 0.5, top.getY() + 1, top.getZ() + 0.5,
                    6, 0.6, 0.6, 0.6, 0.06);
        }
        if (age() % 80 == 0) {
            world.playSound(null, top, SoundEvents.BLOCK_PORTAL_AMBIENT, SoundCategory.BLOCKS, 0.5F, 1.6F);
        }
        if (ModSettings.towerLightning && age() % 600 == 0) {
            world.addWeatherEffect(new EntityLightningBolt(world, top.getX() + 0.5, top.getY() + 1, top.getZ() + 0.5, true));
        }
    }

    /** Energy through the air to a receiver; it pays the loss on top. */
    public int sendFar(int amount, boolean otherDimension) {
        if (!resonating || isInvalid()) {
            return 0;
        }
        receiversThisTick++;
        double loss = otherDimension ? LOSS_FAR : LOSS_NEAR;
        int give = Math.min(amount, (int) ((energy - UPKEEP) / (1 + loss)));
        if (give <= 0) {
            return 0;
        }
        energy -= (int) Math.ceil(give * (1 + loss));
        sentThisTick += give;
        return give;
    }

    /** The tower that should feed a receiver: the fullest in its own dimension, else the fullest anywhere. */
    @Nullable
    public static TileTower forReceiver(World world, BlockPos at) {
        TileTower best = null;
        double bestScore = Double.MAX_VALUE;
        for (TileTower tower : ACTIVE) {
            if (tower.isInvalid() || !tower.resonating) {
                continue;
            }
            boolean same = tower.world == world;
            double score = same ? -tower.energy : CAPACITY - (double) tower.energy; // own dimension first
            if (score < bestScore) {
                best = tower;
                bestScore = score;
            }
        }
        return best;
    }

    /** An advancement for the players near a spot. */
    static void grant(World world, ResourceLocation what, BlockPos at, int range) {
        for (EntityPlayerMP player : world.getEntitiesWithinAABB(EntityPlayerMP.class, new AxisAlignedBB(at).grow(range))) {
            FormedTrigger.INSTANCE.trigger(player, what);
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        ACTIVE.remove(this);
        letGo();
    }

    @Override
    public void onChunkUnload() {
        super.onChunkUnload();
        ACTIVE.remove(this);
    }

    @Override
    public double getRate() {
        return averageSent;
    }

    @Override
    public String rateKey() {
        return "gui.ohmworks.tower_rate";
    }

    @Override
    public int guiExtraSize() {
        return 5;
    }

    @Override
    public int[] guiExtra() {
        return new int[] {statusFlag(), resonating ? 1 : 0, fed.size(), receivers, linked};
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        resonating = tag.getBoolean("Resonating");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setBoolean("Resonating", resonating);
        return super.writeToNBT(tag);
    }
}
