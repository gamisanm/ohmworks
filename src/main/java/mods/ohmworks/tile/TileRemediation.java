package mods.ohmworks.tile;

import java.util.Collections;

import mods.ohmworks.ModContent;
import mods.ohmworks.energy.PowerClass;
import mods.ohmworks.fluid.ModFluids;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.fluids.FluidStack;

/**
 * The remediation station: cleans the land within 8 blocks sideways and 4 up and down. It pumps pools of chemical waste
 * into its tank, 1000 mB a block (what flowed from a pool dries up by itself); it turns poisoned soil back into dirt, one
 * sorbent for every 4 blocks. 160 EU a block, up to 4 blocks every 10 ticks. The waste in its tank goes on by pipe to be
 * neutralized.
 */
public class TileRemediation extends TileEnergy {

    public static final int RADIUS = 8, HEIGHT = 4, EU_PER_BLOCK = 160, PERIOD = 10, PER_PERIOD = 4, SORBENT_USES = 4, SCAN = 512;
    private static final Part[] PARTS = {Part.WINDING, Part.DRIVE};
    private static final int SIDE = 2 * RADIUS + 1, VOLUME = SIDE * SIDE * (2 * HEIGHT + 1);

    private int cursor, cleaned, poisoned = -1, counting, uses;
    private long busyUntil;

    public TileRemediation(BlockPos pos, BlockState state) {
        super(pos, state, 16000, new Slots(1, 0, 0, 0), new Tanks(0, 1, f -> f == ModFluids.chemicalWaste), null);
        ownClass = PowerClass.II;
    }

    @Override
    public Part[] parts() {
        return PARTS;
    }

    @Override
    protected boolean alwaysEjects() {
        return true;
    }

    @Override
    protected boolean isValidInput(ItemStack stack) {
        return stack.getItem() == ModContent.ITEMS.get("sorbent");
    }

    private BlockPos at(int index) {
        int x = index % SIDE, z = index / SIDE % SIDE, y = index / (SIDE * SIDE);
        return worldPosition.offset(x - RADIUS, y - HEIGHT, z - RADIUS);
    }

    /** Powered, it finds nothing to clean around it. */
    @Override
    public Idle idle() {
        return poisoned == 0 && energy > 0 ? Idle.NOTHING_TO_CLEAN : super.idle();
    }

    @Override
    protected boolean work() {
        if (level.isClientSide || age() % PERIOD != 0) {
            return isBusy();
        }
        int done = 0;
        for (int i = 0; i < SCAN && done < PER_PERIOD; i++) {
            BlockPos target = at(cursor);
            if (++cursor >= VOLUME) {
                cursor = 0;
                poisoned = counting;
                counting = 0;
            }
            BlockState state = level.getBlockState(target);
            boolean pool = state.getBlock() == ModContent.WASTE_BLOCK && state.getValue(net.minecraft.world.level.block.LiquidBlock.LEVEL) == 0,
                    soil = state.getBlock() == ModContent.CONTAMINATED_SOIL;
            if (!pool && !soil) {
                continue;
            }
            counting++;
            if (clean(target, state, pool)) {
                cleaned++;
                busyUntil = level.getGameTime() + PERIOD + 2;
                if (level instanceof ServerLevel) {
                    ((ServerLevel) level).sendParticles(ParticleTypes.HAPPY_VILLAGER, target.getX() + 0.5,
                            target.getY() + 1, target.getZ() + 0.5, 4, 0.3, 0.2, 0.3, 0);
                }
                setChanged();
                done++;
            } else if (energy < EU_PER_BLOCK) {
                break;
            }
        }
        return isBusy();
    }

    private boolean clean(BlockPos target, BlockState state, boolean pool) {
        if (energy < EU_PER_BLOCK) {
            return false;
        }
        if (pool) {
            FluidStack waste = new FluidStack(ModFluids.chemicalWaste, 1000);
            if (!tanks.fitsOutputs(Collections.singletonList(waste), 1)) {
                return false;
            }
            tanks.produce(waste);
            level.removeBlock(target, false);
        } else {
            if (uses <= 0) {
                ItemStack sorbent = inventory.getStackInSlot(0);
                if (sorbent.isEmpty()) {
                    return false;
                }
                sorbent.shrink(1);
                inventory.setStackInSlot(0, sorbent);
                uses = SORBENT_USES;
            }
            uses--;
            level.setBlock(target, Blocks.DIRT.defaultBlockState(), 3);
        }
        energy -= EU_PER_BLOCK;
        return true;
    }

    public boolean isBusy() {
        return level != null && level.getGameTime() < busyUntil;
    }

    /** Blocks it cleaned since it was placed. */
    public int getCleaned() {
        return cleaned;
    }

    /** Poisoned blocks and pools it saw in reach on its last full round; -1 before the first. */
    public int getPoisoned() {
        return poisoned;
    }

    @Override
    public double getRate() {
        return isBusy() ? (double) EU_PER_BLOCK * PER_PERIOD / PERIOD : 0;
    }

    @Override
    public int[] guiExtra() {
        return new int[] {statusFlag(), cleaned, poisoned};
    }

    @Override
    public int guiExtraSize() {
        return 3;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        cursor = tag.getInt("Cursor");
        cleaned = tag.getInt("Cleaned");
        poisoned = tag.contains("Poisoned") ? tag.getInt("Poisoned") : -1;
        uses = tag.getInt("Uses");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        tag.putInt("Cursor", cursor);
        tag.putInt("Cleaned", cleaned);
        tag.putInt("Poisoned", poisoned);
        tag.putInt("Uses", uses);
        super.saveAdditional(tag);
    }
}
