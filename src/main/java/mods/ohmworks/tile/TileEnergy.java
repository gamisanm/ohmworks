package mods.ohmworks.tile;

import mods.ohmworks.Caps;

import mods.ohmworks.ModContent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.ModSettings;
import mods.ohmworks.energy.PowerClass;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;

import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.energy.IEuHandler;
import mods.ohmworks.item.ItemElectric;
import mods.ohmworks.item.ItemUpgrade;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;

/**
 * Shared base of every machine: an energy buffer, an inventory with upgrades, an optional fluid tank,
 * an optional multiblock structure and the active/idle block state.
 */
public abstract class TileEnergy extends BlockEntity implements IEuHandler, Ticking {

    public static final int TANK_SIZE = 8000;
    /** Condition of a new part. */
    public static final int INTEGRITY = 1000;
    /** Winding condition lost per tick under a too high voltage class: a machine breaks in five seconds. */
    private static final int WEAR = 10;
    /** Condition a working part loses per tick of work: a part lasts 100 000 ticks, about 80 minutes of work. */
    public static final double WORK_WEAR = 0.01;
    /** Below this a part is worn: the machine smokes and works worse. */
    public static final int WORN = INTEGRITY / 4;
    private static final Part[] WINDING_ONLY = {Part.WINDING};

    /** The block stays lit this long after work stops, so a starved machine does not flicker every tick. */
    private static final int IDLE_DELAY = 20;
    private static final int EJECT_INTERVAL = 10;

    private final int baseCapacity;
    public final Slots slots;
    /** Fluid tanks; a machine without any has an empty set. */
    public final Tanks tanks;
    @Nullable
    public final MultiblockFrame frame;

    protected int energy;
    /** Condition of each part, indexed by {@link Part}, out of {@link #INTEGRITY}; parts the machine lacks stay full. */
    private final double[] condition = new double[Part.values().length];
    /** 0 for a plain part, 1 for one of a better alloy (wears half as fast, takes speed upgrades better), 2 for plastic (a third). */
    private final int[] grade = new int[Part.values().length];
    private long lastWear = -1;
    private int idleTicks;
    private int age;
    /** How hard the machine sounds it works, as last sent to clients: see {@link #strain()}. */
    private int strain;
    /** On the client: the strain the server last sent, for the pitch of the machine's sound. */
    public int soundStrain;
    /** Block event that carries the strain to clients. */
    public static final int STRAIN_EVENT = 3;
    /** Block event for a part that just broke: a snap on the client. */
    public static final int BREAK_EVENT = 4;

    protected final int age() {
        return age;
    }
    private final int[] upgrades = new int[ItemUpgrade.Type.values().length];

    protected final ItemStackHandler inventory;
    /** What each kind of side shows to hoppers and pipes, indexed by {@link SideMode}. */
    private final IItemHandler[] automation = new IItemHandler[SideMode.values().length];
    /** Indexed by {@link MachineSide}. */
    private final SideMode[] sides = new SideMode[MachineSide.values().length];

    protected TileEnergy(BlockPos pos, BlockState state, int capacity, Slots slots, @Nullable Fluid fluid, @Nullable MultiblockFrame frame) {
        this(pos, state, capacity, slots, Tanks.of(fluid), frame);
    }

    {
        Arrays.fill(condition, INTEGRITY);
    }

    protected TileEnergy(BlockPos pos, BlockState state, int capacity, Slots slots, Tanks tanks, @Nullable MultiblockFrame frame) {
        super(ModContent.typeFor(state), pos, state);
        this.baseCapacity = capacity;
        this.slots = slots;
        this.frame = frame;
        this.tanks = tanks;
        tanks.setListener(() -> {
            setChanged();
            tanksChanged();
        });
        this.inventory = new ItemStackHandler(slots.total()) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                if (slots.isInput(slot)) {
                    return isValidInput(slot, stack);
                }
                if (slots.isOutput(slot)) {
                    return true; // the machine itself inserts here; players and pipes are filtered elsewhere
                }
                if (slots.isCircuit(slot)) {
                    return isValidCircuit(stack);
                }
                return slots.isUpgrade(slot) ? stack.getItem() instanceof ItemUpgrade
                        : stack.getItem() instanceof mods.ohmworks.item.Chargeable;
            }

            @Override
            public int getSlotLimit(int slot) {
                return slots.isInput(slot) || slots.isOutput(slot) ? super.getSlotLimit(slot) : 1;
            }

            @Override
            protected void onContentsChanged(int slot) {
                refreshInventory();
                setChanged();
            }
        };
        for (MachineSide side : MachineSide.values()) {
            sides[side.ordinal()] = defaultMode(side);
        }
        for (SideMode mode : SideMode.values()) {
            automation[mode.ordinal()] = new AutomationHandler(mode);
        }
    }

    /** The modes a side can have, the usual one first. */
    protected SideMode[] modes() {
        return slots.inputs > 0 || tanks.inputs > 0 ? SideMode.values() : new SideMode[] {SideMode.OUTPUT, SideMode.OFF};
    }

    protected SideMode defaultMode(MachineSide side) {
        return modes()[0];
    }

    public final MachineSide relative(Direction side) {
        BlockState state = level.getBlockState(worldPosition);
        return MachineSide.of(side,
                state.getBlock() instanceof BlockMachine ? state.getValue(BlockMachine.FACING) : Direction.NORTH);
    }

    /** For a multiblock this is the mode of the whole side of the cube. */
    public final SideMode getMode(Direction side) {
        return sides[relative(side).ordinal()];
    }

    /** What passes a side in this mode, as a translation key: a generator's "input" side, say, gives no energy. */
    public String sideHint(SideMode mode) {
        String kind = this instanceof TileBattery ? "battery" : this instanceof TileSource ? "source" : "machine";
        return "side_hint.ohmworks." + kind + "." + mode.name().toLowerCase(java.util.Locale.ROOT);
    }

    public final boolean isSideChanged(Direction side) {
        MachineSide relative = relative(side);
        return sides[relative.ordinal()] != defaultMode(relative);
    }

    public final SideMode cycleSide(Direction side) {
        return cycleSide(relative(side), 1);
    }

    /** @param step 1 for the next mode, -1 for the previous one */
    public final SideMode cycleSide(MachineSide side, int step) {
        List<SideMode> modes = Arrays.asList(modes());
        SideMode mode = modes.get(Math.floorMod(modes.indexOf(sides[side.ordinal()]) + step, modes.size()));
        sides[side.ordinal()] = mode;
        setChanged();
        EnergyNet.topologyChanged(level);
        BlockState state = level.getBlockState(worldPosition);
        level.sendBlockUpdated(worldPosition, state, state, 3);
        for (BlockPos outlet : outlets()) { // other mods' pipes may have to connect or let go
            level.updateNeighborsAt(outlet, level.getBlockState(outlet).getBlock());
        }
        return mode;
    }

    /** All sides in one number, two bits each. */
    public final int packSides() {
        int packed = 0;
        for (int i = 0; i < sides.length; i++) {
            packed |= sides[i].ordinal() << 2 * i;
        }
        return packed;
    }

    private void unpackSides(int packed) {
        for (int i = 0; i < sides.length; i++) {
            SideMode mode = SideMode.values()[packed >> 2 * i & 3];
            sides[i] = Arrays.asList(modes()).contains(mode) ? mode : defaultMode(MachineSide.values()[i]);
        }
    }

    /** One server tick. @return whether the machine did any work */
    protected abstract boolean work();

    protected boolean isValidInput(ItemStack stack) {
        return false;
    }

    /** What may go into one input slot; most machines take the same in every slot. */
    protected boolean isValidInput(int slot, ItemStack stack) {
        return isValidInput(stack);
    }

    // ------------------------------------------------------------------ the bar on the left of the window

    /** The value of the bar: stored energy, or heat, or rotation for machines that do not run on EU. */
    public int barValue() {
        return getEnergy();
    }

    public int barMax() {
        return getCapacity();
    }

    /** Translation key for the bar's text, formatted with the value and the maximum. */
    public String barKey() {
        return "gui.ohmworks.energy";
    }

    /** Translation key for the rate line, formatted with the rate. */
    public String rateKey() {
        return "gui.ohmworks.rate";
    }

    // ------------------------------------------------------------------ why it stands still

    /**
     * Why the machine stands still, asked while it is not working. The usual reasons are found here: an unbuilt
     * multiblock, no energy, a full buffer with nothing taking from it, an empty tank for its one fluid. Machines
     * with reasons of their own say them first and come here for the rest.
     */
    public Idle idle() {
        if (frame != null && !frame.isFormed()) {
            return Idle.NOT_FORMED;
        }
        if (neededFluid() != null) {
            return Idle.NEEDS_FLUID;
        }
        if (this instanceof TileSource) {
            return energy >= getCapacity() && getCapacity() > 0 ? Idle.BUFFER_FULL : Idle.NONE;
        }
        return usesEu() && energy <= 0 ? Idle.NO_POWER : Idle.NONE;
    }

    /** The one fluid its input tanks take, when they are all empty and take only that one; else null. */
    @Nullable
    public net.minecraft.world.level.material.Fluid neededFluid() {
        if (tanks.inputs == 0 || !tanks.inputContents().isEmpty()) {
            return null;
        }
        net.minecraft.world.level.material.Fluid found = null;
        for (net.minecraft.world.level.material.Fluid f : net.minecraftforge.registries.ForgeRegistries.FLUIDS.getValues()) {
            if (f != net.minecraft.world.level.material.Fluids.EMPTY && f.isSource(f.defaultFluidState()) && tanks.accepts(f)) {
                if (found != null) {
                    return null;
                }
                found = f;
            }
        }
        return found;
    }

    /** For the window: the reason as its number and, above that, the needed fluid's id plus one. */
    public int idleCode() {
        if (level == null || getBlockState().getValue(BlockMachine.ACTIVE) || isBroken()) {
            return 0;
        }
        Idle why = idle();
        net.minecraft.world.level.material.Fluid fluid = why == Idle.NEEDS_FLUID ? neededFluid() : null;
        return why.ordinal() | (fluid == null ? 0 : Tanks.fluidId(fluid) + 1) << 8;
    }

    /** Whether the machine is on the electric grid at all: shows its voltage class. */
    public boolean usesEu() {
        return true;
    }

    // ------------------------------------------------------------------ lubrication

    public static final int LUBE_CAPACITY = 1000;

    /** How many units of lubricant a mB of this fluid gives: plant oil 1, lube oil 3, anything else 0. */
    public static int lubeFactor(FluidStack stack) {
        if (stack.getFluid().isSame(mods.ohmworks.fluid.ModFluids.plantOil)) {
            return 1;
        }
        return stack.getFluid().isSame(mods.ohmworks.fluid.ModFluids.lubeOil) ? 3 : 0;
    }
    /** Oil used per tick of work, in mB: one bucket lasts 100 000 ticks, the life of a part. */
    public static final double LUBE_USE = 0.01;
    private int lubricant;
    private double lubeCarry;

    public int getLubricant() {
        return lubricant;
    }

    public void setLubricant(int amount) {
        lubricant = Math.max(0, Math.min(LUBE_CAPACITY, amount));
        setChanged();
    }

    /** Machines with a drive take oil; it halves the drive's wear. */
    public boolean takesLubricant() {
        return has(Part.DRIVE);
    }

    /** What players, pipes and cells fill and drain: the tanks, plus the oil reserve of machines with a drive. */
    @Nullable
    public IFluidHandler fluidAccess(@Nullable IFluidHandler tanksView, boolean fill) {
        if (!fill || !takesLubricant()) {
            return tanksView;
        }
        return new LubeHandler(tanksView);
    }

    private class LubeHandler implements IFluidHandler {
        @Nullable
        private final IFluidHandler inner;

        LubeHandler(@Nullable IFluidHandler inner) {
            this.inner = inner;
        }

        /** The oil reserve comes after the machine's own tanks. */
        private int own() {
            return inner == null ? 0 : inner.getTanks();
        }

        @Override
        public int getTanks() {
            return own() + 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            if (tank < own()) {
                return inner.getFluidInTank(tank);
            }
            return lubricant > 0 ? new FluidStack(mods.ohmworks.fluid.ModFluids.plantOil, lubricant) : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank < own() ? inner.getTankCapacity(tank) : LUBE_CAPACITY;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank < own() ? inner.isFluidValid(tank, stack) : lubeFactor(stack) > 0;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            int factor = resource.isEmpty() ? 0 : lubeFactor(resource);
            if (factor > 0) {
                // lube oil lasts three times as long: each mB of it counts for three of plant oil
                int room = Math.min(resource.getAmount(), (LUBE_CAPACITY - lubricant) / factor);
                if (action.execute() && room > 0) {
                    lubricant += room * factor;
                    setChanged();
                }
                return room;
            }
            return inner == null ? 0 : inner.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return inner == null ? FluidStack.EMPTY : inner.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return inner == null ? FluidStack.EMPTY : inner.drain(maxDrain, action);
        }
    }

    // ------------------------------------------------------------------ loaded machines

    /** The machines loaded in each level: towers and dispatchers look through them, as 1.12 did its tile list. */
    private static final java.util.Map<net.minecraft.world.level.Level, java.util.Set<TileEnergy>> LOADED =
            new java.util.WeakHashMap<>();

    /** The machines loaded in that level now. Copy it before changing the level. */
    public static java.util.Collection<TileEnergy> loaded(net.minecraft.world.level.Level level) {
        java.util.Set<TileEnergy> set = LOADED.get(level);
        return set == null ? java.util.Collections.emptySet() : set;
    }

    private void unlist() {
        java.util.Set<TileEnergy> set = LOADED.get(level);
        if (set != null) {
            set.remove(this);
        }
    }

    // ------------------------------------------------------------------ shafts

    @Override
    public void onLoad() {
        super.onLoad();
        LOADED.computeIfAbsent(level, l -> java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>())).add(this);
        if (this instanceof mods.ohmworks.shaft.IShaftNode) {
            mods.ohmworks.shaft.ShaftNet.add(level, worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        unlist();
        if (this instanceof mods.ohmworks.shaft.IShaftNode) {
            mods.ohmworks.shaft.ShaftNet.remove(level, worldPosition);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        unlist();
        if (this instanceof mods.ohmworks.shaft.IShaftNode) {
            mods.ohmworks.shaft.ShaftNet.remove(level, worldPosition);
        }
    }

    protected void inventoryChanged() {}

    private void refreshInventory() {
        Arrays.fill(upgrades, 0);
        for (int slot = slots.firstUpgrade(); slot < slots.firstCharging(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.getItem() instanceof ItemUpgrade) {
                upgrades[((ItemUpgrade) stack.getItem()).type.ordinal()]++;
            }
        }
        inventoryChanged();
    }

    protected final int upgrades(ItemUpgrade.Type type) {
        return upgrades[type.ordinal()];
    }

    public int getEnergy() {
        return energy;
    }

    public int getCapacity() {
        return baseCapacity + ItemUpgrade.EXTRA_CAPACITY * upgrades(ItemUpgrade.Type.CAPACITY);
    }

    /** Current and total progress for the GUI. */
    public int getProgress() {
        return 0;
    }

    public int getProgressMax() {
        return 0;
    }

    /** EU per tick used or produced right now, for the GUI. */
    public double getRate() {
        return 0;
    }

    /** Called when what is in the tanks changes. */
    protected void tanksChanged() {}

    public ItemStackHandler getInventory() {
        return inventory;
    }

    /** The blocks through which this machine touches the outside: itself and its ports. */
    public List<BlockPos> outlets() {
        if (frame == null || frame.getPorts().isEmpty()) {
            return Collections.singletonList(worldPosition);
        }
        List<BlockPos> outlets = new ArrayList<>(frame.getPorts());
        outlets.add(worldPosition);
        return outlets;
    }

    @Override
    public final void tick() {
        if (level.isClientSide) {
            return;
        }
        if (frame != null && age % 20 == 0) {
            frame.validate(level, worldPosition);
        }
        age++;
        int before = energy;
        boolean held = isHeld();
        if (held) {
            whileHeld();
        }
        boolean worked = !held && !isBroken() && (frame == null || frame.isFormed()) && work();
        if (worked) {
            wearFromWork();
            if (frame != null && age % 8 == 0 && level instanceof ServerLevel) {
                for (BlockPos chimney : frame.getChimneys()) {
                    TileScrubber scrubber = TileScrubber.on(level, chimney);
                    if (scrubber != null && scrubber.wash(smoke(), 8)) {
                        continue; // washed: white vapour from the scrubber instead
                    }
                    ((ServerLevel) level).sendParticles(ParticleTypes.LARGE_SMOKE, chimney.getX() + 0.5,
                            chimney.getY() + (scrubber != null ? 2.1 : 1.1), chimney.getZ() + 0.5, 2, 0.15, 0.1, 0.15, 0.02);
                }
            }
        }
        if (worked || energy != before) {
            // Not setChanged(): that would also poke comparators every tick.
            level.blockEntityChanged(worldPosition);
        }
        if (age % EJECT_INTERVAL == 0 && (alwaysEjects() || upgrades(ItemUpgrade.Type.EJECTOR) > 0)) {
            eject();
        }
        idleTicks = worked ? 0 : Math.min(idleTicks + 1, IDLE_DELAY);
        if (age % 20 == 0) {
            int now = worked ? strain() : 0;
            if (now != strain) {
                strain = now;
                level.blockEvent(worldPosition, getBlockState().getBlock(), STRAIN_EVENT, now);
            }
        }
        BlockState state = level.getBlockState(worldPosition);
        if (state.getBlock() instanceof BlockMachine) {
            boolean active = worked || state.getValue(BlockMachine.ACTIVE) && idleTicks < IDLE_DELAY;
            if (state.getValue(BlockMachine.ACTIVE) != active) {
                level.setBlock(worldPosition, state.setValue(BlockMachine.ACTIVE, active), 2);
            }
        }
    }

    /** Whether the machine pushes its products out without an ejector upgrade, as a quarry does. */
    protected boolean alwaysEjects() {
        return false;
    }

    /** Moves finished items, and the output tanks, into neighbours through the sides that allow it. */
    private void eject() {
        for (int tank = tanks.inputs; tank < tanks.size(); tank++) {
            pushFluid(tank);
        }
        List<BlockPos> outlets = outlets();
        for (int slot = slots.inputs; slot < slots.firstUpgrade(); slot++) {
            for (BlockPos outlet : outlets) {
                for (Direction side : Direction.values()) {
                    ItemStack stack = inventory.getStackInSlot(slot);
                    if (stack.isEmpty()) {
                        break;
                    }
                    BlockPos target = outlet.relative(side);
                    if (!itemsOutFrom(outlet, side) || outlets.contains(target) || !level.isLoaded(target)) {
                        continue;
                    }
                    BlockEntity tile = level.getBlockEntity(target);
                    IItemHandler items = tile == null ? null
                            : Caps.get(tile, ForgeCapabilities.ITEM_HANDLER, side.getOpposite());
                    if (items != null) {
                        ItemStack left = ItemHandlerHelper.insertItemStacked(items, stack.copy(), false);
                        if (left.getCount() != stack.getCount()) {
                            inventory.setStackInSlot(slot, left);
                        }
                    }
                }
            }
        }
    }

    /** Energy passes every side that is not switched off, so a side for items never cuts the power. */
    @Override
    public boolean acceptsFrom(Direction side) {
        return getMode(side) != SideMode.OFF;
    }

    @Override
    public boolean emitsTo(Direction side) {
        return false;
    }

    /** Until when the grid this machine hangs on sags: an overloaded substation slows down what it feeds. */
    private long sagUntil;

    public void sag(long until) {
        sagUntil = Math.max(sagUntil, until);
    }

    public long sagUntil() {
        return sagUntil;
    }

    public boolean isSagging() {
        return level != null && level.getGameTime() < sagUntil;
    }

    /** Until when a controller holds this machine still. */
    private long heldUntil;

    /** A controller stops the machine until then; it renews the hold while its rule stays true. */
    public void hold(long until) {
        heldUntil = Math.max(heldUntil, until);
    }

    public boolean isHeld() {
        return level != null && level.getGameTime() < heldUntil;
    }

    /** Each tick a controller holds the machine, instead of its work. */
    protected void whileHeld() {}

    /** The first number of {@link #guiExtra}: 2 held by a controller, 1 the grid sags, 0 neither. */
    public final int statusFlag() {
        return isHeld() ? 2 : isSagging() ? 1 : 0;
    }

    /** Numbers for the machine's window after the tanks; the first says whether the grid sags. */
    public int[] guiExtra() {
        return new int[] {statusFlag()};
    }

    /** A button of this machine's own pressed in its window, {@link #FIRST_BUTTON} and up. @return whether it did anything */
    public boolean guiButton(net.minecraft.world.entity.player.Player player, int id) {
        return false;
    }

    /** Ghost slots of patterns in the machine's window, if it sorts or picks items. */
    @Nullable
    public ItemFilter filter() {
        return null;
    }

    /** Button numbers below this switch the machine's sides. */
    public static final int FIRST_BUTTON = 100;

    /** How many {@link #guiExtra} sends; the same on both sides. */
    public int guiExtraSize() {
        return 1;
    }

    /** The class of a single-block machine; multiblocks take theirs from their energy inputs. */
    protected PowerClass ownClass = PowerClass.I;

    /** The highest voltage class this machine takes. Multiblocks are built for class II. */
    /** The class the machine itself is built for, whatever feeds it; for the handbook. */
    public PowerClass baseClass() {
        return ownClass;
    }

    public PowerClass powerClass() {
        return frame != null ? frame.powerClass() : ownClass;
    }

    /** Whether energy inputs of a multiblock feed this controller; sources take none, except the board. */
    public boolean takesHatchEnergy() {
        return !(this instanceof TileSource);
    }

    /** What the circuit slot takes: programmed circuits, or molds in the caster. */
    protected boolean isValidCircuit(ItemStack stack) {
        return stack.getItem() instanceof mods.ohmworks.item.ItemCircuit;
    }

    @Override
    public int receiveEu(int amount, PowerClass sent) {
        if (sent.above(powerClass())) {
            if (ModSettings.machineWear) {
                overload();
            }
            return 0;
        }
        return isBroken() ? 0 : receiveEu(amount);
    }

    /** What goes up this machine's chimney, for a scrubber on it: an electric charge unless it burns fuel. */
    public TileScrubber.Smoke smoke() {
        return TileScrubber.Smoke.CHARGE;
    }

    /** The parts of this machine, the winding first. */
    public Part[] parts() {
        return WINDING_ONLY;
    }

    public boolean has(Part part) {
        for (Part own : parts()) {
            if (own == part) {
                return true;
            }
        }
        return false;
    }

    /** Out of {@link #INTEGRITY}, rounded up, so a part shows 0 only when it is really gone. */
    public int condition(Part part) {
        return (int) Math.ceil(condition[part.ordinal()]);
    }

    public int grade(Part part) {
        return grade[part.ordinal()];
    }

    public double conditionExact(Part part) {
        return condition[part.ordinal()];
    }

    /** For tests and commands. */
    public void setCondition(Part part, double value) {
        condition[part.ordinal()] = Math.max(0, Math.min(INTEGRITY, value));
        setChanged();
    }

    /** The condition of the most worn part. */
    public int getIntegrity() {
        int least = INTEGRITY;
        for (Part part : parts()) {
            least = Math.min(least, condition(part));
        }
        return least;
    }

    /**
     * How the running machine should sound: 2 strained (the grid sags or a part is worn, so it drones lower),
     * 1 under heavy load (a higher, busier sound), 0 plain.
     */
    protected int strain() {
        if (isSagging()) {
            return 2;
        }
        for (Part part : Part.values()) {
            if (isWorn(part)) {
                return 2;
            }
        }
        return heavyLoad() ? 1 : 0;
    }

    /** Whether the machine works harder than usual, as a batch of several recipes at once. */
    protected boolean heavyLoad() {
        return false;
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == STRAIN_EVENT) {
            soundStrain = param;
            return true;
        }
        if (id == BREAK_EVENT) {
            if (level.isClientSide) {
                mods.ohmworks.client.MachineSounds.snap(worldPosition); // client only: level.isClientSide
            }
            return true;
        }
        return super.triggerEvent(id, param);
    }

    public boolean isBroken() {
        return brokenPart() != null;
    }

    @Nullable
    public Part brokenPart() {
        for (Part part : parts()) {
            if (condition[part.ordinal()] <= 0) {
                return part;
            }
        }
        return null;
    }

    public boolean isWorn(Part part) {
        return has(part) && condition[part.ordinal()] < WORN;
    }

    /**
     * Wear from a tick of work: the working parts wear steadily, and each speed upgrade makes them wear 1.6 times
     * faster and burns the winding as well.
     */
    protected void wearFromWork() {
        double rate = WORK_WEAR * ModSettings.workWear;
        if (rate <= 0) {
            return;
        }
        double plainSpeed = Math.pow(ItemUpgrade.SPEED_COST, upgrades(ItemUpgrade.Type.SPEED));
        boolean worn = false;
        boolean oiled = lubricant > 0 && takesLubricant();
        if (oiled) {
            lubeCarry += LUBE_USE;
            if (lubeCarry >= 1) {
                lubricant = Math.max(0, lubricant - (int) lubeCarry);
                lubeCarry -= (int) lubeCarry;
            }
        }
        for (Part part : parts()) {
            // A better part takes half the extra wear of each speed upgrade, a plastic one a third.
            double speed = 1 + (plainSpeed - 1) / (1 + grade[part.ordinal()]);
            double amount = part == Part.WINDING ? rate * (speed - 1) : rate * speed;
            wear(part, part == Part.DRIVE && oiled ? amount / 2 : amount);
            worn |= isWorn(part);
        }
        if (worn && age % 40 == 0 && level instanceof ServerLevel) {
            ((ServerLevel) level).sendParticles(ParticleTypes.SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 1.05,
                    worldPosition.getZ() + 0.5, 3, 0.2, 0.05, 0.2, 0.01);
        }
    }

    protected final void wear(Part part, double amount) {
        int index = part.ordinal();
        if (amount <= 0 || condition[index] <= 0) {
            return;
        }
        amount /= 1 + grade[index]; // better alloys wear half as fast, plastic a third
        condition[index] = Math.max(0, condition[index] - amount);
        if (condition[index] <= 0) {
            level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1F, 0.6F);
            level.blockEvent(worldPosition, getBlockState().getBlock(), BREAK_EVENT, part.ordinal());
            if (level instanceof ServerLevel) {
                ((ServerLevel) level).sendParticles(ParticleTypes.LARGE_SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 1,
                        worldPosition.getZ() + 0.5, 8, 0.3, 0.2, 0.3, 0.01);
            }
            setChanged();
        }
    }

    /** Damage from overvoltage, at most once per tick however many sources push. */
    void overload() {
        long now = level.getGameTime();
        if (now == lastWear || isBroken()) {
            return;
        }
        lastWear = now;
        wear(Part.WINDING, WEAR);
        setChanged();
        if (level instanceof ServerLevel && now % 10 == 0) {
            ((ServerLevel) level).sendParticles(ParticleTypes.LARGE_SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 1,
                    worldPosition.getZ() + 0.5, 4, 0.3, 0.2, 0.3, 0.01);
        }
    }

    public enum Replace { MISSING, INTACT, REPLACED }

    /** Puts a new plain part in. */
    public Replace replace(Part part) {
        return replace(part, 0);
    }

    /** Puts a new part of this grade in. A new part is needless only if the old one is whole and as good. */
    public Replace replace(Part part, int newGrade) {
        if (!has(part)) {
            return Replace.MISSING;
        }
        if (condition[part.ordinal()] >= INTEGRITY && newGrade <= grade[part.ordinal()]) {
            return Replace.INTACT;
        }
        condition[part.ordinal()] = INTEGRITY;
        grade[part.ordinal()] = newGrade;
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.6F, 1.4F);
        return Replace.REPLACED;
    }

    private final FeView[] feViews = new FeView[7];

    private FeView feView(@Nullable Direction side) {
        int index = side == null ? 6 : side.get3DDataValue();
        if (feViews[index] == null) {
            feViews[index] = new FeView(side);
        }
        return feViews[index];
    }

    /**
     * Forge Energy as other mods see this machine from one side: {@link mods.ohmworks.ModSettings#FE_PER_UNIT} FE to
     * one internal unit. It takes FE where it takes energy from our cables; a source gives FE where it sends.
     */
    private final class FeView implements net.minecraftforge.energy.IEnergyStorage {

        @Nullable
        private final Direction side;

        FeView(@Nullable Direction side) {
            this.side = side;
        }

        @Override
        public int receiveEnergy(int fe, boolean simulate) {
            if (!canReceive()) {
                return 0;
            }
            int units = fe / mods.ohmworks.ModSettings.FE_PER_UNIT;
            int taken = simulate ? Math.max(0, Math.min(units, getCapacity() - energy)) : receiveEu(units);
            return taken * mods.ohmworks.ModSettings.FE_PER_UNIT;
        }

        @Override
        public int extractEnergy(int fe, boolean simulate) {
            if (!canExtract()) {
                return 0;
            }
            int units = Math.min(energy, fe / mods.ohmworks.ModSettings.FE_PER_UNIT);
            if (!simulate && units > 0) {
                energy -= units;
                setChanged();
            }
            return units * mods.ohmworks.ModSettings.FE_PER_UNIT;
        }

        @Override
        public int getEnergyStored() {
            return (int) Math.min(Integer.MAX_VALUE, (long) energy * mods.ohmworks.ModSettings.FE_PER_UNIT);
        }

        @Override
        public int getMaxEnergyStored() {
            return (int) Math.min(Integer.MAX_VALUE, (long) getCapacity() * mods.ohmworks.ModSettings.FE_PER_UNIT);
        }

        @Override
        public boolean canExtract() {
            return TileEnergy.this instanceof TileSource && (side == null || emitsTo(side));
        }

        @Override
        public boolean canReceive() {
            return side == null ? !(TileEnergy.this instanceof TileSource) : acceptsFrom(side);
        }
    }

    @Override
    public int receiveEu(int amount) {
        int accepted = Math.max(0, Math.min(amount, getCapacity() - energy));
        energy += accepted;
        if (accepted > 0) {
            level.blockEntityChanged(worldPosition);
        }
        return accepted;
    }


    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        CompoundTag items = tag.getCompound("Items").copy();
        items.remove("Size"); // the slot count comes from the code, not from the save
        inventory.deserializeNBT(items);
        refreshInventory();
        energy = Math.max(0, Math.min(tag.getInt("Energy"), getCapacity()));
        Arrays.fill(condition, INTEGRITY);
        Arrays.fill(grade, 0);
        CompoundTag grades = tag.getCompound("Grades");
        for (Part part : Part.values()) {
            grade[part.ordinal()] = grades.getInt(part.name);
        }
        if (tag.contains("Parts")) {
            CompoundTag parts = tag.getCompound("Parts");
            for (Part part : Part.values()) {
                if (parts.contains(part.name)) {
                    condition[part.ordinal()] = Math.max(0, Math.min(INTEGRITY, parts.getDouble(part.name)));
                }
            }
        }
        lubricant = tag.getInt("Lubricant");
        if (!tag.contains("Parts") && tag.contains("Integrity")) { // saved before machines had parts
            condition[Part.WINDING.ordinal()] = Math.max(0, Math.min(INTEGRITY, tag.getInt("Integrity")));
        }
        tanks.read(tag);
        if (tag.contains("Sides")) { // absent in worlds saved before sides could be set
            unpackSides(tag.getInt("Sides"));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putInt("Energy", energy);
        CompoundTag parts = new CompoundTag();
        for (Part part : parts()) {
            parts.putDouble(part.name, condition[part.ordinal()]);
        }
        tag.put("Parts", parts);
        CompoundTag grades = new CompoundTag();
        for (Part part : parts()) {
            if (grade[part.ordinal()] > 0) {
                grades.putInt(part.name, grade[part.ordinal()]);
            }
        }
        if (!grades.isEmpty()) {
            tag.put("Grades", grades);
        }
        if (lubricant > 0) {
            tag.putInt("Lubricant", lubricant);
        }
        tag.put("Items", inventory.serializeNBT());
        tag.putInt("Sides", packSides());
        if (tanks.size() > 0) {
            tag.put("Tanks", tanks.write());
        }
        super.saveAdditional(tag);
    }

    /** The client only needs the sides; everything else it shows comes through the open container. */
    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putInt("Sides", packSides());
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        unpackSides(tag.getInt("Sides"));
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection network, ClientboundBlockEntityDataPacket packet) {
        handleUpdateTag(packet.getTag());
        int range = frame == null ? 1 : 3; // cables and pipes around have to be redrawn
        mods.ohmworks.client.ClientHooks.redraw(worldPosition, range);
    }



    @Nullable
    @SuppressWarnings("unchecked")
    public <T> T capability(Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ENERGY) {
            return usesEu() ? (T) feView(side) : null;
        }
        return capabilityFor(capability, side == null ? SideMode.BOTH : getMode(side), side);
    }

    /** What the hatch at this spot offers; a machine whose hatches differ by place overrides it. */
    @Nullable
    public <T> T hatchCapability(Capability<T> capability, Hatch hatch, BlockPos at) {
        return hatchCapability(capability, hatch);
    }

    /** What a hatch of the multiblock offers: each kind only its own part of the machine. */
    @Nullable
    public <T> T hatchCapability(Capability<T> capability, Hatch hatch) {
        switch (hatch) {
            case ITEM_IN:
                return capability == ForgeCapabilities.ITEM_HANDLER && slots.inputs > 0
                        ? (T) (automation[SideMode.INPUT.ordinal()]) : null;
            case ITEM_OUT:
                return capability == ForgeCapabilities.ITEM_HANDLER && slots.outputs > 0
                        ? (T) (automation[SideMode.OUTPUT.ordinal()]) : null;
            case FLUID_IN:
            case FLUID_OUT:
                if (capability != ForgeCapabilities.FLUID_HANDLER) {
                    return null;
                }
                IFluidHandler view = fluidAccess(tanks.view(hatch == Hatch.FLUID_IN, hatch == Hatch.FLUID_OUT), hatch == Hatch.FLUID_IN);
                return view == null ? null : (T) (view);
            default:
                return null;
        }
    }

    /**
     * Pushes an output tank into whatever touches the machine's fluid outputs: the output hatches of a multiblock,
     * or the sides of a single block that allow output. Fast enough for a turbine, which pipes are not.
     */
    protected final void pushFluid(int tank) {
        net.minecraftforge.fluids.capability.templates.FluidTank from = tanks.get(tank);
        List<BlockPos> outlets = outlets();
        for (BlockPos outlet : outlets) {
            boolean own = outlet.equals(worldPosition);
            if (own ? frame != null : !(level.getBlockEntity(outlet) instanceof TilePort
                    && ((TilePort) level.getBlockEntity(outlet)).hatch() == Hatch.FLUID_OUT)) {
                continue;
            }
            for (Direction side : Direction.values()) {
                net.minecraftforge.fluids.FluidStack fluid = from.getFluid();
                if (fluid.isEmpty()) {
                    return;
                }
                BlockPos target = outlet.relative(side);
                if (own && !getMode(side).allowsOutput() || outlets.contains(target) || !level.isLoaded(target)) {
                    continue;
                }
                BlockEntity tile = level.getBlockEntity(target);
                net.minecraftforge.fluids.capability.IFluidHandler handler = tile == null ? null
                        : Caps.get(tile, ForgeCapabilities.FLUID_HANDLER, side.getOpposite());
                int filled = handler != null ? handler.fill(fluid.copy(), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE)
                        : tile != null ? mods.ohmworks.compat.Compat.pushGas(tile, side.getOpposite(), fluid.copy()) : 0;
                if (filled > 0) {
                    from.drain(filled, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                }
            }
        }
    }

    /** Whether energy leaves through this side of an outlet: the controller itself, a port or a hatch. */
    public boolean emitsFrom(BlockPos outlet, Direction side) {
        if (outlet.equals(worldPosition)) {
            return emitsTo(side);
        }
        BlockEntity tile = level.getBlockEntity(outlet);
        return tile instanceof TilePort && ((TilePort) tile).emitsTo(side);
    }

    /** Whether the ejector may push finished items out through this side of an outlet. */
    public boolean itemsOutFrom(BlockPos outlet, Direction side) {
        if (outlet.equals(worldPosition)) {
            return getMode(side).allowsOutput();
        }
        BlockEntity tile = level.getBlockEntity(outlet);
        if (!(tile instanceof TilePort)) {
            return false;
        }
        Hatch hatch = ((TilePort) tile).hatch();
        return hatch == Hatch.ITEM_OUT || hatch == Hatch.PORT && getMode(side).allowsOutput();
    }

    @Nullable
    private <T> T capabilityFor(Capability<T> capability, SideMode mode, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER
                && (slots.inputs > 0 && mode.allowsInput() || slots.outputs > 0 && mode.allowsOutput())) {
            return (T) (automation[mode.ordinal()]);
        }
        if (capability == ForgeCapabilities.FLUID_HANDLER) {
            IFluidHandler view = fluidAccess(tanks.view(mode.allowsInput(), mode.allowsOutput()), mode.allowsInput());
            if (view != null) {
                return (T) (view);
            }
        }
        if (tanks.size() > 0) { // Mekanism gases, when Mekanism is there
            T other = mods.ohmworks.compat.Compat.capability(capability,
                    tanks.view(mode.allowsInput(), mode.allowsOutput()), mode.allowsInput(), mode.allowsOutput());
            if (other != null) {
                return other;
            }
        }
        return super.getCapability(capability, side).orElse(null);
    }

    /** What hoppers and pipes see: insert only into inputs, extract only from outputs. */
    private class AutomationHandler implements IItemHandler {
        private final SideMode mode;

        AutomationHandler(SideMode mode) {
            this.mode = mode;
        }

        @Override
        public int getSlots() {
            return slots.firstUpgrade();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return inventory.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? inventory.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return mode.allowsOutput() && slots.isOutput(slot) ? inventory.extractItem(slot, amount, simulate)
                    : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return inventory.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return mode.allowsInput() && slots.isInput(slot) && isValidInput(slot, stack);
        }
    }

    @Override
    public <T> net.minecraftforge.common.util.LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction face) {
        T value = capability(cap, face);
        return value != null ? net.minecraftforge.common.util.LazyOptional.of(() -> value) : super.getCapability(cap, face);
    }
}
