package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import mods.ohmworks.ModContent;
import mods.ohmworks.ModSettings;
import mods.ohmworks.fluid.ModFluids;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * The high-pressure boiler of a thermal power plant: burns furnace fuel or crude oil and turns water into superheated
 * steam, up to {@link #STEAM} mB a tick once hot. The smoke goes up the chimney, the ash into its output. The steam is
 * pushed out of its output hatches; without water its tubes burn out.
 */
public class TileHpBoiler extends TileEnergy {

    public static final int HOT = 1000;
    public static final int STEAM = 512;
    /** Superheated steam per tick of furnace burn time, and per mB of crude oil. */
    public static final int STEAM_PER_BURN = 8, STEAM_PER_OIL = 64, STEAM_PER_FUEL_OIL = 96;
    /** Burn time that leaves one ash. */
    public static final int ASH_EVERY = 6400;
    private static final int OIL_SIP = 16;
    private static final Part[] PARTS = {Part.TUBES};

    private int heat;
    /** Steam the fuel already taken will still make. */
    private int fuel;
    /** Whether the fire now burns oil rather than furnace fuel: oil smoke holds more sulfur. */
    private boolean burnsOil;
    private int ash;
    private int made;

    public TileHpBoiler(BlockPos pos, BlockState state) {
        super(pos, state, 0, new Slots(1, 1, 0, 0), new Tanks(2, 1, f -> f == net.minecraft.world.level.material.Fluids.WATER || f == ModFluids.crudeOil || f == ModFluids.fuelOil),
                new MultiblockFrame(Pattern.highPressureBoiler()));
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    @Override
    protected boolean isValidInput(ItemStack stack) {
        return (net.minecraftforge.common.ForgeHooks.getBurnTime(stack, null) > 0) && !stack.hasCraftingRemainingItem();
    }

    public int getHeat() {
        return heat;
    }

    /** For tests. */
    public void setHeat(int value) {
        heat = Math.max(0, Math.min(HOT, value));
    }

    @Override
    public TileScrubber.Smoke smoke() {
        return burnsOil ? TileScrubber.Smoke.OIL : TileScrubber.Smoke.SOLID;
    }

    private int water() {
        return tanks.amountOf(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1));
    }

    @Override
    protected boolean work() {
        made = 0;
        int room = tanks.get(2).getCapacity() - tanks.get(2).getFluidAmount();
        if (fuel < STEAM && room > 0) {
            ItemStack stack = inventory.getStackInSlot(0);
            int time = net.minecraftforge.common.ForgeHooks.getBurnTime(stack, null);
            if (time > 0 && isValidInput(stack)) {
                fuel += time * STEAM_PER_BURN;
                ash += time;
                burnsOil = false;
                inventory.setStackInSlot(0, ItemHandlerHelper.copyStackWithSize(stack, stack.getCount() - 1));
            } else if (tanks.amountOf(new FluidStack(ModFluids.crudeOil, 1)) >= OIL_SIP) {
                tanks.use(new FluidStack(ModFluids.crudeOil, OIL_SIP));
                fuel += OIL_SIP * STEAM_PER_OIL;
                burnsOil = true;
            } else if (tanks.amountOf(new FluidStack(ModFluids.fuelOil, 1)) >= OIL_SIP) {
                tanks.use(new FluidStack(ModFluids.fuelOil, OIL_SIP));
                fuel += OIL_SIP * STEAM_PER_FUEL_OIL;
                burnsOil = true;
            }
        }
        boolean burning = fuel > 0 && room > 0;
        heat = burning ? Math.min(HOT, heat + 1) : Math.max(0, heat - 2);
        if (burning) {
            int rate = STEAM * heat / HOT;
            if (isWorn(Part.TUBES)) {
                rate = rate * 3 / 4;
            }
            if (heat < HOT / 4) {
                fuel = Math.max(0, fuel - STEAM / 16); // warming up the tubes
            } else if (water() >= rate) {
                made = Math.min(rate, Math.min(room, fuel));
                tanks.use(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, made));
                tanks.produce(new FluidStack(ModFluids.superheatedSteam, made));
                fuel -= made;
            } else if (ModSettings.machineWear) {
                wear(Part.TUBES, 2);
            }
        }
        while (ash >= ASH_EVERY) {
            int out = slots.inputs;
            ItemStack present = inventory.getStackInSlot(out);
            if (!present.isEmpty() && (present.getItem() != ModContent.ITEMS.get("ash") || present.getCount() >= 64)) {
                break;
            }
            inventory.setStackInSlot(out, ModContent.stack("ash", present.getCount() + 1));
            ash -= ASH_EVERY;
        }
        pushFluid(2);
        return burning;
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

    /** Degrees Celsius of the steam, from 20 cold to 540 hot. */
    @Override
    public int barValue() {
        return 20 + heat * 520 / HOT;
    }

    @Override
    public int barMax() {
        return 540;
    }

    @Override
    public String barKey() {
        return "gui.ohmworks.boiler_heat";
    }

    @Override
    public String rateKey() {
        return "gui.ohmworks.rate_steam";
    }

    @Override
    public double getRate() {
        return made;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        heat = tag.getInt("Heat");
        fuel = tag.getInt("Fuel");
        burnsOil = tag.getBoolean("BurnsOil");
        ash = tag.getInt("Ash");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putInt("Heat", heat);
        tag.putInt("Fuel", fuel);
        tag.putBoolean("BurnsOil", burnsOil);
        tag.putInt("Ash", ash);
        super.saveAdditional(tag);
    }
}
