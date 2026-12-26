package mods.ohmworks.fluid;

import mods.ohmworks.Tags;
import net.minecraft.block.material.Material;
import net.minecraftforge.fluids.BlockFluidClassic;
import net.minecraftforge.fluids.Fluid;

/** Crude oil standing in a lake: thick and slow, it spreads only a few blocks. */
public class BlockCrudeOil extends BlockFluidClassic {

    public BlockCrudeOil(Fluid fluid) {
        super(fluid, Material.WATER);
        setRegistryName(Tags.MOD_ID, "crude_oil");
        setTranslationKey(Tags.MOD_ID + ".crude_oil");
        setQuantaPerBlock(4);
        setTickRate(20);
    }
}
