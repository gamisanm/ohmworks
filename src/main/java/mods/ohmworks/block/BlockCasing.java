package mods.ohmworks.block;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.property.ExtendedBlockState;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.common.property.IUnlistedProperty;

/**
 * A multiblock casing. While its structure is formed it is marked {@link #FORMED}, and then it joins its neighbours of
 * the structure: the frame of its texture stays only on the sides that face out of the structure, so a formed
 * multiblock reads as one panel.
 */
public class BlockCasing extends Block {

    public static final PropertyBool FORMED = PropertyBool.create("formed");

    /** Four bits a face, in {@link EnumFacing#getIndex()} order: 1 up, 2 right, 4 down, 8 left as seen from outside. */
    public static final IUnlistedProperty<Integer> JOINS = new IUnlistedProperty<Integer>() {
        @Override
        public String getName() {
            return "joins";
        }

        @Override
        public boolean isValid(Integer value) {
            return true;
        }

        @Override
        public Class<Integer> getType() {
            return Integer.class;
        }

        @Override
        public String valueToString(Integer value) {
            return Integer.toHexString(value);
        }
    };

    public BlockCasing(Material material, SoundType sound) {
        super(material);
        setSoundType(sound);
        setDefaultState(blockState.getBaseState().withProperty(FORMED, false));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new ExtendedBlockState(this, new IProperty[] {FORMED}, new IUnlistedProperty[] {JOINS});
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FORMED) ? 1 : 0;
    }

    @Override
    @SuppressWarnings("deprecation")
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FORMED, (meta & 1) == 1);
    }

    @Override
    public int damageDropped(IBlockState state) {
        return 0;
    }

    /** The texture's up and right on a face, as seen from outside. */
    public static EnumFacing[] axes(EnumFacing face) {
        switch (face) {
            case UP:
                return new EnumFacing[] {EnumFacing.NORTH, EnumFacing.EAST};
            case DOWN:
                return new EnumFacing[] {EnumFacing.SOUTH, EnumFacing.EAST};
            default:
                return new EnumFacing[] {EnumFacing.UP, face.rotateYCCW()};
        }
    }

    @Override
    public IBlockState getExtendedState(IBlockState state, IBlockAccess world, BlockPos pos) {
        if (!(state instanceof IExtendedBlockState) || !state.getValue(FORMED)) {
            return state;
        }
        int joins = 0;
        for (EnumFacing face : EnumFacing.values()) {
            EnumFacing[] axes = axes(face);
            EnumFacing[] sides = {axes[0], axes[1], axes[0].getOpposite(), axes[1].getOpposite()};
            for (int bit = 0; bit < 4; bit++) {
                if (joins(world, pos, face, sides[bit])) {
                    joins |= 1 << (face.getIndex() * 4 + bit);
                }
            }
        }
        return ((IExtendedBlockState) state).withProperty(JOINS, joins);
    }

    /** Whether the face goes on into the neighbour that way, without a step. */
    private boolean joins(IBlockAccess world, BlockPos pos, EnumFacing face, EnumFacing side) {
        BlockPos next = pos.offset(side);
        if (!partOf(world.getBlockState(next))) {
            return false;
        }
        IBlockState cover = world.getBlockState(next.offset(face)); // a block over the neighbour's face hides it
        return !partOf(cover) && !cover.isOpaqueCube();
    }

    private boolean partOf(IBlockState state) {
        Block block = state.getBlock();
        return block == this && state.getValue(FORMED) || block instanceof BlockPort || block instanceof BlockMachine;
    }
}
