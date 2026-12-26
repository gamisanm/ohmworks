package mods.ohmworks.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import mods.ohmworks.ModSettings;
import mods.ohmworks.ModSounds;
import mods.ohmworks.Tags;
import mods.ohmworks.block.BlockMachine;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

/**
 * Plays a looping sound at each working machine near the player. A machine counts as working while
 * its block shows the active state, which the server already sends for the glowing front.
 */
@Mod.EventBusSubscriber(modid = Tags.MOD_ID, value = Side.CLIENT)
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
        Minecraft mc = Minecraft.getMinecraft();
        if (!ModSettings.machineSounds || ModSettings.machineSoundLoudness <= 0 || mc.world == null) {
            return;
        }
        float volume = loudness(kind) * (float) ModSettings.machineSoundLoudness;
        float pitch = 0.95F + mc.world.rand.nextFloat() * 0.1F;
        mc.world.playSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, ModSounds.EVENTS.get(kind),
                SoundCategory.BLOCKS, volume, pitch, false);
    }

    /** The sound kind a block makes, or null. */
    public static String kindOf(IBlockState state) {
        if (!(state.getBlock() instanceof BlockMachine)) {
            return null;
        }
        ResourceLocation id = state.getBlock().getRegistryName();
        return id == null ? null : ModSounds.MACHINES.get(id.getPath());
    }

    /** Machines whose loop is playing right now, for the self test. */
    public static int playing() {
        int count = 0;
        Minecraft mc = Minecraft.getMinecraft();
        for (Loop loop : PLAYING.values()) {
            if (!loop.isDonePlaying() && mc.getSoundHandler().isSoundPlaying(loop)) {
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
        Minecraft mc = Minecraft.getMinecraft();
        WorldClient world = mc.world;
        if (world == null || mc.player == null) {
            PLAYING.clear();
            HEARD.clear();
            return;
        }
        ticks++;
        // A loop that never started (no free channel, no sound device) or that the sound system dropped
        // would otherwise sit here forever; forget it so the next scan can try again.
        PLAYING.values().removeIf(loop -> loop.isDonePlaying()
                || ticks - loop.started > START_TIMEOUT && !mc.getSoundHandler().isSoundPlaying(loop));
        if (ticks % SCAN_INTERVAL != 0) {
            return;
        }
        HEARD.clear();
        if (!ModSettings.machineSounds || ModSettings.machineSoundLoudness <= 0) {
            PLAYING.values().forEach(loop -> loop.fading = true);
            return;
        }
        BlockPos eye = new BlockPos(mc.player.getPositionEyes(1F));
        List<BlockPos> heard = new ArrayList<>();
        for (TileEntity te : world.loadedTileEntityList) {
            BlockPos pos = te.getPos();
            if (te.isInvalid() || pos.distanceSq(eye) > RANGE * RANGE) {
                continue;
            }
            IBlockState state = world.getBlockState(pos);
            if (state.getBlock() instanceof BlockMachine && state.getValue(BlockMachine.ACTIVE) && kindOf(state) != null) {
                heard.add(pos);
            }
        }
        heard.sort(Comparator.comparingDouble(p -> p.distanceSq(eye)));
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
                    loop.stop();
                }
                String kind = kindOf(world.getBlockState(pos));
                loop = new Loop(pos, kind);
                loop.started = ticks;
                PLAYING.put(pos, loop);
                mc.getSoundHandler().playSound(loop);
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
    static final class Loop extends MovingSound {

        private final BlockPos pos;
        private final String kind;
        boolean fading;
        int started;
        private float level;

        Loop(BlockPos pos, String kind) {
            super(ModSounds.EVENTS.get(kind), SoundCategory.BLOCKS);
            this.pos = pos;
            this.kind = kind;
            this.repeat = true;
            this.repeatDelay = 0;
            this.xPosF = pos.getX() + 0.5F;
            this.yPosF = pos.getY() + 0.5F;
            this.zPosF = pos.getZ() + 0.5F;
            this.volume = 0.01F;
            // Small pitch spread so a row of the same machines does not sound like one.
            this.pitch = 0.94F + (Math.floorMod(pos.hashCode(), 13)) * 0.01F;
        }

        void stop() {
            donePlaying = true;
        }

        @Override
        public void update() {
            WorldClient world = Minecraft.getMinecraft().world;
            if (world == null) {
                donePlaying = true;
                return;
            }
            IBlockState state = world.getBlockState(pos);
            boolean on = !fading && ModSettings.machineSounds && kind.equals(kindOf(state))
                    && state.getValue(BlockMachine.ACTIVE);
            if (!on) {
                fading = true;
            }
            level = Math.max(0F, Math.min(1F, level + (on ? FADE : -FADE)));
            if (fading && level <= 0F) {
                donePlaying = true;
                return;
            }
            // Volume above 1 widens the range in place of raising loudness; keep it at most 1.
            volume = Math.max(0.01F, level * loudness(kind) * (float) ModSettings.machineSoundLoudness);
        }
    }
}
