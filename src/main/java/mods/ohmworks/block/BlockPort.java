package mods.ohmworks.block;

import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.energy.EnergyNet;
import mods.ohmworks.tile.TileEnergy;
import mods.ohmworks.tile.TilePort;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** The universal port and every hatch of a multiblock: one block class, told apart by {@link #hatch}. */
public class BlockPort extends Block {

    public final mods.ohmworks.tile.Hatch hatch;

    public BlockPort(mods.ohmworks.tile.Hatch hatch) {
        super(Material.IRON);
        setSoundType(SoundType.METAL);
        this.hatch = hatch;
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Nullable
    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TilePort();
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        EnergyNet.topologyChanged(world);
        mods.ohmworks.shaft.ShaftNet.changed(world);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        EnergyNet.topologyChanged(world);
        mods.ohmworks.shaft.ShaftNet.changed(world);
        super.breakBlock(world, pos, state);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing side, float hitX, float hitY, float hitZ) {
        TileEntity te = world.getTileEntity(pos);
        if (!world.isRemote && te instanceof TilePort) {
            TileEnergy controller = ((TilePort) te).getController();
            if (controller != null) {
                BlockMachine.use(controller, player, hand);
            } else {
                player.sendMessage(new TextComponentTranslation("message.ohmworks.port_idle"));
            }
        }
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format(getTranslationKey() + ".desc"));
    }
}
