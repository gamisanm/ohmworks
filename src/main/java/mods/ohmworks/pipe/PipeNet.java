package mods.ohmworks.pipe;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * The places one pipe can deliver to. Pipes hold nothing themselves: goods go straight from the source to a
 * target. The list is rebuilt when a pipe changes, or periodically to notice new neighbours.
 */
public final class PipeNet {

    private static final int MAX_PIPES = 4096;
    private static final int REFRESH_TICKS = 40;

    /** Server thread only. Bumped each time a pipe is placed, removed or set up differently. */
    private static int topologyVersion;

    private final List<Target> targets = new ArrayList<>();
    private int builtVersion = -1;
    private long rebuildAt;

    /** A block next to a delivering pipe, and the side of that block the pipe touches. */
    static final class Target {
        final BlockPos pos;
        final EnumFacing side;

        Target(BlockPos pos, EnumFacing side) {
            this.pos = pos;
            this.side = side;
        }
    }

    public static void topologyChanged(World world) {
        if (!world.isRemote) {
            topologyVersion++;
        }
    }

    List<Target> targets(World world, TilePipe start) {
        long now = world.getTotalWorldTime();
        if (builtVersion != topologyVersion || now >= rebuildAt || now < rebuildAt - REFRESH_TICKS) {
            rebuild(world, start);
            builtVersion = topologyVersion;
            rebuildAt = now + REFRESH_TICKS;
        }
        return targets;
    }

    private void rebuild(World world, TilePipe start) {
        targets.clear();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<TilePipe> queue = new ArrayDeque<>();
        seen.add(start.getPos());
        queue.add(start);
        while (!queue.isEmpty()) {
            TilePipe pipe = queue.poll();
            for (EnumFacing side : EnumFacing.VALUES) {
                BlockPos next = pipe.getPos().offset(side);
                if (pipe.getMode(side) == TilePipe.Mode.OFF || !world.isBlockLoaded(next)) {
                    continue;
                }
                TileEntity tile = world.getTileEntity(next);
                if (tile instanceof TilePipe) {
                    if (pipe.joins((TilePipe) tile, side) && seen.size() < MAX_PIPES && seen.add(next)) {
                        queue.add((TilePipe) tile);
                    }
                } else if (tile != null && pipe.getMode(side) == TilePipe.Mode.INSERT) {
                    targets.add(new Target(next, side.getOpposite()));
                }
            }
        }
    }
}
