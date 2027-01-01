package mods.ohmworks.item;

import mods.ohmworks.Ohmworks;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import mods.ohmworks.world.Deposits;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.world.level.Level;

/**
 * The seismic scanner: a right-click sends a shock into the ground and lists the ore deposits around, with the
 * direction, the distance and the depth. Deposits in loaded parts of the level are checked against the blocks; one that
 * is not there (a part explored before the deposits came to the mod) is left out.
 */
public class ItemScanner extends ItemElectric {

    public static final int COST = 1000, RANGE = 96, COOLDOWN = 40;
    private static final String[] DIRECTIONS = {"e", "se", "s", "sw", "w", "nw", "n", "ne"};

    public ItemScanner() {
        super(20000);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) {
            return InteractionResultHolder.success(stack);
        }
        if (!use(stack, COST)) {
            player.displayClientMessage(Component.translatable("message.ohmworks.scanner_empty", mods.ohmworks.ModSettings.fe(COST)), true);
            return InteractionResultHolder.fail(stack);
        }
        player.getCooldowns().addCooldown(this, COOLDOWN);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.3F, 0.5F);
        for (Component line : scan(server, (int) Math.floor(player.getX()), (int) Math.floor(player.getZ()))) {
            player.sendSystemMessage(line);
        }
        if (player instanceof ServerPlayer && !(found.isEmpty() && foundOil.isEmpty())) {
            mods.ohmworks.guide.FormedTrigger.INSTANCE.trigger((ServerPlayer) player,
                    new ResourceLocation(mods.ohmworks.Ohmworks.MOD_ID, "prospect"));
        }
        return InteractionResultHolder.success(stack);
    }

    /** What the last scan found, for the advancement and for tests. */
    public static List<Deposits.Deposit> found = new ArrayList<>();
    public static List<mods.ohmworks.world.OilFields.Field> foundOil = new ArrayList<>();

    public static List<Component> scan(ServerLevel level, int x, int z) {
        found = new ArrayList<>();
        for (Deposits.Deposit d : Deposits.near(level.getSeed(), x, z, RANGE)) {
            if (Deposits.confirm(level, d) != 0) {
                found.add(d);
            }
        }
        found.sort(Comparator.comparingDouble(d -> d.center.distToLowCornerSqr(x, d.center.getY(), z)));
        foundOil = level.dimension() == Level.OVERWORLD
                ? mods.ohmworks.world.OilFields.near(level.getSeed(), x, z, RANGE) : new ArrayList<>();
        foundOil.sort(Comparator.comparingDouble(f -> f.center.distToLowCornerSqr(x, f.center.getY(), z)));
        List<Component> lines = new ArrayList<>();
        if (found.isEmpty() && foundOil.isEmpty()) {
            lines.add(Component.translatable("message.ohmworks.scanner_none", RANGE));
            return lines;
        }
        for (mods.ohmworks.world.OilFields.Field f : foundOil) {
            double dx = f.center.getX() - x, dz = f.center.getZ() - z;
            int distance = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
            boolean over = f.covers(x, z);
            Component where = over
                    ? Component.translatable("direction.ohmworks.here")
                    : Component.translatable("direction.ohmworks." + DIRECTIONS[Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8)]);
            lines.add(Component.translatable("message.ohmworks.scanner_oil",
                    mods.ohmworks.world.OilFields.remaining(level, f) / 1000, over ? 0 : distance, where, f.center.getY(),
                    Component.translatable(f.fluid().getFluidType().getDescriptionId()))
                    .withStyle(ChatFormatting.DARK_AQUA));
        }
        if (found.isEmpty()) {
            return lines;
        }
        lines.add(Component.translatable("message.ohmworks.scanner_head", found.size(), RANGE)
                .withStyle(ChatFormatting.GOLD));
        for (Deposits.Deposit d : found) {
            double dx = d.center.getX() - x, dz = d.center.getZ() - z;
            int distance = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
            Component where = distance < 8
                    ? Component.translatable("direction.ohmworks.here")
                    : Component.translatable("direction.ohmworks." + DIRECTIONS[Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8)]);
            MutableComponent line = Component.translatable("message.ohmworks.scanner_line",
                    Component.translatable(d.type.translationKey()), distance, where,
                    d.center.getY() - d.halfThickness, d.center.getY() + d.halfThickness);
            if (Deposits.confirm(level, d) < 0) {
                line.append(Component.translatable("message.ohmworks.scanner_far"));
            }
            if (level.dimension() == Level.OVERWORLD) {
                line.append(Component.translatable("message.ohmworks.scanner_reserve", Deposits.remaining(level, d)));
            }
            lines.add(line);
        }
        return lines;
    }
}
