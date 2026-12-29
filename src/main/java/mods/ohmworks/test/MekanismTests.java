package mods.ohmworks.test;

import mekanism.api.Action;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.gas.Gas;
import mekanism.api.chemical.gas.GasStack;
import mekanism.api.chemical.gas.IGasHandler;
import mods.ohmworks.ModContent;
import mods.ohmworks.Ohmworks;
import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.fluid.ModFluids;
import mods.ohmworks.tile.TileEnergy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Our gases as Mekanism gases. Development only, with Mekanism in the dev run. */
@GameTestHolder(Ohmworks.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MekanismTests {

    private MekanismTests() {}

    @GameTest(template = "test/empty")
    public static void mekanismGases(GameTestHelper helper) {
        if (!ModList.get().isLoaded("mekanism")) {
            helper.succeed();
            return;
        }
        Gas hydrogen = MekanismAPI.gasRegistry().getValue(new ResourceLocation("mekanism", "hydrogen"));
        Gas ammonia = MekanismAPI.gasRegistry().getValue(new ResourceLocation(Ohmworks.MOD_ID, "ammonia"));
        helper.assertTrue(ammonia != null && !ammonia.isEmptyType(), "our ammonia is not a Mekanism gas");

        BlockPos at = new BlockPos(2, 1, 2);
        helper.setBlock(at, ModContent.GAS_HOLDER.defaultBlockState().setValue(BlockMachine.FACING, Direction.NORTH));
        TileEnergy holder = (TileEnergy) helper.getBlockEntity(at);
        IGasHandler gas = holder.getCapability(CapabilityManager.get(new CapabilityToken<IGasHandler>() {}), Direction.UP)
                .orElse(null);
        helper.assertTrue(gas != null, "gas holder offers no Mekanism gas handler");
        GasStack left = gas.insertChemical(new GasStack(hydrogen, 1000), Action.EXECUTE);
        helper.assertTrue(left.isEmpty(), "gas holder left " + left.getAmount() + " mB of hydrogen");
        int held = holder.tanks.amountOf(new FluidStack(ModFluids.hydrogen, 1));
        helper.assertTrue(held == 1000, "gas holder holds " + held + " mB of our hydrogen");
        GasStack out = gas.extractChemical(400, Action.EXECUTE);
        helper.assertTrue(out.getAmount() == 400 && out.getType() == hydrogen, "gas holder gave " + out);
        helper.succeed();
    }
}
