package mods.ohmworks.guide;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;

import mods.ohmworks.Tags;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.ICriterionTrigger;
import net.minecraft.advancements.PlayerAdvancements;
import net.minecraft.advancements.critereon.AbstractCriterionInstance;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.JsonUtils;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;

/** Advancement criterion "ohmworks:multiblock_formed": a multiblock with the given controller formed near the player. */
public final class FormedTrigger implements ICriterionTrigger<FormedTrigger.Instance> {

    public static final ResourceLocation ID = new ResourceLocation(Tags.MOD_ID, "multiblock_formed");
    public static final FormedTrigger INSTANCE = new FormedTrigger();
    private final Map<PlayerAdvancements, Set<Listener<Instance>>> listeners = new HashMap<>();

    private FormedTrigger() {}

    /** The game keeps its list of criteria to itself. */
    public static void register() {
        try {
            Method register = ObfuscationReflectionHelper.findMethod(CriteriaTriggers.class, "func_192118_a",
                    ICriterionTrigger.class, ICriterionTrigger.class);
            register.invoke(null, INSTANCE);
        } catch (ReflectiveOperationException | RuntimeException e) {
            throw new IllegalStateException("Cannot register the multiblock advancement criterion", e);
        }
    }

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void addListener(PlayerAdvancements advancements, Listener<Instance> listener) {
        listeners.computeIfAbsent(advancements, k -> new HashSet<>()).add(listener);
    }

    @Override
    public void removeListener(PlayerAdvancements advancements, Listener<Instance> listener) {
        Set<Listener<Instance>> set = listeners.get(advancements);
        if (set != null) {
            set.remove(listener);
            if (set.isEmpty()) {
                listeners.remove(advancements);
            }
        }
    }

    @Override
    public void removeAllListeners(PlayerAdvancements advancements) {
        listeners.remove(advancements);
    }

    @Override
    public Instance deserializeInstance(JsonObject json, JsonDeserializationContext context) {
        return new Instance(json.has("controller") ? new ResourceLocation(JsonUtils.getString(json, "controller")) : null);
    }

    public void trigger(EntityPlayerMP player, ResourceLocation controller) {
        Set<Listener<Instance>> set = listeners.get(player.getAdvancements());
        if (set == null) {
            return;
        }
        for (Listener<Instance> listener : new ArrayList<>(set)) {
            if (listener.getCriterionInstance().test(controller)) {
                listener.grantCriterion(player.getAdvancements());
            }
        }
    }

    public static final class Instance extends AbstractCriterionInstance {
        @Nullable
        private final ResourceLocation controller;

        Instance(@Nullable ResourceLocation controller) {
            super(ID);
            this.controller = controller;
        }

        boolean test(ResourceLocation formed) {
            return controller == null || controller.equals(formed);
        }
    }
}
