package mods.ohmworks.block;

import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.ModContent;
import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.tile.Ticking;
import mods.ohmworks.tile.TileEnergy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.items.ItemStackHandler;

@SuppressWarnings("deprecation")
public class BlockMachine extends Block implements EntityBlock {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    /** A machine with a model of its own: its neighbours show their faces to it. */
    public static class Shaped extends BlockMachine {
        public Shaped(Properties properties) {
            super(properties);
        }

        @Override
        public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
            return true;
        }
    }

    public BlockMachine(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return ModContent.typeFor(state).create(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return Ticks.ticker();
    }

    /** Particles of a working machine, client side only: see {@link MachineEffects}. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        MachineEffects.animate(state, level, pos, random);
    }

    /** Block events go to the machine, as the transfer arm's swing does. */
    @Override
    public boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        BlockEntity te = level.getBlockEntity(pos);
        return te != null && te.triggerEvent(id, param);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!old.is(state.getBlock())) {
            EnergyNet.topologyChanged(level);
        }
    }

    /** A turn with the wrench. */
    public boolean rotateBlock(Level level, BlockPos pos, Direction axis) {
        BlockState state = level.getBlockState(pos);
        level.setBlock(pos, state.setValue(FACING, state.getValue(FACING).getClockWise()), 3);
        EnergyNet.topologyChanged(level);
        return true;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (state.is(newState.getBlock())) {
            return; // only lit up or turned: the machine stays
        }
        BlockEntity te = level.getBlockEntity(pos);
        if (te instanceof TileEnergy machine) {
            if (machine.frame != null) {
                machine.frame.dissolve(level, pos, state);
            }
            // Waste in its tanks runs out where it stood
            int waste = 0;
            for (int i = 0; i < machine.tanks.size(); i++) {
                net.minecraftforge.fluids.FluidStack in = machine.tanks.get(i).getFluid();
                if (!in.isEmpty() && in.getFluid().isSame(mods.ohmworks.fluid.ModFluids.chemicalWaste)) {
                    waste += in.getAmount();
                }
            }
            if (waste > 0) {
                mods.ohmworks.world.Contamination.spill(level, pos, waste);
            }
            ItemStackHandler items = machine.getInventory();
            for (int i = 0; i < items.getSlots(); i++) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(i));
            }
        }
        EnergyNet.topologyChanged(level);
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        BlockEntity te = level.getBlockEntity(pos);
        if (te instanceof TileEnergy machine && machine.frame != null && player.isShiftKeyDown()
                && player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()) {
            // Sneak-click with empty hands: the building preview.
            if (level.isClientSide && hand == InteractionHand.MAIN_HAND) {
                mods.ohmworks.client.Hologram.toggle(level, pos);
            }
            return InteractionResult.SUCCESS;
        }
        if (!level.isClientSide && te instanceof TileEnergy machine) {
            use(machine, player, hand);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Server side. Also called when a port of a multiblock is clicked. */
    static void use(TileEnergy tile, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof mods.ohmworks.item.ItemSparePart spare) {
            mods.ohmworks.tile.Part part = spare.part;
            if (mods.ohmworks.item.ItemSparePart.isWorn(held)) {
                player.displayClientMessage(Component.translatable("message.ohmworks.part_worn_spare"), true);
                return;
            }
            int oldCondition = tile.has(part) ? tile.condition(part) : 0;
            int oldGrade = tile.has(part) ? tile.grade(part) : 0;
            TileEnergy.Replace result = tile.replace(part, spare.grade);
            if (result == TileEnergy.Replace.REPLACED) {
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                // The old part comes back worn, to be refurbished on a fitter's bench.
                ItemStack old = mods.ohmworks.item.ItemSparePart.worn(part, oldGrade, oldCondition);
                if (!old.isEmpty() && !player.getInventory().add(old)) {
                    player.drop(old, false);
                }
            }
            player.displayClientMessage(Component.translatable("message.ohmworks.part_" + result.name().toLowerCase(java.util.Locale.ROOT),
                    Component.translatable(part.translationKey())), true);
            return;
        }
        if (tile instanceof mods.ohmworks.tile.TileBoard board && held.getItem() instanceof mods.ohmworks.item.ItemCircuit) {
            int number = mods.ohmworks.item.ItemCircuit.number(held);
            if (number >= 1 && number <= 3) { // the circuit is only shown to the board, not put in
                board.setPriority(number);
                player.displayClientMessage(Component.translatable("message.ohmworks.priority",
                        Component.translatable("priority.ohmworks." + number)), true);
                return;
            }
        }
        if (tile instanceof mods.ohmworks.tile.TileTransformer transformer && player.isShiftKeyDown() && held.isEmpty()) {
            boolean up = transformer.toggle();
            player.displayClientMessage(Component.translatable(up ? "message.ohmworks.step_up" : "message.ohmworks.step_down"), true);
            return;
        }
        if (tile.isBroken()) {
            player.displayClientMessage(Component.translatable("message.ohmworks.broken",
                    Component.translatable(tile.brokenPart().translationKey()),
                    Component.translatable("item.ohmworks." + tile.brokenPart().spare())), true);
        }
        net.minecraftforge.fluids.capability.IFluidHandler fluids = tile.fluidAccess(tile.tanks.size() > 0 ? tile.tanks : null, true);
        if (fluids != null && FluidUtil.interactWithFluidHandler(player, hand, fluids)) {
            return;
        }
        BlockPos pos = tile.getBlockPos();
        if (tile.frame != null) {
            tile.frame.validate(tile.getLevel(), pos);
            BlockPos problem = tile.frame.getProblem();
            if (!tile.frame.isFormed() && problem != null) {
                Component needed = Component.translatable(tile.frame.getProblemNeed());
                player.sendSystemMessage(Component.translatable("message.ohmworks.incomplete",
                        problem.getX(), problem.getY(), problem.getZ(), needed));
                player.sendSystemMessage(Component.translatable("message.ohmworks.hologram_hint"));
                return;
            }
        }
        mods.ohmworks.gui.Menus.open(player, tile);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc"));
    }

    /** One ticker for every block entity of the mod that ticks. */
    public static final class Ticks {
        private static final BlockEntityTicker<BlockEntity> TICKER = (level, pos, state, tile) -> {
            if (tile instanceof Ticking ticking) {
                ticking.tick();
            }
        };

        private Ticks() {}

        @SuppressWarnings("unchecked")
        public static <T extends BlockEntity> BlockEntityTicker<T> ticker() {
            return (BlockEntityTicker<T>) TICKER;
        }
    }
}
