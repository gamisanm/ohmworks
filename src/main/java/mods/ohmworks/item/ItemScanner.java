package mods.ohmworks.item;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import mods.ohmworks.world.Deposits;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

/**
 * The seismic scanner: a right-click sends a shock into the ground and lists the ore deposits around, with the
 * direction, the distance and the depth. Deposits in loaded parts of the world are checked against the blocks; one that
 * is not there (a part explored before the deposits came to the mod) is left out.
 */
public class ItemScanner extends ItemElectric {

    public static final int COST = 1000, RANGE = 96, COOLDOWN = 40;
    private static final String[] DIRECTIONS = {"e", "se", "s", "sw", "w", "nw", "n", "ne"};

    public ItemScanner() {
        super(20000);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (world.isRemote) {
            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        }
        if (!use(stack, COST)) {
            player.sendStatusMessage(new TextComponentTranslation("message.ohmworks.scanner_empty", COST), true);
            return new ActionResult<>(EnumActionResult.FAIL, stack);
        }
        player.getCooldownTracker().setCooldown(this, COOLDOWN);
        world.playSound(null, player.posX, player.posY, player.posZ, SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 0.3F, 0.5F);
        for (TextComponentTranslation line : scan(world, (int) Math.floor(player.posX), (int) Math.floor(player.posZ))) {
            player.sendMessage(line);
        }
        if (player instanceof EntityPlayerMP && !(found.isEmpty() && foundOil.isEmpty())) {
            mods.ohmworks.guide.FormedTrigger.INSTANCE.trigger((EntityPlayerMP) player,
                    new ResourceLocation(mods.ohmworks.Tags.MOD_ID, "prospect"));
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    /** What the last scan found, for the advancement and for tests. */
    public static List<Deposits.Deposit> found = new ArrayList<>();
    public static List<mods.ohmworks.world.OilFields.Field> foundOil = new ArrayList<>();

    public static List<TextComponentTranslation> scan(World world, int x, int z) {
        found = new ArrayList<>();
        for (Deposits.Deposit d : Deposits.near(world.getSeed(), x, z, RANGE)) {
            if (Deposits.confirm(world, d) != 0) {
                found.add(d);
            }
        }
        found.sort(Comparator.comparingDouble(d -> d.center.distanceSq(x, d.center.getY(), z)));
        foundOil = world.provider.getDimension() == 0
                ? mods.ohmworks.world.OilFields.near(world.getSeed(), x, z, RANGE) : new ArrayList<>();
        foundOil.sort(Comparator.comparingDouble(f -> f.center.distanceSq(x, f.center.getY(), z)));
        List<TextComponentTranslation> lines = new ArrayList<>();
        if (found.isEmpty() && foundOil.isEmpty()) {
            lines.add(new TextComponentTranslation("message.ohmworks.scanner_none", RANGE));
            return lines;
        }
        for (mods.ohmworks.world.OilFields.Field f : foundOil) {
            double dx = f.center.getX() - x, dz = f.center.getZ() - z;
            int distance = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
            boolean over = f.covers(x, z);
            TextComponentTranslation where = over
                    ? new TextComponentTranslation("direction.ohmworks.here")
                    : new TextComponentTranslation("direction.ohmworks." + DIRECTIONS[Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8)]);
            TextComponentTranslation line = new TextComponentTranslation("message.ohmworks.scanner_oil",
                    mods.ohmworks.world.OilFields.remaining(world, f) / 1000, over ? 0 : distance, where, f.center.getY());
            line.getStyle().setColor(TextFormatting.DARK_AQUA);
            lines.add(line);
        }
        if (found.isEmpty()) {
            return lines;
        }
        TextComponentTranslation head = new TextComponentTranslation("message.ohmworks.scanner_head", found.size(), RANGE);
        head.getStyle().setColor(TextFormatting.GOLD);
        lines.add(head);
        for (Deposits.Deposit d : found) {
            double dx = d.center.getX() - x, dz = d.center.getZ() - z;
            int distance = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
            TextComponentTranslation where = distance < 8
                    ? new TextComponentTranslation("direction.ohmworks.here")
                    : new TextComponentTranslation("direction.ohmworks." + DIRECTIONS[Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8)]);
            TextComponentTranslation line = new TextComponentTranslation("message.ohmworks.scanner_line",
                    new TextComponentTranslation(d.type.translationKey()), distance, where,
                    d.center.getY() - d.halfThickness, d.center.getY() + d.halfThickness);
            if (Deposits.confirm(world, d) < 0) {
                line.appendSibling(new TextComponentTranslation("message.ohmworks.scanner_far"));
            }
            if (world.provider.getDimension() == 0) {
                line.appendSibling(new TextComponentTranslation("message.ohmworks.scanner_reserve", Deposits.remaining(world, d)));
            }
            lines.add(line);
        }
        return lines;
    }
}
