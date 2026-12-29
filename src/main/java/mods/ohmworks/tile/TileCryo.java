package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import mods.ohmworks.energy.PowerClass;
import mods.ohmworks.fluid.ModFluids;
import net.minecraftforge.fluids.FluidStack;

/**
 * The cryogenic plant: compresses air and lets it expand in the cold box until it rains liquid nitrogen, with oxygen
 * left over. It needs class IV through its energy inputs and pushes both out of its output hatches.
 */
public class TileCryo extends TileEnergy {

    public static final int EU_PER_TICK = 1024;
    public static final int NITROGEN = 10, OXYGEN = 4;
    private static final Part[] PARTS = {Part.WINDING, Part.DRIVE};

    private int made;

    public TileCryo(BlockPos pos, BlockState state) {
        super(pos, state, 100000, new Slots(0, 0, 0, 0), new Tanks(0, 2, f -> true), new MultiblockFrame(Pattern.cryogenicPlant()));
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    @Override
    protected boolean work() {
        made = 0;
        boolean room = tanks.get(0).getFluidAmount() + NITROGEN <= tanks.get(0).getCapacity();
        if (powerClass().above(PowerClass.III) && room && energy >= EU_PER_TICK) {
            int cost = isWorn(Part.DRIVE) ? EU_PER_TICK * 5 / 4 : EU_PER_TICK;
            if (energy >= cost) {
                energy -= cost;
                made = isSagging() ? NITROGEN * 3 / 4 : NITROGEN;
                tanks.produce(new FluidStack(ModFluids.liquidNitrogen, made));
                tanks.produce(new FluidStack(ModFluids.oxygen, OXYGEN));
            }
        }
        pushFluid(0);
        pushFluid(1);
        return made > 0;
    }

    @Override
    public double getRate() {
        return made;
    }

    @Override
    public String rateKey() {
        return "gui.ohmworks.rate_nitrogen";
    }
}
