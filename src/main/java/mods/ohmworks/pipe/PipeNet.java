package mods.ohmworks.pipe;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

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
        final Direction side;

        Target(BlockPos pos, Direction side) {
            this.pos = pos;
            this.side = side;
        }
    }

    public static void topologyChanged(Level level) {
        if (!level.isClientSide) {
            topologyVersion++;
        }
    }

    List<Target> targets(Level level, TilePipe start) {
        long now = level.getGameTime();
        if (builtVersion != topologyVersion || now >= rebuildAt || now < rebuildAt - REFRESH_TICKS) {
            rebuild(level, start);
            builtVersion = topologyVersion;
            rebuildAt = now + REFRESH_TICKS;
        }
        return targets;
    }

    private void rebuild(Level level, TilePipe start) {
        targets.clear();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<TilePipe> queue = new ArrayDeque<>();
        seen.add(start.getBlockPos());
        queue.add(start);
        while (!queue.isEmpty()) {
            TilePipe pipe = queue.poll();
            for (Direction side : Direction.values()) {
                BlockPos next = pipe.getBlockPos().relative(side);
                if (pipe.getMode(side) == TilePipe.Mode.OFF || !level.isLoaded(next)) {
                    continue;
                }
                BlockEntity tile = level.getBlockEntity(next);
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
