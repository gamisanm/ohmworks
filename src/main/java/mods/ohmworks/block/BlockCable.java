package mods.ohmworks.block;

import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.energy.IEuHandler;
import mods.ohmworks.energy.PowerClass;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public class BlockCable extends BlockConduit {

    /** Indexed by {@link EnumFacing#getIndex()}. */
    private static final PropertyBool[] SIDES = new PropertyBool[6];

    static {
        for (EnumFacing side : EnumFacing.VALUES) {
            SIDES[side.getIndex()] = PropertyBool.create(side.getName());
        }
    }

    /** EU per tick that fit through this cable. */
    public final int limit;
    /** The highest voltage class it carries without burning. */
    public final PowerClass powerClass;
    /** Share of the energy lost per block, in thousandths. */
    public final int loss;
    /** A rubber coat: loses half as much and does not shock whoever touches it. */
    public final boolean insulated;

    public static final net.minecraft.util.DamageSource SHOCK =
            new net.minecraft.util.DamageSource("ohmworks.shock").setDamageBypassesArmor();

    public BlockCable(int limit, int loss) {
        this(limit, loss, false);
    }

    public BlockCable(int limit, int loss, boolean insulated) {
        this(limit, loss, insulated, insulated ? 3 : 2);
    }

    /** @param radius half the thickness, in 1/16 of a block: as thick as its model */
    public BlockCable(int limit, int loss, boolean insulated, int radius) {
        super(Material.CLOTH, radius);
        this.limit = limit;
        this.powerClass = PowerClass.of(limit);
        this.loss = loss;
        this.insulated = insulated;
        setSoundType(SoundType.CLOTH);
        IBlockState state = blockState.getBaseState();
        for (PropertyBool side : SIDES) {
            state = state.withProperty(side, false);
        }
        setDefaultState(state);
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, SIDES);
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        for (EnumFacing side : EnumFacing.VALUES) {
            state = state.withProperty(SIDES[side.getIndex()], connects(world, pos, side));
        }
        return state;
    }

    @Override
    protected boolean connects(IBlockAccess world, BlockPos pos, EnumFacing side) {
        BlockPos other = pos.offset(side);
        net.minecraft.block.Block near = world.getBlockState(other).getBlock();
        if (near instanceof BlockCable || near instanceof mods.ohmworks.line.BlockMast) {
            return true;
        }
        TileEntity tile = world.getTileEntity(other);
        return tile instanceof IEuHandler && ((IEuHandler) tile).connectsTo(side.getOpposite());
    }

    /** A bare cable under load shocks whatever touches it: harder the higher the class. */
    @Override
    public void onEntityCollision(World world, BlockPos pos, IBlockState state, net.minecraft.entity.Entity entity) {
        if (insulated || world.isRemote || !(entity instanceof net.minecraft.entity.EntityLivingBase)
                || !mods.ohmworks.ModSettings.cableShock) {
            return;
        }
        PowerClass live = EnergyNet.liveClass(world, pos);
        float damage = live == null ? 0 : mods.ohmworks.world.Hazards.through((net.minecraft.entity.EntityLivingBase) entity, 2 << live.ordinal());
        if (damage > 0 && entity.attackEntityFrom(SHOCK, damage)) {
            world.playSound(null, pos, net.minecraft.init.SoundEvents.ENTITY_FIREWORK_BLAST, net.minecraft.util.SoundCategory.BLOCKS, 0.4F, 2F);
            if (world instanceof net.minecraft.world.WorldServer) {
                ((net.minecraft.world.WorldServer) world).spawnParticle(net.minecraft.util.EnumParticleTypes.CRIT_MAGIC,
                        entity.posX, entity.posY + entity.height / 2, entity.posZ, 8, 0.2, 0.3, 0.2, 0.1);
            }
        }
    }

    /** Cable blocks one bitumen or rubber coats where they lie. */
    public static final int COATED_PER_ITEM = 4;

    /** The insulated cable of the same metal, or null when there is none (or this one is insulated already). */
    @Nullable
    public net.minecraft.block.Block insulatedKind() {
        if (insulated || getRegistryName() == null) {
            return null;
        }
        net.minecraft.block.Block kind = net.minecraftforge.fml.common.registry.ForgeRegistries.BLOCKS.getValue(
                new net.minecraft.util.ResourceLocation(getRegistryName().getNamespace(), "insulated_" + getRegistryName().getPath()));
        return kind instanceof BlockCable && kind != net.minecraft.init.Blocks.AIR ? kind : null;
    }

    /** Whether the stack coats bare cable: bitumen, or rubber by the ore dictionary. */
    public static boolean isCoating(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() == mods.ohmworks.ModContent.ITEMS.get("bitumen")) {
            return true;
        }
        for (int id : net.minecraftforge.oredict.OreDictionary.getOreIDs(stack)) {
            if ("itemRubber".equals(net.minecraftforge.oredict.OreDictionary.getOreName(id))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Coats the bare cable at pos and the same cable joined to it, up to {@link #COATED_PER_ITEM} blocks, nearest first.
     * @return how many blocks were coated
     */
    public static int coat(World world, BlockPos pos) {
        net.minecraft.block.Block bare = world.getBlockState(pos).getBlock();
        if (!(bare instanceof BlockCable) || ((BlockCable) bare).insulatedKind() == null) {
            return 0;
        }
        IBlockState coated = ((BlockCable) bare).insulatedKind().getDefaultState();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        queue.add(pos);
        seen.add(pos);
        int done = 0;
        while (!queue.isEmpty() && done < COATED_PER_ITEM) {
            BlockPos at = queue.poll();
            world.setBlockState(at, coated);
            done++;
            for (EnumFacing side : EnumFacing.VALUES) {
                BlockPos next = at.offset(side);
                if (seen.add(next) && world.getBlockState(next).getBlock() == bare) {
                    queue.add(next);
                }
            }
        }
        return done;
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, net.minecraft.entity.player.EntityPlayer player,
                                    net.minecraft.util.EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack held = player.getHeldItem(hand);
        if (!isCoating(held) || insulatedKind() == null) {
            return false;
        }
        if (!world.isRemote) {
            coat(world, pos);
            if (!player.capabilities.isCreativeMode) {
                held.shrink(1);
            }
            world.playSound(null, pos, net.minecraft.init.SoundEvents.BLOCK_SLIME_PLACE, net.minecraft.util.SoundCategory.BLOCKS, 0.7F, 0.8F);
        }
        return true;
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        EnergyNet.topologyChanged(world);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        EnergyNet.topologyChanged(world);
        super.breakBlock(world, pos, state);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format("tooltip.ohmworks.cable", limit));
        tooltip.add(I18n.format("tooltip.ohmworks.cable_class", I18n.format(powerClass.translationKey()), loss / 10.0));
        tooltip.add(I18n.format(insulated ? "tooltip.ohmworks.cable_insulated" : "tooltip.ohmworks.cable_bare"));
    }
}
