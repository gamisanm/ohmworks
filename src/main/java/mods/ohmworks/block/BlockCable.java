package mods.ohmworks.block;

import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.ModSettings;
import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.energy.IEuHandler;
import mods.ohmworks.energy.PowerClass;
import mods.ohmworks.world.Damage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.registries.ForgeRegistries;

public class BlockCable extends BlockConduit {

    /** EU per tick that fit through this cable. */
    public final int limit;
    /** The highest voltage class it carries without burning. */
    public final PowerClass powerClass;
    /** Share of the energy lost per block, in thousandths. */
    public final int loss;
    /** A rubber coat: loses half as much and does not shock whoever touches it. */
    public final boolean insulated;

    public BlockCable(Properties properties, int limit, int loss) {
        this(properties, limit, loss, false);
    }

    public BlockCable(Properties properties, int limit, int loss, boolean insulated) {
        this(properties, limit, loss, insulated, insulated ? 3 : 2);
    }

    /** @param radius half the thickness, in 1/16 of a block: as thick as its model */
    public BlockCable(Properties properties, int limit, int loss, boolean insulated, int radius) {
        super(properties, radius);
        this.limit = limit;
        this.powerClass = PowerClass.of(limit);
        this.loss = loss;
        this.insulated = insulated;
        BlockState state = stateDefinition.any();
        for (BooleanProperty side : PipeBlock.PROPERTY_BY_DIRECTION.values()) {
            state = state.setValue(side, false);
        }
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PipeBlock.PROPERTY_BY_DIRECTION.values().toArray(new BooleanProperty[0]));
    }

    @Override
    protected BlockState withLinks(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side), reaches(level, pos, side));
        }
        return state;
    }

    @Override
    protected boolean linked(BlockState state, Direction side) {
        return state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side));
    }

    private static boolean reaches(BlockGetter level, BlockPos pos, Direction side) {
        BlockPos other = pos.relative(side);
        Block near = level.getBlockState(other).getBlock();
        if (near instanceof BlockCable || near instanceof mods.ohmworks.line.BlockMast) {
            return true;
        }
        BlockEntity tile = level.getBlockEntity(other);
        if (tile instanceof IEuHandler handler) {
            return handler.connectsTo(side.getOpposite());
        }
        // blocks of other mods that take Forge Energy
        return tile != null && tile.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY,
                side.getOpposite()).map(net.minecraftforge.energy.IEnergyStorage::canReceive).orElse(false);
    }

    /** A bare cable under load shocks whatever touches it: harder the higher the class. */
    @Override
    @SuppressWarnings("deprecation")
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (insulated || level.isClientSide || !(entity instanceof LivingEntity living) || !ModSettings.cableShock) {
            return;
        }
        PowerClass live = EnergyNet.liveClass(level, pos);
        float damage = live == null ? 0 : mods.ohmworks.world.Hazards.through(living, 2 << live.ordinal());
        if (damage > 0 && entity.hurt(Damage.source(level, Damage.SHOCK), damage)) {
            level.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 0.4F, 2F);
            if (level instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.ENCHANTED_HIT, entity.getX(), entity.getY() + entity.getBbHeight() / 2,
                        entity.getZ(), 8, 0.2, 0.3, 0.2, 0.1);
            }
        }
    }

    /** Cable blocks one bitumen or rubber coats where they lie. */
    public static final int COATED_PER_ITEM = 4;

    private static final TagKey<Item> RUBBER = TagKey.create(Registries.ITEM, new ResourceLocation("forge", "rubber"));

    /** The insulated cable of the same metal, or null when there is none (or this one is insulated already). */
    @Nullable
    public Block insulatedKind() {
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(this);
        if (insulated || id == null) {
            return null;
        }
        Block kind = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id.getNamespace(), "insulated_" + id.getPath()));
        return kind instanceof BlockCable ? kind : null;
    }

    /** Whether the stack coats bare cable: bitumen, or rubber by its forge tag. */
    public static boolean isCoating(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.getItem() == mods.ohmworks.ModContent.ITEMS.get("bitumen") || stack.is(RUBBER);
    }

    /**
     * Coats the bare cable at pos and the same cable joined to it, up to {@link #COATED_PER_ITEM} blocks, nearest first.
     * @return how many blocks were coated
     */
    public static int coat(Level level, BlockPos pos) {
        BlockState from = level.getBlockState(pos);
        if (!(from.getBlock() instanceof BlockCable bare) || bare.insulatedKind() == null) {
            return 0;
        }
        Block coated = bare.insulatedKind();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        queue.add(pos);
        seen.add(pos);
        int done = 0;
        while (!queue.isEmpty() && done < COATED_PER_ITEM) {
            BlockPos at = queue.poll();
            BlockState old = level.getBlockState(at);
            BlockState now = coated.defaultBlockState();
            for (BooleanProperty side : PipeBlock.PROPERTY_BY_DIRECTION.values()) {
                now = now.setValue(side, old.getValue(side));
            }
            level.setBlock(at, now, 3);
            done++;
            for (Direction side : Direction.values()) {
                BlockPos next = at.relative(side);
                if (seen.add(next) && level.getBlockState(next).getBlock() == bare) {
                    queue.add(next);
                }
            }
        }
        return done;
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (!isCoating(held) || insulatedKind() == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            coat(level, pos);
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            level.playSound(null, pos, SoundEvents.SLIME_BLOCK_PLACE, SoundSource.BLOCKS, 0.7F, 0.8F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!old.is(this)) {
            EnergyNet.topologyChanged(level);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            EnergyNet.topologyChanged(level);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.ohmworks.cable", ModSettings.fe(limit)));
        tooltip.add(Component.translatable("tooltip.ohmworks.cable_class", Component.translatable(powerClass.translationKey()), loss / 10.0));
        tooltip.add(Component.translatable(insulated ? "tooltip.ohmworks.cable_insulated" : "tooltip.ohmworks.cable_bare"));
    }
}
