package mods.ohmworks.block;

import java.util.List;

import javax.annotation.Nullable;

import mods.ohmworks.item.ItemSparePart;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.oredict.OreDictionary;

/** The fitter's bench: right-click it holding a worn part to refurbish it with a bit of material from the inventory. */
public class BlockFitterBench extends Block {

    public BlockFitterBench() {
        super(Material.IRON);
        setSoundType(SoundType.METAL);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack held = player.getHeldItem(hand);
        if (!ItemSparePart.isWorn(held)) {
            if (!world.isRemote && hand == EnumHand.MAIN_HAND) {
                player.sendStatusMessage(new TextComponentTranslation("message.ohmworks.bench_hint"), true);
            }
            return hand == EnumHand.MAIN_HAND;
        }
        if (world.isRemote) {
            return true;
        }
        ItemSparePart spare = (ItemSparePart) held.getItem();
        if (!player.capabilities.isCreativeMode && !take(player, spare.repair)) {
            List<ItemStack> ores = OreDictionary.getOres(spare.repair, false);
            Object need = ores.isEmpty() ? spare.repair : new TextComponentTranslation(ores.get(0).getTranslationKey() + ".name");
            player.sendStatusMessage(new TextComponentTranslation("message.ohmworks.bench_need", need), true);
            return true;
        }
        ItemStack fresh = new ItemStack(spare);
        if (held.getCount() == 1) {
            player.setHeldItem(hand, fresh);
        } else {
            held.shrink(1);
            if (!player.inventory.addItemStackToInventory(fresh)) {
                player.dropItem(fresh, false);
            }
        }
        world.playSound(null, pos, SoundEvents.BLOCK_ANVIL_USE, SoundCategory.BLOCKS, 0.5F, 1.6F);
        player.sendStatusMessage(new TextComponentTranslation("message.ohmworks.bench_done",
                new TextComponentTranslation(spare.getTranslationKey() + ".name")), true);
        return true;
    }

    /** Takes one item of the ore dictionary name from the player's inventory. */
    public static boolean take(EntityPlayer player, String ore) {
        int id = OreDictionary.doesOreNameExist(ore) ? OreDictionary.getOreID(ore) : -1;
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            ItemStack stack = player.inventory.getStackInSlot(i);
            if (stack.isEmpty() || ItemSparePart.isWorn(stack)) {
                continue;
            }
            for (int found : OreDictionary.getOreIDs(stack)) {
                if (found == id) {
                    player.inventory.decrStackSize(i, 1);
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format("tile.ohmworks.fitter_bench.desc"));
    }
}
