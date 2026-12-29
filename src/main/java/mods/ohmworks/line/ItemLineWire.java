package mods.ohmworks.line;

import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.energy.PowerClass;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Steel-cored aluminium wire. Right-click two pylons to string it between them; one coil per 8 blocks. */
public class ItemLineWire extends Item {

    public static final int REACH = 32;
    public static final int BLOCKS_PER_COIL = 8;

    public ItemLineWire() {
        super(new Item.Properties());
    }

    /** A span over this many blocks earns the long-span advancement. */
    public static final int LONG_SPAN = 64;

    /** How far wire from this pylon reaches: {@link #REACH}, more on a tall mast. */
    public static int reach(Level level, BlockPos pylon) {
        return REACH + BlockMast.REACH_PER_SECTION * BlockMast.sectionsUnder(level, pylon);
    }

    /** The longest span between these two pylons: the lower of them limits it. */
    public static int reach(Level level, BlockPos a, BlockPos b) {
        return Math.min(reach(level, a), reach(level, b));
    }

    /** Coils of wire a span of this length takes. */
    public static int wiresFor(BlockPos a, BlockPos b) {
        return Math.max(1, (int) Math.ceil(Math.sqrt(a.distSqr(b)) / BLOCKS_PER_COIL));
    }

    @Override
    public InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        InteractionHand hand = context.getHand();
        Direction facing = context.getClickedFace();
        if (player == null) {
            return InteractionResult.PASS;
        }
        BlockEntity tile = level.getBlockEntity(pos);
        if (!(tile instanceof TilePylon)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = player.getItemInHand(hand);
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains("First")) {
            CompoundTag first = new CompoundTag();
            first.putLong("First", pos.asLong());
            first.putString("Dim", level.dimension().location().toString());
            stack.setTag(first);
            player.displayClientMessage(Component.translatable("message.ohmworks.line_first"), true);
            return InteractionResult.SUCCESS;
        }
        BlockPos first = BlockPos.of(tag.getLong("First"));
        boolean sameWorld = tag.getString("Dim").equals(level.dimension().location().toString());
        stack.setTag(null);
        String problem = sameWorld ? check(level, first, pos) : "message.ohmworks.line_far";
        int needed = wiresFor(first, pos);
        if (problem == null && !player.getAbilities().instabuild && stack.getCount() < needed) {
            player.displayClientMessage(Component.translatable("message.ohmworks.line_short", needed), true);
            return InteractionResult.FAIL;
        }
        if (problem != null) {
            player.displayClientMessage(Component.translatable(problem, reach(level, first, pos)), true);
            return InteractionResult.FAIL;
        }
        link(level, first, pos);
        if (!player.getAbilities().instabuild) {
            stack.shrink(needed);
        }
        player.displayClientMessage(Component.translatable("message.ohmworks.line_done", needed), true);
        if (first.distSqr(pos) > LONG_SPAN * LONG_SPAN && player instanceof net.minecraft.server.level.ServerPlayer) {
            mods.ohmworks.guide.FormedTrigger.INSTANCE.trigger((net.minecraft.server.level.ServerPlayer) player,
                    new net.minecraft.resources.ResourceLocation("ohmworks", "long_span"));
        }
        return InteractionResult.SUCCESS;
    }

    /** Strings a wire between two pylons; for tests too. */
    public static void link(Level level, BlockPos a, BlockPos b) {
        ((TilePylon) level.getBlockEntity(a)).addLink(b);
        ((TilePylon) level.getBlockEntity(b)).addLink(a);
    }

    /** @return why the wire cannot go between these pylons, or null */
    @Nullable
    public static String check(Level level, BlockPos a, BlockPos b) {
        BlockEntity first = level.getBlockEntity(a);
        BlockEntity second = level.getBlockEntity(b);
        if (!(first instanceof TilePylon) || !(second instanceof TilePylon) || a.equals(b)) {
            return "message.ohmworks.line_pylons";
        }
        if (((TilePylon) first).isLinked(b)) {
            return "message.ohmworks.line_already";
        }
        if (((TilePylon) first).isFull() || ((TilePylon) second).isFull()) {
            return "message.ohmworks.line_full";
        }
        int reach = reach(level, a, b);
        if (a.distSqr(b) > reach * reach) {
            return "message.ohmworks.line_far";
        }
        return null;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains("First");
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc", REACH, BLOCKS_PER_COIL));
        tooltip.add(Component.translatable("tooltip.ohmworks.line_mast", BlockMast.REACH_PER_SECTION, REACH + BlockMast.REACH_PER_SECTION * BlockMast.MAX_SECTIONS));
        for (PowerClass c : new PowerClass[] {PowerClass.I, PowerClass.II, PowerClass.III, PowerClass.IV}) {
            tooltip.add(Component.translatable("tooltip.ohmworks.line_loss", Component.translatable(c.translationKey()),
                    EnergyNet.lineLoss(100, c) / 10.0));
        }
    }
}
