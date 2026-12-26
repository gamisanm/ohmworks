package mods.ohmworks.shaft;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Couples shafts on all six sides: turns rotation round corners and splits it. */
public class BlockGearbox extends Block {

    public BlockGearbox() {
        super(Material.IRON);
        setSoundType(SoundType.METAL);
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        ShaftNet.changed(world);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        ShaftNet.changed(world);
        super.breakBlock(world, pos, state);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing side, float hitX, float hitY, float hitZ) {
        if (!player.getHeldItem(hand).isEmpty() || hand != EnumHand.MAIN_HAND) {
            return false;
        }
        if (!world.isRemote) {
            BlockShaft.report(world, pos, player);
        }
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format(getTranslationKey() + ".desc"));
    }
}
