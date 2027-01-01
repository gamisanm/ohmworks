package mods.ohmworks.tile;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.block.BlockTrunk;

/**
 * The ends of a trunk pipeline. Each joins the trunk by its front only. A {@link Station} takes fluid in from pipes
 * on its other sides and pumps it down the trunk into {@link Terminal}s, which give it out on their other sides.
 * Pumping costs power by the length of the way: far terminals get less for the same power, and past
 * {@link Station#REACH} blocks of trunk nothing arrives at all; a terminal beside a second station relays it further.
 */
public abstract class TilePipeline extends TileEnergy {

    protected TilePipeline(BlockPos pos, BlockState state, int capacity, Tanks tanks) {
        super(pos, state, capacity, new Slots(0, 0, 0, 0), tanks, null);
    }

    /** The side the trunk joins. */
    public Direction front() {
        BlockState state = getBlockState();
        return state.hasProperty(BlockMachine.FACING) ? state.getValue(BlockMachine.FACING) : Direction.NORTH;
    }

    /** The pumping station: class II power; moving a mB one block of trunk costs {@link #COST} EU. */
    public static class Station extends TilePipeline {
        public static final int REACH = 128, RATE = 1000;
        /** mB moved one block for one EU. */
        public static final int COST = 500;
        private static final Part[] PARTS = {Part.DRIVE};

        private final Map<BlockPos, Integer> terminals = new HashMap<>();
        private int pumped;

        public Station(BlockPos pos, BlockState state) {
            super(pos, state, 20000, new Tanks(1, 0, f -> true));
            ownClass = mods.ohmworks.energy.PowerClass.II;
        }

        @Override
        public Part[] parts() {
            return PARTS;
        }

        /** mB pumped in the last tick. */
        public int getPumped() {
            return pumped;
        }

        /** Terminals in reach, by the blocks of trunk to each; for tests and the screen. */
        public Map<BlockPos, Integer> getTerminals() {
            return terminals;
        }

        /** Walks the trunk from the front, up to {@link #REACH} blocks, and notes each terminal facing it. */
        public void survey() {
            terminals.clear();
            BlockPos start = worldPosition.relative(front());
            if (!(level.getBlockState(start).getBlock() instanceof BlockTrunk)) {
                return;
            }
            Map<BlockPos, Integer> seen = new HashMap<>();
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            seen.put(start, 1);
            queue.add(start);
            while (!queue.isEmpty()) {
                BlockPos at = queue.poll();
                int distance = seen.get(at);
                for (Direction side : Direction.values()) {
                    BlockPos next = at.relative(side);
                    if (seen.containsKey(next) || !level.isLoaded(next)) {
                        continue;
                    }
                    if (level.getBlockState(next).getBlock() instanceof BlockTrunk) {
                        if (distance < REACH) {
                            seen.put(next, distance + 1);
                            queue.add(next);
                        }
                    } else if (level.getBlockEntity(next) instanceof Terminal terminal && terminal.front() == side.getOpposite()) {
                        terminals.merge(next, distance, Math::min);
                    }
                }
            }
        }

        @Override
        protected boolean work() {
            pumped = 0;
            if (age() % 40 == 1 || age() < 2) {
                survey();
                if (!terminals.isEmpty()) {
                    TileTower.grant(level, new net.minecraft.resources.ResourceLocation(mods.ohmworks.Ohmworks.MOD_ID, "pipeline"), worldPosition, 16);
                }
            }
            FluidStack fluid = tanks.get(0).getFluid();
            if (fluid.isEmpty() || terminals.isEmpty() || isBroken()) {
                return false;
            }
            List<Map.Entry<BlockPos, Integer>> order = new ArrayList<>(terminals.entrySet());
            order.sort(Map.Entry.comparingByValue());
            long budget = (long) energy * COST;
            for (Map.Entry<BlockPos, Integer> e : order) {
                if (pumped >= RATE || !(level.getBlockEntity(e.getKey()) instanceof Terminal terminal)) {
                    continue;
                }
                int distance = e.getValue();
                int want = (int) Math.min(Math.min(RATE - pumped, tanks.get(0).getFluidAmount()), budget / distance);
                if (want <= 0) {
                    break;
                }
                int moved = terminal.receive(new FluidStack(tanks.get(0).getFluid(), want));
                if (moved > 0) {
                    tanks.get(0).drain(moved, IFluidHandler.FluidAction.EXECUTE);
                    budget -= (long) moved * distance;
                    pumped += moved;
                }
            }
            energy = (int) Math.min(energy, (budget + COST - 1) / COST);
            return pumped > 0;
        }

        @Override
        public double getRate() {
            return pumped;
        }

        @Override
        public String rateKey() {
            return "gui.ohmworks.rate_pumped";
        }
    }

    /** The pipeline terminal: a tank the trunk fills, emptied into whatever lies on its other sides. No power. */
    public static class Terminal extends TilePipeline {
        public Terminal(BlockPos pos, BlockState state) {
            super(pos, state, 0, new Tanks(0, 1, f -> false, 16000));
        }

        /** @return how much of it the terminal took */
        public int receive(FluidStack fluid) {
            return tanks.get(0).fill(fluid, IFluidHandler.FluidAction.EXECUTE);
        }

        @Override
        protected boolean work() {
            boolean had = !tanks.get(0).isEmpty();
            pushFluid(0);
            return had;
        }

        @Override
        protected void wearFromWork() {}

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
    }
}
