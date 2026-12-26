package mods.ohmworks.block;

import java.util.UUID;

import mods.ohmworks.Tags;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Asphalt speeds up whoever stands on it, walker, mob or ridden horse, by a movement speed modifier like sprinting's.
 * Runs on both sides, so the player's own client moves faster too.
 */
@Mod.EventBusSubscriber(modid = Tags.MOD_ID)
public final class RoadEvents {

    /** Two fifths faster. Multiplies the total, as sprinting does, so the two add up. */
    public static final double BONUS = 0.4;
    private static final UUID ID = UUID.fromString("8f1c6a52-3d0e-4b7a-9a61-5c2e7d4b0a13");
    private static final AttributeModifier ROAD = new AttributeModifier(ID, "ohmworks asphalt", BONUS, 2).setSaved(false);
    /** A mob's AI counts its speed twice, as stride and as pace, so it gets the square root: the same two fifths. */
    private static final AttributeModifier MOB_ROAD =
            new AttributeModifier(ID, "ohmworks asphalt", Math.sqrt(1 + BONUS) - 1, 2).setSaved(false);

    private RoadEvents() {
    }

    @SubscribeEvent
    public static void livingUpdate(LivingEvent.LivingUpdateEvent event) {
        EntityLivingBase entity = event.getEntityLiving();
        IAttributeInstance speed = entity.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        AttributeModifier want = !onAsphalt(entity) ? null
                : entity instanceof net.minecraft.entity.player.EntityPlayer || entity.getControllingPassenger() != null ? ROAD : MOB_ROAD;
        AttributeModifier has = speed.getModifier(ID);
        if (has != null && (want == null || has.getAmount() != want.getAmount())) {
            speed.removeModifier(ID);
            has = null;
        }
        if (want != null && has == null) {
            speed.applyModifier(want);
        }
    }

    /** Standing on asphalt, or just stepped off it in a jump: the road counts until the feet land elsewhere. */
    public static boolean onAsphalt(EntityLivingBase entity) {
        if (entity.isInWater() || entity.isSneaking()) {
            return false;
        }
        BlockPos below = new BlockPos(entity.posX, entity.posY - 0.2, entity.posZ);
        return entity.world.getBlockState(below).getBlock() instanceof BlockAsphalt;
    }
}
