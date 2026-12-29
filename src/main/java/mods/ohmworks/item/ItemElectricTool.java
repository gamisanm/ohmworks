package mods.ohmworks.item;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.common.TierSortingRegistry;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.common.ToolActions;

/**
 * A digging tool that spends energy instead of durability. Without energy it digs like a bare hand.
 * <p>
 * Drills have a 3x3 mode (sneak + right-click in the air): the eight blocks around the one dug, across the face that
 * was hit, go too, each for its own energy, at half the speed. The chainsaw fells a whole tree: every log joined to the one
 * cut, unless the player sneaks.
 */
public class ItemElectricTool extends ItemElectric {

    private static final String WIDE = "Wide";
    /** Logs one cut may fell. */
    public static final int TREE_LIMIT = 160;
    /** How far from the cut log a tree may spread sideways. */
    private static final int TREE_REACH = 8;

    private final int cost;
    /** The vanilla tier whose blocks it can harvest. */
    private final Tier tier;
    private final float speed;
    private final boolean drill;
    /** Obsidian goes three times faster. */
    private final boolean obsidianBit;
    /** The blocks it digs fast and harvests. */
    private final Set<TagKey<Block>> mineable;
    private final Set<ToolAction> actions;

    /** Set while the extra blocks of one dig are broken, so they do not start more of their own. */
    private static boolean extra;

    private ItemElectricTool(int capacity, int cost, Tier tier, float speed, boolean drill, boolean obsidianBit,
                             Set<TagKey<Block>> mineable, Set<ToolAction> actions) {
        super(capacity);
        this.cost = cost;
        this.tier = tier;
        this.speed = speed;
        this.drill = drill;
        this.obsidianBit = obsidianBit;
        this.mineable = mineable;
        this.actions = actions;
    }

    private static final Set<TagKey<Block>> STONE_AND_EARTH = Set.of(BlockTags.MINEABLE_WITH_PICKAXE,
            BlockTags.MINEABLE_WITH_SHOVEL);
    private static final Set<ToolAction> DRILL_ACTIONS = union(ToolActions.DEFAULT_PICKAXE_ACTIONS,
            ToolActions.DEFAULT_SHOVEL_ACTIONS);

    private static Set<ToolAction> union(Set<ToolAction> a, Set<ToolAction> b) {
        Set<ToolAction> out = new HashSet<>(a);
        out.addAll(b);
        return Set.copyOf(out);
    }

    public static ItemElectricTool drill() {
        return new ItemElectricTool(30000, 50, Tiers.DIAMOND, 10F, true, false, STONE_AND_EARTH, DRILL_ACTIONS);
    }

    /** Titanium body, tungsten carbide bit: faster, holds more, and cuts obsidian. */
    public static ItemElectricTool advancedDrill() {
        return new ItemElectricTool(120000, 80, Tiers.NETHERITE, 16F, true, true, STONE_AND_EARTH, DRILL_ACTIONS);
    }

    public static ItemElectricTool chainsaw() {
        return new ItemElectricTool(30000, 50, Tiers.DIAMOND, 12F, false, false,
                Set.of(BlockTags.MINEABLE_WITH_AXE, BlockTags.LEAVES, BlockTags.MINEABLE_WITH_HOE),
                ToolActions.DEFAULT_AXE_ACTIONS);
    }

    public int cost() {
        return cost;
    }

    public boolean isDrill() {
        return drill;
    }

    public static boolean isWide(ItemStack stack) {
        return stack.hasTag() && stack.getTag().getBoolean(WIDE);
    }

    public static void setWide(ItemStack stack, boolean wide) {
        stack.getOrCreateTag().putBoolean(WIDE, wide);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        if (getEnergy(stack) < cost) {
            return 1F;
        }
        float s = speed;
        if (obsidianBit && (state.is(Blocks.OBSIDIAN) || state.is(Blocks.CRYING_OBSIDIAN))) {
            s *= 3;
        }
        if (drill && isWide(stack)) {
            s /= 2;
        }
        return digs(state) ? s : 1F;
    }

    private boolean digs(BlockState state) {
        for (TagKey<Block> tag : mineable) {
            if (state.is(tag)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        return getEnergy(stack) >= cost && digs(state) && TierSortingRegistry.isCorrectTierForDrops(tier, state);
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ToolAction action) {
        return actions.contains(action);
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity entity) {
        if (!level.isClientSide && state.getDestroySpeed(level, pos) != 0F) {
            use(stack, cost);
        }
        return true;
    }

    @Override
    public boolean onBlockStartBreak(ItemStack stack, BlockPos pos, Player player) {
        Level level = player.level();
        if (extra || level.isClientSide || !(player instanceof ServerPlayer) || ((ServerPlayer) player).connection == null
                || getEnergy(stack) < cost) { // other mods' fake players often have no connection: one block only
            return false;
        }
        BlockState state = level.getBlockState(pos);
        List<BlockPos> more;
        if (drill && isWide(stack)) {
            BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
            if (hit.getType() != HitResult.Type.BLOCK || !pos.equals(hit.getBlockPos())) {
                return false;
            }
            more = around(level, pos, hit.getDirection(), state.getDestroySpeed(level, pos), stack);
        } else if (!drill && !player.isShiftKeyDown() && state.is(BlockTags.LOGS)) {
            more = tree(level, pos);
        } else {
            return false;
        }
        extra = true;
        try {
            for (BlockPos at : more) {
                if (getEnergy(stack) < cost * 2 || player.getMainHandItem() != stack) {
                    break; // keep enough for the block the player is digging
                }
                ((ServerPlayer) player).gameMode.destroyBlock(at);
            }
        } finally {
            extra = false;
        }
        return false;
    }

    /** The eight blocks around pos across the face hit that this drill may take: no harder than about the centre. */
    private List<BlockPos> around(Level level, BlockPos pos, Direction face, float hardness, ItemStack stack) {
        List<BlockPos> out = new ArrayList<>();
        Direction.Axis axis = face.getAxis();
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                if (a == 0 && b == 0) {
                    continue;
                }
                BlockPos at = axis == Direction.Axis.Y ? pos.offset(a, 0, b)
                        : axis == Direction.Axis.X ? pos.offset(0, a, b) : pos.offset(a, b, 0);
                BlockState s = level.getBlockState(at);
                float h = s.getDestroySpeed(level, at);
                if (s.isAir() || h < 0 || h > Math.max(hardness * 2, 3F)
                        || level.getBlockEntity(at) != null || !isCorrectToolForDrops(stack, s)
                        || getDestroySpeed(stack, s) <= 1F) {
                    continue;
                }
                out.add(at);
            }
        }
        return out;
    }

    /** Every log joined to the one cut (diagonals count), nearest first, up to {@link #TREE_LIMIT}. */
    public static List<BlockPos> tree(Level level, BlockPos start) {
        List<BlockPos> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        seen.add(start);
        open.add(start);
        while (!open.isEmpty() && out.size() < TREE_LIMIT) {
            BlockPos at = open.poll();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = 0; dy <= 1; dy++) { // a tree grows up: logs below the cut stay
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos next = at.offset(dx, dy, dz);
                        if (Math.abs(next.getX() - start.getX()) > TREE_REACH
                                || Math.abs(next.getZ() - start.getZ()) > TREE_REACH || !seen.add(next)) {
                            continue;
                        }
                        BlockState s = level.getBlockState(next);
                        if (s.is(BlockTags.LOGS) && out.size() < TREE_LIMIT) {
                            out.add(next);
                            open.add(next);
                        }
                    }
                }
            }
        }
        return out;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (drill && player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                setWide(stack, !isWide(stack));
                player.displayClientMessage(Component.translatable(
                        isWide(stack) ? "msg.ohmworks.drill_wide" : "msg.ohmworks.drill_single"), true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        if (drill) {
            tooltip.add(Component.translatable(isWide(stack) ? "msg.ohmworks.drill_wide" : "msg.ohmworks.drill_single"));
        }
    }
}
