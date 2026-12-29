package mods.ohmworks.world;

import mods.ohmworks.Ohmworks;

import mods.ohmworks.ModContent;
import mods.ohmworks.ModSettings;
import mods.ohmworks.item.ItemProtective;
import mods.ohmworks.tile.TileReactor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.TickEvent;

/**
 * Shocks, poison and radiation against the protective suit, and radiation itself: a working reactor irradiates whoever
 * stands within {@link #REACTOR_REACH} blocks of it, and spent fuel rods irradiate whoever carries them.
 */
@Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID)
public final class Hazards {

    public static final int REACTOR_REACH = 5;
    private static final int EVERY = 20;

    private Hazards() {
    }

    /** Pieces of the protective suit worn, 0 to 4. */
    public static int suit(LivingEntity living) {
        int n = 0;
        for (ItemStack stack : living.getArmorSlots()) {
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
    public static boolean stopped(LivingEntity living) {
        int n = suit(living);
        if (n == 0 || living.getRandom().nextInt(4) >= n) {
            return false;
        }
        wear(living);
        return true;
    }

    /** What is left of a hit after the suit: three quarters with one piece, nothing with all four. */
    public static float through(LivingEntity living, float damage) {
        int n = suit(living);
        if (n > 0) {
            wear(living);
        }
        return damage * (4 - n) / 4F;
    }

    private static void wear(LivingEntity living) {
        if (living.getRandom().nextInt(10) != 0) {
            return;
        }
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET};
        EquipmentSlot slot = slots[living.getRandom().nextInt(4)];
        ItemStack stack = living.getItemBySlot(slot);
        if (stack.getItem() instanceof ItemProtective) {
            stack.hurtAndBreak(1, living, e -> {});
        }
    }

    /** How strong the radiation is where the player stands: 0 none, 1 mild, 2 and more harmful. */
    public static int dose(Player player) {
        int dose = 0;
        if (nearWorkingReactor(player.level(), player.blockPosition())) {
            dose++;
        }
        Item spent = ModContent.ITEMS.get("depleted_fuel_rod");
        int rods = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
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

    public static boolean nearWorkingReactor(Level level, BlockPos pos) {
        int r = REACTOR_REACH;
        for (int cx = (pos.getX() - r) >> 4; cx <= (pos.getX() + r) >> 4; cx++) {
            for (int cz = (pos.getZ() - r) >> 4; cz <= (pos.getZ() + r) >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    continue;
                }
                for (BlockEntity tile : level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (tile instanceof TileReactor && ((TileReactor) tile).getActiveRods() > 0
                            && tile.getBlockPos().distSqr(pos) <= r * r) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        Player player = event.player;
        if (event.phase != TickEvent.Phase.END || player.level().isClientSide || !ModSettings.radiation
                || player.isCreative() || player.isSpectator() || player.level().getGameTime() % EVERY != 0) {
            return;
        }
        irradiate(player, dose(player));
    }

    /** One second of radiation at this dose. @return whether it got through the suit */
    public static boolean irradiate(Player player, int dose) {
        if (dose <= 0 || stopped(player)) {
            return false;
        }
        player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 60, dose - 1));
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
        if (dose >= 2) {
            player.hurt(Damage.source(player.level(), Damage.RADIATION), dose - 1);
        }
        player.displayClientMessage(Component.translatable("msg.ohmworks.radiation"), true);
        return true;
    }
}
