package mods.ohmworks.test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import mods.ohmworks.ModContent;
import mods.ohmworks.Ohmworks;
import mods.ohmworks.material.Form;
import mods.ohmworks.material.Material;
import mods.ohmworks.material.Materials;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Writes the furnace recipes (./gw.sh runData, into src/generated/resources): our ores and the crushed, purified
 * and dust forms of every metal a furnace melts give ingots, by smelting and, twice as fast, in a blast furnace;
 * raw rubber and porcelain blend smelt too. Metals hotter than {@link ModContent#FURNACE_HEAT}, or kept for the
 * induction furnace, get none. Development only: the jar leaves this package out, the JSON it wrote stays.
 */
@Mod.EventBusSubscriber(modid = Ohmworks.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class SmeltingData implements DataProvider {

    private final PackOutput output;

    private SmeltingData(PackOutput output) {
        this.output = output;
    }

    @SubscribeEvent
    public static void gather(GatherDataEvent event) {
        event.getGenerator().addProvider(event.includeServer(), new SmeltingData(event.getGenerator().getPackOutput()));
    }

    private record Smelt(String name, List<String> inputs, String result, float xp, boolean blast) {}

    private static List<Smelt> recipes() {
        List<Smelt> list = new ArrayList<>();
        list.add(new Smelt("rubber", List.of("ohmworks:raw_rubber"), "ohmworks:rubber", 0.2F, false));
        list.add(new Smelt("porcelain_insulator", List.of("ohmworks:porcelain_blend"), "ohmworks:porcelain_insulator", 0.3F, false));
        for (String metal : ModContent.ORES) {
            Material material = Materials.get(metal);
            if (!ModContent.furnaceMelts(material)) {
                continue;
            }
            float xp = metal.equals("silver") || metal.equals("nickel") ? 0.9F : 0.7F;
            list.add(new Smelt(metal + "_ingot_from_ore", List.of("ohmworks:" + metal + "_ore", "ohmworks:deepslate_" + metal + "_ore"),
                    material.id(Form.INGOT).toString(), xp, true));
        }
        for (Material material : Materials.all()) {
            ResourceLocation ingot = material.id(Form.INGOT);
            if (ingot == null || !ModContent.furnaceMelts(material)) {
                continue;
            }
            for (Form form : new Form[] {Form.CRUSHED, Form.PURIFIED, Form.DUST}) {
                if (material.forms.contains(form)) {
                    list.add(new Smelt(material.name + "_ingot_from_" + form.name().toLowerCase(java.util.Locale.ROOT),
                            List.of(material.id(form).toString()), ingot.toString(), 0.3F, true));
                }
            }
        }
        return list;
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        Path root = output.getOutputFolder(PackOutput.Target.DATA_PACK).resolve(Ohmworks.MOD_ID).resolve("recipes");
        List<CompletableFuture<?>> writes = new ArrayList<>();
        for (Smelt s : recipes()) {
            writes.add(DataProvider.saveStable(cache, json("minecraft:smelting", s, 200), root.resolve("smelting/" + s.name + ".json")));
            if (s.blast) {
                writes.add(DataProvider.saveStable(cache, json("minecraft:blasting", s, 100), root.resolve("blasting/" + s.name + ".json")));
            }
        }
        return CompletableFuture.allOf(writes.toArray(CompletableFuture[]::new));
    }

    private static JsonObject json(String type, Smelt s, int time) {
        JsonObject o = new JsonObject();
        o.addProperty("type", type);
        if (s.inputs.size() == 1) {
            JsonObject in = new JsonObject();
            in.addProperty("item", s.inputs.get(0));
            o.add("ingredient", in);
        } else {
            JsonArray in = new JsonArray();
            for (String id : s.inputs) {
                JsonObject one = new JsonObject();
                one.addProperty("item", id);
                in.add(one);
            }
            o.add("ingredient", in);
        }
        o.addProperty("result", s.result);
        o.addProperty("experience", s.xp);
        o.addProperty("cookingtime", time);
        return o;
    }

    @Override
    public String getName() {
        return "Ohmworks furnace recipes";
    }
}
