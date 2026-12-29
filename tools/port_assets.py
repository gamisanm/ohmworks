"""Converts the generated 1.12.2 resources of Ohmworks (../voltworks) into 1.20.1 resources.

The 1.12.2 generator (voltworks/tools/gen_assets.py) stays the single source of textures, models, names,
recipes, advancements and the handbook. This script maps them to 1.20.1 formats:
  textures/blocks -> textures/block, items -> item; model and blockstate references;
  .lang -> .json with 1.13+ keys; EU numbers in texts -> FE (x4);
  crafting recipes and machine recipes -> data/ohmworks/recipes, ore dictionary -> forge tags;
  advancements -> data/ohmworks/advancements; loot tables and tags generated.

Usage: python port_assets.py   (paths are relative to this file)
"""
import json
import re
import shutil
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
PROJECT = HERE.parent
OLD = PROJECT.parent / "voltworks" / "src" / "main" / "resources" / "assets" / "ohmworks"
OUT_ASSETS = PROJECT / "src" / "main" / "resources" / "assets" / "ohmworks"
OUT_DATA = PROJECT / "src" / "main" / "resources" / "data"
MOD = "ohmworks"
FE_PER_EU = 4

REPORT = []  # lines that need a human look


def save(data, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def load(path):
    return json.loads(path.read_text(encoding="utf-8"))


# ---------------------------------------------------------------- materials and names

MATERIALS = load(OLD / "materials.json")["materials"]
ORE_PREFIX = {"ingot": "ingot", "nugget": "nugget", "dust": "dust", "dust_small": "dustSmall", "plate": "plate",
              "plate_dense": "plateDense", "rod": "stick", "bolt": "bolt", "screw": "screw", "ring": "ring",
              "gear": "gear", "gear_small": "gearSmall", "foil": "foil", "wire": "wire", "crushed": "crushed",
              "purified": "crushedPurified", "block": "block"}
# Forge tag folder per form (forge:<folder>/<material>)
TAG_FOLDER = {"ingot": "ingots", "nugget": "nuggets", "dust": "dusts", "dust_small": "small_dusts", "plate": "plates",
              "plate_dense": "dense_plates", "rod": "rods", "bolt": "bolts", "screw": "screws", "ring": "rings",
              "gear": "gears", "gear_small": "small_gears", "foil": "foils", "wire": "wires", "crushed": "crushed_ores",
              "purified": "purified_ores", "block": "storage_blocks"}
# Items the game has since 1.17 and that the 1.20.1 port uses instead of its own
NEW_VANILLA = {("copper", "ingot"): "minecraft:copper_ingot", ("copper", "block"): "minecraft:copper_block"}
DROPPED = {"ingot_copper", "copper_block", "copper_ore"}
ORES = ["copper", "tin", "lead", "silver", "nickel", "tungsten", "uranium"]
MINERALS = ["bauxite", "salt", "oil_shale", "rutile", "monazite", "fluorite"]
# Ore blocks of the mod; copper comes from the game now
OUR_ORES = [m for m in ORES if m != "copper"] + MINERALS


def camel(name):
    return "".join(w[:1].upper() + w[1:] for w in name.split("_"))


def registry_name(form, material):
    return f"{material}_block" if form == "block" else f"{form}_{material}"


# ore dictionary name -> (tag, result item)
ORE_DICT = {}
for m in MATERIALS:
    name = m["name"]
    vanilla = m.get("vanilla", {})
    for form in set(m.get("forms", [])) | set(vanilla):
        ore = ORE_PREFIX[form] + camel(name)
        tag = f"forge:{TAG_FOLDER[form]}/{name}"
        if (name, form) in NEW_VANILLA:
            item = NEW_VANILLA[(name, form)]
        elif form in vanilla:
            item = vanilla[form]
        else:
            item = f"{MOD}:{registry_name(form, name)}"
        ORE_DICT[ore] = (tag, item)
for metal in ORES:
    ORE_DICT["ore" + camel(metal)] = (f"forge:ores/{metal}", "minecraft:copper_ore" if metal == "copper" else f"{MOD}:{metal}_ore")
for metal in ("iron", "gold"):
    ORE_DICT["ore" + camel(metal)] = (f"forge:ores/{metal}", f"minecraft:{metal}_ore")
for mineral in MINERALS:
    ORE_DICT["ore" + camel(mineral)] = (f"forge:ores/{mineral}", f"{MOD}:{mineral}_ore")
DYES = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple",
        "blue", "brown", "green", "red", "black"]
for dye in DYES:
    ORE_DICT["dye" + camel(dye)] = (f"forge:dyes/{dye}", f"minecraft:{dye}_dye")
ORE_DICT.update({
    "dustRedstone": ("forge:dusts/redstone", "minecraft:redstone"),
    "dustGlowstone": ("forge:dusts/glowstone", "minecraft:glowstone_dust"),
    "gemDiamond": ("forge:gems/diamond", "minecraft:diamond"),
    "gemQuartz": ("forge:gems/quartz", "minecraft:quartz"),
    "stickWood": ("forge:rods/wooden", "minecraft:stick"),
    "plankWood": ("minecraft:planks", "minecraft:oak_planks"),
    "logWood": ("minecraft:logs", "minecraft:oak_log"),
    "blockGlass": ("forge:glass", "minecraft:glass"),
    "paneGlass": ("forge:glass_panes", "minecraft:glass_pane"),
    "stone": ("forge:stone", "minecraft:stone"),
    "cobblestone": ("forge:cobblestone", "minecraft:cobblestone"),
    "sand": ("forge:sand", "minecraft:sand"),
    "slimeball": ("forge:slimeballs", "minecraft:slime_ball"),
    "leather": ("forge:leather", "minecraft:leather"),
    "wool": ("minecraft:wool", "minecraft:white_wool"),
    "string": ("forge:string", "minecraft:string"),
    "itemRubber": ("forge:rubber", f"{MOD}:rubber"),
    "itemSilicon": ("forge:silicon", f"{MOD}:silicon"),
    "gearPlastic": ("forge:gears/plastic", f"{MOD}:plastic_gear"),
    "itemFluoroplastic": ("forge:fluoroplastic", f"{MOD}:fluoroplastic_pellets"),
    "blockPlasticPanel": (f"{MOD}:plastic_panels", f"{MOD}:plastic_panel_white"),
    "dustFeldspar": ("forge:dusts/feldspar", f"{MOD}:dust_feldspar"),
    "dustSmallCoal": ("forge:small_dusts/coal", f"{MOD}:dust_small_coal"),
    "dustCoal": ("forge:dusts/coal", f"{MOD}:dust_coal"),
    "oreCoal": ("forge:ores/coal", "minecraft:coal_ore"),
    "oreDiamond": ("forge:ores/diamond", "minecraft:diamond_ore"),
    "oreEmerald": ("forge:ores/emerald", "minecraft:emerald_ore"),
    "oreLapis": ("forge:ores/lapis", "minecraft:lapis_ore"),
    "oreRedstone": ("forge:ores/redstone", "minecraft:redstone_ore"),
    "oreQuartz": ("forge:ores/quartz", "minecraft:nether_quartz_ore"),
    "gravel": ("forge:gravel", "minecraft:gravel"),
    "sandstone": ("forge:sandstone", "minecraft:sandstone"),
    "glowstone": ("forge:storage_blocks/glowstone", "minecraft:glowstone"),
    # Applied Energistics 2 for 1.20.1 (recipes using them load only with AE2)
    "crystalCertusQuartz": ("forge:gems/certus_quartz", "ae2:certus_quartz_crystal"),
    "crystalFluix": ("forge:gems/fluix", "ae2:fluix_crystal"),
    "oreCertusQuartz": ("forge:ores/certus_quartz", "ae2:quartz_block"),
    "oreChargedCertusQuartz": ("forge:ores/certus_quartz", "ae2:quartz_block"),
    "dustCertusQuartz": ("forge:dusts/certus_quartz", "ae2:certus_quartz_dust"),
    "dustFluix": ("forge:dusts/fluix", "ae2:fluix_dust"),
})
# 1.12 ids renamed by the 1.13 flattening, and metadata items
FLAT = {"minecraft:brick_block": "minecraft:bricks", "minecraft:reeds": "minecraft:sugar_cane",
        "minecraft:wool": "minecraft:white_wool"}
DYE_META = ["ink_sac", "red_dye", "green_dye", "cocoa_beans", "lapis_lazuli", "purple_dye", "cyan_dye",
            "light_gray_dye", "gray_dye", "pink_dye", "lime_dye", "yellow_dye", "light_blue_dye", "magenta_dye",
            "orange_dye", "bone_meal"]
LOG_META = ["oak_log", "spruce_log", "birch_log", "jungle_log"]
MOD_IDS = {"appliedenergistics2": "ae2", "mekanism": "mekanism", "jei": "jei"}


def flat_item(item):
    """A 1.12 item id, maybe with @meta, as a 1.20 id."""
    meta = None
    if "@" in item:
        item, meta = item.split("@")
        meta = int(meta)
    if item.startswith(f"{MOD}:") and item[len(MOD) + 1:] in DROPPED:
        item = {"ingot_copper": "minecraft:copper_ingot", "copper_block": "minecraft:copper_block",
                "copper_ore": "minecraft:copper_ore"}[item[len(MOD) + 1:]]
    if item == "minecraft:dye" and meta is not None:
        return "minecraft:" + DYE_META[meta]
    if item == "minecraft:log" and meta is not None:
        return "minecraft:" + LOG_META[meta]
    if item == "minecraft:planks":
        return "minecraft:oak_planks"
    return FLAT.get(item, item)


def ingredient(name):
    """An ore dictionary name or an item id as a 1.20 ingredient."""
    if name == "minecraft:coal@*":
        return {"tag": "minecraft:coals"}
    if ":" in name:
        return {"item": flat_item(name)}
    if name not in ORE_DICT:
        REPORT.append(f"unknown ore name {name}")
        return {"tag": "forge:" + name}
    return {"tag": ORE_DICT[name][0]}


def result_item(name):
    if ":" in name:
        return flat_item(name)
    if name not in ORE_DICT:
        REPORT.append(f"unknown result {name}")
        return f"{MOD}:{name}"
    return ORE_DICT[name][1]


# ---------------------------------------------------------------- texts

NUM = r"(\d[\d ,]*(?:\.\d+)?)"


def eu_to_fe(text):
    def scale(num):
        clean = num.replace(" ", "").replace(",", "")
        value = float(clean) * FE_PER_EU
        out = f"{value:g}" if value != int(value) else f"{int(value):,}".replace(",", " ")
        return out

    # ranges like 96–120 EU/t
    text = re.sub(NUM + r"(\s*[–-]\s*)" + NUM + r"(\s*)(k|M)?(\s*)EU",
                  lambda m: f"{scale(m.group(1))}{m.group(2)}{scale(m.group(3))}{m.group(4)}{m.group(5) or ''}{m.group(6)}FE", text)
    text = re.sub(NUM + r"(\s*)(k|M|million|billion|млн|млрд|тыс\.)?(\s*)EU",
                  lambda m: f"{scale(m.group(1))}{m.group(2)}{m.group(3) or ''}{m.group(4)}FE", text)
    text = text.replace("%s EU", "%s FE").replace("EU/t", "FE/t")
    if "EU" in text:
        REPORT.append("EU left: " + text[:160])
    return text


def lang():
    for code in ("en_us", "ru_ru"):
        out = {}
        for line in (OLD / "lang" / f"{code}.lang").read_text(encoding="utf-8").splitlines():
            if not line.strip() or line.startswith("#") or "=" not in line:
                continue
            key, value = line.split("=", 1)
            if key.startswith("tile.") and key.endswith(".name"):
                key = "block." + key[5:-5]
            elif key.startswith("tile."):
                key = "block." + key[5:]
            elif key.startswith("item.") and key.endswith(".name"):
                key = key[:-5]
            elif key.startswith("fluid."):
                key = "fluid_type." + key[6:]
            elif key.startswith("hwyla."):
                key = "jade." + key[6:]
            if key.startswith("message.ohmworks.eu_to_fe") or key.startswith("message.ohmworks.fe_to_eu"):
                continue
            out[key] = eu_to_fe(value.replace("\\n", "\n"))
        out["itemGroup.ohmworks"] = "Ohmworks"
        save(out, OUT_ASSETS / "lang" / f"{code}.json")


def handbook():
    for code in ("en_us", "ru_ru"):
        data = load(OLD / "handbook" / f"{code}.json")

        def walk(node):
            if isinstance(node, str):
                if node.startswith(f"{MOD}:") and node[len(MOD) + 1:] in DROPPED:
                    return flat_item(node)
                return eu_to_fe(node)
            if isinstance(node, list):
                return [walk(n) for n in node]
            if isinstance(node, dict):
                return {k: walk(v) for k, v in node.items()}
            return node
        save(walk(data), OUT_ASSETS / "handbook" / f"{code}.json")


# ---------------------------------------------------------------- textures, models, blockstates, sounds

def fix_refs(text):
    text = text.replace(f'"{MOD}:blocks/', f'"{MOD}:block/').replace(f'"{MOD}:items/', f'"{MOD}:item/')
    text = re.sub(r'"blocks/', '"minecraft:block/', text)
    text = re.sub(r'"items/', '"minecraft:item/', text)
    return text


CUTOUT = ("conveyor_belt", "lattice_mast", "pylon", "quarry_marker", "quarry_frame", "insulator_stack", "resonator",
          "plastic_grating", "plastic_ladder")


def render_type(model):
    """The render layer a block model needs, as the 1.12 block classes chose it; None for solid."""
    if model.endswith("_ore"):
        return "minecraft:cutout_mipped"
    if model.startswith("polycarbonate_glass"):
        return "minecraft:translucent"
    if model.startswith(CUTOUT):
        return "minecraft:cutout"
    return None


def art():
    for old, new in (("blocks", "block"), ("items", "item"), ("gui", "gui"), ("models", "models")):
        src = OLD / "textures" / old
        dst = OUT_ASSETS / "textures" / new
        if dst.exists():
            shutil.rmtree(dst)
        shutil.copytree(src, dst)
    for kind in ("block", "item"):
        dst = OUT_ASSETS / "models" / kind
        if dst.exists():
            shutil.rmtree(dst)
        dst.mkdir(parents=True)
        for f in (OLD / "models" / kind).glob("*.json"):
            if f.stem in DROPPED:
                continue
            text = fix_refs(f.read_text(encoding="utf-8"))
            text = re.sub(rf'"parent": "{MOD}:(?!block/|item/)', f'"parent": "{MOD}:block/', text)
            (dst / f.name).write_text(text, encoding="utf-8")
    # deepslate variants of our ores
    for ore in OUR_ORES:
        model = load(OUT_ASSETS / "models" / "block" / f"{ore}_ore.json")
        model["textures"]["particle"] = "minecraft:block/deepslate"
        model["textures"]["stone"] = "minecraft:block/deepslate"
        save(model, OUT_ASSETS / "models" / "block" / f"deepslate_{ore}_ore.json")
    # 1.12 chose the render layer in code; 1.20 reads it from the model.
    for f in (OUT_ASSETS / "models" / "block").glob("*.json"):
        kind = render_type(f.stem)
        if kind:
            model = load(f)
            model["render_type"] = kind
            save(model, f)
    dst = OUT_ASSETS / "blockstates"
    if dst.exists():
        shutil.rmtree(dst)
    dst.mkdir(parents=True)
    for f in (OLD / "blockstates").glob("*.json"):
        if f.stem in DROPPED:
            continue
        text = re.sub(rf'"model": "{MOD}:(?!block/)', f'"model": "{MOD}:block/', f.read_text(encoding="utf-8"))
        text = re.sub(r'"model": "(?!\w+:)', '"model": "minecraft:block/', text)
        (dst / f.name).write_text(text, encoding="utf-8")
    for ore in OUR_ORES:
        save({"variants": {"": {"model": f"{MOD}:block/deepslate_{ore}_ore"}}}, dst / f"deepslate_{ore}_ore.json")
        save({"parent": f"{MOD}:block/deepslate_{ore}_ore"}, OUT_ASSETS / "models" / "item" / f"deepslate_{ore}_ore.json")
    if (OUT_ASSETS / "sounds").exists():
        shutil.rmtree(OUT_ASSETS / "sounds")
    shutil.copytree(OLD / "sounds", OUT_ASSETS / "sounds")
    shutil.copy(OLD / "sounds.json", OUT_ASSETS / "sounds.json")
    # The game has its own copper ingot and block since 1.17: those forms move from ours to "vanilla".
    root = load(OLD / "materials.json")
    for material in root["materials"]:
        for (name, form), item in NEW_VANILLA.items():
            if material["name"] == name and form in material.get("forms", []):
                material["forms"].remove(form)
                material.setdefault("vanilla", {})[form] = item
    rest = {k: v for k, v in root.items() if k != "materials"}
    lines = ",\n".join("    " + json.dumps(m, ensure_ascii=False) for m in root["materials"])
    extra = "".join(f',\n  {json.dumps(k)}: {json.dumps(v, ensure_ascii=False)}' for k, v in rest.items())
    (OUT_ASSETS / "materials.json").write_text('{\n  "materials": [\n' + lines + "\n  ]" + extra + "\n}\n",
                                                encoding="utf-8")


# ---------------------------------------------------------------- recipes

def crafting():
    out = OUT_DATA / MOD / "recipes"
    if out.exists():
        shutil.rmtree(out)
    for f in (OLD / "recipes").glob("*.json"):
        r = load(f)
        kind = r.get("type", "")
        if f.stem in DROPPED or r.get("result", {}).get("item", "").split(":")[-1] in DROPPED:
            continue

        def ing(e):
            if isinstance(e, list):
                return [ing(x) for x in e]
            if e.get("type") == "forge:ore_dict":
                return ingredient(e["ore"])
            return {"item": flat_item(e["item"] + (f"@{e['data']}" if "data" in e and e["item"] in ("minecraft:dye", "minecraft:log") else ""))}
        res = r["result"]
        result = {"item": flat_item(res["item"]), "count": res.get("count", 1)}
        if kind in ("forge:ore_shaped", "minecraft:crafting_shaped"):
            new = {"type": "minecraft:crafting_shaped", "pattern": r["pattern"],
                   "key": {k: ing(v) for k, v in r["key"].items()}, "result": result}
        elif kind in ("forge:ore_shapeless", "minecraft:crafting_shapeless"):
            new = {"type": "minecraft:crafting_shapeless", "ingredients": [ing(i) for i in r["ingredients"]], "result": result}
        else:
            REPORT.append(f"recipe {f.name}: type {kind} kept as is")
            new = r
        if r.get("conditions"):
            REPORT.append(f"recipe {f.name}: had conditions {r['conditions']}")
        save(new, out / f.name)


def amount(entry):
    m = re.match(r"(\d+)x (.+)", entry)
    return (int(m.group(1)), m.group(2)) if m else (1, entry)


def fluid_id(name):
    if name.startswith(f"{MOD}_"):
        name = name[len(MOD) + 1:]
    if name in ("water", "lava"):
        return f"minecraft:{name}"
    return name if ":" in name else f"{MOD}:{name}"


def machine_recipes():
    out = OUT_DATA / MOD / "recipes" / "machines"
    for f in (OLD / "machine_recipes").glob("*.json"):
        machine = f.stem
        for r in load(f)["recipes"]:
            new = {"type": f"{MOD}:{machine}"}
            if "mod" in r:
                new["conditions"] = [{"type": "forge:mod_loaded", "modid": MOD_IDS.get(r["mod"], r["mod"])}]
            ins = []
            for e in r.get("in", []):
                n, name = amount(e)
                ins.append(dict(ingredient(name), count=n))
            outs = []
            for e in r.get("out", []):
                chance = None
                if isinstance(e, dict):
                    chance = e.get("chance")
                    e = e["item"]
                n, name = amount(e)
                out_entry = {"item": result_item(name), "count": n}
                if chance is not None:
                    out_entry["chance"] = chance
                outs.append(out_entry)
            if ins:
                new["ingredients"] = ins
            if outs:
                new["results"] = outs
            if r.get("fluids_in"):
                new["fluid_ingredients"] = [{"fluid": fluid_id(amount(e)[1]), "amount": amount(e)[0]} for e in r["fluids_in"]]
            if r.get("fluids_out"):
                new["fluid_results"] = [{"fluid": fluid_id(amount(e)[1]), "amount": amount(e)[0]} for e in r["fluids_out"]]
            new["time"] = r["ticks"]
            if "eut" in r:
                new["energy"] = r["eut"] * FE_PER_EU
            if "tier" in r:
                new["tier"] = r["tier"]
            if "circuit" in r:
                new["circuit"] = r["circuit"]
            if any(i.get("item", "").split(":")[-1] in DROPPED for i in outs):
                continue
            save(new, out / machine / f"{r['id']}.json")


# ---------------------------------------------------------------- advancements

def advancements():
    out = OUT_DATA / MOD / "advancements"
    if out.exists():
        shutil.rmtree(out)
    for f in (OLD / "advancements").glob("*.json"):
        a = load(f)
        icon = a.get("display", {}).get("icon")
        if icon:
            icon["item"] = flat_item(icon["item"] + (f"@{icon['data']}" if "data" in icon else ""))
            icon.pop("data", None)
        if "background" in a.get("display", {}):
            a["display"]["background"] = a["display"]["background"].replace("textures/blocks/", "textures/block/")
        for crit in a.get("criteria", {}).values():
            items = crit.get("conditions", {}).get("items")
            if items:
                new = []
                for it in items:
                    if "item" in it:
                        new.append({"items": [flat_item(it["item"])]})
                    elif "ore" in it or it.get("type") == "forge:ore_dict":
                        new.append({"tag": ingredient(it["ore"])["tag"]})
                    else:
                        new.append(it)
                crit["conditions"]["items"] = new
        save(a, out / f.name)


# ---------------------------------------------------------------- tags and loot

def blocks_and_items():
    """Registry names of every block, from the blockstates (generated from ModContent)."""
    return sorted(p.stem for p in (OUT_ASSETS / "blockstates").glob("*.json"))


def tags_and_loot(blocks):
    loot = OUT_DATA / MOD / "loot_tables" / "blocks"
    if loot.exists():
        shutil.rmtree(loot)
    skip_loot = {"quarry_frame", "crude_oil", "chemical_waste"}
    for b in blocks:
        if b in skip_loot:
            continue
        save({"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{b}"}],
                                                     "conditions": [{"condition": "minecraft:survives_explosion"}]}]},
             loot / f"{b}.json")
    forge_items = {}
    for ore, (tag, item) in ORE_DICT.items():
        if tag.startswith("forge:") and item.startswith(f"{MOD}:"):
            forge_items.setdefault(tag, []).append(item)
    for ore in OUR_ORES:
        forge_items.setdefault(f"forge:ores/{ore}", []).append(f"{MOD}:deepslate_{ore}_ore")
    forge_items.setdefault(f"{MOD}:plastic_panels", [])
    forge_items[f"{MOD}:plastic_panels"] = [f"{MOD}:plastic_panel_{d}" for d in
                                            ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
                                             "silver", "cyan", "purple", "blue", "brown", "green", "red", "black"]]
    tags_root = OUT_DATA
    for sub in ("forge/tags", f"{MOD}/tags"):
        if (tags_root / sub).exists():
            shutil.rmtree(tags_root / sub)
    for tag, items in forge_items.items():
        ns, path = tag.split(":")
        values = sorted(set(items))
        save({"replace": False, "values": values}, tags_root / ns / "tags" / "items" / f"{path}.json")
        # block tags too, for ores and storage blocks
        if path.startswith("ores/") or path.startswith("storage_blocks/"):
            save({"replace": False, "values": values}, tags_root / ns / "tags" / "blocks" / f"{path}.json")
    # folders: forge:ores, forge:ingots ... include their sub-tags
    folders = {}
    for tag in forge_items:
        ns, path = tag.split(":")
        if ns == "forge" and "/" in path:
            folders.setdefault(path.split("/")[0], []).append("#" + tag)
    for folder, subs in folders.items():
        save({"replace": False, "values": sorted(subs)}, tags_root / "forge" / "tags" / "items" / f"{folder}.json")
        if folder in ("ores", "storage_blocks"):
            save({"replace": False, "values": sorted(subs)}, tags_root / "forge" / "tags" / "blocks" / f"{folder}.json")
    mineable = [f"{MOD}:{b}" for b in blocks if b not in skip_loot and b != "contaminated_soil"]
    save({"replace": False, "values": mineable}, tags_root / "minecraft" / "tags" / "blocks" / "mineable" / "pickaxe.json")
    save({"replace": False, "values": [f"{MOD}:contaminated_soil"]}, tags_root / "minecraft" / "tags" / "blocks" / "mineable" / "shovel.json")
    stone = [f"{MOD}:{o}_ore" for o in ("tin", "bauxite", "salt", "oil_shale")]
    stone += [f"{MOD}:deepslate_{o}_ore" for o in ("tin", "bauxite", "salt", "oil_shale")]
    iron = [f"{MOD}:{p}{o}_ore" for o in ("lead", "silver", "nickel", "tungsten", "uranium", "rutile", "monazite", "fluorite")
            for p in ("", "deepslate_")]
    save({"replace": False, "values": stone}, tags_root / "minecraft" / "tags" / "blocks" / "needs_stone_tool.json")
    save({"replace": False, "values": iron}, tags_root / "minecraft" / "tags" / "blocks" / "needs_iron_tool.json")


def main():
    art()
    lang()
    handbook()
    crafting()
    machine_recipes()
    advancements()
    tags_and_loot(blocks_and_items())
    (HERE / "port_report.txt").write_text("\n".join(REPORT) + "\n", encoding="utf-8")
    print(f"done; {len(REPORT)} notes in tools/port_report.txt")


if __name__ == "__main__":
    main()
