package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

/**
 * The dispatcher's room: watches the energy stores and distribution boards within {@link #RANGE} blocks. It draws what
 * flows into and out of the stores, and when they run low it switches off the boards of secondary shops (priority 3)
 * first and then the ordinary ones (priority 2); vital ones (priority 1) are never cut. Priorities are set by clicking
 * a board with programmed circuit 1, 2 or 3.
 */
public class TileDispatcher extends TileEnergy {

    public static final int RANGE = 48;
    /** Stored share, in thousandths, below which each priority is cut, and above which it comes back. */
    public static final int CUT_SECONDARY = 250, CUT_ORDINARY = 100, BACK_SECONDARY = 400, BACK_ORDINARY = 250;
    /** A cut priority comes back this much above the level it was cut at. */
    public static final int MARGIN = 150, STEP = 50, MAX_CUT = 900;
    /** Boards listed on the panel, nearest first. */
    public static final int ROWS = 24;
    /** Buttons: the thresholds down and up, then one per board row to switch it, then one per row for its priority. */
    public static final int SECONDARY_DOWN = FIRST_BUTTON, SECONDARY_UP = FIRST_BUTTON + 1, ORDINARY_DOWN = FIRST_BUTTON + 2,
            ORDINARY_UP = FIRST_BUTTON + 3, SWITCH = FIRST_BUTTON + 10, PRIORITY = SWITCH + ROWS;
    public static final int SAMPLES = 48, SAMPLE_TICKS = 100;
    private static final int SCAN_TICKS = 20;

    private final int[] historyIn = new int[SAMPLES], historyOut = new int[SAMPLES];
    private int samples;
    private int charge, flowIn, flowOut, boards, cut, stores;
    private boolean secondaryCut, ordinaryCut;
    private double sumIn, sumOut;
    private int summed;
    private int cutSecondary = CUT_SECONDARY, cutOrdinary = CUT_ORDINARY;
    private final List<TileBoard> rows = new ArrayList<>();

    public TileDispatcher(BlockPos pos, BlockState state) {
        super(pos, state, 0, new Slots(0, 0, 0, 0), Tanks.none(), new MultiblockFrame(Pattern.dispatcher()));
    }

    @Override
    protected boolean work() {
        if (age() % SCAN_TICKS != 0) {
            return stores > 0;
        }
        List<TileStorage> found = new ArrayList<>();
        List<TileBoard> shops = new ArrayList<>();
        for (TileEnergy tile : new java.util.ArrayList<>(TileEnergy.loaded(level))) {
            if (tile.getBlockPos().distSqr(worldPosition) > RANGE * RANGE) {
                continue;
            }
            if (tile instanceof TileStorage && ((TileStorage) tile).frame.isFormed()) {
                found.add((TileStorage) tile);
            } else if (tile instanceof TileBoard) {
                shops.add((TileBoard) tile);
            }
        }
        long stored = 0, capacity = 0;
        double in = 0, out = 0;
        for (TileStorage store : found) {
            stored += store.getEnergy();
            capacity += store.getCapacity();
            in += store.getAverageIn();
            out += store.getAverageOut();
        }
        stores = found.size();
        charge = capacity == 0 ? 0 : (int) (stored * 1000 / capacity);
        flowIn = (int) Math.round(in);
        flowOut = (int) Math.round(out);
        sumIn += in;
        sumOut += out;
        summed++;
        if (age() % SAMPLE_TICKS == 0) {
            System.arraycopy(historyIn, 1, historyIn, 0, SAMPLES - 1);
            System.arraycopy(historyOut, 1, historyOut, 0, SAMPLES - 1);
            historyIn[SAMPLES - 1] = (int) Math.round(sumIn / summed);
            historyOut[SAMPLES - 1] = (int) Math.round(sumOut / summed);
            samples = Math.min(SAMPLES, samples + 1);
            sumIn = sumOut = summed = 0;
        }
        // Cut and restore with a margin, so the shops do not flicker on and off around one level.
        if (stores == 0) {
            secondaryCut = ordinaryCut = false;
        } else {
            secondaryCut = secondaryCut ? charge < cutSecondary + MARGIN : charge < cutSecondary;
            ordinaryCut = ordinaryCut ? charge < cutOrdinary + MARGIN : charge < cutOrdinary;
        }
        boards = shops.size();
        cut = 0;
        long until = level.getGameTime() + SCAN_TICKS * 3;
        for (TileBoard board : shops) {
            boolean off = board.getPriority() == 3 && secondaryCut || board.getPriority() == 2 && ordinaryCut;
            board.shed(off ? until : 0);
            cut += off || board.isManualOff() ? 1 : 0;
        }
        shops.sort(java.util.Comparator.comparingDouble((TileBoard b) -> b.getBlockPos().distSqr(worldPosition)).thenComparingLong(b -> b.getBlockPos().asLong()));
        rows.clear();
        rows.addAll(shops.subList(0, Math.min(ROWS, shops.size())));
        return stores > 0;
    }

    public int getCutSecondary() {
        return cutSecondary;
    }

    public int getCutOrdinary() {
        return cutOrdinary;
    }

    /** Thresholds in thousandths; kept between 0 and {@link #MAX_CUT}. */
    public void setThresholds(int secondary, int ordinary) {
        cutSecondary = Math.max(0, Math.min(MAX_CUT, secondary));
        cutOrdinary = Math.max(0, Math.min(MAX_CUT, ordinary));
        setChanged();
    }

    /** The boards on the panel, nearest first, as of the last look round. */
    public List<TileBoard> getRows() {
        return rows;
    }

    @Override
    public boolean guiButton(net.minecraft.world.entity.player.Player player, int id) {
        switch (id) {
            case SECONDARY_DOWN: setThresholds(cutSecondary - STEP, cutOrdinary); return true;
            case SECONDARY_UP: setThresholds(cutSecondary + STEP, cutOrdinary); return true;
            case ORDINARY_DOWN: setThresholds(cutSecondary, cutOrdinary - STEP); return true;
            case ORDINARY_UP: setThresholds(cutSecondary, cutOrdinary + STEP); return true;
            default:
        }
        boolean priority = id >= PRIORITY;
        int row = id - (priority ? PRIORITY : SWITCH);
        if (row < 0 || row >= rows.size() || rows.get(row).isRemoved()) {
            return false;
        }
        TileBoard board = rows.get(row);
        if (priority) {
            board.setPriority(board.getPriority() % 3 + 1);
        } else {
            board.setManualOff(!board.isManualOff());
        }
        return true;
    }

    /** A board row for the panel: where it is from the dispatcher, its priority and state; then what it gives. */
    public static int packRow(BlockPos offset, int priority, int state) {
        return (offset.getX() + 128) | (offset.getY() + 128) << 8 | (offset.getZ() + 128) << 16 | priority << 24 | state << 26;
    }

    public static BlockPos rowOffset(int packed) {
        return new BlockPos((packed & 255) - 128, (packed >> 8 & 255) - 128, (packed >> 16 & 255) - 128);
    }

    public static int rowPriority(int packed) {
        return packed >> 24 & 3;
    }

    /** 0 on, 1 cut by the dispatcher, 2 switched off by hand. */
    public static int rowState(int packed) {
        return packed >> 26 & 3;
    }

    /** A room of screens does not wear out. */
    @Override
    protected void wearFromWork() {}

    public int getCharge() {
        return charge;
    }

    public int getCut() {
        return cut;
    }

    public int getBoards() {
        return boards;
    }

    public int getStores() {
        return stores;
    }

    @Override
    public boolean usesEu() {
        return false;
    }

    @Override
    public boolean acceptsFrom(Direction side) {
        return false;
    }

    @Override
    public int receiveEu(int amount) {
        return 0;
    }

    @Override
    public int receiveEu(int amount, mods.ohmworks.energy.PowerClass sent) {
        return 0;
    }

    /** The bar shows how full the stores are, in tenths of a percent. */
    @Override
    public int barValue() {
        return charge;
    }

    @Override
    public int barMax() {
        return 1000;
    }

    @Override
    public String barKey() {
        return "gui.ohmworks.grid_charge";
    }

    @Override
    public String rateKey() {
        return "gui.ohmworks.grid_cut";
    }

    @Override
    public double getRate() {
        return cut;
    }

    /** sag, stores, boards, cut, in, out, samples, then the history of in and of out. */
    public static final int EXTRA_HEAD = 7;
    /** After the history: the two thresholds, the number of rows, then two values a row. */
    public static final int EXTRA_PANEL = EXTRA_HEAD + 2 * SAMPLES;

    @Override
    public int guiExtraSize() {
        return EXTRA_PANEL + 3 + 2 * ROWS;
    }

    @Override
    public int[] guiExtra() {
        int[] extra = new int[guiExtraSize()];
        extra[0] = statusFlag();
        extra[1] = stores;
        extra[2] = boards;
        extra[3] = cut;
        extra[4] = flowIn;
        extra[5] = flowOut;
        extra[6] = samples;
        System.arraycopy(historyIn, 0, extra, EXTRA_HEAD, SAMPLES);
        System.arraycopy(historyOut, 0, extra, EXTRA_HEAD + SAMPLES, SAMPLES);
        extra[EXTRA_PANEL] = cutSecondary;
        extra[EXTRA_PANEL + 1] = cutOrdinary;
        extra[EXTRA_PANEL + 2] = rows.size();
        for (int i = 0; i < rows.size(); i++) {
            TileBoard board = rows.get(i);
            int state = board.isManualOff() ? 2 : board.isShed() ? 1 : 0;
            extra[EXTRA_PANEL + 3 + 2 * i] = packRow(board.getBlockPos().subtract(worldPosition), board.getPriority(), state);
            extra[EXTRA_PANEL + 4 + 2 * i] = (int) Math.round(board.getAverageOut());
        }
        return extra;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        int[] in = tag.getIntArray("HistoryIn"), out = tag.getIntArray("HistoryOut");
        if (in.length == SAMPLES && out.length == SAMPLES) {
            System.arraycopy(in, 0, historyIn, 0, SAMPLES);
            System.arraycopy(out, 0, historyOut, 0, SAMPLES);
            samples = tag.getInt("Samples");
        }
        cutSecondary = tag.contains("CutSecondary") ? tag.getInt("CutSecondary") : CUT_SECONDARY;
        cutOrdinary = tag.contains("CutOrdinary") ? tag.getInt("CutOrdinary") : CUT_ORDINARY;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putIntArray("HistoryIn", historyIn);
        tag.putIntArray("HistoryOut", historyOut);
        tag.putInt("Samples", samples);
        tag.putInt("CutSecondary", cutSecondary);
        tag.putInt("CutOrdinary", cutOrdinary);
        super.saveAdditional(tag);
    }
}
