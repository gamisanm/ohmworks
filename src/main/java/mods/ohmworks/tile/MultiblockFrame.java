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
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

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
    public static boolean chimneyClear(net.minecraft.world.IBlockAccess world, BlockPos chimney) {
        return world.isAirBlock(chimney.up()) || world.getBlockState(chimney.up()).getBlock() == ModContent.FLUE_SCRUBBER;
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
    public void release(World world, BlockPos controller) {
        for (BlockPos pos : ports) {
            TileEntity tile = world.isBlockLoaded(pos) ? world.getTileEntity(pos) : null;
            if (tile instanceof TilePort && ((TilePort) tile).getOwner() == world.getTileEntity(controller)) {
                ((TilePort) tile).setController(null);
            }
        }
        ports = Collections.emptyList();
    }

    /** Marks the casings of the structure as formed, or back as loose blocks. */
    private void mark(World world, BlockPos controller, IBlockState state, boolean on) {
        if (!(casing instanceof mods.ohmworks.block.BlockCasing)) {
            return;
        }
        for (Pattern.Entry entry : pattern.place(controller, state)) {
            if (entry.kind != Pattern.CASING && entry.kind != Pattern.CASING_ONLY || !world.isBlockLoaded(entry.pos)) {
                continue;
            }
            IBlockState here = world.getBlockState(entry.pos);
            if (here.getBlock() == casing && here.getValue(mods.ohmworks.block.BlockCasing.FORMED) != on) {
                world.setBlockState(entry.pos, here.withProperty(mods.ohmworks.block.BlockCasing.FORMED, on), 2);
            }
        }
    }

    /** The controller is gone: its casings are loose blocks again. */
    public void dissolve(World world, BlockPos controller, IBlockState state) {
        release(world, controller);
        if (formed) {
            mark(world, controller, state, false);
        }
        formed = false;
    }

    /** Translation key of what a spot needs, or null if the block there is right. */
    @Nullable
    public static String check(World world, Pattern pattern, Pattern.Entry entry) {
        IBlockState state = world.getBlockState(entry.pos);
        Block block = state.getBlock();
        switch (entry.kind) {
            case Pattern.AIR:
                return block.isAir(state, world, entry.pos) ? null : "message.ohmworks.air";
            case Pattern.CASING:
                return block == pattern.casing || block instanceof BlockPort ? null : pattern.casing.getTranslationKey() + ".name";
            case Pattern.CASING_ONLY:
                return block == pattern.casing ? null : pattern.casing.getTranslationKey() + ".name";
            case Pattern.CHIMNEY:
                return block == ModContent.CHIMNEY ? null : ModContent.CHIMNEY.getTranslationKey() + ".name";
            default:
                Block extra = pattern.extras.get(entry.kind);
                return extra == null || block == extra ? null : extra.getTranslationKey() + ".name";
        }
    }

    public void validate(World world, BlockPos controller) {
        IBlockState state = world.getBlockState(controller);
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
            if (!world.isBlockLoaded(entry.pos) || entry.kind == Pattern.CHIMNEY && !world.isBlockLoaded(entry.pos.up())) {
                return; // partly unloaded: keep the last known answer
            }
            String problemHere = check(world, pattern, entry);
            if (problemHere == null && entry.kind == Pattern.CHIMNEY && !chimneyClear(world, entry.pos)) {
                wrong = entry.pos.up();
                need = "message.ohmworks.chimney_blocked";
                break;
            }
            if (problemHere != null) {
                wrong = entry.pos;
                need = problemHere;
                break;
            }
            Block block = world.getBlockState(entry.pos).getBlock();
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
            mark(world, controller, state, nowFormed);
        }
        if (nowFormed && !formed && world instanceof net.minecraft.world.WorldServer) {
            for (net.minecraft.entity.player.EntityPlayerMP player : world.getEntitiesWithinAABB(net.minecraft.entity.player.EntityPlayerMP.class,
                    new net.minecraft.util.math.AxisAlignedBB(controller).grow(24))) {
                mods.ohmworks.guide.FormedTrigger.INSTANCE.trigger(player, state.getBlock().getRegistryName());
            }
        }
        boolean changed = nowFormed != formed || nowFormed && (!foundPorts.equals(ports) || best != powerClass);
        if (!nowFormed) {
            release(world, controller);
        }
        problem = wrong;
        problemNeed = need;
        formed = nowFormed;
        ports = nowFormed ? foundPorts : Collections.emptyList();
        chimneys = nowFormed ? foundChimneys : Collections.emptyList();
        powerClass = nowFormed ? best : PowerClass.II;
        for (BlockPos pos : ports) {
            TileEntity tile = world.getTileEntity(pos);
            if (tile instanceof TilePort && ((TilePort) tile).getController() == null) {
                ((TilePort) tile).setController(controller);
            }
        }
        if (changed) {
            EnergyNet.topologyChanged(world);
        }
    }
}
