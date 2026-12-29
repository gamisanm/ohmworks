package mods.ohmworks.block;

import java.util.UUID;

import mods.ohmworks.Ohmworks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Asphalt speeds up whoever stands on it, walker, mob or ridden horse, by a movement speed modifier like sprinting's.
 * Runs on both sides, so the player's own client moves faster too.
 */
@Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID)
public final class RoadEvents {

    /** Two fifths faster. Multiplies the total, as sprinting does, so the two add up. */
    public static final double BONUS = 0.4;
    private static final UUID ID = UUID.fromString("8f1c6a52-3d0e-4b7a-9a61-5c2e7d4b0a13");
    private static final AttributeModifier ROAD =
            new AttributeModifier(ID, "ohmworks asphalt", BONUS, AttributeModifier.Operation.MULTIPLY_TOTAL);
    /** A mob's AI counts its speed twice, as stride and as pace, so it gets the square root: the same two fifths. */
    private static final AttributeModifier MOB_ROAD = new AttributeModifier(ID, "ohmworks asphalt",
            Math.sqrt(1 + BONUS) - 1, AttributeModifier.Operation.MULTIPLY_TOTAL);

    private RoadEvents() {
    }

    @SubscribeEvent
    public static void livingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        AttributeInstance speed = entity.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        AttributeModifier want = !onAsphalt(entity) ? null
                : entity instanceof Player || entity.getControllingPassenger() != null ? ROAD : MOB_ROAD;
        AttributeModifier has = speed.getModifier(ID);
        if (has != null && (want == null || has.getAmount() != want.getAmount())) {
            speed.removeModifier(ID);
            has = null;
        }
        if (want != null && has == null) {
            speed.addTransientModifier(want);
        }
    }

    /** Standing on asphalt, or just stepped off it in a jump: the road counts until the feet land elsewhere. */
    public static boolean onAsphalt(LivingEntity entity) {
        if (entity.isInWater() || entity.isShiftKeyDown()) {
            return false;
        }
        BlockPos below = BlockPos.containing(entity.getX(), entity.getY() - 0.2, entity.getZ());
        return entity.level().getBlockState(below).getBlock() instanceof BlockAsphalt;
    }
}
