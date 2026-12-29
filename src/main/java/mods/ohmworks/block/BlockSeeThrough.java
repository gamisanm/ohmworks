package mods.ohmworks.block;

import mods.ohmworks.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Polycarbonate glass and plastic grating: light passes, and blocks of one kind side by side show no seams. */
public class BlockSeeThrough extends Block {

    private final boolean glass;

    public BlockSeeThrough(Properties properties, boolean glass) {
        super(properties);
        this.glass = glass;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1F;
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean skipRendering(BlockState state, BlockState other, Direction side) {
        return other.is(this) || super.skipRendering(state, other, side);
    }

    /** For the tests and the handbook: whether this is the blast-proof glass. */
    public boolean isGlass() {
        return glass && this == ModContent.POLYCARBONATE_GLASS;
    }
}
