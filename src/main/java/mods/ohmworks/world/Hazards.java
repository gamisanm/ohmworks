package mods.ohmworks.world;

import mods.ohmworks.ModContent;
import mods.ohmworks.ModSettings;
import mods.ohmworks.Tags;
import mods.ohmworks.item.ItemProtective;
import mods.ohmworks.tile.TileReactor;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Shocks, poison and radiation against the protective suit, and radiation itself: a working reactor irradiates whoever
 * stands within {@link #REACTOR_REACH} blocks of it, and spent fuel rods irradiate whoever carries them.
 */
@Mod.EventBusSubscriber(modid = Tags.MOD_ID)
public final class Hazards {

    public static final int REACTOR_REACH = 5;
    private static final int EVERY = 20;
    public static final DamageSource RADIATION = new DamageSource("ohmworks.radiation").setDamageBypassesArmor();

    private Hazards() {
    }

    /** Pieces of the protective suit worn, 0 to 4. */
    public static int suit(EntityLivingBase living) {
        int n = 0;
        for (ItemStack stack : living.getArmorInventoryList()) {
            if (stack.getItem() instanceof ItemProtective) {
                n++;
            }
        }
        return n;
    }

    /**
     * Whether the suit stops this one hazard: each piece stops a quarter, the whole suit everything. A stopped hazard
     * now and then wears a piece.
     */
    public static boolean stopped(EntityLivingBase living) {
        int n = suit(living);
        if (n == 0 || living.getRNG().nextInt(4) >= n) {
            return false;
        }
        wear(living);
        return true;
    }

    /** What is left of a hit after the suit: three quarters with one piece, nothing with all four. */
    public static float through(EntityLivingBase living, float damage) {
        int n = suit(living);
        if (n > 0) {
            wear(living);
        }
        return damage * (4 - n) / 4F;
    }

    private static void wear(EntityLivingBase living) {
        if (living.getRNG().nextInt(10) != 0) {
            return;
        }
        EntityEquipmentSlot[] slots = {EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS,
                EntityEquipmentSlot.FEET};
        EntityEquipmentSlot slot = slots[living.getRNG().nextInt(4)];
        ItemStack stack = living.getItemStackFromSlot(slot);
        if (stack.getItem() instanceof ItemProtective) {
            stack.damageItem(1, living);
        }
    }

    /** How strong the radiation is where the player stands: 0 none, 1 mild, 2 and more harmful. */
    public static int dose(EntityPlayer player) {
        int dose = 0;
        if (nearWorkingReactor(player.world, player.getPosition())) {
            dose++;
        }
        Item spent = ModContent.ITEMS.get("depleted_fuel_rod");
        int rods = 0;
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            ItemStack stack = player.inventory.getStackInSlot(i);
            if (stack.getItem() == spent) {
                rods += stack.getCount();
            }
        }
        if (rods > 0) {
            dose++;
        }
        if (rods >= 4) {
            dose++;
        }
        return dose;
    }

    public static boolean nearWorkingReactor(World world, BlockPos pos) {
        int r = REACTOR_REACH;
        for (int cx = (pos.getX() - r) >> 4; cx <= (pos.getX() + r) >> 4; cx++) {
            for (int cz = (pos.getZ() - r) >> 4; cz <= (pos.getZ() + r) >> 4; cz++) {
                if (!world.isChunkGeneratedAt(cx, cz)) {
                    continue;
                }
                Chunk chunk = world.getChunk(cx, cz);
                for (TileEntity tile : chunk.getTileEntityMap().values()) {
                    if (tile instanceof TileReactor && ((TileReactor) tile).getActiveRods() > 0
                            && tile.getPos().distanceSq(pos) <= r * r) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        EntityPlayer player = event.player;
        if (event.phase != TickEvent.Phase.END || player.world.isRemote || !ModSettings.radiation
                || player.isCreative() || player.isSpectator() || player.world.getTotalWorldTime() % EVERY != 0) {
            return;
        }
        irradiate(player, dose(player));
    }

    /** One second of radiation at this dose. @return whether it got through the suit */
    public static boolean irradiate(EntityPlayer player, int dose) {
        if (dose <= 0 || stopped(player)) {
            return false;
        }
        player.addPotionEffect(new PotionEffect(MobEffects.HUNGER, 60, dose - 1));
        player.addPotionEffect(new PotionEffect(MobEffects.WEAKNESS, 60, 0));
        if (dose >= 2) {
            player.attackEntityFrom(RADIATION, dose - 1);
        }
        player.sendStatusMessage(new TextComponentTranslation("msg.ohmworks.radiation"), true);
        return true;
    }
}
