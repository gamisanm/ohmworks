package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import mods.ohmworks.Ohmworks;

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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;

/**
 * The resonance tower: sends energy through the air. It must first be charged with {@link #START} EU at class V, which
 * only a power plant can give; then it resonates. While it resonates it feeds every machine within
 * {@link ModSettings#towerRange} blocks without a cable, at the machine's own class, and every resonance receiver,
 * in this dimension or another. Each EU sent costs a little more: a tenth more nearby, a quarter more to another
 * dimension. It keeps its coils cold with liquid nitrogen, or a fifth as much liquid helium. Without coolant or energy the field collapses, the winding
 * takes a jolt, and the tower must be charged again from {@link #START}.
 */
public class TileTower extends TileEnergy {

    public static final int CAPACITY = 250_000_000, START = 100_000_000;
    public static final int UPKEEP = 1024, NITROGEN_PER_TICK = 5, HELIUM_PER_TICK = 1;
    public static final double LOSS_NEAR = 0.10, LOSS_FAR = 0.25;
    private static final int RESCAN = 20, SMOOTH_TICKS = 20;
    private static final Part[] PARTS = {Part.WINDING};
    /** Towers that resonate now, in any dimension. */
    private static final Set<TileTower> ACTIVE = Collections.newSetFromMap(new WeakHashMap<>());

    private boolean resonating;
    /** While it resonates the tower keeps its own chunk loaded: receivers far away still need it. */
    private boolean held;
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

    public TileTower(BlockPos pos, BlockState state) {
        super(pos, state, CAPACITY, new Slots(0, 0, 0, 0), new Tanks(1, 0, f -> f == ModFluids.liquidNitrogen || f == ModFluids.liquidHelium),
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

    /** Liquid helium is five times colder to the coils than nitrogen: a fifth as much keeps them cold. */
    private int coolantPerTick() {
        return tanks.get(0).getFluid().getFluid() == ModFluids.liquidHelium ? HELIUM_PER_TICK : NITROGEN_PER_TICK;
    }

    /** An empty tank asks for nitrogen, the coolant most players have first. */
    @Override
    public net.minecraft.world.level.material.Fluid neededFluid() {
        return tanks.get(0).isEmpty() ? ModFluids.liquidNitrogen : null;
    }

    private boolean cold() {
        return tanks.get(0).getFluidAmount() >= coolantPerTick();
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
                level.playSound(null, worldPosition, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 1.5F, 1.2F);
                grant(level, new ResourceLocation(mods.ohmworks.Ohmworks.MOD_ID, "resonance"), worldPosition, ModSettings.towerRange);
                setChanged();
            }
            return false;
        }
        if (!cold() || energy < UPKEEP || powerClass() != PowerClass.V) {
            collapse();
            return false;
        }
        ACTIVE.add(this);
        if (!held) {
            hold(); // after a reload
        }
        tanks.get(0).drain(coolantPerTick(), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        energy -= UPKEEP;
        if (age() % RESCAN == 0) {
            rescan();
            share();
            sync();
        }
        for (TileEnergy machine : fed) {
            if (machine.isRemoved() || machine.isBroken()) {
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
        for (TileEnergy tile : new ArrayList<>(TileEnergy.loaded(level))) {
            if (!(tile instanceof TileEnergy) || tile instanceof TileSource || tile instanceof TileTower
                    || !((TileEnergy) tile).usesEu()) {
                continue;
            }
            if (covers(tile.getBlockPos()) && nearestTo(tile.getBlockPos()) == this) {
                fed.add((TileEnergy) tile);
            }
        }
    }

    private boolean covers(BlockPos at) {
        double dx = at.getX() - worldPosition.getX(), dz = at.getZ() - worldPosition.getZ();
        int range = ModSettings.towerRange;
        return dx * dx + dz * dz <= (double) range * range;
    }

    private double flatDistanceSq(BlockPos at) {
        double dx = at.getX() - worldPosition.getX(), dz = at.getZ() - worldPosition.getZ();
        return dx * dx + dz * dz;
    }

    /** Where fields overlap, a machine is fed by the nearest tower only, so no machine is fed twice. */
    private TileTower nearestTo(BlockPos at) {
        TileTower best = this;
        for (TileTower other : ACTIVE) {
            if (other == this || other.level != level || other.isRemoved() || !other.resonating || !other.covers(at)) {
                continue;
            }
            double d = other.flatDistanceSq(at), b = best.flatDistanceSq(at);
            if (d < b || d == b && other.worldPosition.asLong() < best.worldPosition.asLong()) {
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
            if (other == this || other.isRemoved() || !other.resonating) {
                continue;
            }
            linked++;
            if (fullest == null || other.energy > fullest.energy) {
                fullest = other;
            }
        }
        if (linked > 0) {
            grant(level, new ResourceLocation(mods.ohmworks.Ohmworks.MOD_ID, "resonance_network"), worldPosition, ModSettings.towerRange);
        }
        if (fullest == null || !ModSettings.towerNetwork) {
            return;
        }
        long gap = (long) fullest.energy - energy;
        if (gap < CAPACITY * SHARE_GAP) {
            return;
        }
        boolean same = fullest.level == level;
        double loss = same ? LOSS_NEAR : LOSS_FAR;
        long amount = Math.min(Math.min(gap / 2, (long) SHARE_RATE * RESCAN), (long) getCapacity() - energy);
        long cost = (long) Math.ceil(amount * (1 + loss));
        if (amount <= 0 || fullest.energy - cost < START / 2) {
            return; // never pull a tower down towards a collapse
        }
        fullest.energy -= (int) cost;
        energy += (int) amount;
        fullest.setChanged();
        level.blockEntityChanged(worldPosition);
        if (same && fullest.worldPosition.distSqr(worldPosition) <= (double) LINK_ARC_RANGE * LINK_ARC_RANGE) {
            linkTop = fullest.top();
        }
    }

    /** Whether this tower is the one that feeds that machine. */
    public boolean feeds(BlockEntity machine) {
        return fed.contains(machine);
    }

    public int getLinked() {
        return linked;
    }

    private void hold() {
        if (held || !ModSettings.towerChunkLoading || !(level instanceof ServerLevel server)) {
            return;
        }
        held = force(server, worldPosition, true);
    }

    private void letGo() {
        if (held && level instanceof ServerLevel server) {
            force(server, worldPosition, false);
        }
        held = false;
    }

    private static boolean force(ServerLevel level, BlockPos at, boolean add) {
        net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(at);
        return net.minecraftforge.common.world.ForgeChunkManager.forceChunk(level, mods.ohmworks.Ohmworks.MOD_ID, at,
                chunk.x, chunk.z, add, true);
    }

    /**
     * After a level loads: chunks the towers held stay held while the tower stands and resonates (it lets go itself
     * when it stops); those of towers that are gone are let go. Registered in the mod's setup.
     */
    public static void validate(ServerLevel level, net.minecraftforge.common.world.ForgeChunkManager.TicketHelper tickets) {
        for (BlockPos owner : new ArrayList<>(tickets.getBlockTickets().keySet())) {
            if (!(level.getBlockEntity(owner) instanceof TileTower)) {
                tickets.removeAllTickets(owner);
            }
        }
    }

    /** Tells the clients what to draw, when it changed. */
    private void sync() {
        long hash = resonating ? 1 : 0;
        hash = hash * 31 + (receivers > 0 ? 1 : 0);
        hash = hash * 31 + (linkTop == null ? 0 : linkTop.asLong());
        for (int i = 0; i < Math.min(MAX_ARCS, fed.size()); i++) {
            hash = hash * 31 + fed.get(i).getBlockPos().asLong();
        }
        if (hash != syncedHash) {
            syncedHash = hash;
            net.minecraft.world.level.block.state.BlockState state = level.getBlockState(worldPosition);
            level.sendBlockUpdated(worldPosition, state, state, 2);
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putBoolean("Res", resonating);
        tag.putBoolean("Recv", receivers > 0);
        int count = Math.min(MAX_ARCS, fed.size());
        int[] targets = new int[3 * count]; // offsets from the tower
        for (int i = 0; i < count; i++) {
            BlockPos at = fed.get(i).getBlockPos();
            targets[3 * i] = at.getX() - worldPosition.getX();
            targets[3 * i + 1] = at.getY() - worldPosition.getY();
            targets[3 * i + 2] = at.getZ() - worldPosition.getZ();
        }
        tag.putIntArray("Arcs", targets);
        if (linkTop != null) {
            tag.putIntArray("Link", new int[] {linkTop.getX() - worldPosition.getX(), linkTop.getY() - worldPosition.getY(), linkTop.getZ() - worldPosition.getZ()});
        }
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        super.handleUpdateTag(tag);
        clientResonating = tag.getBoolean("Res");
        clientReceivers = tag.getBoolean("Recv");
        List<BlockPos> list = new ArrayList<>();
        int[] targets = tag.getIntArray("Arcs");
        for (int i = 0; i + 2 < targets.length; i += 3) {
            list.add(worldPosition.offset(targets[i], targets[i + 1], targets[i + 2]));
        }
        arcs = list;
        int[] link = tag.getIntArray("Link");
        clientLink = link.length == 3 ? worldPosition.offset(link[0], link[1], link[2]) : null;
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
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        return INFINITE_EXTENT_AABB;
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
        level.playSound(null, worldPosition, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 1F, 0.6F);
        sync();
        if (level instanceof ServerLevel) {
            ((ServerLevel) level).sendParticles(ParticleTypes.CLOUD, worldPosition.getX() + 0.5, worldPosition.getY() + 9, worldPosition.getZ() + 2.5,
                    40, 1, 3, 1, 0.05);
        }
        setChanged();
    }

    /** The top of the tower: the resonator, nine blocks above the controller and two behind it. */
    private BlockPos top() {
        BlockState state = level.getBlockState(worldPosition);
        if (!state.hasProperty(mods.ohmworks.block.BlockMachine.FACING)) {
            // The controller is already gone (broken while resonating) but the renderer still asks for a frame.
            return worldPosition.above(9);
        }
        for (Pattern.Entry entry : frame.pattern.place(worldPosition, state)) {
            if (entry.kind == 'E') {
                return entry.pos;
            }
        }
        return worldPosition.above(9);
    }

    private void effects() {
        if (!(level instanceof ServerLevel)) {
            return;
        }
        BlockPos top = top();
        if (age() % 10 == 0) {
            ((ServerLevel) level).sendParticles(ParticleTypes.END_ROD, top.getX() + 0.5, top.getY() + 1, top.getZ() + 0.5,
                    6, 0.6, 0.6, 0.6, 0.06);
        }
        if (age() % 80 == 0) {
            level.playSound(null, top, SoundEvents.PORTAL_AMBIENT, SoundSource.BLOCKS, 0.5F, 1.6F);
        }
        if (ModSettings.towerLightning && age() % 600 == 0) {
            net.minecraft.world.entity.LightningBolt bolt = net.minecraft.world.entity.EntityType.LIGHTNING_BOLT.create(level);
            if (bolt != null) {
                bolt.moveTo(top.getX() + 0.5, top.getY() + 1, top.getZ() + 0.5);
                bolt.setVisualOnly(true);
                level.addFreshEntity(bolt);
            }
        }
    }

    /** Energy through the air to a receiver; it pays the loss on top. */
    public int sendFar(int amount, boolean otherDimension) {
        if (!resonating || isRemoved()) {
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
    public static TileTower forReceiver(Level level, BlockPos at) {
        TileTower best = null;
        double bestScore = Double.MAX_VALUE;
        for (TileTower tower : ACTIVE) {
            if (tower.isRemoved() || !tower.resonating) {
                continue;
            }
            boolean same = tower.level == level;
            double score = same ? -tower.energy : CAPACITY - (double) tower.energy; // own dimension first
            if (score < bestScore) {
                best = tower;
                bestScore = score;
            }
        }
        return best;
    }

    /** An advancement for the players near a spot. */
    static void grant(Level level, ResourceLocation what, BlockPos at, int range) {
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, new AABB(at).inflate(range))) {
            FormedTrigger.INSTANCE.trigger(player, what);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        ACTIVE.remove(this);
        letGo();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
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
    public void load(CompoundTag tag) {
        super.load(tag);
        resonating = tag.getBoolean("Resonating");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putBoolean("Resonating", resonating);
        super.saveAdditional(tag);
    }
}
