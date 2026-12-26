package mods.ohmworks.tile;

import java.util.Arrays;

import mods.ohmworks.block.BlockMachine;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidTankProperties;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;

/**
 * The controller: up to {@link #RULES} rules "if a sensor on one side reads above (or below) a number, then stop the
 * machine on another side, or send a redstone signal out of it". It looks every {@link #PERIOD} ticks, for
 * {@link #COST} EU; without energy every rule rests and the machines it held run again. Class I.
 */
public class TileController extends TileEnergy {

    public static final int RULES = 4;
    public static final int PERIOD = 10;
    public static final int COST = 2;
    /** Buttons: {@link #FIRST_BUTTON} + rule * 16 + field * 2, plus 1 to step back. */
    public static final int FIELDS = 7;
    public static final int SENSOR = 0, SENSOR_SIDE = 1, COMPARE = 2, VALUE = 3, VALUE_BIG = 4, ACTION = 5, ACTION_SIDE = 6;

    public enum Sensor {
        NONE(0, 0, 0), ENERGY(100, 1, 10), FLUID(100, 1, 10), ITEMS(9999, 1, 64), WORKING(1, 1, 1), REDSTONE(15, 1, 5),
        DAYLIGHT(1, 1, 1);

        public final int max, step, bigStep;

        Sensor(int max, int step, int bigStep) {
            this.max = max;
            this.step = step;
            this.bigStep = bigStep;
        }

        /** Percent, a count, or a yes/no. */
        public boolean percent() {
            return this == ENERGY || this == FLUID;
        }
    }

    public enum Action { STOP, SIGNAL }

    private final Sensor[] sensor = new Sensor[RULES];
    private final MachineSide[] sensorSide = new MachineSide[RULES];
    private final boolean[] above = new boolean[RULES];
    private final int[] value = new int[RULES];
    private final Action[] action = new Action[RULES];
    private final MachineSide[] actionSide = new MachineSide[RULES];
    /** What each rule read last time, -1 when there was nothing to read, and whether it held. */
    private final int[] reading = new int[RULES];
    private final boolean[] firing = new boolean[RULES];
    /** Redstone strength sent out of each side, by {@link EnumFacing} index. */
    private final int[] signal = new int[6];

    public TileController() {
        super(1000, new Slots(0, 0, 0, 0), Tanks.none(), null);
        Arrays.fill(sensor, Sensor.NONE);
        Arrays.fill(sensorSide, MachineSide.BACK);
        Arrays.fill(above, true);
        Arrays.fill(value, 50);
        Arrays.fill(action, Action.STOP);
        Arrays.fill(actionSide, MachineSide.FRONT);
        Arrays.fill(reading, -1);
    }

    public EnumFacing facing() {
        IBlockState state = world.getBlockState(pos);
        return state.getBlock() instanceof BlockMachine ? state.getValue(BlockMachine.FACING) : EnumFacing.NORTH;
    }

    /** The world direction of a side of the controller. */
    public EnumFacing toFacing(MachineSide side) {
        for (EnumFacing f : EnumFacing.VALUES) {
            if (MachineSide.of(f, facing()) == side) {
                return f;
            }
        }
        return EnumFacing.NORTH;
    }

    // ---------------------------------------------------------------- the rules, for code and tests

    public void setRule(int rule, Sensor s, MachineSide from, boolean isAbove, int number, Action a, MachineSide to) {
        sensor[rule] = s;
        sensorSide[rule] = from;
        above[rule] = isAbove;
        value[rule] = Math.max(0, Math.min(s.max, number));
        action[rule] = a;
        actionSide[rule] = to;
        markDirty();
    }

    public boolean isFiring(int rule) {
        return firing[rule];
    }

    public int getReading(int rule) {
        return reading[rule];
    }

    public int signalTowards(EnumFacing side) {
        return signal[side.getIndex()];
    }

    // ---------------------------------------------------------------- work

    @Override
    protected boolean work() {
        if (age() % PERIOD != 0) {
            return any();
        }
        boolean[] was = firing.clone();
        int[] out = new int[6];
        if (energy >= COST) {
            energy -= COST;
            long until = world.getTotalWorldTime() + PERIOD + 5;
            for (int r = 0; r < RULES; r++) {
                reading[r] = sensor[r] == Sensor.NONE ? -1 : read(sensor[r], toFacing(sensorSide[r]));
                firing[r] = reading[r] >= 0 && (above[r] ? reading[r] > value[r] : reading[r] < value[r]);
                if (!firing[r]) {
                    continue;
                }
                EnumFacing target = toFacing(actionSide[r]);
                if (action[r] == Action.STOP) {
                    TileEnergy machine = machineAt(pos.offset(target));
                    if (machine != null) {
                        machine.hold(until);
                    }
                } else {
                    out[target.getIndex()] = 15;
                }
            }
        } else {
            Arrays.fill(firing, false);
        }
        if (!Arrays.equals(out, signal)) {
            System.arraycopy(out, 0, signal, 0, 6);
            world.notifyNeighborsOfStateChange(pos, getBlockType(), false);
        }
        if (!Arrays.equals(was, firing)) {
            world.addBlockEvent(pos, getBlockType(), 2, 0); // the relay clicks
            markDirty();
        }
        return any();
    }

    private boolean any() {
        for (boolean f : firing) {
            if (f) {
                return true;
            }
        }
        return false;
    }

    private TileEnergy machineAt(BlockPos at) {
        if (!world.isBlockLoaded(at)) {
            return null;
        }
        TileEntity tile = world.getTileEntity(at);
        if (tile instanceof TilePort) {
            tile = ((TilePort) tile).getController();
        }
        return tile instanceof TileEnergy && tile != this ? (TileEnergy) tile : null;
    }

    /** What a sensor reads on that side, or -1 if there is nothing it can read. */
    int read(Sensor s, EnumFacing side) {
        BlockPos at = pos.offset(side);
        if (s == Sensor.DAYLIGHT) {
            return world.provider.hasSkyLight() && world.isDaytime() ? 1 : 0;
        }
        if (s == Sensor.REDSTONE) {
            return world.getRedstonePower(at, side);
        }
        if (!world.isBlockLoaded(at)) {
            return -1;
        }
        TileEntity tile = world.getTileEntity(at);
        TileEnergy machine = machineAt(at);
        switch (s) {
            case ENERGY:
                return machine == null || machine.barMax() <= 0 ? -1 : (int) ((long) machine.barValue() * 100 / machine.barMax());
            case WORKING: {
                if (machine == null) {
                    return -1;
                }
                IBlockState state = world.getBlockState(machine.getPos());
                return state.getBlock() instanceof BlockMachine && state.getValue(BlockMachine.ACTIVE) ? 1 : 0;
            }
            case FLUID: {
                if (machine != null && machine.tanks.size() > 0) {
                    long amount = 0, capacity = 0;
                    for (int i = 0; i < machine.tanks.size(); i++) {
                        amount += machine.tanks.get(i).getFluidAmount();
                        capacity += machine.tanks.get(i).getCapacity();
                    }
                    return capacity <= 0 ? -1 : (int) (amount * 100 / capacity);
                }
                IFluidHandler fluids = tile == null ? null
                        : tile.getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, side.getOpposite());
                if (fluids == null) {
                    return -1;
                }
                long amount = 0, capacity = 0;
                for (IFluidTankProperties tank : fluids.getTankProperties()) {
                    amount += tank.getContents() == null ? 0 : tank.getContents().amount;
                    capacity += tank.getCapacity();
                }
                return capacity <= 0 ? -1 : (int) (amount * 100 / capacity);
            }
            case ITEMS: {
                IItemHandler items = tile == null ? null
                        : tile.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, side.getOpposite());
                if (items == null) {
                    return -1;
                }
                int count = 0;
                for (int i = 0; i < items.getSlots(); i++) {
                    ItemStack stack = items.getStackInSlot(i);
                    count += stack.getCount();
                }
                return count;
            }
            default:
                return -1;
        }
    }

    // ---------------------------------------------------------------- the window

    @Override
    public boolean guiButton(EntityPlayer player, int id) {
        int n = id - FIRST_BUTTON;
        if (n < 0 || n >= RULES * 16) {
            return false;
        }
        int rule = n / 16, field = n % 16 / 2, step = n % 2 == 0 ? 1 : -1;
        switch (field) {
            case SENSOR:
                sensor[rule] = cycle(Sensor.values(), sensor[rule], step);
                value[rule] = Math.min(value[rule], sensor[rule].max);
                if (sensor[rule].max == 1) { // a yes/no: above 0 means yes
                    above[rule] = true;
                    value[rule] = 0;
                }
                break;
            case SENSOR_SIDE:
                sensorSide[rule] = cycle(MachineSide.values(), sensorSide[rule], step);
                break;
            case COMPARE:
                above[rule] = !above[rule];
                if (sensor[rule].max == 1) {
                    value[rule] = above[rule] ? 0 : 1;
                }
                break;
            case VALUE:
            case VALUE_BIG:
                if (sensor[rule].max == 1) { // yes or no: "above 0" or "below 1"
                    above[rule] = !above[rule];
                    value[rule] = above[rule] ? 0 : 1;
                    break;
                }
                int by = (field == VALUE ? sensor[rule].step : sensor[rule].bigStep) * step;
                value[rule] = Math.max(0, Math.min(sensor[rule].max, value[rule] + by));
                break;
            case ACTION:
                action[rule] = cycle(Action.values(), action[rule], step);
                break;
            case ACTION_SIDE:
                actionSide[rule] = cycle(MachineSide.values(), actionSide[rule], step);
                break;
            default:
                return false;
        }
        markDirty();
        return true;
    }

    private static <T> T cycle(T[] values, T now, int step) {
        int i = Arrays.asList(values).indexOf(now);
        return values[Math.floorMod(i + step, values.length)];
    }

    /** Per rule: the packed settings, the number, what it reads. */
    public static final int EXTRA_PER_RULE = 3;

    public static int pack(int sensor, int sensorSide, boolean above, int action, int actionSide, boolean firing) {
        return sensor | sensorSide << 3 | (above ? 1 : 0) << 6 | action << 7 | actionSide << 9 | (firing ? 1 : 0) << 12;
    }

    public static Sensor sensorOf(int packed) {
        return Sensor.values()[packed & 7];
    }

    public static MachineSide sensorSideOf(int packed) {
        return MachineSide.values()[packed >> 3 & 7];
    }

    public static boolean aboveOf(int packed) {
        return (packed >> 6 & 1) == 1;
    }

    public static Action actionOf(int packed) {
        return Action.values()[packed >> 7 & 3];
    }

    public static MachineSide actionSideOf(int packed) {
        return MachineSide.values()[packed >> 9 & 7];
    }

    public static boolean firingOf(int packed) {
        return (packed >> 12 & 1) == 1;
    }

    @Override
    public int[] guiExtra() {
        int[] extra = new int[guiExtraSize()];
        extra[0] = statusFlag();
        for (int r = 0; r < RULES; r++) {
            extra[1 + EXTRA_PER_RULE * r] = pack(sensor[r].ordinal(), sensorSide[r].ordinal(), above[r], action[r].ordinal(),
                    actionSide[r].ordinal(), firing[r]);
            extra[2 + EXTRA_PER_RULE * r] = value[r];
            extra[3 + EXTRA_PER_RULE * r] = reading[r];
        }
        return extra;
    }

    @Override
    public int guiExtraSize() {
        return 1 + EXTRA_PER_RULE * RULES;
    }

    @Override
    public boolean receiveClientEvent(int id, int type) {
        if (id == 2) {
            if (world.isRemote) {
                mods.ohmworks.client.MachineSounds.once(pos, "click"); // client only: world.isRemote
            }
            return true;
        }
        return super.receiveClientEvent(id, type);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        for (int r = 0; r < RULES; r++) {
            if (!tag.hasKey("Rule" + r)) {
                continue;
            }
            NBTTagCompound t = tag.getCompoundTag("Rule" + r);
            sensor[r] = Sensor.values()[Math.floorMod(t.getInteger("Sensor"), Sensor.values().length)];
            sensorSide[r] = MachineSide.values()[Math.floorMod(t.getInteger("From"), 6)];
            above[r] = t.getBoolean("Above");
            value[r] = t.getInteger("Value");
            action[r] = Action.values()[Math.floorMod(t.getInteger("Action"), Action.values().length)];
            actionSide[r] = MachineSide.values()[Math.floorMod(t.getInteger("To"), 6)];
        }
        int[] saved = tag.getIntArray("Signal");
        if (saved.length == 6) {
            System.arraycopy(saved, 0, signal, 0, 6);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        for (int r = 0; r < RULES; r++) {
            NBTTagCompound t = new NBTTagCompound();
            t.setInteger("Sensor", sensor[r].ordinal());
            t.setInteger("From", sensorSide[r].ordinal());
            t.setBoolean("Above", above[r]);
            t.setInteger("Value", value[r]);
            t.setInteger("Action", action[r].ordinal());
            t.setInteger("To", actionSide[r].ordinal());
            tag.setTag("Rule" + r, t);
        }
        tag.setIntArray("Signal", signal.clone());
        return super.writeToNBT(tag);
    }
}
