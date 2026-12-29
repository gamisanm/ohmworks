package mods.ohmworks.world;

import mods.ohmworks.Ohmworks;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;

/** The mod's kinds of damage; they are data (data/ohmworks/damage_type), with armour bypassed by tag. */
public final class Damage {

    public static final ResourceKey<DamageType> SHOCK = key("shock");
    public static final ResourceKey<DamageType> RADIATION = key("radiation");

    private Damage() {}

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(Ohmworks.MOD_ID, name));
    }

    public static DamageSource source(Level level, ResourceKey<DamageType> type) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type));
    }
}
