package mods.ohmworks.compat;

import javax.annotation.Nullable;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.common.Loader;

/**
 * The doors to other mods, in types of our own and Forge's only, so this class loads without them. Each call goes on
 * to a class of that mod's compat only when the mod is there.
 */
public final class Compat {

    public static final boolean MEKANISM = Loader.isModLoaded("mekanism");

    private Compat() {}

    /** After our fluids are registered: our gases become Mekanism gases. */
    public static void registerGases() {
        if (MEKANISM) {
            MekanismGases.register();
        }
    }

    /** A capability of another mod for a machine's tanks, as seen from one side; null if none. */
    @Nullable
    public static <T> T capability(Capability<T> capability, @Nullable IFluidHandler tanks, boolean fill, boolean drain) {
        if (MEKANISM && tanks != null) {
            return MekanismGases.capability(capability, tanks, fill, drain);
        }
        return null;
    }

    /** Pushes gas into a Mekanism tube or tank on that side; returns how much went. */
    public static int pushGas(TileEntity target, EnumFacing side, FluidStack fluid) {
        return MEKANISM ? MekanismGases.push(target, side, fluid) : 0;
    }
}
