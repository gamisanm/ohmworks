package mods.ohmworks;

import javax.annotation.Nullable;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;

/**
 * Capabilities the 1.12 way: a handler or null. The code of this mod asks for them that way; only the
 * overrides Forge calls wrap the answer in a {@link LazyOptional}.
 */
public final class Caps {

    private Caps() {}

    @Nullable
    public static <T> T get(@Nullable BlockEntity tile, Capability<T> capability, @Nullable Direction side) {
        return tile == null ? null : tile.getCapability(capability, side).orElse(null);
    }

    @Nullable
    public static <T> T get(ItemStack stack, Capability<T> capability) {
        return stack.isEmpty() ? null : stack.getCapability(capability).orElse(null);
    }

    public static boolean has(@Nullable BlockEntity tile, Capability<?> capability, @Nullable Direction side) {
        return tile != null && tile.getCapability(capability, side).isPresent();
    }

    /** The answer of a {@code capability} method, as Forge wants it. */
    public static <T> LazyOptional<T> wrap(@Nullable T value) {
        return value == null ? LazyOptional.empty() : LazyOptional.of(() -> value);
    }
}
