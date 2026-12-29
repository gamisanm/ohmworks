package mods.ohmworks.fluid;

import java.util.function.Supplier;

import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.fluids.ForgeFlowingFluid;

/** Crude oil standing in a lake: thick and slow, it spreads only a few blocks. */
public class BlockCrudeOil extends LiquidBlock {

    public BlockCrudeOil(Supplier<? extends ForgeFlowingFluid> fluid, BlockBehaviour.Properties properties) {
        super(fluid, properties);
    }
}
