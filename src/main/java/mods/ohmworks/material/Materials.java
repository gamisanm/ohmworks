package mods.ohmworks.material;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.oredict.OreDictionary;

/**
 * All materials, read from assets/ohmworks/materials.json. tools/gen_assets.py reads the same file for textures,
 * models, names and recipes, so a new material needs only an entry there.
 */
public final class Materials {

    private static final String FILE = "/assets/ohmworks/materials.json";
    private static final Map<String, Material> ALL = load();

    private Materials() {}

    private static Map<String, Material> load() {
        Map<String, Material> materials = new LinkedHashMap<>();
        try (InputStream in = Materials.class.getResourceAsStream(FILE)) {
            JsonObject root = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (JsonElement element : root.getAsJsonArray("materials")) {
                JsonObject entry = element.getAsJsonObject();
                String name = entry.get("name").getAsString();
                Set<Form> forms = EnumSet.noneOf(Form.class);
                for (JsonElement form : array(entry, "forms")) {
                    forms.add(Form.byKey(form.getAsString()));
                }
                Map<Form, String> vanilla = new EnumMap<>(Form.class);
                if (entry.has("vanilla")) {
                    for (Map.Entry<String, JsonElement> form : entry.getAsJsonObject("vanilla").entrySet()) {
                        vanilla.put(Form.byKey(form.getKey()), form.getValue().getAsString());
                    }
                }
                int color = Integer.parseInt(entry.get("color").getAsString().substring(1), 16);
                int melting = entry.has("melting") ? entry.get("melting").getAsInt() : 0;
                materials.put(name, new Material(name, color, melting, forms, vanilla));
            }
        } catch (Exception e) {
            throw new IllegalStateException("Could not read " + FILE, e);
        }
        return Collections.unmodifiableMap(materials);
    }

    private static JsonArray array(JsonObject entry, String key) {
        return entry.has(key) ? entry.getAsJsonArray(key) : new JsonArray();
    }

    public static Collection<Material> all() {
        return ALL.values();
    }

    @Nullable
    public static Material get(String name) {
        return ALL.get(name);
    }

    public static Material require(String name) {
        Material material = ALL.get(name);
        if (material == null) {
            throw new IllegalArgumentException("Unknown material " + name);
        }
        return material;
    }

    public static ItemStack stack(String material, Form form, int count) {
        return require(material).stack(form, count);
    }

    /** Adds the game's own items of each material to the ore dictionary, where Forge has not already. */
    public static void registerVanillaOres() {
        for (Material material : ALL.values()) {
            material.vanilla.forEach((form, id) -> {
                String oreName = material.oreName(form);
                Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
                if (item == null) {
                    Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id));
                    item = block == null ? null : Item.getItemFromBlock(block);
                }
                if (item != null && OreDictionary.getOres(oreName, false).isEmpty()) {
                    OreDictionary.registerOre(oreName, new ItemStack(item));
                }
            });
        }
    }
}
