package mods.ohmworks.tile;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.core.BlockPos;

import mods.ohmworks.Ohmworks;

import mods.ohmworks.energy.PowerClass;
import mods.ohmworks.item.ItemCircuit;
import net.minecraft.resources.ResourceLocation;

/**
 * The resonance receiver: takes energy from a resonating tower through the air, from the fullest in its own dimension
 * or else the fullest in another, and gives it to its cables at the class of its programmed circuit (class III without one).
 */
public class TileReceiver extends TileSource {

    public static final int CAPACITY = 200_000, RATE = 8192;
    private double averageIn;
    private boolean linked;

    public TileReceiver(BlockPos pos, BlockState state) {
        super(pos, state, CAPACITY, PowerClass.V.limit, new Slots(0, 0, 0, 0, 1), null, null);
    }

    @Override
    public PowerClass outputClass() {
        int number = ItemCircuit.number(inventory.getStackInSlot(slots.circuitSlot()));
        return number >= 1 && number <= 5 ? PowerClass.values()[number - 1] : PowerClass.III;
    }

    @Override
    protected int maxOutput() {
        return outputClass().limit;
    }

    @Override
    protected SideMode[] modes() {
        return new SideMode[] {SideMode.OUTPUT, SideMode.OFF};
    }

    /** It wears only from overloads, like a store. */
    @Override
    protected void wearFromWork() {}

    public boolean isLinked() {
        return linked;
    }

    /** It needs a resonating tower. */
    @Override
    public Idle idle() {
        return !linked ? Idle.NO_TOWER : Idle.NONE;
    }

    @Override
    protected boolean work() {
        int got = 0;
        TileTower tower = TileTower.forReceiver(level, worldPosition);
        linked = tower != null;
        int room = Math.min(RATE, CAPACITY - energy);
        if (tower != null && room > 0) {
            boolean far = tower.getLevel() != level;
            got = tower.sendFar(room, far);
            energy += got;
            if (got > 0 && far && age() % 100 == 0) {
                TileTower.grant(level, new ResourceLocation(mods.ohmworks.Ohmworks.MOD_ID, "far_receiver"), worldPosition, 16);
            }
        }
        averageIn += (got - averageIn) * 0.05;
        int before = energy;
        push();
        return got > 0 || energy != before;
    }

    @Override
    public double getRate() {
        return averageIn;
    }

    @Override
    public String rateKey() {
        return "gui.ohmworks.receiver_rate";
    }
}
