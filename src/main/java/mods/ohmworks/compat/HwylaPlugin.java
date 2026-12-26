package mods.ohmworks.compat;

import java.util.ArrayList;
import java.util.List;

import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import mcp.mobius.waila.api.IWailaDataProvider;
import mcp.mobius.waila.api.IWailaPlugin;
import mcp.mobius.waila.api.IWailaRegistrar;
import mcp.mobius.waila.api.WailaPlugin;
import mods.ohmworks.tile.Part;
import mods.ohmworks.tile.TileEnergy;
import mods.ohmworks.tile.TilePort;
import mods.ohmworks.tile.TileSolar;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;

/**
 * Hwyla: looking at a machine (or a port or hatch of a multiblock) shows its energy, progress, tanks, the worst of its
 * parts and whether a controller holds it or the grid sags. The server sends the numbers; the client words them.
 */
@WailaPlugin
public class HwylaPlugin implements IWailaPlugin, IWailaDataProvider {

    /** Set when Hwyla calls us, for the self-test. */
    public static boolean registered;

    @Override
    public void register(IWailaRegistrar registrar) {
        registrar.registerBodyProvider(this, TileEnergy.class);
        registrar.registerNBTProvider(this, TileEnergy.class);
        registrar.registerBodyProvider(this, TilePort.class);
        registrar.registerNBTProvider(this, TilePort.class);
        registered = true;
    }

    private static TileEnergy machine(TileEntity tile) {
        if (tile instanceof TilePort) {
            return ((TilePort) tile).getController();
        }
        return tile instanceof TileEnergy ? (TileEnergy) tile : null;
    }

    @Override
    public NBTTagCompound getNBTData(EntityPlayerMP player, TileEntity tile, NBTTagCompound tag, World world, BlockPos pos) {
        return data(tile, tag);
    }

    /** What the server tells the client about a machine. */
    public static NBTTagCompound data(TileEntity tile, NBTTagCompound tag) {
        TileEnergy te = machine(tile);
        if (te == null) {
            return tag;
        }
        NBTTagCompound v = new NBTTagCompound();
        v.setString("BarKey", te.barKey());
        v.setInteger("Bar", te.barValue());
        v.setInteger("BarMax", te.barMax());
        v.setInteger("Progress", te.getProgress());
        v.setInteger("ProgressMax", te.getProgressMax());
        v.setInteger("Flag", te.statusFlag());
        v.setBoolean("Broken", te.isBroken());
        NBTTagList tanks = new NBTTagList();
        for (int i = 0; i < te.tanks.size(); i++) {
            FluidStack fluid = te.tanks.get(i).getFluid();
            if (fluid != null && fluid.amount > 0) {
                NBTTagCompound t = fluid.writeToNBT(new NBTTagCompound());
                t.setInteger("Capacity", te.tanks.get(i).getCapacity());
                tanks.appendTag(t);
            }
        }
        v.setTag("Tanks", tanks);
        Part worst = null;
        for (Part part : te.parts()) {
            if (worst == null || te.condition(part) < te.condition(worst)) {
                worst = part;
            }
        }
        if (worst != null && te.condition(worst) < TileEnergy.WORN) {
            v.setString("Part", worst.translationKey());
            v.setInteger("PartLeft", te.condition(worst) * 100 / TileEnergy.INTEGRITY);
        }
        if (te instanceof TileSolar) {
            v.setInteger("Dust", ((TileSolar) te).getDust() / 10);
        }
        tag.setTag("Ohmworks", v);
        return tag;
    }

    @Override
    public List<String> getWailaBody(ItemStack stack, List<String> tooltip, IWailaDataAccessor accessor, IWailaConfigHandler config) {
        tooltip.addAll(lines(accessor.getNBTData()));
        return tooltip;
    }

    /** The lines for a machine, from what the server sent. */
    public static List<String> lines(NBTTagCompound tag) {
        List<String> lines = new ArrayList<>();
        if (tag == null || !tag.hasKey("Ohmworks")) {
            return lines;
        }
        NBTTagCompound v = tag.getCompoundTag("Ohmworks");
        if (v.getInteger("BarMax") > 0) {
            lines.add(I18n.format(v.getString("BarKey"), v.getInteger("Bar"), v.getInteger("BarMax")));
        }
        int max = v.getInteger("ProgressMax"), progress = v.getInteger("Progress");
        if (max > 0 && progress > 0) {
            lines.add(I18n.format("hwyla.ohmworks.progress", progress * 100 / max));
        }
        NBTTagList tanks = v.getTagList("Tanks", 10);
        for (int i = 0; i < tanks.tagCount(); i++) {
            NBTTagCompound t = tanks.getCompoundTagAt(i);
            FluidStack fluid = FluidStack.loadFluidStackFromNBT(t);
            if (fluid != null) {
                lines.add(TextFormatting.AQUA + I18n.format("gui.ohmworks.fluid", fluid.getLocalizedName(), fluid.amount,
                        t.getInteger("Capacity")));
            }
        }
        if (v.hasKey("Dust")) {
            lines.add(I18n.format("gui.ohmworks.solar_dust", v.getInteger("Dust")));
        }
        if (v.getBoolean("Broken")) {
            lines.add(TextFormatting.RED + I18n.format("gui.ohmworks.broken"));
        } else if (v.hasKey("Part")) {
            lines.add(TextFormatting.GOLD + I18n.format(v.getString("Part")) + ": " + v.getInteger("PartLeft") + "%");
        }
        if (v.getInteger("Flag") == 2) {
            lines.add(TextFormatting.BLUE + I18n.format("gui.ohmworks.held"));
        } else if (v.getInteger("Flag") == 1) {
            lines.add(TextFormatting.GOLD + I18n.format("gui.ohmworks.sag"));
        }
        return lines;
    }
}
