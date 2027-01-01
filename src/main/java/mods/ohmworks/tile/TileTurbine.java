package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import mods.ohmworks.fluid.ModFluids;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraftforge.fluids.FluidStack;

/**
 * A rotor that turns into class IV energy, spun up gradually. It speeds up while there is demand for its energy and
 * something to drive it, and coasts down when the grid wants nothing: a sudden load meets a slow rotor, and the buffer
 * has to cover it until the rotor is up to speed. Subclasses say what drives it.
 */
public abstract class TileTurbine extends TileSource {

    /** Seconds from rest to full speed: 20; coasting down takes twice as long. */
    public static final double SPIN_UP = 1 / 400.0, SPIN_DOWN = 1 / 800.0;
    private static final Part[] PARTS = {Part.WINDING, Part.BLADES};

    protected double speed;
    protected int made;

    protected TileTurbine(BlockPos pos, BlockState state, int capacity, int output, Slots slots, Tanks tanks, MultiblockFrame frame) {
        super(pos, state, tanks, capacity, output, slots, frame);
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    public double getSpeed() {
        return speed;
    }

    /** For tests. */
    public void setSpeed(double value) {
        speed = Math.max(0, Math.min(1, value));
    }

    /** Speed gained in a tick with demand and drive. */
    protected double spinUp() {
        return SPIN_UP;
    }

    /** Speed lost in a tick without. */
    protected double spinDown() {
        return SPIN_DOWN;
    }

    /** Whether something drives the rotor this tick. */
    protected abstract boolean driven();

    /** Makes up to {@code eu} EU from what drives it; @return how much it made */
    protected abstract int drive(int eu);

    @Override
    protected boolean work() {
        boolean demand = energy < getCapacity() / 2;
        double top = isWorn(Part.BLADES) ? 0.75 : 1;
        if (demand && driven()) {
            speed = Math.min(top, speed + spinUp());
        } else {
            speed = Math.max(0, speed - spinDown());
        }
        made = 0;
        int want = Math.min((int) (outputLimit * speed), getCapacity() - energy);
        if (want > 0) {
            made = drive(want);
            energy += made;
        }
        push();
        return speed > 0.01 && made > 0;
    }

    @Override
    public double getRate() {
        return speed * 100;
    }

    @Override
    public String rateKey() {
        return "gui.ohmworks.turbine_speed";
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        speed = tag.getDouble("Speed");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putDouble("Speed", speed);
        super.saveAdditional(tag);
    }

    /**
     * The gas turbine: burns methane, liquefied gas, refinery gas or kerosene, each at its own
     * {@link mods.ohmworks.fluid.FluidFuels#euPerMb}, up to {@link #OUTPUT} EU/t at class III. Light and quick: it
     * is up to speed in five seconds, a peaker for the loads the steam turbine is too slow to meet.
     */
    public static class Gas extends TileTurbine {
        public static final int OUTPUT = 512;
        private int carry;

        public Gas(BlockPos pos, BlockState state) {
            super(pos, state, 40000, OUTPUT, new Slots(0, 0, 0, 0),
                    new Tanks(1, 0, mods.ohmworks.fluid.FluidFuels::turbineFuel), new MultiblockFrame(Pattern.gasTurbine()));
        }

        @Override
        protected double spinUp() {
            return 1 / 100.0;
        }

        @Override
        protected double spinDown() {
            return 1 / 200.0;
        }

        @Override
        protected boolean driven() {
            return tanks.get(0).getFluidAmount() > 0;
        }

        @Override
        protected int drive(int eu) {
            int perMb = mods.ohmworks.fluid.FluidFuels.euPerMb(tanks.get(0).getFluid().getFluid());
            if (perMb <= 0) {
                return 0;
            }
            // what a mB gives beyond this tick's need is kept for the next, so no fuel is lost to rounding
            int need = Math.max(0, eu - carry);
            int mb = Math.min((need + perMb - 1) / perMb, tanks.get(0).getFluidAmount());
            if (mb > 0) {
                tanks.get(0).drain(mb, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            }
            int have = carry + mb * perMb;
            int made = Math.min(eu, have);
            carry = have - made;
            return made;
        }

        @Override
        public void load(CompoundTag tag) {
            super.load(tag);
            carry = tag.getInt("Carry");
        }

        @Override
        protected void saveAdditional(CompoundTag tag) {
            tag.putInt("Carry", carry);
            super.saveAdditional(tag);
        }
    }

    /**
     * The steam turbine: superheated steam in, 4 EU per mB, nine tenths of it back out as water. Near a working
     * cooling tower it exhausts into the tower's vacuum: 5 EU per mB, and all the water comes back.
     */
    public static class Steam extends TileTurbine {
        public static final int OUTPUT = 2048;
        public static final int EU_PER_MB = 4, EU_PER_MB_COOLED = 5;
        private BlockPos towerAt;
        private boolean cooled;

        public Steam(BlockPos pos, BlockState state) {
            super(pos, state, 100000, OUTPUT, new Slots(0, 0, 0, 0), new Tanks(1, 1, f -> f == ModFluids.superheatedSteam),
                    new MultiblockFrame(Pattern.steamTurbine()));
        }

        @Override
        protected boolean driven() {
            return tanks.get(0).getFluidAmount() > 0;
        }

        public boolean isCooled() {
            return cooled;
        }

        @Override
        protected int drive(int eu) {
            if (age() % 20 == 0 || age() < 2) {
                TileCoolingTower tower = TileCoolingTower.near(level, worldPosition);
                towerAt = tower == null ? null : tower.getBlockPos();
            }
            TileCoolingTower tower = towerAt != null && level.isLoaded(towerAt)
                    && level.getBlockEntity(towerAt) instanceof TileCoolingTower ? (TileCoolingTower) level.getBlockEntity(towerAt) : null;
            int steam = Math.min((eu + EU_PER_MB_COOLED - 1) / EU_PER_MB_COOLED, tanks.get(0).getFluidAmount());
            cooled = tower != null && steam > 0 && tower.condense(steam);
            int perMb = cooled ? EU_PER_MB_COOLED : EU_PER_MB;
            if (!cooled) {
                steam = Math.min((eu + EU_PER_MB - 1) / EU_PER_MB, tanks.get(0).getFluidAmount());
            }
            if (steam <= 0) {
                return 0;
            }
            tanks.get(0).drain(steam, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            tanks.produce(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, cooled ? steam : steam * 9 / 10));
            pushFluid(1);
            return Math.min(eu, steam * perMb);
        }
    }
}
