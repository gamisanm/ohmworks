package mods.ohmworks.fluid;

import java.util.function.Supplier;

import mods.ohmworks.world.Contamination;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.ForgeFlowingFluid;

/**
 * Chemical waste let out into the world: a sour green pool. Whatever wades in it is poisoned, and a pool slowly
 * poisons the soil around it and kills the plants (see {@link Contamination}).
 */
public class BlockWaste extends LiquidBlock {

    public BlockWaste(Supplier<? extends ForgeFlowingFluid> fluid, BlockBehaviour.Properties properties) {
        super(fluid, properties.randomTicks());
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return state.getFluidState().isSource();
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getFluidState().isSource()) {
            Contamination.spread(level, pos, random);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide && entity instanceof LivingEntity living) {
            if (Contamination.poison(living, 100, 1)) {
                living.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 140, 0));
            }
        }
    }
}
