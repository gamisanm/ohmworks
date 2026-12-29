package mods.ohmworks.block;

import mods.ohmworks.tile.TileController;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The controller: a machine that gives a redstone signal by its rules. */
public class BlockController extends BlockMachine {

    public BlockController(Properties properties) {
        super(properties);
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    /** side points from the block asking towards this one. */
    @Override
    @SuppressWarnings("deprecation")
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        BlockEntity tile = level.getBlockEntity(pos);
        return tile instanceof TileController controller ? controller.signalTowards(side.getOpposite()) : 0;
    }
}
