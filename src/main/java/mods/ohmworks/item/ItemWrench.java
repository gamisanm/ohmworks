package mods.ohmworks.item;

import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.block.BlockConduit;
import mods.ohmworks.block.BlockMachine;
import mods.ohmworks.block.BlockPipe;
import mods.ohmworks.block.BlockPort;
import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.pipe.TilePipe;
import mods.ohmworks.tile.SideMode;
import mods.ohmworks.tile.TileEnergy;
import mods.ohmworks.tile.TilePort;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

/**
 * Sets up the sides of pipes and multiblock ports. Machines it either turns or sets up, sneak-right-click in
 * the air switches between the two. Sneak-right-click on any of these blocks picks it up.
 */
public class ItemWrench extends Item {

    private static final String SIDES_TAG = "Sides";

    public ItemWrench() {
        super(new Item.Properties().stacksTo(1));
    }

    private static boolean setsSides(ItemStack stack) {
        return stack.hasTag() && stack.getTag().getBoolean(SIDES_TAG);
    }

    private static String modeKey(ItemStack stack) {
        return "wrench_mode.ohmworks." + (setsSides(stack) ? "sides" : "turn");
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack wrench, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction side = context.getClickedFace();
        Player player = context.getPlayer();
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        boolean known = block instanceof BlockMachine || block instanceof BlockPort || block instanceof BlockConduit;
        if (player == null || !known || !player.mayUseItemAt(pos, side, wrench) || !level.mayInteract(player, pos)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS; // the click is sent to the server all the same
        }
        BlockEntity tile = level.getBlockEntity(pos);
        if (player.isShiftKeyDown()) {
            Block.dropResources(state, level, pos, tile, player, wrench);
            level.removeBlock(pos, false);
        } else if (block instanceof BlockPipe && tile instanceof TilePipe) {
            Vec3 hit = context.getClickLocation();
            Direction aimed = BlockPipe.clickedSide(side, hit.x - pos.getX(), hit.y - pos.getY(), hit.z - pos.getZ());
            TilePipe.Mode mode = ((TilePipe) tile).cycle(aimed);
            String key = level.getBlockEntity(pos.relative(aimed)) instanceof TilePipe && mode != TilePipe.Mode.OFF
                    ? "pipe_mode.ohmworks.joined" : mode.translationKey();
            tell(player, "message.ohmworks.side", "side.ohmworks." + aimed.getName(), key);
        } else if (tile instanceof TilePort) {
            TileEnergy machine = ((TilePort) tile).getController();
            if (machine == null) {
                tell(player, "message.ohmworks.port_idle");
            } else {
                setUp(player, machine, side);
            }
        } else if (tile instanceof TileEnergy) {
            if (setsSides(wrench)) {
                setUp(player, (TileEnergy) tile, side);
            } else {
                Direction facing =
                        side.getAxis().isHorizontal() ? side : state.getValue(BlockMachine.FACING).getClockWise();
                level.setBlock(pos, state.setValue(BlockMachine.FACING, facing), 3);
                EnergyNet.topologyChanged(level);
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static void setUp(Player player, TileEnergy machine, Direction side) {
        SideMode mode = machine.cycleSide(side);
        tell(player, "message.ohmworks.side_hint", machine.relative(side).translationKey(), mode.translationKey(),
                machine.sideHint(mode));
    }

    /** Shows a line above the hotbar. The arguments are translated on the client. */
    private static void tell(Player player, String key, String... arguments) {
        Object[] texts = new Object[arguments.length];
        for (int i = 0; i < arguments.length; i++) {
            texts[i] = Component.translatable(arguments[i]);
        }
        player.displayClientMessage(Component.translatable(key, texts), true);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide) {
            boolean sides = !setsSides(stack);
            stack.getOrCreateTag().putBoolean(SIDES_TAG, sides);
            tell(player, "message.ohmworks.wrench", modeKey(stack));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("message.ohmworks.wrench", Component.translatable(modeKey(stack))));
        for (int line = 1; line <= 3; line++) {
            tooltip.add(Component.translatable(getDescriptionId() + ".desc" + line));
        }
    }
}
