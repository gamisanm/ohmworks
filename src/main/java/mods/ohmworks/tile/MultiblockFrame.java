package mods.ohmworks.tile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.ModContent;
import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.block.BlockPort;
import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.energy.PowerClass;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * A structure of a given {@link Pattern} around a controller. Hatches and ports can stand in for casings: they pass
 * energy, items and fluids to the controller, each in its own way.
 */
public final class MultiblockFrame {

    public final Pattern pattern;
    public final Block casing;
    private boolean formed;
    private List<BlockPos> ports = Collections.emptyList();
    private List<BlockPos> chimneys = Collections.emptyList();
    private PowerClass powerClass = PowerClass.II;
    @Nullable
    private BlockPos problem;
    /** Translation key of what belongs at {@link #problem}. */
    private String problemNeed = "";

    public MultiblockFrame(Pattern pattern) {
        this.pattern = pattern;
        this.casing = pattern.casing;
    }

    public boolean isFormed() {
        return formed;
    }

    /** Every port and hatch of the complete structure. */
    public List<BlockPos> getPorts() {
        return ports;
    }

    /** A chimney needs open air above it, or a scrubber. */
    public static boolean chimneyClear(net.minecraft.world.level.BlockGetter level, BlockPos chimney) {
        return level.getBlockState(chimney.above()).isAir() || level.getBlockState(chimney.above()).getBlock() == ModContent.FLUE_SCRUBBER;
    }

    public List<BlockPos> getChimneys() {
        return chimneys;
    }

    /** Class II, or the best energy input's class if it is higher. */
    public PowerClass powerClass() {
        return powerClass;
    }

    /** The first block that is wrong, or null if the structure is complete. */
    @Nullable
    public BlockPos getProblem() {
        return problem;
    }

    public String getProblemNeed() {
        return problemNeed;
    }

    /** Tells the ports that they no longer belong to this machine. */
    public void release(Level level, BlockPos controller) {
        for (BlockPos pos : ports) {
            BlockEntity tile = level.isLoaded(pos) ? level.getBlockEntity(pos) : null;
            if (tile instanceof TilePort && ((TilePort) tile).getOwner() == level.getBlockEntity(controller)) {
                ((TilePort) tile).setController(null);
            }
        }
        ports = Collections.emptyList();
    }

    /** Marks the casings of the structure as formed, or back as loose blocks. */
    private void mark(Level level, BlockPos controller, BlockState state, boolean on) {
        if (!(casing instanceof mods.ohmworks.block.BlockCasing)) {
            return;
        }
        for (Pattern.Entry entry : pattern.place(controller, state)) {
            if (entry.kind != Pattern.CASING && entry.kind != Pattern.CASING_ONLY || !level.isLoaded(entry.pos)) {
                continue;
            }
            BlockState here = level.getBlockState(entry.pos);
            if (here.getBlock() == casing && here.getValue(mods.ohmworks.block.BlockCasing.FORMED) != on) {
                level.setBlock(entry.pos, here.setValue(mods.ohmworks.block.BlockCasing.FORMED, on), 2);
            }
        }
    }

    /** The controller is gone: its casings are loose blocks again. */
    public void dissolve(Level level, BlockPos controller, BlockState state) {
        release(level, controller);
        if (formed) {
            mark(level, controller, state, false);
        }
        formed = false;
    }

    /** Translation key of what a spot needs, or null if the block there is right. */
    @Nullable
    public static String check(Level level, Pattern pattern, Pattern.Entry entry) {
        BlockState state = level.getBlockState(entry.pos);
        Block block = state.getBlock();
        switch (entry.kind) {
            case Pattern.AIR:
                return state.isAir() ? null : "message.ohmworks.air";
            case Pattern.CASING:
                return block == pattern.casing || block instanceof BlockPort ? null : pattern.casing.getDescriptionId();
            case Pattern.CASING_ONLY:
                return block == pattern.casing ? null : pattern.casing.getDescriptionId();
            case Pattern.CHIMNEY:
                return block == ModContent.CHIMNEY ? null : ModContent.CHIMNEY.getDescriptionId();
            default:
                Block extra = pattern.extras.get(entry.kind);
                return extra == null || block == extra ? null : extra.getDescriptionId();
        }
    }

    public void validate(Level level, BlockPos controller) {
        BlockState state = level.getBlockState(controller);
        if (!(state.getBlock() instanceof BlockMachine)) {
            return;
        }
        List<BlockPos> foundPorts = new ArrayList<>();
        List<BlockPos> foundChimneys = new ArrayList<>();
        PowerClass best = PowerClass.II;
        BlockPos wrong = null;
        String need = "";
        for (Pattern.Entry entry : pattern.place(controller, state)) {
            if (entry.kind == Pattern.CONTROLLER) {
                continue;
            }
            if (!level.isLoaded(entry.pos) || entry.kind == Pattern.CHIMNEY && !level.isLoaded(entry.pos.above())) {
                return; // partly unloaded: keep the last known answer
            }
            String problemHere = check(level, pattern, entry);
            if (problemHere == null && entry.kind == Pattern.CHIMNEY && !chimneyClear(level, entry.pos)) {
                wrong = entry.pos.above();
                need = "message.ohmworks.chimney_blocked";
                break;
            }
            if (problemHere != null) {
                wrong = entry.pos;
                need = problemHere;
                break;
            }
            Block block = level.getBlockState(entry.pos).getBlock();
            if (block instanceof BlockPort) {
                foundPorts.add(entry.pos);
                Hatch hatch = ((BlockPort) block).hatch;
                if (hatch.energyIn() && hatch.powerClass.above(best)) {
                    best = hatch.powerClass;
                }
            } else if (entry.kind == Pattern.CHIMNEY) {
                foundChimneys.add(entry.pos);
            }
        }
        boolean nowFormed = wrong == null;
        if (nowFormed != formed) {
            mark(level, controller, state, nowFormed);
        }
        if (nowFormed && !formed && level instanceof net.minecraft.server.level.ServerLevel) {
            for (net.minecraft.server.level.ServerPlayer player : level.getEntitiesOfClass(net.minecraft.server.level.ServerPlayer.class,
                    new net.minecraft.world.phys.AABB(controller).inflate(24))) {
                mods.ohmworks.guide.FormedTrigger.INSTANCE.trigger(player, state.getBlock().builtInRegistryHolder().key().location());
            }
        }
        boolean changed = nowFormed != formed || nowFormed && (!foundPorts.equals(ports) || best != powerClass);
        if (!nowFormed) {
            release(level, controller);
        }
        problem = wrong;
        problemNeed = need;
        formed = nowFormed;
        ports = nowFormed ? foundPorts : Collections.emptyList();
        chimneys = nowFormed ? foundChimneys : Collections.emptyList();
        powerClass = nowFormed ? best : PowerClass.II;
        for (BlockPos pos : ports) {
            BlockEntity tile = level.getBlockEntity(pos);
            if (tile instanceof TilePort && ((TilePort) tile).getController() == null) {
                ((TilePort) tile).setController(controller);
            }
        }
        if (changed) {
            EnergyNet.topologyChanged(level);
        }
    }
}
