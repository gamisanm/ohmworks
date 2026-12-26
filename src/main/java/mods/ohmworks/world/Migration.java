package mods.ohmworks.world;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.function.Function;

import mods.ohmworks.Tags;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.datafix.FixTypes;
import net.minecraft.util.datafix.IFixableData;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.ModFixs;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.registries.IForgeRegistryEntry;

/**
 * The mod was called Voltworks (id "voltworks") before 1.21 and Gridworks (id "gridworks") in 1.21. Worlds, settings
 * and recipe overrides made then still load: blocks and items are remapped by name, block entities and item stacks have
 * old "id:" ids and "id_" fluid names rewritten, saved world data is adopted, and the old config file and recipe folder
 * are copied over once (the newest old name first).
 */
@Mod.EventBusSubscriber(modid = Tags.MOD_ID)
public final class Migration {

    /** Old mod ids, newest first. */
    public static final String[] OLD = {"gridworks", "voltworks"};
    private static final int FIX_VERSION = 1;

    private Migration() {
    }

    /** Before the settings load (from the mod class's static initializer). */
    public static void copyOldConfig() {
        File dir = Loader.instance().getConfigDir();
        for (String old : OLD) {
            copyOldConfig(dir, old);
        }
    }

    private static void copyOldConfig(File dir, String old) {
        File oldCfg = new File(dir, old + ".cfg");
        File newCfg = new File(dir, Tags.MOD_ID + ".cfg");
        try {
            if (oldCfg.isFile() && !newCfg.exists()) {
                String text = new String(Files.readAllBytes(oldCfg.toPath()), StandardCharsets.UTF_8);
                Files.write(newCfg.toPath(), text.replace(old, Tags.MOD_ID).getBytes(StandardCharsets.UTF_8));
            }
            File oldRecipes = new File(dir, old + "/recipes");
            File newRecipes = new File(dir, Tags.MOD_ID + "/recipes");
            if (oldRecipes.isDirectory() && !newRecipes.exists() && newRecipes.mkdirs()) {
                File[] files = oldRecipes.listFiles();
                if (files != null) {
                    for (File f : files) {
                        if (f.isFile()) {
                            Files.copy(f.toPath(), new File(newRecipes, f.getName()).toPath());
                        }
                    }
                }
            }
        } catch (IOException e) {
            // A fresh config is no harm
        }
    }

    /** In pre-init: rewrites old ids inside block entities and item stacks of worlds saved before the rename. */
    public static void registerFixes() {
        ModFixs fixes = FMLCommonHandler.instance().getDataFixer().init(Tags.MOD_ID, FIX_VERSION);
        IFixableData fix = new IFixableData() {
            @Override
            public int getFixVersion() {
                return FIX_VERSION;
            }

            @Override
            public NBTTagCompound fixTagCompound(NBTTagCompound tag) {
                return rewrite(tag);
            }
        };
        fixes.registerFix(FixTypes.BLOCK_ENTITY, fix);
        fixes.registerFix(FixTypes.ITEM_INSTANCE, fix);
    }

    /** Old "voltworks:..." ids and "voltworks_..." fluid names in every string of the tag, nested ones too. */
    public static NBTTagCompound rewrite(NBTTagCompound tag) {
        for (String key : tag.getKeySet().toArray(new String[0])) {
            NBTBase value = tag.getTag(key);
            NBTBase fixed = rewrite(value);
            if (fixed != value) {
                tag.setTag(key, fixed);
            }
        }
        return tag;
    }

    private static NBTBase rewrite(NBTBase value) {
        if (value instanceof NBTTagString) {
            String s = ((NBTTagString) value).getString();
            String n = renamed(s);
            return n.equals(s) ? value : new NBTTagString(n);
        }
        if (value instanceof NBTTagCompound) {
            return rewrite((NBTTagCompound) value);
        }
        if (value instanceof NBTTagList) {
            NBTTagList list = (NBTTagList) value;
            for (int i = 0; i < list.tagCount(); i++) {
                NBTBase item = list.get(i);
                NBTBase fixed = rewrite(item);
                if (fixed != item) {
                    list.set(i, fixed);
                }
            }
        }
        return value;
    }

    public static String renamed(String s) {
        for (String old : OLD) {
            if (s.startsWith(old + ":") || s.startsWith(old + "_")) {
                return Tags.MOD_ID + s.substring(old.length());
            }
        }
        return s;
    }

    public static boolean isOld(String namespace) {
        for (String old : OLD) {
            if (old.equals(namespace)) {
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void blocks(RegistryEvent.MissingMappings<Block> event) {
        remap(event, net.minecraftforge.fml.common.registry.ForgeRegistries.BLOCKS);
    }

    @SubscribeEvent
    public static void items(RegistryEvent.MissingMappings<Item> event) {
        remap(event, net.minecraftforge.fml.common.registry.ForgeRegistries.ITEMS);
    }

    private static <T extends IForgeRegistryEntry<T>> void remap(RegistryEvent.MissingMappings<T> event, IForgeRegistry<T> registry) {
        for (RegistryEvent.MissingMappings.Mapping<T> mapping : event.getAllMappings()) {
            if (isOld(mapping.key.getNamespace())) {
                T now = registry.getValue(new ResourceLocation(Tags.MOD_ID, mapping.key.getPath()));
                if (now != null) {
                    mapping.remap(now);
                }
            }
        }
    }

    /** World data saved under the old name is taken over under the new one. */
    public static <T extends WorldSavedData> T load(MapStorage storage, Class<T> type, String name, Function<String, T> make) {
        @SuppressWarnings("unchecked")
        T data = (T) storage.getOrLoadData(type, name);
        if (data == null) {
            data = make.apply(name);
            for (String oldId : OLD) {
                @SuppressWarnings("unchecked")
                T old = (T) storage.getOrLoadData(type, renamedBack(name, oldId));
                if (old != null) {
                    data.readFromNBT(old.writeToNBT(new NBTTagCompound()));
                    data.markDirty();
                    break;
                }
            }
            storage.setData(name, data);
        }
        return data;
    }

    private static String renamedBack(String name, String old) {
        return name.startsWith(Tags.MOD_ID) ? old + name.substring(Tags.MOD_ID.length()) : name;
    }
}
