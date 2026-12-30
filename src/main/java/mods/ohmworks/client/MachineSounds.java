package mods.ohmworks.client;

import mods.ohmworks.Ohmworks;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import mods.ohmworks.ModSettings;
import mods.ohmworks.ModSounds;
import mods.ohmworks.block.BlockMachine;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.api.distmarker.Dist;

/**
 * Plays a looping sound at each working machine near the player. A machine counts as working while
 * its block shows the active state, which the server already sends for the glowing front.
 */
@Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID, value = Dist.CLIENT)
public final class MachineSounds {

    /** How far machines are heard, in blocks. */
    public static final int RANGE = 16;
    /** At most this many loops at once, nearest first, so other sounds keep their channels. */
    public static final int MAX_LOOPS = 10;
    private static final int SCAN_INTERVAL = 10;
    private static final float FADE = 0.08F;

    /** A loop the sound system has not started within this many ticks is dropped and tried again later. */
    private static final int START_TIMEOUT = 20;

    private static final Map<BlockPos, Loop> PLAYING = new HashMap<>();
    private static final java.util.Set<BlockPos> HEARD = new java.util.HashSet<>();
    private static int ticks;

    private MachineSounds() {}

    /** Loudness of a kind before the player's setting: hums are quiet, burners and turbines loud. */
    static float loudness(String kind) {
        switch (kind) {
            case "hum": return 0.75F;
            case "geiger": return 0.8F;
            case "click": return 0.5F;
            default: return 1F;
        }
    }

    /** A single sound at a machine, as the transfer arm's swing: on this client only, if machine sounds are on. */
    public static void once(BlockPos pos, String kind) {
        Minecraft mc = Minecraft.getInstance();
        if (!ModSettings.machineSounds || ModSettings.machineSoundLoudness <= 0 || mc.level == null) {
            return;
        }
        float volume = loudness(kind) * (float) ModSettings.machineSoundLoudness;
        float pitch = 0.95F + mc.level.random.nextFloat() * 0.1F;
        mc.level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, ModSounds.get(kind),
                SoundSource.BLOCKS, volume, pitch, false);
    }

    /** A part of the machine just broke: a sharp snap, heard even with machine sounds off. */
    public static void snap(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        double x = pos.getX() + 0.5, y = pos.getY() + 0.5, z = pos.getZ() + 0.5;
        mc.level.playLocalSound(x, y, z, net.minecraft.sounds.SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 0.9F, 0.55F, false);
        mc.level.playLocalSound(x, y, z, net.minecraft.sounds.SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1F, 0.7F, false);
    }

    /** Pitch and loudness of a strain from the server: 0 plain, 1 heavy load (busier), 2 strained (droning low). */
    static float strainPitch(int strain) {
        return strain == 1 ? 1.12F : strain == 2 ? 0.84F : 1F;
    }

    static float strainVolume(int strain) {
        return strain == 1 ? 1.15F : 1F;
    }

    /** The sound kind a block makes, or null. */
    public static String kindOf(BlockState state) {
        if (!(state.getBlock() instanceof BlockMachine)) {
            return null;
        }
        ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(state.getBlock());
        return id == null ? null : ModSounds.MACHINES.get(id.getPath());
    }

    /** Machines whose loop is playing right now, for the self test. */
    public static int playing() {
        int count = 0;
        Minecraft mc = Minecraft.getInstance();
        for (Loop loop : PLAYING.values()) {
            if (!loop.isStopped() && mc.getSoundManager().isActive(loop)) {
                count++;
            }
        }
        return count;
    }

    /** Whether the last scan chose this machine to be heard (the sound system may still be silent). */
    public static boolean heardAt(BlockPos pos) {
        return HEARD.contains(pos);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            PLAYING.clear();
            HEARD.clear();
            return;
        }
        ticks++;
        // A loop that never started (no free channel, no sound device) or that the sound system dropped
        // would otherwise sit here forever; forget it so the next scan can try again.
        PLAYING.values().removeIf(loop -> loop.isStopped()
                || ticks - loop.started > START_TIMEOUT && !mc.getSoundManager().isActive(loop));
        if (ticks % SCAN_INTERVAL != 0) {
            return;
        }
        HEARD.clear();
        if (!ModSettings.machineSounds || ModSettings.machineSoundLoudness <= 0) {
            PLAYING.values().forEach(loop -> loop.fading = true);
            return;
        }
        BlockPos eye = BlockPos.containing(mc.player.getEyePosition(1F));
        List<BlockPos> heard = new ArrayList<>();
        List<BlockEntity> near = new ArrayList<>();
        int r = (RANGE >> 4) + 1;
        for (int cx = (eye.getX() >> 4) - r; cx <= (eye.getX() >> 4) + r; cx++) {
            for (int cz = (eye.getZ() >> 4) - r; cz <= (eye.getZ() >> 4) + r; cz++) {
                if (level.hasChunk(cx, cz)) {
                    near.addAll(level.getChunk(cx, cz).getBlockEntities().values());
                }
            }
        }
        for (BlockEntity te : near) {
            BlockPos pos = te.getBlockPos();
            if (te.isRemoved() || pos.distSqr(eye) > RANGE * RANGE) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof BlockMachine && state.getValue(BlockMachine.ACTIVE) && kindOf(state) != null) {
                heard.add(pos);
            }
        }
        heard.sort(Comparator.comparingDouble(p -> p.distSqr(eye)));
        HEARD.addAll(heard.subList(0, Math.min(MAX_LOOPS, heard.size())));
        for (int i = 0; i < heard.size(); i++) {
            BlockPos pos = heard.get(i);
            Loop loop = PLAYING.get(pos);
            if (i >= MAX_LOOPS) {
                if (loop != null) {
                    loop.fading = true;
                }
                continue;
            }
            if (loop == null || loop.fading) {
                if (loop != null) {
                    loop.end();
                }
                String kind = kindOf(level.getBlockState(pos));
                loop = new Loop(pos, kind);
                loop.started = ticks;
                PLAYING.put(pos, loop);
                mc.getSoundManager().play(loop);
            }
        }
        for (Iterator<Map.Entry<BlockPos, Loop>> it = PLAYING.entrySet().iterator(); it.hasNext();) {
            Map.Entry<BlockPos, Loop> entry = it.next();
            if (!heard.contains(entry.getKey())) {
                entry.getValue().fading = true;
            }
        }
    }

    /** One machine's loop: fades in, follows the setting, fades out when the machine stops or goes. */
    static final class Loop extends AbstractTickableSoundInstance {

        private final BlockPos pos;
        private final String kind;
        boolean fading;
        int started;
        private float fade;
        private final float basePitch;
        private float shift = 1F;

        Loop(BlockPos pos, String kind) {
            super(ModSounds.get(kind), SoundSource.BLOCKS, RandomSource.create());
            this.pos = pos;
            this.kind = kind;
            this.looping = true;
            this.delay = 0;
            this.x = pos.getX() + 0.5;
            this.y = pos.getY() + 0.5;
            this.z = pos.getZ() + 0.5;
            this.volume = 0.01F;
            // Small pitch spread so a row of the same machines does not sound like one.
            this.basePitch = 0.94F + (Math.floorMod(pos.hashCode(), 13)) * 0.01F;
            this.pitch = basePitch;
        }

        void end() {
            stop();
        }

        @Override
        public void tick() {
            ClientLevel level = Minecraft.getInstance().level;
            if (level == null) {
                stop();
                return;
            }
            BlockState state = level.getBlockState(pos);
            boolean on = !fading && ModSettings.machineSounds && kind.equals(kindOf(state))
                    && state.getValue(BlockMachine.ACTIVE);
            if (!on) {
                fading = true;
            }
            fade = Math.max(0F, Math.min(1F, fade + (on ? FADE : -FADE)));
            if (fading && fade <= 0F) {
                stop();
                return;
            }
            int strain = level.getBlockEntity(pos) instanceof mods.ohmworks.tile.TileEnergy te ? te.soundStrain : 0;
            // Glide to the new pitch over about a second, as a motor speeding up or bogging down.
            shift += (strainPitch(strain) - shift) * 0.05F;
            pitch = basePitch * shift;
            // Volume above 1 widens the range in place of raising loudness; keep it at most 1.
            volume = Math.max(0.01F, Math.min(1F, fade * loudness(kind) * strainVolume(strain)
                    * (float) ModSettings.machineSoundLoudness));
        }
    }
}
