package mods.ohmworks.block;

import java.util.function.Supplier;

import mods.ohmworks.tile.TileController;
import mods.ohmworks.tile.TileEnergy;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/** The controller's block: a machine that also sends redstone out of the sides its rules name. */
public class BlockController extends BlockMachine {

    public BlockController(Supplier<TileEnergy> tile) {
        super(tile);
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean canProvidePower(IBlockState state) {
        return true;
    }

    /** side points from this block away from the one asking. */
    @Override
    @SuppressWarnings("deprecation")
    public int getWeakPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        TileEntity tile = world.getTileEntity(pos);
        return tile instanceof TileController ? ((TileController) tile).signalTowards(side.getOpposite()) : 0;
    }
}
