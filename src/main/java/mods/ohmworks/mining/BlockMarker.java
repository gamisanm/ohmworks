package mods.ohmworks.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A survey marker: a thin post. Two of them on opposite corners, at one height, mark out a quarry. */
public class BlockMarker extends Block {

    private static final VoxelShape SHAPE = Block.box(6, 0, 6, 10, 13, 10);

    public BlockMarker(Properties properties) {
        super(properties);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
