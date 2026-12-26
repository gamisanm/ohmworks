package mods.ohmworks.block;

import java.util.List;
import java.util.function.Supplier;

import javax.annotation.Nullable;

import mods.ohmworks.Ohmworks;
import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.tile.TileEnergy;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.ItemStackHandler;

@SuppressWarnings("deprecation")
public class BlockMachine extends Block {

    public static final PropertyDirection FACING = BlockHorizontal.FACING;
    public static final PropertyBool ACTIVE = PropertyBool.create("active");

    private final Supplier<TileEnergy> tile;

    /** A machine with a model of its own: its neighbours show their faces to it. */
    public static class Shaped extends BlockMachine {
        public Shaped(Supplier<TileEnergy> tile) {
            super(tile);
            setLightOpacity(0);
        }

        @Override
        @SuppressWarnings("deprecation")
        public boolean isOpaqueCube(IBlockState state) {
            return false;
        }

        @Override
        @SuppressWarnings("deprecation")
        public boolean isFullCube(IBlockState state) {
            return false;
        }

        @Override
        @SuppressWarnings("deprecation")
        public net.minecraft.block.state.BlockFaceShape getBlockFaceShape(net.minecraft.world.IBlockAccess world,
                IBlockState state, BlockPos pos, EnumFacing face) {
            return net.minecraft.block.state.BlockFaceShape.UNDEFINED;
        }
    }

    public BlockMachine(Supplier<TileEnergy> tile) {
        super(Material.IRON);
        this.tile = tile;
        setSoundType(SoundType.METAL);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(ACTIVE, false));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, ACTIVE);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex() | (state.getValue(ACTIVE) ? 4 : 0);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3))
                .withProperty(ACTIVE, (meta & 4) != 0);
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rotation) {
        return state.withProperty(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return state.withRotation(mirror.toRotation(state.getValue(FACING)));
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float hitX, float hitY,
                                            float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
        return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
    }

    /** Block events go to the machine, as the transfer arm's swing does. */
    @Override
    public boolean eventReceived(IBlockState state, World world, BlockPos pos, int id, int param) {
        TileEntity te = world.getTileEntity(pos);
        return te != null && te.receiveClientEvent(id, param);
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Nullable
    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return tile.get();
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        EnergyNet.topologyChanged(world);
    }

    @Override
    public boolean rotateBlock(World world, BlockPos pos, EnumFacing axis) {
        boolean rotated = super.rotateBlock(world, pos, axis);
        EnergyNet.topologyChanged(world);
        return rotated;
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEnergy) {
            if (((TileEnergy) te).frame != null) {
                ((TileEnergy) te).frame.dissolve(world, pos, state);
            }
            // Waste in its tanks runs out where it stood
            int waste = 0;
            mods.ohmworks.tile.Tanks tanks = ((TileEnergy) te).tanks;
            for (int i = 0; tanks != null && i < tanks.size(); i++) {
                net.minecraftforge.fluids.FluidStack in = tanks.get(i).getFluid();
                if (in != null && in.getFluid() == mods.ohmworks.fluid.ModFluids.chemicalWaste) {
                    waste += in.amount;
                }
            }
            if (waste > 0) {
                mods.ohmworks.world.Contamination.spill(world, pos, waste);
            }
            ItemStackHandler items = ((TileEnergy) te).getInventory();
            for (int i = 0; i < items.getSlots(); i++) {
                InventoryHelper.spawnItemStack(world, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(i));
            }
        }
        EnergyNet.topologyChanged(world);
        super.breakBlock(world, pos, state);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing side, float hitX, float hitY, float hitZ) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEnergy && ((TileEnergy) te).frame != null && player.isSneaking()
                && player.getHeldItemMainhand().isEmpty() && player.getHeldItemOffhand().isEmpty()) {
            // Sneak-click with empty hands: the building preview.
            if (world.isRemote && hand == EnumHand.MAIN_HAND) {
                mods.ohmworks.client.Hologram.toggle(world, pos);
            }
            return true;
        }
        if (!world.isRemote && te instanceof TileEnergy) {
            use((TileEnergy) te, player, hand);
        }
        return true;
    }

    /** Server side. Also called when a port of a multiblock is clicked. */
    static void use(TileEnergy tile, EntityPlayer player, EnumHand hand) {
        net.minecraft.item.ItemStack held = player.getHeldItem(hand);
        if (held.getItem() instanceof mods.ohmworks.item.ItemSparePart) {
            mods.ohmworks.item.ItemSparePart spare = (mods.ohmworks.item.ItemSparePart) held.getItem();
            mods.ohmworks.tile.Part part = spare.part;
            if (mods.ohmworks.item.ItemSparePart.isWorn(held)) {
                player.sendStatusMessage(new TextComponentTranslation("message.ohmworks.part_worn_spare"), true);
                return;
            }
            int oldCondition = tile.has(part) ? tile.condition(part) : 0;
            int oldGrade = tile.has(part) ? tile.grade(part) : 0;
            TileEnergy.Replace result = tile.replace(part, spare.grade);
            if (result == TileEnergy.Replace.REPLACED) {
                if (!player.capabilities.isCreativeMode) {
                    held.shrink(1);
                }
                // The old part comes back worn, to be refurbished on a fitter's bench.
                net.minecraft.item.ItemStack old = mods.ohmworks.item.ItemSparePart.worn(part, oldGrade, oldCondition);
                if (!old.isEmpty() && !player.inventory.addItemStackToInventory(old)) {
                    player.dropItem(old, false);
                }
            }
            player.sendStatusMessage(new TextComponentTranslation("message.ohmworks.part_" + result.name().toLowerCase(java.util.Locale.ROOT),
                    new TextComponentTranslation(part.translationKey())), true);
            return;
        }
        if (tile instanceof mods.ohmworks.tile.TileBoard && held.getItem() instanceof mods.ohmworks.item.ItemCircuit) {
            int number = mods.ohmworks.item.ItemCircuit.number(held);
            if (number >= 1 && number <= 3) { // the circuit is only shown to the board, not put in
                ((mods.ohmworks.tile.TileBoard) tile).setPriority(number);
                player.sendStatusMessage(new TextComponentTranslation("message.ohmworks.priority",
                        new TextComponentTranslation("priority.ohmworks." + number)), true);
                return;
            }
        }
        if (tile instanceof mods.ohmworks.tile.TileTransformer && player.isSneaking() && held.isEmpty()) {
            boolean up = ((mods.ohmworks.tile.TileTransformer) tile).toggle();
            player.sendStatusMessage(new TextComponentTranslation(up ? "message.ohmworks.step_up" : "message.ohmworks.step_down"), true);
            return;
        }
        if (tile instanceof mods.ohmworks.tile.TileConverter && player.isSneaking() && held.isEmpty()) {
            boolean toEu = ((mods.ohmworks.tile.TileConverter) tile).toggle();
            player.sendStatusMessage(new TextComponentTranslation(toEu ? "message.ohmworks.fe_to_eu" : "message.ohmworks.eu_to_fe",
                    mods.ohmworks.tile.TileConverter.ratio()), true);
            return;
        }
        if (tile.isBroken()) {
            player.sendStatusMessage(new TextComponentTranslation("message.ohmworks.broken",
                    new TextComponentTranslation(tile.brokenPart().translationKey()),
                    new TextComponentTranslation("item.ohmworks." + tile.brokenPart().spare() + ".name")), true);
        }
        net.minecraftforge.fluids.capability.IFluidHandler fluids = tile.fluidAccess(tile.tanks.size() > 0 ? tile.tanks : null, true);
        if (fluids != null && FluidUtil.interactWithFluidHandler(player, hand, fluids)) {
            return;
        }
        BlockPos pos = tile.getPos();
        if (tile.frame != null) {
            tile.frame.validate(tile.getWorld(), pos);
            BlockPos problem = tile.frame.getProblem();
            if (!tile.frame.isFormed() && problem != null) {
                ITextComponent needed = new TextComponentTranslation(tile.frame.getProblemNeed());
                player.sendMessage(new TextComponentTranslation("message.ohmworks.incomplete",
                        problem.getX(), problem.getY(), problem.getZ(), needed));
                player.sendMessage(new TextComponentTranslation("message.ohmworks.hologram_hint"));
                return;
            }
        }
        player.openGui(Ohmworks.instance, 0, tile.getWorld(), pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format(getTranslationKey() + ".desc"));
    }
}
