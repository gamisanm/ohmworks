package mods.ohmworks.fluid;

import java.util.Random;

import mods.ohmworks.Tags;
import mods.ohmworks.world.Contamination;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.BlockFluidClassic;
import net.minecraftforge.fluids.Fluid;

/**
 * Chemical waste let out into the world: a sour green pool. Whatever wades in it is poisoned, and a pool slowly
 * poisons the soil around it and kills the plants (see {@link Contamination}).
 */
public class BlockWaste extends BlockFluidClassic {

    public BlockWaste(Fluid fluid) {
        super(fluid, Material.WATER);
        setRegistryName(Tags.MOD_ID, "chemical_waste");
        setTranslationKey(Tags.MOD_ID + ".chemical_waste");
        setQuantaPerBlock(5);
        setTickRate(10);
        setTickRandomly(true);
    }

    @Override
    public void randomTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (!world.isRemote && isSourceBlock(world, pos)) {
            Contamination.spread(world, pos, random);
        }
    }

    @Override
    public void onEntityCollision(World world, BlockPos pos, IBlockState state, Entity entity) {
        if (!world.isRemote && entity instanceof EntityLivingBase) {
            EntityLivingBase living = (EntityLivingBase) entity;
            if (Contamination.poison(living, 100, 1)) {
                living.addPotionEffect(new PotionEffect(MobEffects.NAUSEA, 140, 0));
            }
        }
    }
}
