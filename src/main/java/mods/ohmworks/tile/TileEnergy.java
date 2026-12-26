package mods.ohmworks.tile;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.ModSettings;
import mods.ohmworks.energy.PowerClass;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.WorldServer;

import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.energy.IEuHandler;
import mods.ohmworks.item.ItemElectric;
import mods.ohmworks.item.ItemUpgrade;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;

/**
 * Shared base of every machine: an energy buffer, an inventory with upgrades, an optional fluid tank,
 * an optional multiblock structure and the active/idle block state.
 */
public abstract class TileEnergy extends TileEntity implements IEuHandler, ITickable {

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

    protected final int age() {
        return age;
    }
    private final int[] upgrades = new int[ItemUpgrade.Type.values().length];

    protected final ItemStackHandler inventory;
    /** What each kind of side shows to hoppers and pipes, indexed by {@link SideMode}. */
    private final IItemHandler[] automation = new IItemHandler[SideMode.values().length];
    /** Indexed by {@link MachineSide}. */
    private final SideMode[] sides = new SideMode[MachineSide.values().length];

    protected TileEnergy(int capacity, Slots slots, @Nullable Fluid fluid, @Nullable MultiblockFrame frame) {
        this(capacity, slots, Tanks.of(fluid), frame);
    }

    {
        Arrays.fill(condition, INTEGRITY);
    }

    protected TileEnergy(int capacity, Slots slots, Tanks tanks, @Nullable MultiblockFrame frame) {
        this.baseCapacity = capacity;
        this.slots = slots;
        this.frame = frame;
        this.tanks = tanks;
        tanks.setListener(() -> {
            markDirty();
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
                markDirty();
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

    public final MachineSide relative(EnumFacing side) {
        IBlockState state = world.getBlockState(pos);
        return MachineSide.of(side,
                state.getBlock() instanceof BlockMachine ? state.getValue(BlockMachine.FACING) : EnumFacing.NORTH);
    }

    /** For a multiblock this is the mode of the whole side of the cube. */
    public final SideMode getMode(EnumFacing side) {
        return sides[relative(side).ordinal()];
    }

    /** What passes a side in this mode, as a translation key: a generator's "input" side, say, gives no energy. */
    public String sideHint(SideMode mode) {
        String kind = this instanceof TileBattery ? "battery" : this instanceof TileSource ? "source" : "machine";
        return "side_hint.ohmworks." + kind + "." + mode.name().toLowerCase(java.util.Locale.ROOT);
    }

    public final boolean isSideChanged(EnumFacing side) {
        MachineSide relative = relative(side);
        return sides[relative.ordinal()] != defaultMode(relative);
    }

    public final SideMode cycleSide(EnumFacing side) {
        return cycleSide(relative(side), 1);
    }

    /** @param step 1 for the next mode, -1 for the previous one */
    public final SideMode cycleSide(MachineSide side, int step) {
        List<SideMode> modes = Arrays.asList(modes());
        SideMode mode = modes.get(Math.floorMod(modes.indexOf(sides[side.ordinal()]) + step, modes.size()));
        sides[side.ordinal()] = mode;
        markDirty();
        EnergyNet.topologyChanged(world);
        IBlockState state = world.getBlockState(pos);
        world.notifyBlockUpdate(pos, state, state, 3);
        for (BlockPos outlet : outlets()) { // other mods' pipes may have to connect or let go
            world.notifyNeighborsOfStateChange(outlet, world.getBlockState(outlet).getBlock(), false);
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

    /** Whether the machine is on the electric grid at all: shows its voltage class. */
    public boolean usesEu() {
        return true;
    }

    // ------------------------------------------------------------------ lubrication

    public static final int LUBE_CAPACITY = 1000;
    /** Oil used per tick of work, in mB: one bucket lasts 100 000 ticks, the life of a part. */
    public static final double LUBE_USE = 0.01;
    private int lubricant;
    private double lubeCarry;

    public int getLubricant() {
        return lubricant;
    }

    public void setLubricant(int amount) {
        lubricant = Math.max(0, Math.min(LUBE_CAPACITY, amount));
        markDirty();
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

        @Override
        public net.minecraftforge.fluids.capability.IFluidTankProperties[] getTankProperties() {
            net.minecraftforge.fluids.capability.IFluidTankProperties[] own = inner == null
                    ? new net.minecraftforge.fluids.capability.IFluidTankProperties[0] : inner.getTankProperties();
            net.minecraftforge.fluids.capability.IFluidTankProperties[] all = Arrays.copyOf(own, own.length + 1);
            all[own.length] = new net.minecraftforge.fluids.capability.FluidTankProperties(
                    lubricant > 0 ? new net.minecraftforge.fluids.FluidStack(mods.ohmworks.fluid.ModFluids.plantOil, lubricant) : null,
                    LUBE_CAPACITY, true, false);
            return all;
        }

        @Override
        public int fill(net.minecraftforge.fluids.FluidStack resource, boolean doFill) {
            if (resource != null && resource.getFluid() == mods.ohmworks.fluid.ModFluids.plantOil) {
                int room = Math.min(resource.amount, LUBE_CAPACITY - lubricant);
                if (doFill && room > 0) {
                    lubricant += room;
                    markDirty();
                }
                return room;
            }
            return inner == null ? 0 : inner.fill(resource, doFill);
        }

        @Nullable
        @Override
        public net.minecraftforge.fluids.FluidStack drain(net.minecraftforge.fluids.FluidStack resource, boolean doDrain) {
            return inner == null ? null : inner.drain(resource, doDrain);
        }

        @Nullable
        @Override
        public net.minecraftforge.fluids.FluidStack drain(int maxDrain, boolean doDrain) {
            return inner == null ? null : inner.drain(maxDrain, doDrain);
        }
    }

    // ------------------------------------------------------------------ shafts

    @Override
    public void onLoad() {
        if (this instanceof mods.ohmworks.shaft.IShaftNode) {
            mods.ohmworks.shaft.ShaftNet.add(world, pos);
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (this instanceof mods.ohmworks.shaft.IShaftNode) {
            mods.ohmworks.shaft.ShaftNet.remove(world, pos);
        }
    }

    @Override
    public void onChunkUnload() {
        if (this instanceof mods.ohmworks.shaft.IShaftNode) {
            mods.ohmworks.shaft.ShaftNet.remove(world, pos);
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
            return Collections.singletonList(pos);
        }
        List<BlockPos> outlets = new ArrayList<>(frame.getPorts());
        outlets.add(pos);
        return outlets;
    }

    @Override
    public final void update() {
        if (world.isRemote) {
            return;
        }
        if (frame != null && age % 20 == 0) {
            frame.validate(world, pos);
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
            if (frame != null && age % 8 == 0 && world instanceof WorldServer) {
                for (BlockPos chimney : frame.getChimneys()) {
                    TileScrubber scrubber = TileScrubber.on(world, chimney);
                    if (scrubber != null && scrubber.wash(smoke(), 8)) {
                        continue; // washed: white vapour from the scrubber instead
                    }
                    ((WorldServer) world).spawnParticle(EnumParticleTypes.SMOKE_LARGE, chimney.getX() + 0.5,
                            chimney.getY() + (scrubber != null ? 2.1 : 1.1), chimney.getZ() + 0.5, 2, 0.15, 0.1, 0.15, 0.02);
                }
            }
        }
        if (worked || energy != before) {
            // Not markDirty(): that would also poke comparators every tick.
            world.markChunkDirty(pos, this);
        }
        if (age % EJECT_INTERVAL == 0 && (alwaysEjects() || upgrades(ItemUpgrade.Type.EJECTOR) > 0)) {
            eject();
        }
        idleTicks = worked ? 0 : Math.min(idleTicks + 1, IDLE_DELAY);
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() instanceof BlockMachine) {
            boolean active = worked || state.getValue(BlockMachine.ACTIVE) && idleTicks < IDLE_DELAY;
            if (state.getValue(BlockMachine.ACTIVE) != active) {
                world.setBlockState(pos, state.withProperty(BlockMachine.ACTIVE, active), 2);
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
                for (EnumFacing side : EnumFacing.VALUES) {
                    ItemStack stack = inventory.getStackInSlot(slot);
                    if (stack.isEmpty()) {
                        break;
                    }
                    BlockPos target = outlet.offset(side);
                    if (!itemsOutFrom(outlet, side) || outlets.contains(target) || !world.isBlockLoaded(target)) {
                        continue;
                    }
                    TileEntity tile = world.getTileEntity(target);
                    IItemHandler items = tile == null ? null
                            : tile.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, side.getOpposite());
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
    public boolean acceptsFrom(EnumFacing side) {
        return getMode(side) != SideMode.OFF;
    }

    @Override
    public boolean emitsTo(EnumFacing side) {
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
        return world != null && world.getTotalWorldTime() < sagUntil;
    }

    /** Until when a controller holds this machine still. */
    private long heldUntil;

    /** A controller stops the machine until then; it renews the hold while its rule stays true. */
    public void hold(long until) {
        heldUntil = Math.max(heldUntil, until);
    }

    public boolean isHeld() {
        return world != null && world.getTotalWorldTime() < heldUntil;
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
    public boolean guiButton(net.minecraft.entity.player.EntityPlayer player, int id) {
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
        markDirty();
    }

    /** The condition of the most worn part. */
    public int getIntegrity() {
        int least = INTEGRITY;
        for (Part part : parts()) {
            least = Math.min(least, condition(part));
        }
        return least;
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
        if (worn && age % 40 == 0 && world instanceof WorldServer) {
            ((WorldServer) world).spawnParticle(EnumParticleTypes.SMOKE_NORMAL, pos.getX() + 0.5, pos.getY() + 1.05,
                    pos.getZ() + 0.5, 3, 0.2, 0.05, 0.2, 0.01);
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
            world.playSound(null, pos, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, 1F, 0.6F);
            if (world instanceof WorldServer) {
                ((WorldServer) world).spawnParticle(EnumParticleTypes.SMOKE_LARGE, pos.getX() + 0.5, pos.getY() + 1,
                        pos.getZ() + 0.5, 8, 0.3, 0.2, 0.3, 0.01);
            }
            markDirty();
        }
    }

    /** Damage from overvoltage, at most once per tick however many sources push. */
    void overload() {
        long now = world.getTotalWorldTime();
        if (now == lastWear || isBroken()) {
            return;
        }
        lastWear = now;
        wear(Part.WINDING, WEAR);
        markDirty();
        if (world instanceof WorldServer && now % 10 == 0) {
            ((WorldServer) world).spawnParticle(EnumParticleTypes.SMOKE_LARGE, pos.getX() + 0.5, pos.getY() + 1,
                    pos.getZ() + 0.5, 4, 0.3, 0.2, 0.3, 0.01);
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
        markDirty();
        world.playSound(null, pos, SoundEvents.BLOCK_ANVIL_USE, SoundCategory.BLOCKS, 0.6F, 1.4F);
        return Replace.REPLACED;
    }

    @Override
    public int receiveEu(int amount) {
        int accepted = Math.max(0, Math.min(amount, getCapacity() - energy));
        energy += accepted;
        if (accepted > 0) {
            world.markChunkDirty(pos, this);
        }
        return accepted;
    }

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        NBTTagCompound items = tag.getCompoundTag("Items").copy();
        items.removeTag("Size"); // the slot count comes from the code, not from the save
        inventory.deserializeNBT(items);
        refreshInventory();
        energy = Math.max(0, Math.min(tag.getInteger("Energy"), getCapacity()));
        Arrays.fill(condition, INTEGRITY);
        Arrays.fill(grade, 0);
        NBTTagCompound grades = tag.getCompoundTag("Grades");
        for (Part part : Part.values()) {
            grade[part.ordinal()] = grades.getInteger(part.name);
        }
        if (tag.hasKey("Parts")) {
            NBTTagCompound parts = tag.getCompoundTag("Parts");
            for (Part part : Part.values()) {
                if (parts.hasKey(part.name)) {
                    condition[part.ordinal()] = Math.max(0, Math.min(INTEGRITY, parts.getDouble(part.name)));
                }
            }
        }
        lubricant = tag.getInteger("Lubricant");
        if (!tag.hasKey("Parts") && tag.hasKey("Integrity")) { // saved before machines had parts
            condition[Part.WINDING.ordinal()] = Math.max(0, Math.min(INTEGRITY, tag.getInteger("Integrity")));
        }
        tanks.read(tag);
        if (tag.hasKey("Sides")) { // absent in worlds saved before sides could be set
            unpackSides(tag.getInteger("Sides"));
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setInteger("Energy", energy);
        NBTTagCompound parts = new NBTTagCompound();
        for (Part part : parts()) {
            parts.setDouble(part.name, condition[part.ordinal()]);
        }
        tag.setTag("Parts", parts);
        NBTTagCompound grades = new NBTTagCompound();
        for (Part part : parts()) {
            if (grade[part.ordinal()] > 0) {
                grades.setInteger(part.name, grade[part.ordinal()]);
            }
        }
        if (!grades.isEmpty()) {
            tag.setTag("Grades", grades);
        }
        if (lubricant > 0) {
            tag.setInteger("Lubricant", lubricant);
        }
        tag.setTag("Items", inventory.serializeNBT());
        tag.setInteger("Sides", packSides());
        if (tanks.size() > 0) {
            tag.setTag("Tanks", tanks.write());
        }
        return super.writeToNBT(tag);
    }

    /** The client only needs the sides; everything else it shows comes through the open container. */
    @Override
    public NBTTagCompound getUpdateTag() {
        NBTTagCompound tag = super.getUpdateTag();
        tag.setInteger("Sides", packSides());
        return tag;
    }

    @Override
    public void handleUpdateTag(NBTTagCompound tag) {
        unpackSides(tag.getInteger("Sides"));
    }

    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(pos, 0, getUpdateTag());
    }

    @Override
    public void onDataPacket(NetworkManager network, SPacketUpdateTileEntity packet) {
        handleUpdateTag(packet.getNbtCompound());
        int range = frame == null ? 1 : 3; // cables and pipes around have to be redrawn
        world.markBlockRangeForRenderUpdate(pos.add(-range, -range, -range), pos.add(range, range, range));
    }

    @Override
    public boolean hasFastRenderer() {
        return true;
    }

    @Override
    public boolean hasCapability(Capability<?> capability, @Nullable EnumFacing side) {
        return getCapability(capability, side) != null;
    }

    @Nullable
    @Override
    public <T> T getCapability(Capability<T> capability, @Nullable EnumFacing side) {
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
                return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY && slots.inputs > 0
                        ? CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(automation[SideMode.INPUT.ordinal()]) : null;
            case ITEM_OUT:
                return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY && slots.outputs > 0
                        ? CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(automation[SideMode.OUTPUT.ordinal()]) : null;
            case FLUID_IN:
            case FLUID_OUT:
                if (capability != CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY) {
                    return null;
                }
                IFluidHandler view = fluidAccess(tanks.view(hatch == Hatch.FLUID_IN, hatch == Hatch.FLUID_OUT), hatch == Hatch.FLUID_IN);
                return view == null ? null : CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY.cast(view);
            default:
                return null;
        }
    }

    /**
     * Pushes an output tank into whatever touches the machine's fluid outputs: the output hatches of a multiblock,
     * or the sides of a single block that allow output. Fast enough for a turbine, which pipes are not.
     */
    protected final void pushFluid(int tank) {
        net.minecraftforge.fluids.FluidTank from = tanks.get(tank);
        List<BlockPos> outlets = outlets();
        for (BlockPos outlet : outlets) {
            boolean own = outlet.equals(pos);
            if (own ? frame != null : !(world.getTileEntity(outlet) instanceof TilePort
                    && ((TilePort) world.getTileEntity(outlet)).hatch() == Hatch.FLUID_OUT)) {
                continue;
            }
            for (EnumFacing side : EnumFacing.VALUES) {
                net.minecraftforge.fluids.FluidStack fluid = from.getFluid();
                if (fluid == null || fluid.amount <= 0) {
                    return;
                }
                BlockPos target = outlet.offset(side);
                if (own && !getMode(side).allowsOutput() || outlets.contains(target) || !world.isBlockLoaded(target)) {
                    continue;
                }
                TileEntity tile = world.getTileEntity(target);
                net.minecraftforge.fluids.capability.IFluidHandler handler = tile == null ? null
                        : tile.getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, side.getOpposite());
                int filled = handler != null ? handler.fill(fluid.copy(), true)
                        : tile != null ? mods.ohmworks.compat.Compat.pushGas(tile, side.getOpposite(), fluid.copy()) : 0;
                if (filled > 0) {
                    from.drainInternal(filled, true);
                }
            }
        }
    }

    /** Whether energy leaves through this side of an outlet: the controller itself, a port or a hatch. */
    public boolean emitsFrom(BlockPos outlet, EnumFacing side) {
        if (outlet.equals(pos)) {
            return emitsTo(side);
        }
        TileEntity tile = world.getTileEntity(outlet);
        return tile instanceof TilePort && ((TilePort) tile).emitsTo(side);
    }

    /** Whether the ejector may push finished items out through this side of an outlet. */
    public boolean itemsOutFrom(BlockPos outlet, EnumFacing side) {
        if (outlet.equals(pos)) {
            return getMode(side).allowsOutput();
        }
        TileEntity tile = world.getTileEntity(outlet);
        if (!(tile instanceof TilePort)) {
            return false;
        }
        Hatch hatch = ((TilePort) tile).hatch();
        return hatch == Hatch.ITEM_OUT || hatch == Hatch.PORT && getMode(side).allowsOutput();
    }

    @Nullable
    private <T> T capabilityFor(Capability<T> capability, SideMode mode, @Nullable EnumFacing side) {
        if (capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY
                && (slots.inputs > 0 && mode.allowsInput() || slots.outputs > 0 && mode.allowsOutput())) {
            return CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(automation[mode.ordinal()]);
        }
        if (capability == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY) {
            IFluidHandler view = fluidAccess(tanks.view(mode.allowsInput(), mode.allowsOutput()), mode.allowsInput());
            if (view != null) {
                return CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY.cast(view);
            }
        }
        if (tanks.size() > 0) { // Mekanism gases, when Mekanism is there
            T other = mods.ohmworks.compat.Compat.capability(capability,
                    tanks.view(mode.allowsInput(), mode.allowsOutput()), mode.allowsInput(), mode.allowsOutput());
            if (other != null) {
                return other;
            }
        }
        return super.getCapability(capability, side);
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
}
