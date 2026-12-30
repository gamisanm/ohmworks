package mods.ohmworks.test;

import java.nio.file.Files;

import mods.ohmworks.Ohmworks;
import mods.ohmworks.client.Hologram;
import mods.ohmworks.fluid.ModFluids;
import mods.ohmworks.tile.Pattern;
import mods.ohmworks.tile.TileEnergy;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Dev only, never shipped: when {@code run/promo.txt} exists, the dev client opens the test world made by
 * {@link TestWorld}, hides the HUD and takes screenshots for release posts into {@code run/screenshots}: the
 * turbine's sight glasses, the reactor glowing at night, a machine window saying why it stands still, and the
 * placement hologram from JEI. Then it quits.
 */
@Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID, value = Dist.CLIENT)
public final class PromoShots {

    private static final String WORLD = "Ohmworks Test World";
    private static final BlockPos TURBINE = new BlockPos(103, -59, 29), REACTOR = new BlockPos(12, -59, 42),
            SCRUBBER = new BlockPos(39, -60, 5), BUILT = new BlockPos(13, -59, -5);
    private static final BlockPos TOWER = new BlockPos(48, -59, 44);
    /** name, time of day, x, y, z, yaw, pitch, field of view */
    private static final Object[][] GALLERY = {
            {"power_line", 12300, -41.0, -56.0, -13.0, -76, -6, 70},
            {"substation", 6000, 89.5, -56.0, 21.0, 0, 22, 70},
            {"machines", 6000, 3.5, -58.4, 1.2, -42, 14, 70},
            {"machines_night", 14500, 3.5, -58.4, 1.2, -42, 14, 70},
            {"steam_line", 6000, -19.0, -56.5, 10.0, 140, 22, 70},
            {"wind", 6000, -1.5, 98.8, -14.5, 45, 4, 70},
            {"multiblocks", 6000, 2.5, -55.5, 21.5, -62, 14, 75},
            {"tower_night", 15000, 48.5, -50.0, 30.5, 0, 20, 80},
    };
    private static boolean started;
    private static int ticks = -1;

    private PromoShots() {}

    @SubscribeEvent
    public static void onTitle(ScreenEvent.Init.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (started || !(event.getScreen() instanceof TitleScreen)
                || !Files.exists(mc.gameDirectory.toPath().resolve("promo.txt"))) {
            return;
        }
        started = true;
        mc.createWorldOpenFlows().loadLevel(event.getScreen(), WORLD);
        ticks = 0;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || ticks < 0 || mc.player == null || mc.level == null) {
            return;
        }
        ticks++;
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        if (ticks == 10) {
            mc.getWindow().setWindowed(1600, 900);
            mc.options.hideGui = true;
            mc.player.getInventory().selected = 8; // an empty hand
            server.execute(() -> {
                ServerPlayer p = player(server);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                p.getInventory().setItem(8, net.minecraft.world.item.ItemStack.EMPTY);
                server.overworld().setDayTime(6000);
                server.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, server);
            });
        }
        // keep the turbine and the reactor fed, the tower cold
        if (ticks % 5 == 0) {
            server.execute(() -> {
                if (server.overworld().getBlockEntity(TOWER) instanceof TileEnergy t) {
                    t.tanks.view(true, false).fill(new FluidStack(ModFluids.liquidNitrogen, 16000), IFluidHandler.FluidAction.EXECUTE);
                }
                if (server.overworld().getBlockEntity(TURBINE) instanceof TileEnergy t) {
                    t.tanks.view(true, false).fill(new FluidStack(ModFluids.superheatedSteam, 16000), IFluidHandler.FluidAction.EXECUTE);
                }
                if (server.overworld().getBlockEntity(REACTOR) instanceof TileEnergy r) {
                    r.tanks.view(true, false).fill(new FluidStack(ModFluids.heavyWater, 4000), IFluidHandler.FluidAction.EXECUTE);
                    r.tanks.view(true, false).fill(new FluidStack(Fluids.WATER, 16000), IFluidHandler.FluidAction.EXECUTE);
                }
            });
        }
        if (ticks == 20) {
            server.execute(() -> powerLine(server.overworld()));
        }
        if (ticks == 40) {
            look(server, TURBINE.getX() + 3.2, TURBINE.getY() + 0.1, TURBINE.getZ() - 5.2, 35F, 12F);
        }
        if (ticks == 220) {
            grab(mc, "promo_turbine.png");
        }
        if (ticks == 225) {
            server.execute(() -> server.overworld().setDayTime(14500));
            look(server, REACTOR.getX() + 2.7, REACTOR.getY() + 0.6, REACTOR.getZ() - 3.9, 38F, 30F);
        }
        if (ticks == 290) {
            grab(mc, "promo_reactor.png");
        }
        if (ticks == 295) {
            server.execute(() -> server.overworld().setDayTime(6000));
            look(server, SCRUBBER.getX() + 0.5, SCRUBBER.getY(), SCRUBBER.getZ() - 2.5, 0F, 10F);
        }
        if (ticks == 330) {
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(SCRUBBER).add(0, 0, -0.5), Direction.NORTH, SCRUBBER, false));
        }
        if (ticks == 370) {
            grab(mc, "promo_idle.png");
        }
        if (ticks == 375) {
            mc.player.closeContainer();
            look(server, 20.5, -58.2, -2.5, 180F, 44F);
            mc.options.fov().set(90);
        }
        if (ticks == 400) {
            Hologram.plan(turbine(), Pattern.steamTurbine());
        }
        if (ticks == 440) {
            grab(mc, "promo_hologram.png");
        }
        // the controller placed with the bottom layer: the hologram shows what is still missing
        if (ticks == 445) {
            Hologram.plan(turbine(), Pattern.steamTurbine()); // off again
            mc.options.fov().set(70);
            server.execute(() -> {
                net.minecraft.server.level.ServerLevel w = server.overworld();
                w.setBlock(BUILT, turbine().defaultBlockState().setValue(mods.ohmworks.block.BlockMachine.FACING, Direction.SOUTH), 3);
                for (Pattern.Entry e : Pattern.steamTurbine().place(BUILT, Direction.SOUTH)) {
                    if (e.pos.getY() < BUILT.getY()) {
                        w.setBlock(e.pos, mods.ohmworks.ModContent.TURBINE_CASING.defaultBlockState(), 3);
                    }
                }
            });
            look(server, BUILT.getX() + 4.6, BUILT.getY() + 1.2, BUILT.getZ() + 4.2, 145F, 22F);
        }
        if (ticks == 460) {
            Hologram.toggle(mc.level, BUILT);
        }
        if (ticks == 500) {
            grab(mc, "promo_missing.png");
        }
        // the gallery for the mod page: each view is set at its tick, shot 50 ticks later
        int at = ticks - 505;
        if (at >= 0 && at % 60 == 0 && at / 60 < GALLERY.length) {
            Object[] v = GALLERY[at / 60];
            long time = ((Number) v[1]).longValue();
            server.execute(() -> server.overworld().setDayTime(time));
            mc.options.fov().set(((Number) v[7]).intValue());
            look(server, (double) v[2], (double) v[3], (double) v[4], ((Number) v[5]).floatValue(), ((Number) v[6]).floatValue());
        }
        if (at >= 0 && at % 60 == 50 && at / 60 < GALLERY.length) {
            grab(mc, "gallery_" + GALLERY[at / 60][0] + ".png");
        }
        if (at == GALLERY.length * 60 + 10) {
            mc.options.fov().set(70);
            mc.stop();
        }
    }

    /** Four lattice masts six sections tall across the empty floor, a pylon on each, strung together. */
    private static void powerLine(net.minecraft.server.level.ServerLevel w) {
        BlockPos previous = null;
        for (int x = -36; x <= 30; x += 22) {
            for (int y = -60; y < -54; y++) {
                w.setBlock(new BlockPos(x, y, -16), mods.ohmworks.ModContent.LATTICE_MAST.defaultBlockState(), 3);
            }
            BlockPos top = new BlockPos(x, -54, -16);
            w.setBlock(top, mods.ohmworks.ModContent.PYLON.defaultBlockState(), 3);
            if (previous != null && !(w.getBlockEntity(top) instanceof mods.ohmworks.line.TilePylon p && p.isLinked(previous))) {
                mods.ohmworks.line.ItemLineWire.link(w, previous, top);
            }
            previous = top;
        }
    }

    private static net.minecraft.world.level.block.Block turbine() {
        return ForgeRegistries.BLOCKS.getValue(new ResourceLocation(Ohmworks.MOD_ID, "steam_turbine"));
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().get(0);
    }

    private static void look(MinecraftServer server, double x, double y, double z, float yaw, float pitch) {
        server.execute(() -> player(server).teleportTo(server.overworld(), x, y, z, yaw, pitch));
    }

    private static void grab(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), m -> { });
    }
}
