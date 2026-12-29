package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import mods.ohmworks.fluid.ModFluids;
import net.minecraft.core.Direction;
import net.minecraftforge.fluids.FluidStack;

/**
 * The heat exchanger: hot sodium from the reactor boils water into superheated steam and goes back as liquid sodium.
 * The sodium carries the core's heat better than boiling water in the core does: each mB of hot sodium gives
 * {@link #STEAM_PER_SODIUM} mB of steam, a quarter more than the reactor alone.
 */
public class TileExchanger extends TileEnergy {

    public static final double STEAM_PER_SODIUM = 1.25;
    /** Hot sodium it takes per tick at most: two reactors' worth. */
    public static final int RATE = 1024;

    private int made;

    public TileExchanger(BlockPos pos, BlockState state) {
        super(pos, state, 0, new Slots(0, 0, 0, 0),
                new Tanks(2, 2, f -> f == ModFluids.hotSodium || f == net.minecraft.world.level.material.Fluids.WATER),
                new MultiblockFrame(Pattern.heatExchanger()));
    }

    @Override
    protected boolean work() {
        made = 0;
        int hot = tanks.amountOf(new FluidStack(ModFluids.hotSodium, 1));
        int water = tanks.amountOf(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1));
        int sodium = Math.min(RATE, Math.min(hot, (int) (water / STEAM_PER_SODIUM)));
        // only as much as the outputs can hold
        while (sodium > 0 && !tanks.fitsOutputs(java.util.Arrays.asList(
                new FluidStack(ModFluids.superheatedSteam, (int) (sodium * STEAM_PER_SODIUM)),
                new FluidStack(ModFluids.liquidSodium, sodium)), 1)) {
            sodium /= 2;
        }
        if (sodium > 0) {
            int steam = (int) (sodium * STEAM_PER_SODIUM);
            tanks.use(new FluidStack(ModFluids.hotSodium, sodium));
            tanks.use(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, steam));
            tanks.produce(new FluidStack(ModFluids.superheatedSteam, steam));
            tanks.produce(new FluidStack(ModFluids.liquidSodium, sodium));
            made = steam;
        }
        pushFluid(2);
        pushFluid(3);
        return made > 0;
    }

    /** It wears only from nothing: there is nothing to break in a bundle of tubes. */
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

    @Override
    public String rateKey() {
        return "gui.ohmworks.rate_steam";
    }

    @Override
    public double getRate() {
        return made;
    }
}
