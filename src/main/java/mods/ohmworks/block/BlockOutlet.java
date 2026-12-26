package mods.ohmworks.block;

import mods.ohmworks.tile.TileOutlet;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/** The waste outlet: takes chemical waste from pipes and pours it out beneath it, into the world. */
public class BlockOutlet extends Block {

    public BlockOutlet() {
        super(Material.IRON);
        setSoundType(SoundType.METAL);
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileOutlet();
    }
}
