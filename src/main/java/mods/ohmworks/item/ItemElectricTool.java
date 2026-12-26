package mods.ohmworks.item;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.Nullable;

import com.google.common.collect.ImmutableSet;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * A digging tool that spends EU instead of durability. Without energy it digs like a bare hand.
 * <p>
 * Drills have a 3x3 mode (sneak + right-click in the air): the eight blocks around the one dug, across the face that
 * was hit, go too, each for its own EU, at half the speed. The chainsaw fells a whole tree: every log joined to the one
 * cut, unless the player sneaks.
 */
public class ItemElectricTool extends ItemElectric {

    private static final String WIDE = "Wide";
    /** Logs one cut may fell. */
    public static final int TREE_LIMIT = 160;
    /** How far from the cut log a tree may spread sideways. */
    private static final int TREE_REACH = 8;

    private final int cost;
    private final int harvestLevel;
    private final float speed;
    private final boolean drill;
    /** Obsidian goes three times faster. */
    private final boolean obsidianBit;
    private final Set<String> toolClasses;
    private final Set<Material> materials;

    /** Set while the extra blocks of one dig are broken, so they do not start more of their own. */
    private static boolean extra;

    private ItemElectricTool(int capacity, int cost, int harvestLevel, float speed, boolean drill, boolean obsidianBit,
                             Set<String> toolClasses, Set<Material> materials) {
        super(capacity);
        this.cost = cost;
        this.harvestLevel = harvestLevel;
        this.speed = speed;
        this.drill = drill;
        this.obsidianBit = obsidianBit;
        this.toolClasses = toolClasses;
        this.materials = materials;
    }

    private static final Set<Material> STONE_AND_EARTH = ImmutableSet.of(Material.ROCK, Material.IRON, Material.ANVIL,
            Material.GROUND, Material.GRASS, Material.SAND, Material.CLAY, Material.SNOW, Material.CRAFTED_SNOW);

    public static ItemElectricTool drill() {
        return new ItemElectricTool(30000, 50, 3, 10F, true, false, ImmutableSet.of("pickaxe", "shovel"), STONE_AND_EARTH);
    }

    /** Titanium body, tungsten carbide bit: faster, holds more, and cuts obsidian. */
    public static ItemElectricTool advancedDrill() {
        return new ItemElectricTool(120000, 80, 4, 16F, true, true, ImmutableSet.of("pickaxe", "shovel"), STONE_AND_EARTH);
    }

    public static ItemElectricTool chainsaw() {
        return new ItemElectricTool(30000, 50, 3, 12F, false, false, ImmutableSet.of("axe"),
                ImmutableSet.of(Material.WOOD, Material.LEAVES, Material.PLANTS, Material.VINE, Material.GOURD));
    }

    public int cost() {
        return cost;
    }

    public boolean isDrill() {
        return drill;
    }

    public static boolean isWide(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag != null && tag.getBoolean(WIDE);
    }

    public static void setWide(ItemStack stack, boolean wide) {
        if (!stack.hasTagCompound()) {
            stack.setTagCompound(new NBTTagCompound());
        }
        stack.getTagCompound().setBoolean(WIDE, wide);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, IBlockState state) {
        if (getEnergy(stack) < cost) {
            return 1F;
        }
        float s = speed;
        if (obsidianBit && state.getBlock() == Blocks.OBSIDIAN) {
            s *= 3;
        }
        if (drill && isWide(stack)) {
            s /= 2;
        }
        for (String toolClass : toolClasses) {
            if (state.getBlock().isToolEffective(toolClass, state)) {
                return s;
            }
        }
        return materials.contains(state.getMaterial()) ? s : 1F;
    }

    @Override
    public boolean canHarvestBlock(IBlockState state, ItemStack stack) {
        return getEnergy(stack) >= cost && materials.contains(state.getMaterial());
    }

    @Override
    public Set<String> getToolClasses(ItemStack stack) {
        return toolClasses;
    }

    @Override
    public int getHarvestLevel(ItemStack stack, String toolClass, @Nullable EntityPlayer player,
                               @Nullable IBlockState state) {
        return toolClasses.contains(toolClass) && getEnergy(stack) >= cost ? harvestLevel : -1;
    }

    @Override
    public boolean onBlockDestroyed(ItemStack stack, World world, IBlockState state, BlockPos pos,
                                    EntityLivingBase entity) {
        if (!world.isRemote && state.getBlockHardness(world, pos) != 0F) {
            use(stack, cost);
        }
        return true;
    }

    @Override
    public boolean onBlockStartBreak(ItemStack stack, BlockPos pos, EntityPlayer player) {
        World world = player.world;
        if (extra || world.isRemote || !(player instanceof EntityPlayerMP) || ((EntityPlayerMP) player).connection == null
                || getEnergy(stack) < cost) { // other mods' fake players often have no connection: one block only
            return false;
        }
        IBlockState state = world.getBlockState(pos);
        List<BlockPos> more;
        if (drill && isWide(stack)) {
            RayTraceResult hit = rayTrace(world, player, false);
            if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK || !pos.equals(hit.getBlockPos())) {
                return false;
            }
            more = around(world, pos, hit.sideHit, state.getBlockHardness(world, pos), stack);
        } else if (!drill && !player.isSneaking() && state.getBlock().isWood(world, pos)) {
            more = tree(world, pos);
        } else {
            return false;
        }
        extra = true;
        try {
            for (BlockPos at : more) {
                if (getEnergy(stack) < cost * 2 || player.getHeldItemMainhand() != stack) {
                    break; // keep enough for the block the player is digging
                }
                ((EntityPlayerMP) player).interactionManager.tryHarvestBlock(at);
            }
        } finally {
            extra = false;
        }
        return false;
    }

    /** The eight blocks around pos across the face hit that this drill may take: no harder than about the centre. */
    private List<BlockPos> around(World world, BlockPos pos, EnumFacing face, float hardness, ItemStack stack) {
        List<BlockPos> out = new ArrayList<>();
        EnumFacing.Axis axis = face.getAxis();
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                if (a == 0 && b == 0) {
                    continue;
                }
                BlockPos at = axis == EnumFacing.Axis.Y ? pos.add(a, 0, b)
                        : axis == EnumFacing.Axis.X ? pos.add(0, a, b) : pos.add(a, b, 0);
                IBlockState s = world.getBlockState(at);
                float h = s.getBlockHardness(world, at);
                if (s.getBlock().isAir(s, world, at) || h < 0 || h > Math.max(hardness * 2, 3F)
                        || world.getTileEntity(at) != null || !canHarvestBlock(s, stack)
                        || getDestroySpeed(stack, s) <= 1F) {
                    continue;
                }
                out.add(at);
            }
        }
        return out;
    }

    /** Every log joined to the one cut (diagonals count), nearest first, up to {@link #TREE_LIMIT}. */
    public static List<BlockPos> tree(World world, BlockPos start) {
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
                        BlockPos next = at.add(dx, dy, dz);
                        if (Math.abs(next.getX() - start.getX()) > TREE_REACH
                                || Math.abs(next.getZ() - start.getZ()) > TREE_REACH || !seen.add(next)) {
                            continue;
                        }
                        IBlockState s = world.getBlockState(next);
                        if (s.getBlock().isWood(world, next) && out.size() < TREE_LIMIT) {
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
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (drill && player.isSneaking()) {
            if (!world.isRemote) {
                setWide(stack, !isWide(stack));
                player.sendStatusMessage(new TextComponentTranslation(
                        isWide(stack) ? "msg.ohmworks.drill_wide" : "msg.ohmworks.drill_single"), true);
            }
            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        }
        return new ActionResult<>(EnumActionResult.PASS, stack);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        super.addInformation(stack, world, tooltip, flag);
        if (drill) {
            tooltip.add(I18n.format(isWide(stack) ? "msg.ohmworks.drill_wide" : "msg.ohmworks.drill_single"));
        }
    }
}
