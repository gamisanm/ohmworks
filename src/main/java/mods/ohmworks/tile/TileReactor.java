package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import mods.ohmworks.ModContent;
import mods.ohmworks.ModSettings;
import mods.ohmworks.fluid.ModFluids;
import mods.ohmworks.item.ItemFuelRod;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.fluids.FluidStack;

/**
 * The reactor: fuel rods heat the core and the core boils water into superheated steam, with heavy water as the
 * moderator; without heavy water the rods do not react. Steam that cannot leave, or water that runs out, leaves the heat
 * in the core: above {@link #SAFE} °C the vessel wears out, and with the vessel gone the reactor stops until it is
 * replaced. A redstone signal on the controller pulls the control rods in. Nothing ever explodes.
 * <p>
 * With liquid sodium in it the core heats the sodium first, and the hot sodium goes out to a heat exchanger, which
 * makes a quarter more steam of it; water still boils with whatever heat is left.
 */
public class TileReactor extends TileEnergy {

    public static final int RODS = 4;
    /** Superheated steam a rod makes per tick at full heat. */
    public static final int ROD_STEAM = 128;
    public static final int SAFE = 1000, MAX = 1200;
    /** Ticks a rod runs on one mB of heavy water. */
    public static final int HEAVY_WATER_TICKS = 100;
    private static final Part[] PARTS = {Part.VESSEL};

    private double temperature = 20;
    private double heavyCarry;
    private int made, heated;
    private int active;

    public TileReactor(BlockPos pos, BlockState state) {
        super(pos, state, 0, new Slots(RODS, RODS, 0, 0),
                new Tanks(3, 2, f -> f == net.minecraft.world.level.material.Fluids.WATER || f == ModFluids.heavyWater || f == ModFluids.liquidSodium),
                new MultiblockFrame(Pattern.reactor()));
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    @Override
    protected boolean isValidInput(ItemStack stack) {
        return stack.getItem() instanceof ItemFuelRod;
    }

    public double getTemperature() {
        return temperature;
    }

    /** For tests. */
    public void setTemperature(double value) {
        temperature = value;
    }

    public int getActiveRods() {
        return active;
    }

    /** The vessel wears only from heat. */
    @Override
    protected void wearFromWork() {}

    @Override
    protected boolean work() {
        made = 0;
        active = 0;
        boolean withdrawn = level.hasNeighborSignal(worldPosition);
        int heavy = tanks.amountOf(new FluidStack(ModFluids.heavyWater, 1));
        if (!withdrawn && heavy > 0) {
            for (int slot = 0; slot < RODS; slot++) {
                ItemStack rod = inventory.getStackInSlot(slot);
                if (!(rod.getItem() instanceof ItemFuelRod)) {
                    continue;
                }
                active++;
                if (ItemFuelRod.burn(rod)) {
                    spend(slot);
                }
            }
            heavyCarry += active / (double) HEAVY_WATER_TICKS;
            if (heavyCarry >= 1) {
                tanks.use(new FluidStack(ModFluids.heavyWater, (int) heavyCarry));
                heavyCarry -= (int) heavyCarry;
            }
        }
        int heat = active * ROD_STEAM;
        // Below 200 °C the core only warms up; at 400 °C it boils all the water its heat allows.
        double boil = Math.max(0, Math.min(1, (temperature - 200) / 200));
        int usable = (int) (heat * boil);
        // Sodium first: it carries the heat out to the heat exchanger
        int sodium = tanks.amountOf(new FluidStack(ModFluids.liquidSodium, 1));
        heated = Math.min(usable, sodium);
        while (heated > 0 && !tanks.fitsOutputs(java.util.Collections.singletonList(new FluidStack(ModFluids.hotSodium, heated)), 1)) {
            heated /= 2;
        }
        if (heated > 0) {
            tanks.use(new FluidStack(ModFluids.liquidSodium, heated));
            tanks.produce(new FluidStack(ModFluids.hotSodium, heated));
        }
        int water = tanks.amountOf(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1));
        made = Math.min(usable - heated, water);
        while (made > 0 && !tanks.fitsOutputs(java.util.Collections.singletonList(new FluidStack(ModFluids.superheatedSteam, made)), 1)) {
            made /= 2;
        }
        if (made > 0) {
            tanks.use(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, made));
            tanks.produce(new FluidStack(ModFluids.superheatedSteam, made));
        }
        temperature += (heat - made - heated) / 128.0 - (temperature - 20) / 400.0;
        temperature = Math.max(20, Math.min(MAX, temperature));
        if (temperature > SAFE && ModSettings.machineWear) {
            wear(Part.VESSEL, (temperature - SAFE) / 50 + 1);
            if (age() % 20 == 0 && level instanceof ServerLevel) {
                level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8F, 0.5F);
                ((ServerLevel) level).sendParticles(ParticleTypes.LARGE_SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 1.2,
                        worldPosition.getZ() + 0.5, 6, 0.6, 0.2, 0.6, 0.02);
            }
        }
        pushFluid(3);
        pushFluid(4);
        return active > 0;
    }

    /** A spent rod moves to the outputs, if there is room; otherwise it stays, cold. */
    private void spend(int slot) {
        for (int out = RODS; out < RODS * 2; out++) {
            if (inventory.getStackInSlot(out).isEmpty()) {
                inventory.setStackInSlot(out, ModContent.stack("depleted_fuel_rod", 1));
                inventory.setStackInSlot(slot, ItemStack.EMPTY);
                return;
            }
        }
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

    @Override
    public int barValue() {
        return (int) temperature;
    }

    @Override
    public int barMax() {
        return MAX;
    }

    @Override
    public String barKey() {
        return "gui.ohmworks.reactor_heat";
    }

    @Override
    public String rateKey() {
        return "gui.ohmworks.rate_steam";
    }

    @Override
    public double getRate() {
        return made + heated;
    }

    /** Hot sodium made last tick. */
    public int getHeated() {
        return heated;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        temperature = tag.contains("Temperature") ? tag.getDouble("Temperature") : 20;
        heavyCarry = tag.getDouble("HeavyCarry");
        // Before 1.4 the reactor had three tanks, the third the steam: move it to the steam output
        net.minecraftforge.fluids.FluidStack third = tanks.get(2).getFluid();
        if (third != null && third.getFluid() == ModFluids.superheatedSteam) {
            tanks.get(2).setFluid(null);
            tanks.produce(third);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putDouble("Temperature", temperature);
        tag.putDouble("HeavyCarry", heavyCarry);
        super.saveAdditional(tag);
    }
}
