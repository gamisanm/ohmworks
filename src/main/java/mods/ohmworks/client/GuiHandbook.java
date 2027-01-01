package mods.ohmworks.client;

import mods.ohmworks.Ohmworks;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import mods.ohmworks.ModContent;
import mods.ohmworks.energy.PowerClass;
import mods.ohmworks.recipe.Recipe;
import mods.ohmworks.recipe.RecipeMap;
import mods.ohmworks.tile.Part;
import mods.ohmworks.tile.Pattern;
import mods.ohmworks.tile.TileEnergy;
import mods.ohmworks.tile.TileSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.registries.ForgeRegistries;
import mods.ohmworks.gui.LegacyFont;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.crafting.IShapedRecipe;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;

/**
 * The engineer's handbook, in three tabs with a search over all of them:
 * <ul>
 * <li>chapters: the eras, written in assets/ohmworks/handbook/&lt;language&gt;.json;</li>
 * <li>machines: a page for each, built here from the game itself: its parts and class, its crafting recipe, its
 * multiblock layer by layer with the blocks it takes, and some of its recipes;</li>
 * <li>chains: processing chains, each step drawn from the recipe it names, so a changed recipe shows as changed.</li>
 * </ul>
 * An item that has a page opens it on a click; "back" returns.
 */
public class GuiHandbook extends Screen {

    private static final int W = 360, H = 224, LIST = 112, LINE = 10, ROW = 18, HEADER = 12, LIST_TOP = 40;
    private static final int PAPER = 0xFFEFE6CF, EDGE = 0xFF4B3A26, INK = 0xFF3A2E20, HEAD = 0xFF8A3B12, SIDE = 0xFFE2D5B5;
    private static final int MUTED = 0xFF6E5E48, SLOT = 0xFFD9CCAD;
    private static final int CELL = 12, CONTENT_TOP = 25, CONTENT_BOTTOM = 20;
    public static final int CHAPTERS = 0, MACHINES = 1, CHAINS = 2, GUIDES = 3, TOPICS = 4;
    /** The tabs as they stand left to right. */
    private static final int[] TAB_ORDER = {CHAPTERS, GUIDES, TOPICS, MACHINES, CHAINS};

    // Remembered between openings
    private static int tab;
    private static String current = "chapter:0";
    private static int page, scroll;
    private static String query = "";
    private static final Deque<String> HISTORY = new ArrayDeque<>();

    private final List<Entry> entries = new ArrayList<>();
    private final Map<String, Entry> byKey = new HashMap<>();
    private final Map<Item, Entry> machineByItem = new HashMap<>();
    private List<List<El>> pages = new ArrayList<>();
    private final List<Hit> hits = new ArrayList<>();
    private EditBox search;
    /** Valid while a frame is drawn. */
    private GuiGraphics g;
    private LegacyFont fontRenderer;
    private int left, top, mouseX, mouseY;
    private boolean failed;
    private int ticks;

    /** A page of the book. */
    private static final class Entry {
        String key, title, group, machine;
        int tab;
        ItemStack icon = ItemStack.EMPTY;
        final List<ItemStack> items = new ArrayList<>();
        final List<String> text = new ArrayList<>();
        final List<String[]> steps = new ArrayList<>(); // step, note
        final List<String[]> checks = new ArrayList<>(); // a guide's steps: advancement, icon, title, text
        String haystack = "";
    }

    /** Something under the mouse: a tooltip, and what a click does. */
    private static final class Hit {
        final int x, y, w, h;
        final List<String> tooltip;
        final Runnable click;

        Hit(int x, int y, int w, int h, List<String> tooltip, Runnable click) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.tooltip = tooltip;
            this.click = click;
        }

        boolean over(int mx, int my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new GuiHandbook());
    }

    public GuiHandbook() {
        super(Component.translatable("item.ohmworks.handbook"));
        minecraft = Minecraft.getInstance();
        font = minecraft.font;
        fontRenderer = new LegacyFont(font);
        String lang = Minecraft.getInstance().getLanguageManager().getSelected().toLowerCase(Locale.ROOT);
        if (!load(lang)) {
            load("en_us");
        }
    }

    // ------------------------------------------------------------------ loading

    private boolean load(String lang) {
        try (Reader reader = new InputStreamReader(Minecraft.getInstance().getResourceManager()
                .getResource(new ResourceLocation(Ohmworks.MOD_ID, "handbook/" + lang + ".json")).orElseThrow().open(), StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            entries.clear();
            int index = 0;
            for (JsonElement e : root.getAsJsonArray("chapters")) {
                JsonObject o = e.getAsJsonObject();
                Entry c = new Entry();
                c.key = "chapter:" + index++;
                c.tab = CHAPTERS;
                c.title = o.get("title").getAsString();
                c.icon = stack(o.get("icon").getAsString());
                for (JsonElement item : o.getAsJsonArray("items")) {
                    ItemStack s = stack(item.getAsString());
                    if (!s.isEmpty()) {
                        c.items.add(s);
                    }
                }
                for (JsonElement line : o.getAsJsonArray("text")) {
                    c.text.add(line.getAsString());
                }
                add(c);
            }
            if (root.has("machines")) {
                for (JsonElement g : root.getAsJsonArray("machines")) {
                    JsonObject group = g.getAsJsonObject();
                    for (JsonElement m : group.getAsJsonArray("machines")) {
                        String name = m.getAsString();
                        Block block = block(name);
                        if (block == null) {
                            continue;
                        }
                        Entry e = new Entry();
                        e.key = "machine:" + name;
                        e.tab = MACHINES;
                        e.machine = name;
                        e.group = group.get("title").getAsString();
                        e.icon = new ItemStack(block);
                        e.title = e.icon.getHoverName().getString();
                        e.text.add(I18n.get("block." + Ohmworks.MOD_ID + "." + name + ".desc"));
                        add(e);
                        machineByItem.put(e.icon.getItem(), e);
                    }
                }
            }
            if (root.has("chains")) {
                for (JsonElement c : root.getAsJsonArray("chains")) {
                    JsonObject o = c.getAsJsonObject();
                    Entry e = new Entry();
                    e.key = "chain:" + o.get("id").getAsString();
                    e.tab = CHAINS;
                    e.title = o.get("title").getAsString();
                    e.icon = stack(o.get("icon").getAsString());
                    for (JsonElement line : o.getAsJsonArray("text")) {
                        e.text.add(line.getAsString());
                    }
                    for (JsonElement s : o.getAsJsonArray("steps")) {
                        JsonObject step = s.getAsJsonObject();
                        e.steps.add(new String[] {step.get("step").getAsString(), step.get("note").getAsString()});
                        e.text.add(step.get("note").getAsString());
                    }
                    add(e);
                }
            }
            if (root.has("guides")) {
                for (JsonElement gd : root.getAsJsonArray("guides")) {
                    JsonObject o = gd.getAsJsonObject();
                    Entry e = new Entry();
                    e.key = "guide:" + o.get("id").getAsString();
                    e.tab = GUIDES;
                    e.title = o.get("title").getAsString();
                    e.icon = stack(o.get("icon").getAsString());
                    for (JsonElement line : o.getAsJsonArray("text")) {
                        e.text.add(line.getAsString());
                    }
                    for (JsonElement s : o.getAsJsonArray("steps")) {
                        JsonObject step = s.getAsJsonObject();
                        e.checks.add(new String[] {step.get("check").getAsString(), step.get("icon").getAsString(),
                                step.get("title").getAsString(), step.get("text").getAsString()});
                    }
                    add(e);
                }
            }
            if (root.has("topics")) {
                for (JsonElement tp : root.getAsJsonArray("topics")) {
                    JsonObject o = tp.getAsJsonObject();
                    Entry e = new Entry();
                    e.key = "topic:" + o.get("id").getAsString();
                    e.tab = TOPICS;
                    e.group = o.get("group").getAsString();
                    e.title = o.get("title").getAsString();
                    e.icon = stack(o.get("icon").getAsString());
                    for (JsonElement line : o.getAsJsonArray("text")) {
                        e.text.add(line.getAsString());
                    }
                    add(e);
                }
            }
            for (Entry e : entries) {
                StringBuilder all = new StringBuilder(e.title);
                if (e.group != null) {
                    all.append(' ').append(e.group);
                }
                for (String line : e.text) {
                    all.append(' ').append(line);
                }
                for (String[] c : e.checks) {
                    all.append(' ').append(c[2]).append(' ').append(c[3]);
                }
                for (ItemStack s : e.items) {
                    all.append(' ').append(s.getHoverName().getString());
                }
                e.haystack = all.toString().toLowerCase(Locale.ROOT);
            }
            return !entries.isEmpty();
        } catch (Exception ex) {
            return false;
        }
    }

    private void add(Entry e) {
        entries.add(e);
        byKey.put(e.key, e);
    }

    private static ItemStack stack(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        Item item = key == null || !ForgeRegistries.ITEMS.containsKey(key) ? null : ForgeRegistries.ITEMS.getValue(key);
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    /** One of our blocks by its name, or null. */
    @javax.annotation.Nullable
    private static Block block(String name) {
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(Ohmworks.MOD_ID, name));
        return block == null || block == Blocks.AIR ? null : block;
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void init() {
        fontRenderer = new LegacyFont(font);
        left = (width - W) / 2;
        top = (height - H) / 2;
        search = new EditBox(font, left + 5, top + 5, LIST - 10, 12, Component.translatable("gui.ohmworks.handbook.search"));
        search.setMaxLength(40);
        search.setValue(query);
        search.setBordered(true);
        if (!byKey.containsKey(current)) {
            current = entries.isEmpty() ? "" : entries.get(0).key;
        }
        paginate();
        reveal();
    }

    private int pageWidth() {
        return W - LIST - 16;
    }

    /** Builds the current entry and cuts it into pages that fit. */
    private void paginate() {
        pages = new ArrayList<>();
        Entry e = byKey.get(current);
        List<El> elements = e == null ? Collections.emptyList() : build(e);
        int room = H - CONTENT_TOP - CONTENT_BOTTOM;
        List<El> page = new ArrayList<>();
        int used = 0;
        for (int i = 0; i < elements.size(); i++) {
            El el = elements.get(i);
            // a heading stays with what follows it
            int need = el.h + (el instanceof Text && ((Text) el).color == HEAD && i + 1 < elements.size() ? elements.get(i + 1).h : 0);
            if (used + need > room && !page.isEmpty()) {
                pages.add(page);
                page = new ArrayList<>();
                used = 0;
            }
            if (page.isEmpty() && el instanceof Gap) {
                continue; // no gap at the top of a page
            }
            page.add(el);
            used += el.h;
        }
        pages.add(page);
        GuiHandbook.page = Math.max(0, Math.min(GuiHandbook.page, pages.size() - 1));
    }

    private List<El> build(Entry e) {
        List<El> out = new ArrayList<>();
        switch (e.tab) {
            case MACHINES:
                buildMachine(e, out);
                break;
            case CHAINS:
                buildChain(e, out);
                break;
            case GUIDES:
                buildGuide(e, out);
                break;
            case TOPICS:
                paragraphs(e.text, out);
                break;
            default:
                buildChapter(e, out);
        }
        return out;
    }

    private void buildChapter(Entry e, List<El> out) {
        List<Slot> slots = new ArrayList<>();
        for (ItemStack s : e.items) {
            slots.add(Slot.of(s));
        }
        items(slots, out);
        paragraphs(e.text, out);
    }

    private void buildChain(Entry e, List<El> out) {
        paragraphs(e.text.subList(0, e.text.size() - e.steps.size()), out);
        for (String[] step : e.steps) {
            out.add(new Gap());
            Step s = step(step[0]);
            if (s == null) {
                out.add(new Text("\u00a7o" + I18n.get("gui.ohmworks.handbook.step_missing") + " " + step[0], MUTED));
            } else {
                out.add(s);
                if (s.rate != null) {
                    out.add(new Text(s.rate, MUTED));
                }
            }
            for (String line : fontRenderer.listFormattedStringToWidth(step[1], pageWidth())) {
                out.add(new Text(line, INK));
            }
        }
    }

    /** A guide: what it is for, how far along, then each step with its tick, the next one marked. */
    private void buildGuide(Entry e, List<El> out) {
        paragraphs(e.text, out);
        int done = 0;
        boolean[] ok = new boolean[e.checks.size()];
        for (int i = 0; i < ok.length; i++) {
            ResourceLocation id = ResourceLocation.tryParse(e.checks.get(i)[0]);
            ok[i] = id != null && GuideProgress.done(id);
            done += ok[i] ? 1 : 0;
        }
        out.add(new Gap());
        out.add(new Text(done == ok.length ? I18n.get("gui.ohmworks.handbook.guide_complete")
                : I18n.get("gui.ohmworks.handbook.guide_done", done, ok.length), MUTED));
        boolean next = false;
        for (int i = 0; i < ok.length; i++) {
            String[] c = e.checks.get(i);
            boolean first = !ok[i] && !next;
            next |= first;
            out.add(new Gap());
            out.add(new Check(stack(c[1]), c[2], ok[i], first));
            for (String line : fontRenderer.listFormattedStringToWidth(c[3], pageWidth() - Check.INDENT)) {
                out.add(new Indented(line, ok[i] ? MUTED : INK, Check.INDENT));
            }
        }
    }

    private void buildMachine(Entry e, List<El> out) {
        Block block = block(e.machine);
        BlockEntity te = null;
        try {
            te = block instanceof EntityBlock entity ? entity.newBlockEntity(BlockPos.ZERO, block.defaultBlockState()) : null;
        } catch (RuntimeException ignored) {
            // a machine that cannot be made without a level gets a page without its facts
        }
        RecipeMap map = RecipeMap.ALL.get(e.machine);
        out.add(new Text(I18n.get("gui.ohmworks.handbook.era", e.group), MUTED));
        if (te instanceof TileEnergy) {
            TileEnergy tile = (TileEnergy) te;
            String power = null;
            if (tile instanceof TileSource) {
                try {
                    power = I18n.get("gui.ohmworks.handbook.class_out", ((TileSource) tile).outputClass().name());
                } catch (RuntimeException ignored) {
                    // sends at the class of its circuit
                }
            } else if (map != null && map.unit != RecipeMap.Unit.EU) {
                power = I18n.get("gui.ohmworks.handbook.runs_on",
                        I18n.get(map.unit == RecipeMap.Unit.RU ? "gui.ohmworks.handbook.unit_ru" : "gui.ohmworks.handbook.unit_heat"));
            } else if (tile.usesEu() && tile.frame != null) {
                power = I18n.get("gui.ohmworks.handbook.class_hatch");
            } else if (tile.usesEu()) {
                power = I18n.get("gui.ohmworks.handbook.class", tile.baseClass().name());
            }
            if (power != null) {
                out.add(new Text(power, MUTED));
            }
            List<String> parts = new ArrayList<>();
            for (Part part : tile.parts()) {
                parts.add(I18n.get(part.translationKey()));
            }
            if (!parts.isEmpty()) {
                for (String line : fontRenderer.listFormattedStringToWidth(
                        I18n.get("gui.ohmworks.handbook.parts", String.join(", ", parts)), pageWidth())) {
                    out.add(new Text(line, MUTED));
                }
            }
        }
        out.add(new Gap());
        paragraphs(Collections.singletonList(e.text.get(0)), out);
        // How to make it
        ItemStack stack = e.icon;
        out.add(new Gap());
        CraftingRecipe craft = craftingRecipe(stack);
        if (craft != null) {
            out.add(heading(I18n.get("gui.ohmworks.handbook.craft")));
            out.add(new Craft(craft));
        } else {
            Step made = madeIn(stack);
            if (made != null) {
                made.made = true;
                out.add(heading(I18n.get("gui.ohmworks.handbook.made_in")));
                out.add(made);
            } else {
                out.add(new Text(I18n.get("gui.ohmworks.handbook.no_craft"), MUTED));
            }
        }
        // The multiblock, layer by layer
        if (te instanceof TileEnergy && ((TileEnergy) te).frame != null) {
            Pattern pattern = ((TileEnergy) te).frame.pattern;
            out.add(new Gap());
            for (String line : fontRenderer.listFormattedStringToWidth("\u00a7l" + I18n.get("gui.ohmworks.handbook.layers"), pageWidth())) {
                out.add(new Text(line, HEAD));
            }
            for (int l = 0; l < pattern.height(); l++) {
                out.add(new Layer(pattern, block, l));
            }
            out.add(new Gap());
            out.add(heading(I18n.get("gui.ohmworks.handbook.blocks")));
            items(blocksOf(pattern, block), out);
            for (String line : fontRenderer.listFormattedStringToWidth(I18n.get("gui.ohmworks.handbook.hatch_note"), pageWidth())) {
                out.add(new Text(line, MUTED));
            }
        }
        // What it makes
        if (map != null && map.size() > 0) {
            out.add(new Gap());
            out.add(heading(I18n.get("gui.ohmworks.handbook.recipes", map.size())));
            int shown = 0;
            for (Recipe r : map.list()) {
                if (shown++ == 3) {
                    break;
                }
                Step s = step(map, r);
                out.add(s);
                out.add(new Text(s.rate, MUTED));
            }
            if (net.minecraftforge.fml.ModList.get().isLoaded("jei")) {
                out.add(new Text(I18n.get("gui.ohmworks.handbook.more_jei"), MUTED));
            }
        }
    }

    /** Every block a structure takes, with how many. */
    public static List<Slot> blocksOf(Pattern pattern, Block controller) {
        List<Slot> slots = new ArrayList<>();
        slots.add(Slot.of(new ItemStack(controller)));
        int casings = pattern.count(Pattern.CASING) + pattern.count(Pattern.CASING_ONLY);
        if (casings > 0) {
            slots.add(Slot.of(new ItemStack(pattern.casing, casings)));
        }
        int chimneys = pattern.count(Pattern.CHIMNEY);
        if (chimneys > 0) {
            slots.add(Slot.of(new ItemStack(ModContent.CHIMNEY, chimneys)));
        }
        for (Map.Entry<Character, Block> extra : pattern.extras.entrySet()) {
            slots.add(Slot.of(new ItemStack(extra.getValue(), pattern.count(extra.getKey()))));
        }
        return slots;
    }

    private void items(List<Slot> slots, List<El> out) {
        int perRow = pageWidth() / 18;
        for (int i = 0; i < slots.size(); i += perRow) {
            out.add(new Items(slots.subList(i, Math.min(slots.size(), i + perRow))));
        }
    }

    private Text heading(String text) {
        return new Text("\u00a7l" + text, HEAD);
    }

    /** Paragraphs wrapped to the page: "# " starts a heading; a gap between paragraphs, none inside a list. */
    private void paragraphs(List<String> text, List<El> out) {
        String previous = null;
        for (String paragraph : text) {
            boolean step = paragraph.matches("\\d+\\..*");
            boolean afterHeading = previous != null && previous.startsWith("# ");
            boolean listGoesOn = step && previous != null && previous.matches("\\d+\\..*");
            if (previous != null && !afterHeading && !listGoesOn) {
                out.add(new Gap());
            }
            previous = paragraph;
            if (paragraph.startsWith("@flow ")) {
                out.add(new Flow(paragraph.substring(6)));
            } else if (paragraph.startsWith("@calc ")) {
                out.add(new Calc(paragraph.substring(6).trim()));
            } else if (paragraph.startsWith("# ")) {
                for (String line : fontRenderer.listFormattedStringToWidth("\u00a7l" + paragraph.substring(2), pageWidth())) {
                    out.add(new Text("\u00a7l" + line.replace("\u00a7l", ""), HEAD));
                }
            } else {
                for (String line : fontRenderer.listFormattedStringToWidth(paragraph, pageWidth())) {
                    out.add(new Text(line, INK));
                }
            }
        }
    }

    // ------------------------------------------------------------------ recipes

    @javax.annotation.Nullable
    private static CraftingRecipe craftingRecipe(ItemStack stack) {
        net.minecraft.client.multiplayer.ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return null;
        }
        for (CraftingRecipe recipe : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            ItemStack out = recipe.getResultItem(level.registryAccess());
            if (!out.isEmpty() && out.getItem() == stack.getItem()) {
                return recipe;
            }
        }
        return null;
    }

    /** The first machine recipe that makes this item. */
    @javax.annotation.Nullable
    private Step madeIn(ItemStack stack) {
        for (RecipeMap map : RecipeMap.ALL.values()) {
            for (Recipe r : map.list()) {
                for (Recipe.Output o : r.outputs) {
                    if (o.stack.getItem() == stack.getItem()) {
                        return step(map, r);
                    }
                }
            }
        }
        return null;
    }

    /** A chain step from its description; null if the recipe it names is gone. */
    @javax.annotation.Nullable
    Step step(String spec) {
        int colon = spec.indexOf(':');
        String kind = spec.substring(0, colon), rest = spec.substring(colon + 1);
        switch (kind) {
            case "map": {
                String[] parts = rest.split("/", 2);
                RecipeMap map = RecipeMap.ALL.get(parts[0]);
                if (map == null) {
                    return null;
                }
                for (Recipe r : map.list()) {
                    if (r.id.equals(parts[1])) {
                        return step(map, r);
                    }
                }
                return null;
            }
            case "smelt": {
                List<ItemStack> inputs = rest.startsWith("#") ? java.util.Arrays.asList(Ingredient.of(net.minecraft.tags.ItemTags.create(
                        new ResourceLocation(rest.substring(1)))).getItems()) : Collections.singletonList(stack(rest));
                net.minecraft.client.multiplayer.ClientLevel level = Minecraft.getInstance().level;
                if (inputs.isEmpty() || inputs.get(0).isEmpty() || level == null) {
                    return null;
                }
                ItemStack result = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SimpleContainer(inputs.get(0)), level)
                        .map(r -> r.getResultItem(level.registryAccess())).orElse(ItemStack.EMPTY);
                if (result.isEmpty()) {
                    return null;
                }
                return new Step(Collections.singletonList(Slot.of(inputs.toArray(new ItemStack[0]), 1)),
                        new ItemStack(ModContent.ELECTRIC_FURNACE), Collections.singletonList(Slot.of(result.copy())), null);
            }
            case "source":
            case "use": {
                String[] parts = rest.split(":", 2);
                Block machine = block(parts[0]);
                Slot what = parts[1].startsWith("fluid:") ? Slot.fluid(fluidStack(parts[1].substring(6), 1000))
                        : Slot.of(stack(parts[1]));
                if (machine == null || what == null) {
                    return null;
                }
                List<Slot> none = Collections.emptyList();
                List<Slot> one = Collections.singletonList(what);
                return kind.equals("source") ? new Step(none, new ItemStack(machine), one, null)
                        : new Step(one, new ItemStack(machine), none, null);
            }
            default:
                return null;
        }
    }

    @javax.annotation.Nullable
    private static FluidStack fluidStack(String id, int amount) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null || !ForgeRegistries.FLUIDS.containsKey(key)) {
            return null;
        }
        return new FluidStack(ForgeRegistries.FLUIDS.getValue(key), amount);
    }

    private Step step(RecipeMap map, Recipe r) {
        List<Slot> in = new ArrayList<>(), out = new ArrayList<>();
        for (Recipe.Input i : r.inputs) {
            in.add(Slot.of(i.ingredient, i.count));
        }
        for (FluidStack f : r.fluidInputs) {
            in.add(Slot.fluid(f));
        }
        if (r.circuit > 0) {
            ItemStack c = map.circuitItem(r.circuit);
            if (!c.isEmpty()) {
                in.add(Slot.of(c));
            }
        }
        for (Recipe.Output o : r.outputs) {
            Slot s = Slot.of(o.stack.copy());
            s.chance = o.chance;
            out.add(s);
        }
        for (FluidStack f : r.fluidOutputs) {
            out.add(Slot.fluid(f));
        }
        Block machine = block(map.name);
        String seconds = r.ticks % 20 == 0 ? String.valueOf(r.ticks / 20) : String.format(Locale.ROOT, "%.1f", r.ticks / 20F);
        String rate = I18n.get("gui.ohmworks.handbook.rate", map.unit.shown(r.eut), I18n.get(map.unit.key()), seconds);
        return new Step(in, machine == null ? ItemStack.EMPTY : new ItemStack(machine), out, rate);
    }

    // ------------------------------------------------------------------ elements

    /** An ingredient or a product: items (shown in turn), or a fluid. */
    public static final class Slot {
        ItemStack[] stacks = new ItemStack[0];
        FluidStack fluid;
        float chance = 1;

        static Slot of(ItemStack stack) {
            Slot s = new Slot();
            s.stacks = new ItemStack[] {stack};
            return s;
        }

        static Slot of(ItemStack[] stacks, int count) {
            Slot s = new Slot();
            s.stacks = new ItemStack[stacks.length];
            for (int i = 0; i < stacks.length; i++) {
                ItemStack c = stacks[i].copy();
                c.setCount(count);
                s.stacks[i] = c;
            }
            return s;
        }

        static Slot of(Ingredient ingredient, int count) {
            return of(ingredient.getItems(), count);
        }

        @javax.annotation.Nullable
        static Slot fluid(@javax.annotation.Nullable FluidStack fluid) {
            if (fluid == null) {
                return null;
            }
            Slot s = new Slot();
            s.fluid = fluid;
            return s;
        }

        ItemStack shown() {
            if (stacks.length == 0) {
                return ItemStack.EMPTY;
            }
            return stacks[(int) (System.currentTimeMillis() / 1000 % stacks.length)];
        }
    }

    private abstract class El {
        int h;

        abstract void draw(int x, int y, int mx, int my);
    }

    private final class Gap extends El {
        Gap() {
            h = 5;
        }

        @Override
        void draw(int x, int y, int mx, int my) {
        }
    }

    private final class Text extends El {
        final String line;
        final int color;

        Text(String line, int color) {
            this.line = line;
            this.color = color;
            h = LINE;
        }

        @Override
        void draw(int x, int y, int mx, int my) {
            fontRenderer.drawString(line, x, y, color);
        }
    }

    /** A step of a guide: a box, ticked when done, its icon and title; the next step to do is marked. */
    private final class Check extends El {
        static final int INDENT = 30;
        final ItemStack icon;
        final String title;
        final boolean done, next;

        Check(ItemStack icon, String title, boolean done, boolean next) {
            this.icon = icon;
            this.title = title;
            this.done = done;
            this.next = next;
            h = 18;
        }

        @Override
        void draw(int x, int y, int mx, int my) {
            drawRect(x, y + 4, x + 10, y + 14, EDGE);
            drawRect(x + 1, y + 5, x + 9, y + 13, done ? 0xFF6FA35A : PAPER);
            if (done) {
                fontRenderer.drawString("\u2714", x + 1, y + 5, 0xFFFFFFFF);
            }
            item(icon, x + 12, y + 1);
            String t = (next ? "\u00a7l" : "") + title;
            if (next) {
                String mark = I18n.get("gui.ohmworks.handbook.guide_next") + " ";
                fontRenderer.drawString(mark, x + INDENT, y + 5, HEAD);
                fontRenderer.drawString(t, x + INDENT + fontRenderer.getStringWidth(mark), y + 5, HEAD);
            } else {
                fontRenderer.drawString(t, x + INDENT, y + 5, done ? MUTED : INK);
            }
        }
    }

    /**
     * A small diagram: "@flow a > b > c", items in a row with arrows between, each with its tooltip and page. An id
     * may carry a label after a "|": "ohmworks:copper_cable|32".
     */
    private final class Flow extends El {
        static final int STEP = 30;
        final List<ItemStack> stacks = new ArrayList<>();
        final List<String> labels = new ArrayList<>();

        Flow(String spec) {
            h = 24;
            for (String part : spec.split(">")) {
                String[] p = part.trim().split("\\|", 2);
                ItemStack s = stack(p[0].trim());
                stacks.add(s);
                labels.add(p.length > 1 ? p[1].trim() : "");
                if (p.length > 1) {
                    h = 30;
                }
            }
        }

        boolean valid() {
            for (ItemStack s : stacks) {
                if (s.isEmpty()) {
                    return false;
                }
            }
            return stacks.size() >= 2 && stacks.size() * STEP - 8 <= pageWidth();
        }

        @Override
        void draw(int x, int y, int mx, int my) {
            for (int i = 0; i < stacks.size(); i++) {
                int sx = x + i * STEP;
                slotBack(sx, y + 2);
                item(stacks.get(i), sx, y + 2);
                hit(stacks.get(i), sx, y + 2);
                String label = labels.get(i);
                if (!label.isEmpty()) {
                    fontRenderer.drawString(label, sx + 8 - fontRenderer.getStringWidth(label) / 2, y + 21, MUTED);
                }
                if (i + 1 < stacks.size()) {
                    fontRenderer.drawString("\u2192", sx + 20, y + 6, HEAD);
                }
            }
        }
    }

    // ------------------------------------------------------------------ calculators

    /** What the calculators are set to, kept while the game runs. */
    private static int calcMachine, calcCount = 4, calcGenerator, calcWay, calcLength = 100, calcSent = 256,
            calcSource, calcSources = 1;

    /** Generators for the power calculator, with what each gives at full, in EU/t. */
    private static final String[] GENERATORS = {"generator", "dynamo", "geothermal_generator", "fuel_cell", "diesel_generator",
            "large_generator", "petrol_generator", "gas_turbine", "steam_turbine"};
    private static final int[] GENERATOR_EU = {10, 10, 20, 30, 96, 100, 128,
            mods.ohmworks.tile.TileTurbine.Gas.OUTPUT, mods.ohmworks.tile.TileTurbine.Steam.OUTPUT};
    private static final String[] CABLES = {"copper_cable", "insulated_copper_cable", "gold_cable", "insulated_gold_cable",
            "electrum_cable", "insulated_aluminium_cable", "superconducting_cable"};
    /** Steam sources: what each makes at full, in mB a tick, and whether it is superheated. */
    private static final String[] SOURCES = {"boiler", "high_pressure_boiler", "nuclear_reactor"};
    private static final int[] SOURCE_MB = {mods.ohmworks.tile.TileBoiler.STEAM, mods.ohmworks.tile.TileHpBoiler.STEAM,
            mods.ohmworks.tile.TileReactor.RODS * mods.ohmworks.tile.TileReactor.ROD_STEAM};
    /** Machines with recipes, for the power calculator: icon, the most EU/t a recipe takes, the highest tier. */
    private static List<Object[]> calcMachines;

    private static List<Object[]> calcMachines() {
        if (calcMachines == null || calcMachines.isEmpty()) {
            calcMachines = new ArrayList<>();
            for (Map.Entry<String, RecipeMap> m : RecipeMap.ALL.entrySet()) {
                Block block = block(m.getKey());
                int eut = 0, tier = 1;
                for (Recipe r : m.getValue().list()) {
                    eut = Math.max(eut, r.eut);
                    tier = Math.max(tier, r.tier);
                }
                if (block != null && eut > 0) {
                    calcMachines.add(new Object[] {new ItemStack(block), eut, tier});
                }
            }
        }
        return calcMachines;
    }

    private static ItemStack own(String name) {
        return stack(Ohmworks.MOD_ID + ":" + name);
    }

    private static int fe(long eu) {
        return (int) Math.min(Integer.MAX_VALUE, eu * mods.ohmworks.ModSettings.FE_PER_UNIT);
    }

    private static String number(long n) {
        return String.format(Locale.ROOT, "%,d", n).replace(',', ' ');
    }

    private static int wrap(int value, int size) {
        return ((value % size) + size) % size;
    }

    /** Steps a count: one, or ten with shift held. */
    private static int step(int value, int sign, int min, int max) {
        return Math.max(min, Math.min(max, value + sign * (Screen.hasShiftDown() ? 10 : 1)));
    }

    /**
     * A calculator: rows of settings, each with arrows, and the answer under them, worked out as it is drawn.
     * "power": machines, how many, a generator: how much they draw, the class, how many generators, the cable.
     * "line": a cable or a line at a class, a length, the power sent: what is lost and what arrives.
     * "steam": a steam source and how many: the steam, and what it drives.
     */
    private final class Calc extends El {
        static final int ROW = 18;
        final String kind;

        Calc(String kind) {
            this.kind = kind;
            h = "line".equals(kind) ? 3 * ROW + 4 + 3 * LINE : ("power".equals(kind) ? 3 : 2) * ROW + 4 + 4 * LINE;
        }

        boolean valid() {
            return "power".equals(kind) || "line".equals(kind) || "steam".equals(kind);
        }

        private void row(int x, int y, String label, ItemStack icon, String value, Runnable down, Runnable up) {
            fontRenderer.drawString(label, x, y + 5, MUTED);
            int vx = x + 62;
            if (!icon.isEmpty()) {
                item(icon, vx, y);
                hit(icon, vx, y);
                vx += 18;
            }
            int room = x + pageWidth() - 28 - vx;
            fontRenderer.drawString(fontRenderer.trimStringToWidth(value, room), vx, y + 5, INK);
            arrow("<", x + pageWidth() - 24, y + 5, true, mouseX, mouseY, down);
            arrow(">", x + pageWidth() - 10, y + 5, true, mouseX, mouseY, up);
        }

        private void answer(int x, int y, int line, String text, int color) {
            fontRenderer.drawString(fontRenderer.trimStringToWidth(text, pageWidth()), x, y + line * LINE, color);
        }

        @Override
        void draw(int x, int y, int mx, int my) {
            switch (kind) {
                case "power":
                    drawPower(x, y);
                    break;
                case "line":
                    drawLine(x, y);
                    break;
                case "steam":
                    drawSteam(x, y);
                    break;
                default:
            }
        }

        private void drawPower(int x, int y) {
            List<Object[]> machines = calcMachines();
            if (machines.isEmpty()) {
                return;
            }
            calcMachine = wrap(calcMachine, machines.size());
            Object[] m = machines.get(calcMachine);
            ItemStack icon = (ItemStack) m[0];
            row(x, y, I18n.get("gui.ohmworks.calc.machine"), icon, icon.getHoverName().getString(),
                    () -> calcMachine--, () -> calcMachine++);
            row(x, y + ROW, I18n.get("gui.ohmworks.calc.count"), ItemStack.EMPTY, String.valueOf(calcCount),
                    () -> calcCount = step(calcCount, -1, 1, 256), () -> calcCount = step(calcCount, 1, 1, 256));
            calcGenerator = wrap(calcGenerator, GENERATORS.length);
            ItemStack gen = own(GENERATORS[calcGenerator]);
            row(x, y + 2 * ROW, I18n.get("gui.ohmworks.calc.generator"), gen,
                    gen.getHoverName().getString() + " " + number(fe(GENERATOR_EU[calcGenerator])),
                    () -> calcGenerator--, () -> calcGenerator++);
            long eu = (long) calcCount * (Integer) m[1];
            int tier = Math.min(PowerClass.values().length, (Integer) m[2]);
            int top = y + 3 * ROW + 4;
            answer(x, top, 0, I18n.get("gui.ohmworks.calc.draws", number(fe(eu))), INK);
            answer(x, top, 1, I18n.get("gui.ohmworks.calc.needs_class", I18n.get(PowerClass.values()[tier - 1].translationKey())), INK);
            answer(x, top, 2, I18n.get("gui.ohmworks.calc.generators", number((eu + GENERATOR_EU[calcGenerator] - 1) / GENERATOR_EU[calcGenerator])), INK);
            String cable = null;
            for (String c : CABLES) {
                Block b = block(c);
                if (b instanceof mods.ohmworks.block.BlockCable bc && bc.limit >= eu) {
                    cable = new ItemStack(b).getHoverName().getString();
                    break;
                }
            }
            answer(x, top, 3, cable == null ? I18n.get("gui.ohmworks.calc.no_cable") : I18n.get("gui.ohmworks.calc.cable", cable),
                    cable == null ? 0xFFB03020 : INK);
        }

        private void drawLine(int x, int y) {
            int ways = CABLES.length + PowerClass.values().length;
            calcWay = wrap(calcWay, ways);
            boolean cable = calcWay < CABLES.length;
            PowerClass lineClass = cable ? null : PowerClass.values()[calcWay - CABLES.length];
            ItemStack icon = cable ? own(CABLES[calcWay]) : own("line_wire");
            String name = cable ? icon.getHoverName().getString()
                    : I18n.get("gui.ohmworks.calc.line_class", I18n.get(lineClass.translationKey()));
            row(x, y, I18n.get("gui.ohmworks.calc.way"), icon, name, () -> calcWay--, () -> calcWay++);
            row(x, y + ROW, I18n.get("gui.ohmworks.calc.length"), ItemStack.EMPTY, I18n.get("gui.ohmworks.calc.blocks", calcLength),
                    () -> calcLength = Math.max(1, calcLength - (Screen.hasShiftDown() ? 100 : 10)),
                    () -> calcLength = Math.min(10000, calcLength + (Screen.hasShiftDown() ? 100 : 10)));
            row(x, y + 2 * ROW, I18n.get("gui.ohmworks.calc.sent"), ItemStack.EMPTY, number(fe(calcSent)) + " FE/t",
                    () -> calcSent = Math.max(8, calcSent / 2), () -> calcSent = Math.min(1 << 20, calcSent * 2));
            int permille;
            String warning = null;
            if (cable) {
                Block b = block(CABLES[calcWay]);
                mods.ohmworks.block.BlockCable bc = b instanceof mods.ohmworks.block.BlockCable c ? c : null;
                permille = bc == null ? 0 : (int) Math.min(1000, (long) bc.loss * calcLength);
                if (bc != null && calcSent > bc.limit) {
                    warning = I18n.get("gui.ohmworks.calc.burns", number(fe(bc.limit)));
                }
            } else {
                permille = Math.min(1000, mods.ohmworks.energy.EnergyNet.lineLoss(calcLength, lineClass));
                if (calcSent > lineClass.limit) {
                    warning = I18n.get("gui.ohmworks.calc.step_up", I18n.get(lineClass.translationKey()));
                }
            }
            int top = y + 3 * ROW + 4;
            answer(x, top, 0, I18n.get("gui.ohmworks.calc.lost", String.format(Locale.ROOT, "%.1f", permille / 10.0)), INK);
            answer(x, top, 1, I18n.get("gui.ohmworks.calc.arrives", number(Math.round(fe(calcSent) * (1000 - permille) / 1000.0))), INK);
            answer(x, top, 2, warning == null ? I18n.get("gui.ohmworks.calc.carries") : warning, warning == null ? 0xFF3F7F2F : 0xFFB03020);
        }

        private void drawSteam(int x, int y) {
            calcSource = wrap(calcSource, SOURCES.length);
            ItemStack icon = own(SOURCES[calcSource]);
            row(x, y, I18n.get("gui.ohmworks.calc.source"), icon, icon.getHoverName().getString(),
                    () -> calcSource--, () -> calcSource++);
            row(x, y + ROW, I18n.get("gui.ohmworks.calc.count"), ItemStack.EMPTY, String.valueOf(calcSources),
                    () -> calcSources = step(calcSources, -1, 1, 64), () -> calcSources = step(calcSources, 1, 1, 64));
            long mb = (long) SOURCE_MB[calcSource] * calcSources;
            int top = y + 2 * ROW + 4;
            boolean superheated = calcSource > 0;
            answer(x, top, 0, I18n.get(superheated ? "gui.ohmworks.calc.superheated" : "gui.ohmworks.calc.steam", number(mb)), INK);
            if (superheated) {
                int perTurbine = mods.ohmworks.tile.TileTurbine.Steam.OUTPUT / mods.ohmworks.tile.TileTurbine.Steam.EU_PER_MB;
                answer(x, top, 1, I18n.get("gui.ohmworks.calc.turbines", String.format(Locale.ROOT, "%.1f", mb / (double) perTurbine)), INK);
                answer(x, top, 2, I18n.get("gui.ohmworks.calc.power", number(fe(mb * mods.ohmworks.tile.TileTurbine.Steam.EU_PER_MB))), INK);
                answer(x, top, 3, I18n.get("gui.ohmworks.calc.power_cooled",
                        number(fe(mb * mods.ohmworks.tile.TileTurbine.Steam.EU_PER_MB_COOLED))), MUTED);
            } else {
                int perEngine = mods.ohmworks.tile.TileSteamEngine.MAX * mods.ohmworks.tile.TileSteamEngine.STEAM_PER_RU;
                long ru = mb / mods.ohmworks.tile.TileSteamEngine.STEAM_PER_RU;
                answer(x, top, 1, I18n.get("gui.ohmworks.calc.engines", String.format(Locale.ROOT, "%.1f", mb / (double) perEngine)), INK);
                answer(x, top, 2, I18n.get("gui.ohmworks.calc.rotation", number(ru)), INK);
                answer(x, top, 3, I18n.get("gui.ohmworks.calc.dynamos", number(fe(ru / 2))), MUTED);
            }
        }
    }

    /** A line of text set in from the left. */
    private final class Indented extends El {
        final String line;
        final int color, indent;

        Indented(String line, int color, int indent) {
            this.line = line;
            this.color = color;
            this.indent = indent;
            h = LINE;
        }

        @Override
        void draw(int x, int y, int mx, int my) {
            fontRenderer.drawString(line, x + indent, y, color);
        }
    }

    private final class Items extends El {
        final List<Slot> slots;

        Items(List<Slot> slots) {
            this.slots = slots;
            h = 20;
        }

        @Override
        void draw(int x, int y, int mx, int my) {
            for (int i = 0; i < slots.size(); i++) {
                slot(slots.get(i), x + i * 18, y + 1);
            }
        }
    }

    private final class Craft extends El {
        final Slot[] grid = new Slot[9];
        final Slot result;

        Craft(CraftingRecipe recipe) {
            h = 58;
            int width = recipe instanceof IShapedRecipe ? ((IShapedRecipe) recipe).getRecipeWidth() : 3;
            List<Ingredient> ingredients = recipe.getIngredients();
            for (int i = 0; i < ingredients.size() && i < 9; i++) {
                int row = i / width, column = i % width;
                Ingredient ing = ingredients.get(i);
                if (!ing.isEmpty() && ing.getItems().length > 0) {
                    grid[row * 3 + column] = Slot.of(ing, 1);
                }
            }
            result = Slot.of(recipe.getResultItem(Minecraft.getInstance().level.registryAccess()).copy());
        }

        @Override
        void draw(int x, int y, int mx, int my) {
            for (int i = 0; i < 9; i++) {
                int sx = x + (i % 3) * 18, sy = y + 2 + (i / 3) * 18;
                if (grid[i] != null) {
                    slot(grid[i], sx, sy);
                } else {
                    slotBack(sx, sy);
                }
            }
            fontRenderer.drawString("\u2192", x + 60, y + 22, INK);
            slot(result, x + 74, y + 20);
        }
    }

    private final class Step extends El {
        final List<Slot> in, out;
        final ItemStack machine;
        final String rate;
        boolean made;

        Step(List<Slot> in, ItemStack machine, List<Slot> out, String rate) {
            this.in = in;
            this.machine = machine;
            this.out = out;
            this.rate = rate;
            h = 20;
        }

        @Override
        void draw(int x, int y, int mx, int my) {
            int cx = x;
            for (Slot s : in) {
                slot(s, cx, y + 1);
                cx += 18;
            }
            if (!in.isEmpty()) {
                fontRenderer.drawString("\u2192", cx + 1, y + 5, INK);
                cx += 10;
            }
            drawRect(cx - 1, y, cx + 17, y + 18, 0xFFC9B58C);
            item(machine, cx, y + 1);
            hit(machine, cx, y + 1);
            cx += 18;
            if (!out.isEmpty()) {
                fontRenderer.drawString("\u2192", cx + 1, y + 5, INK);
                cx += 10;
            }
            for (Slot s : out) {
                slot(s, cx, y + 1);
                cx += 18;
            }
        }
    }

    private final class Layer extends El {
        final Pattern pattern;
        final Block controller;
        final int layer;
        final int rows, columns;

        Layer(Pattern pattern, Block controller, int layer) {
            this.pattern = pattern;
            this.controller = controller;
            this.layer = layer;
            int r = 0, c = 0;
            for (int l = 0; l < pattern.height(); l++) {
                r = Math.max(r, pattern.layer(l).length);
                for (String row : pattern.layer(l)) {
                    c = Math.max(c, row.length());
                }
            }
            rows = r;
            columns = c;
            h = 12 + rows * CELL + 3;
        }

        ItemStack stackFor(char kind) {
            switch (kind) {
                case Pattern.CONTROLLER:
                    return new ItemStack(controller);
                case Pattern.CASING:
                case Pattern.CASING_ONLY:
                    return new ItemStack(pattern.casing);
                case Pattern.CHIMNEY:
                    return new ItemStack(ModContent.CHIMNEY);
                default:
                    Block extra = pattern.extras.get(kind);
                    return extra == null ? ItemStack.EMPTY : new ItemStack(extra);
            }
        }

        @Override
        void draw(int x, int y, int mx, int my) {
            fontRenderer.drawString(I18n.get("gui.ohmworks.handbook.layer", layer + 1, pattern.height()), x, y + 1, MUTED);
            String[] layerRows = pattern.layer(layer);
            int gy = y + 11;
            for (int r = 0; r < layerRows.length; r++) {
                for (int c = 0; c < layerRows[r].length(); c++) {
                    char kind = layerRows[r].charAt(c);
                    if (kind == ' ') {
                        continue;
                    }
                    int cx = x + c * CELL, cy = gy + (rows - 1 - r) * CELL;
                    drawRect(cx, cy, cx + CELL, cy + CELL, 0xFF8B7B5E);
                    drawRect(cx, cy, cx + CELL - 1, cy + CELL - 1, kind == Pattern.AIR ? 0xFF6B5E48 : SLOT);
                    List<String> tip = new ArrayList<>();
                    ItemStack stack = stackFor(kind);
                    if (kind == Pattern.AIR) {
                        tip.add(I18n.get("jei.ohmworks.air_cell"));
                    } else if (!stack.isEmpty()) {
                        g.pose().pushPose();
                        g.pose().translate(cx + 1, cy + 1, 0);
                        g.pose().scale(0.625F, 0.625F, 1F);
                        item(stack, 0, 0);
                        g.pose().popPose();
                        tip.add(stack.getHoverName().getString());
                        if (kind == Pattern.CASING) {
                            tip.add("\u00a77" + I18n.get("jei.ohmworks.hatches"));
                        }
                    }
                    if (!tip.isEmpty()) {
                        hits.add(new Hit(cx, cy, CELL, CELL, tip, null));
                    }
                }
            }
            if (layer == 0) {
                fontRenderer.drawString("\u25B2 " + I18n.get("jei.ohmworks.front"), x + columns * CELL + 6, gy + rows * CELL - 9, MUTED);
            }
        }
    }

    // ------------------------------------------------------------------ drawing

    private void slotBack(int x, int y) {
        drawRect(x - 1, y - 1, x + 17, y + 17, 0xFFA89570);
        drawRect(x, y, x + 17, y + 17, 0xFFF6F0DF);
        drawRect(x, y, x + 16, y + 16, SLOT);
    }

    private void slot(Slot s, int x, int y) {
        slotBack(x, y);
        if (s.fluid != null) {
            IClientFluidTypeExtensions f = IClientFluidTypeExtensions.of(s.fluid.getFluid());
            TextureAtlasSprite sprite = minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(f.getStillTexture(s.fluid));
            int color = f.getTintColor(s.fluid);
            g.setColor((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, 1F);
            g.blit(x, y, 0, 16, 16, sprite);
            g.setColor(1F, 1F, 1F, 1F);
            small(s.fluid.getAmount() >= 1000 && s.fluid.getAmount() % 1000 == 0 ? s.fluid.getAmount() / 1000 + "B" : String.valueOf(s.fluid.getAmount()), x, y);
            List<String> tip = new ArrayList<>();
            tip.add(s.fluid.getDisplayName().getString());
            tip.add("\u00a77" + s.fluid.getAmount() + " mB");
            hits.add(new Hit(x, y, 16, 16, tip, null));
            return;
        }
        ItemStack stack = s.shown();
        item(stack, x, y);
        if (stack.isEmpty()) {
            return;
        }
        if (s.chance < 1) {
            small(Math.round(s.chance * 100) + "%", x, y);
        } else if (stack.getCount() > 1) {
            String count = String.valueOf(stack.getCount());
            g.pose().pushPose();
            g.pose().translate(0, 0, 200); // over the item
            fontRenderer.drawStringWithShadow(count, x + 17 - fontRenderer.getStringWidth(count), y + 9, 0xFFFFFF);
            g.pose().popPose();
        }
        List<String> tip = hit(stack, x, y);
        if (s.chance < 1 && tip != null) {
            tip.add("\u00a76" + I18n.get("gui.ohmworks.handbook.chance", Math.round(s.chance * 100)));
        }
    }

    /** A half-size label in the bottom right of a slot. */
    private void small(String text, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x + 16 - fontRenderer.getStringWidth(text) * 0.5F, y + 12, 200);
        g.pose().scale(0.5F, 0.5F, 1F);
        fontRenderer.drawStringWithShadow(text, 0, 0, 0xFFFFFF);
        g.pose().popPose();
    }

    /** The item's page on a click if it has one, and its tooltip, made only under the mouse. */
    @javax.annotation.Nullable
    private List<String> hit(ItemStack stack, int x, int y) {
        if (stack.isEmpty()) {
            return null;
        }
        Entry page = machineByItem.get(stack.getItem());
        List<String> tip = null;
        if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
            tip = new ArrayList<>();
            for (Component line : getTooltipFromItem(minecraft, stack)) {
                tip.add(line.getString());
            }
            if (!tip.isEmpty() && stack.getRarity().color.getChar() != 0) {
                tip.set(0, "\u00a7" + stack.getRarity().color.getChar() + tip.get(0));
            }
            if (page != null && !page.key.equals(current)) {
                tip.add("\u00a79" + I18n.get("gui.ohmworks.handbook.open"));
            }
        }
        hits.add(new Hit(x, y, 16, 16, tip, page == null || page.key.equals(current) ? null : () -> go(page.key)));
        return tip;
    }

    private void item(ItemStack stack, int x, int y) {
        if (stack.isEmpty()) {
            return;
        }
        g.renderItem(stack, x, y);
    }

    /** The rows of the list on the left: entries of the tab, with era headings for machines, or what the search found. */
    private List<Object> rows() {
        List<Object> rows = new ArrayList<>();
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (!q.isEmpty()) {
            List<Entry> found = new ArrayList<>();
            for (Entry e : entries) {
                if (e.haystack.contains(q)) {
                    found.add(e);
                }
            }
            // titles that match come first
            found.sort((a, b) -> Boolean.compare(!a.title.toLowerCase(Locale.ROOT).contains(q), !b.title.toLowerCase(Locale.ROOT).contains(q)));
            rows.add(found.isEmpty() ? I18n.get("gui.ohmworks.handbook.nothing") : I18n.get("gui.ohmworks.handbook.found", found.size()));
            rows.addAll(found);
            return rows;
        }
        String group = null;
        for (Entry e : entries) {
            if (e.tab != tab) {
                continue;
            }
            if (e.group != null && !e.group.equals(group)) {
                group = e.group;
                rows.add(group);
            }
            rows.add(e);
        }
        return rows;
    }

    /** Scrolls the list so the open page shows in it. */
    private void reveal() {
        int y = 0;
        for (Object row : rows()) {
            if (row instanceof Entry && ((Entry) row).key.equals(current)) {
                int view = H - 4 - LIST_TOP;
                if (y < scroll || y + ROW > scroll + view) {
                    scroll = Math.max(0, y - view / 3);
                }
                return;
            }
            y += row instanceof String ? HEADER : ROW;
        }
    }

    private int listHeight(List<Object> rows) {
        int h = 0;
        for (Object row : rows) {
            h += row instanceof String ? HEADER : ROW;
        }
        return h;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        g = graphics;
        fontRenderer.use(graphics);
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        hits.clear();
        renderBackground(graphics);
        drawRect(left - 2, top - 2, left + W + 2, top + H + 2, EDGE);
        drawRect(left, top, left + W, top + H, PAPER);
        drawRect(left, top, left + LIST, top + H, SIDE);
        drawRect(left + LIST, top, left + LIST + 1, top + H, EDGE);
        search.render(graphics, mouseX, mouseY, partialTicks);
        if (search.getValue().isEmpty() && !search.isFocused()) {
            fontRenderer.drawString(I18n.get("gui.ohmworks.handbook.search"), left + 9, top + 7, 0xFF8A8A8A);
        }
        // Tabs
        String[] tabKeys = {"tab_chapters", "tab_machines", "tab_chains", "tab_guides", "tab_topics"};
        ItemStack[] tabIcons = {stack(Ohmworks.MOD_ID + ":handbook"), new ItemStack(ModContent.MACHINE_CASING),
                new ItemStack(ModContent.DISTILLATION_COLUMN), new ItemStack(net.minecraft.world.item.Items.WRITABLE_BOOK), new ItemStack(ModContent.SUBSTATION)};
        int tw = (LIST - 8) / TAB_ORDER.length;
        for (int slot = 0; slot < TAB_ORDER.length; slot++) {
            int i = TAB_ORDER[slot];
            int tx = left + 4 + slot * tw, ty = top + 20;
            boolean on = query.isEmpty() && tab == i;
            drawRect(tx, ty, tx + tw - 2, ty + 18, on ? 0xFFC9B58C : 0xFFD8C9A6);
            item(tabIcons[i], tx + (tw - 2) / 2 - 8, ty + 1);
            final int which = i;
            hits.add(new Hit(tx, ty, tw - 2, 18, Collections.singletonList(I18n.get("gui.ohmworks.handbook." + tabKeys[i])), () -> {
                tab = which;
                query = "";
                search.setValue("");
                scroll = 0;
            }));
        }
        // The list
        List<Object> rows = rows();
        int listBottom = top + H - 4;
        int maxScroll = Math.max(0, listHeight(rows) - (listBottom - top - LIST_TOP));
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        int y = top + LIST_TOP - scroll;
        for (Object row : rows) {
            int h = row instanceof String ? HEADER : ROW;
            if (y + h > top + LIST_TOP - 1 && y < listBottom) {
                if (row instanceof String) {
                    if (y >= top + LIST_TOP - 2 && y + 9 <= listBottom) {
                        fontRenderer.drawString(fontRenderer.trimStringToWidth((String) row, LIST - 8), left + 4, y + 2, MUTED);
                    }
                } else if (y >= top + LIST_TOP - 2 && y + 16 <= listBottom) {
                    Entry e = (Entry) row;
                    boolean on = e.key.equals(current);
                    boolean over = mouseX >= left && mouseX < left + LIST && mouseY >= y && mouseY < y + ROW;
                    if (on || over) {
                        drawRect(left + 2, y, left + LIST - 2, y + ROW, on ? 0xFFC9B58C : 0xFFD8C9A6);
                    }
                    item(e.icon, left + 4, y + 1);
                    String title = e.title;
                    if (fontRenderer.getStringWidth(title) > LIST - 28) {
                        title = fontRenderer.trimStringToWidth(title, LIST - 34) + "\u2026";
                    }
                    fontRenderer.drawString(title, left + 23, y + 5, on ? HEAD : INK);
                    final String key = e.key;
                    hits.add(new Hit(left + 2, y, LIST - 4, ROW, fontRenderer.getStringWidth(e.title) > LIST - 28
                            ? Collections.singletonList(e.title) : null, () -> go(key)));
                }
            }
            y += h;
        }
        if (maxScroll > 0) {
            int track = listBottom - (top + LIST_TOP);
            int bar = Math.max(10, track * track / (track + maxScroll));
            int by = top + LIST_TOP + (track - bar) * scroll / maxScroll;
            drawRect(left + LIST - 3, by, left + LIST - 1, by + bar, 0xFFA89570);
        }
        // The page
        Entry e = byKey.get(current);
        if (e != null) {
            int x = left + LIST + 8;
            item(e.icon, x, top + 4);
            String title = fontRenderer.trimStringToWidth("\u00a7l" + e.title, pageWidth() - 20);
            fontRenderer.drawString(title, x + 20, top + 8, HEAD);
            drawRect(x, top + 21, left + W - 8, top + 22, 0xFFB8A57E);
            int py = top + CONTENT_TOP;
            for (El el : pages.get(page)) {
                try {
                    el.draw(x, py, mouseX, mouseY);
                } catch (RuntimeException ex) {
                    if (!failed) {
                        failed = true;
                        org.apache.logging.log4j.LogManager.getLogger(Ohmworks.MOD_ID).error("Handbook page {} failed to draw", current, ex);
                    }
                }
                py += el.h;
            }
            String count = (page + 1) + " / " + pages.size();
            int cx = left + LIST + (W - LIST) / 2;
            fontRenderer.drawString(count, cx - fontRenderer.getStringWidth(count) / 2, top + H - 14, INK);
            arrow("<", cx - 40, top + H - 14, page > 0, mouseX, mouseY, () -> page--);
            arrow(">", cx + 34, top + H - 14, page < pages.size() - 1, mouseX, mouseY, () -> page++);
            if (!HISTORY.isEmpty()) {
                String back = I18n.get("gui.ohmworks.handbook.back");
                int bx = left + LIST + 8, by = top + H - 14;
                boolean over = mouseX >= bx - 2 && mouseX < bx + fontRenderer.getStringWidth(back) + 2 && mouseY >= by - 3 && mouseY < by + 11;
                fontRenderer.drawString(back, bx, by, over ? HEAD : INK);
                hits.add(new Hit(bx - 2, by - 3, fontRenderer.getStringWidth(back) + 4, 14, null, this::back));
            }
        }
        super.render(graphics, mouseX, mouseY, partialTicks);
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (hit.over(mouseX, mouseY) && hit.tooltip != null && !hit.tooltip.isEmpty()) {
                drawHoveringText(hit.tooltip, mouseX, mouseY);
                break;
            }
        }
    }

    private void drawRect(int left, int top, int right, int bottom, int color) {
        g.fill(left, top, right, bottom, color);
    }

    private void drawHoveringText(List<String> lines, int x, int y) {
        List<Component> text = new ArrayList<>();
        for (String line : lines) {
            text.add(Component.literal(line));
        }
        g.renderComponentTooltip(font, text, x, y);
    }

    private void arrow(String s, int x, int y, boolean active, int mouseX, int mouseY, Runnable turn) {
        if (!active) {
            return;
        }
        boolean over = mouseX >= x - 3 && mouseX < x + 9 && mouseY >= y - 3 && mouseY < y + 11;
        fontRenderer.drawString("\u00a7l" + s, x, y, over ? HEAD : INK);
        hits.add(new Hit(x - 3, y - 3, 12, 14, null, turn));
    }

    // ------------------------------------------------------------------ input

    /** Opens a page, remembering the one left for "back". */
    private void go(String key) {
        if (key.equals(current) || !byKey.containsKey(key)) {
            return;
        }
        HISTORY.push(current);
        while (HISTORY.size() > 32) {
            HISTORY.removeLast();
        }
        open(key);
    }

    private void back() {
        if (!HISTORY.isEmpty()) {
            open(HISTORY.pop());
        }
    }

    private void open(String key) {
        current = key;
        Entry e = byKey.get(key);
        if (e != null && query.isEmpty()) {
            tab = e.tab;
        }
        page = 0;
        paginate();
        reveal();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean inSearch = search.isMouseOver(mouseX, mouseY);
        search.setFocused(inSearch);
        if (inSearch) {
            search.mouseClicked(mouseX, mouseY, button);
        }
        if (button == 1 && search.isFocused()) {
            search.setValue("");
            query = "";
            return true;
        }
        if (button != 0) {
            return inSearch;
        }
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (hit.over((int) mouseX, (int) mouseY) && hit.click != null) {
                hit.click.run();
                click();
                return true;
            }
        }
        return inSearch;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double wheel) {
        if (wheel == 0) {
            return false;
        }
        double mx = mouseX;
        if (mx < left + LIST) {
            scroll += wheel < 0 ? ROW * 2 : -ROW * 2;
        } else if (wheel < 0 && page < pages.size() - 1) {
            page++;
        } else if (wheel > 0 && page > 0) {
            page--;
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            return super.keyPressed(key, scan, modifiers);
        }
        if (search.isFocused() && search.keyPressed(key, scan, modifiers)) {
            typed();
            return true;
        }
        if (search.isFocused() && key != GLFW.GLFW_KEY_RIGHT && key != GLFW.GLFW_KEY_LEFT) {
            return true; // the inventory key and the like are letters here
        }
        if (key == GLFW.GLFW_KEY_RIGHT && page < pages.size() - 1) {
            page++;
        } else if (key == GLFW.GLFW_KEY_LEFT && page > 0) {
            page--;
        } else if (key == GLFW.GLFW_KEY_BACKSPACE && !search.isFocused()) {
            back();
        } else {
            return super.keyPressed(key, scan, modifiers);
        }
        return true;
    }

    @Override
    public boolean charTyped(char typed, int modifiers) {
        if (!search.isFocused() && Character.isLetterOrDigit(typed)) {
            search.setFocused(true);
        }
        if (search.isFocused() && search.charTyped(typed, modifiers)) {
            typed();
            return true;
        }
        return false;
    }

    private void typed() {
        if (!search.getValue().equals(query)) {
            query = search.getValue();
            scroll = 0;
        }
    }

    @Override
    public void tick() {
        search.tick();
        // a guide ticks its steps as the player gets on
        if (++ticks % 20 == 0 && current.startsWith("guide:")) {
            paginate();
        }
    }

    private void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1F));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------ for the self test

    /** Opens a chapter at a page. */
    public static void show(int chapterIndex, int pageIndex) {
        show("chapter:" + chapterIndex, pageIndex, "");
    }

    /** The screen to go back to when the book closes: a machine window that opened a page. */
    @javax.annotation.Nullable
    private static Screen returnTo;

    /** Opens a page from another screen, and goes back to that screen when the book closes. */
    public static void showFrom(Screen back, String key) {
        show(key, 0, "");
        returnTo = back;
    }

    /**
     * Opens the page of an item: a machine's own page, else the first chapter that shows it, else a search for its
     * name. With a screen, the book goes back to it on close.
     */
    public static void showFor(ItemStack stack, @javax.annotation.Nullable Screen back) {
        GuiHandbook probe = new GuiHandbook();
        String key = pageOf(probe, stack);
        if (key != null) {
            show(key, 0, "");
        } else {
            show(current, page, stack.getHoverName().getString());
        }
        returnTo = back;
    }

    @javax.annotation.Nullable
    private static String pageOf(GuiHandbook gui, ItemStack stack) {
        Entry machine = gui.machineByItem.get(stack.getItem());
        if (machine != null) {
            return machine.key;
        }
        for (Entry e : gui.entries) {
            for (ItemStack s : e.items) {
                if (s.getItem() == stack.getItem()) {
                    return e.key;
                }
            }
        }
        return null;
    }

    /** For the self test: the page an item opens, or "search". */
    public static String pageFor(ItemStack stack) {
        String key = pageOf(new GuiHandbook(), stack);
        return key == null ? "search" : key;
    }

    /** Whether the book has this page, so a screen knows a click would open something. */
    public static boolean hasPage(String key) {
        String lang = Minecraft.getInstance().getLanguageManager().getSelected();
        if (pageKeys == null || !lang.equals(pageKeysLang)) {
            pageKeys = new java.util.HashSet<>(new GuiHandbook().byKey.keySet());
            pageKeysLang = lang;
        }
        return pageKeys.contains(key);
    }

    private static java.util.Set<String> pageKeys;
    private static String pageKeysLang;

    @Override
    public void onClose() {
        Screen back = returnTo;
        returnTo = null;
        if (back != null && minecraft.player != null) {
            minecraft.setScreen(back);
        } else {
            super.onClose();
        }
    }

    /** Opens any page by its key (chapter:N, machine:name, chain:id), with a search typed in. */
    public static void show(String key, int pageIndex, String searchText) {
        returnTo = null;
        current = key;
        page = pageIndex;
        query = searchText;
        scroll = 0;
        HISTORY.clear();
        GuiHandbook gui = new GuiHandbook();
        Entry e = gui.byKey.get(key);
        if (e != null) {
            tab = e.tab;
        }
        Minecraft.getInstance().setScreen(gui);
    }

    /**
     * Builds every page and reports what is wrong: pages that fail, machines without a way to make them, chain steps
     * whose recipe is gone, text that did not format. The first line counts the pages by tab.
     */
    public static List<String> audit() {
        GuiHandbook gui = new GuiHandbook();
        List<String> report = new ArrayList<>();
        int[] counts = new int[5];
        int layers = 0, crafts = 0, steps = 0;
        List<String> problems = new ArrayList<>();
        for (Entry e : gui.entries) {
            counts[e.tab]++;
            try {
                List<El> els = gui.build(e);
                boolean made = false;
                for (El el : els) {
                    if (el instanceof Layer) {
                        layers++;
                    }
                    if (el instanceof Craft) {
                        crafts++;
                        made = true;
                    }
                    if (el instanceof Step) {
                        steps++;
                    }
                    if (el instanceof Calc && !((Calc) el).valid()) {
                        problems.add(e.key + " unknown calculator " + ((Calc) el).kind);
                    }
                    if (el instanceof Flow && !((Flow) el).valid()) {
                        problems.add(e.key + " diagram has an unknown item or is too wide");
                    }
                    if (el instanceof Text && (((Text) el).line.contains("Format error") || ((Text) el).line.contains("gui.ohmworks")
                            || ((Text) el).line.contains("tile.ohmworks"))) {
                        problems.add(e.key + " text: " + ((Text) el).line);
                    }
                    if (el instanceof Text && ((Text) el).line.contains(I18n.get("gui.ohmworks.handbook.step_missing"))) {
                        problems.add(e.key + " step gone: " + ((Text) el).line);
                    }
                }
                for (El el : els) {
                    made |= el instanceof Step && ((Step) el).made;
                }
                if (e.tab == MACHINES && !made) {
                    problems.add(e.key + " has no recipe");
                }
            } catch (RuntimeException ex) {
                problems.add(e.key + " fails: " + ex);
            }
        }
        report.add(counts[0] + " chapters, " + counts[1] + " machines, " + counts[2] + " chains, " + layers + " layers, "
                + crafts + " crafting grids, " + steps + " recipe rows");
        report.addAll(problems);
        return report;
    }

    /** How many pages a search finds. */
    public static int searchCount(String text) {
        GuiHandbook gui = new GuiHandbook();
        String q = text.toLowerCase(Locale.ROOT);
        int n = 0;
        for (Entry e : gui.entries) {
            n += e.haystack.contains(q) ? 1 : 0;
        }
        return n;
    }

    /** Whether the first page a search lists is this one. */
    public static String searchFirst(String text) {
        String saved = query;
        query = text;
        GuiHandbook gui = new GuiHandbook();
        List<Object> rows = gui.rows();
        query = saved;
        return rows.size() > 1 && rows.get(1) instanceof Entry ? ((Entry) rows.get(1)).key : "";
    }
}
