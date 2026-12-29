package mods.ohmworks.guide;

import javax.annotation.Nullable;

import com.google.gson.JsonObject;

import mods.ohmworks.Ohmworks;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;

/**
 * Advancement criterion "ohmworks:multiblock_formed": a multiblock with the given controller formed near the player
 * (also used for other mod milestones, named by a made-up "controller" id).
 */
public final class FormedTrigger extends SimpleCriterionTrigger<FormedTrigger.Instance> {

    public static final ResourceLocation ID = new ResourceLocation(Ohmworks.MOD_ID, "multiblock_formed");
    public static final FormedTrigger INSTANCE = new FormedTrigger();

    private FormedTrigger() {}

    /** Called once from the mod's common setup. */
    public static void register() {
        CriteriaTriggers.register(INSTANCE);
    }

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    protected Instance createInstance(JsonObject json, ContextAwarePredicate player, DeserializationContext context) {
        return new Instance(player,
                json.has("controller") ? new ResourceLocation(GsonHelper.getAsString(json, "controller")) : null);
    }

    public void trigger(ServerPlayer player, ResourceLocation controller) {
        trigger(player, instance -> instance.test(controller));
    }

    public static final class Instance extends AbstractCriterionTriggerInstance {
        @Nullable
        private final ResourceLocation controller;

        Instance(ContextAwarePredicate player, @Nullable ResourceLocation controller) {
            super(ID, player);
            this.controller = controller;
        }

        boolean test(ResourceLocation formed) {
            return controller == null || controller.equals(formed);
        }
    }
}
