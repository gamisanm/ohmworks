package mods.ohmworks.block;

import java.util.Random;

import mods.ohmworks.world.Contamination;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.IPlantable;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Soil soaked with chemical waste: nothing grows on it, and whatever walks on it is poisoned now and then. */
public class BlockContaminatedSoil extends Block {

    public BlockContaminatedSoil() {
        super(Material.GROUND);
        setSoundType(SoundType.GROUND);
    }

    @Override
    public boolean canSustainPlant(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing direction, IPlantable plantable) {
        return false;
    }

    @Override
    public void onEntityWalk(World world, BlockPos pos, Entity entity) {
        if (!world.isRemote && entity instanceof EntityLivingBase && world.rand.nextInt(4) == 0) {
            Contamination.poison((EntityLivingBase) entity, 60, 0);
        }
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random rand) {
        if (rand.nextInt(5) == 0 && world.isAirBlock(pos.up())) {
            world.spawnParticle(EnumParticleTypes.SPELL_MOB, pos.getX() + rand.nextDouble(), pos.getY() + 1.05,
                    pos.getZ() + rand.nextDouble(), 0.45, 0.55, 0.12);
        }
    }
}
