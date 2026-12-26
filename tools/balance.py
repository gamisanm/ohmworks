"""Balance report: the cheapest way to make every item, in energy and in raw resources.

Reads the generated crafting and machine recipes, finds for each item the route that costs least
(energy plus a price per raw resource), and prints what every machine and key part costs.

Run:  tools/.venv/Scripts/python tools/balance.py [item ...]
"""
import glob
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "ohmworks")

# Default EU/t of each machine map (RecipeMap.java); shaft machines count RU as half an EU.
EUT = {"crusher": 2, "press": 2, "wire_mill": 2, "ore_washer": 3, "centrifuge": 5, "alloy_smelter": 4,
       "electrolyzer": 30, "blast_furnace": 16, "millstone": 4, "crank_press": 4, "lathe": 3, "power_hammer": 6,
       "crucible": 8, "cutter": 8, "bender": 8, "mixer": 6, "caster": 12, "vacuum_pump": 16, "assembler": 16,
       "induction_furnace": 48, "refinery": 24, "chemical_reactor": 30, "electrolytic_bath": 64,
       "photolithograph": 512, "distillation_column": 64, "cracker": 48}
RU_MAPS = {"millstone", "crank_press", "lathe", "power_hammer"}
# What a raw resource is worth in EU, so routes that save ore beat routes that save a little energy.
RAW_PRICE = {"ore": 4000, "default": 200, "water": 0, "lava": 20, "free": 0}
FREE = {"water", "minecraft:water_bucket"}
# Gathered by hand, never made: recipes that make them (crushing stone to cobble) are left out.
RAW = {"minecraft:cobblestone", "minecraft:stone", "minecraft:sand", "minecraft:gravel", "minecraft:sandstone"}

FORMS = [("crushedPurified", "purified"), ("dustSmall", "dust_small"), ("ingot", "ingot"), ("nugget", "nugget"),
         ("dust", "dust"), ("plate", "plate"), ("stick", "rod"), ("foil", "foil"), ("wire", "wire"),
         ("crushed", "crushed"), ("block", "block"), ("gear", "gear"), ("ring", "ring"), ("bolt", "bolt"),
         ("screw", "screw")]
VANILLA = {"ingotIron": "minecraft:iron_ingot", "ingotGold": "minecraft:gold_ingot", "dustRedstone": "minecraft:redstone",
           "gemQuartz": "minecraft:quartz", "dustGlowstone": "minecraft:glowstone_dust", "gemDiamond": "minecraft:diamond",
           "blockGlass": "minecraft:glass", "stickWood": "minecraft:stick", "plankWood": "minecraft:planks",
           "logWood": "minecraft:log", "cobblestone": "minecraft:cobblestone", "stone": "minecraft:stone",
           "sand": "minecraft:sand", "gravel": "minecraft:gravel", "sandstone": "minecraft:sandstone",
           "gemEmerald": "minecraft:emerald", "gemLapis": "minecraft:dye@4", "slimeball": "minecraft:slime_ball",
           "obsidian": "minecraft:obsidian", "blockIron": "minecraft:iron_block", "nuggetGold": "minecraft:gold_nugget",
           "paneGlass": "minecraft:glass_pane", "oreIron": "ore:iron", "oreGold": "ore:gold", "oreCoal": "ore:coal",
           "oreRedstone": "ore:redstone", "oreDiamond": "ore:diamond", "glowstone": "minecraft:glowstone",
           "chestWood": "minecraft:chest", "itemSilicon": "ohmworks:silicon", "itemRubber": "ohmworks:rubber",
           "dye": "minecraft:dye", "dyeWhite": "minecraft:dye@15", "blockRedstone": "minecraft:redstone_block",
           "wool": "minecraft:wool", "blockWool": "minecraft:wool", "minecraft:coal@*": "minecraft:coal"}


def canon(name):
    """One name for an item however it is written: ore dictionary, ohmworks:, minecraft:."""
    name = name.strip()
    if name in VANILLA:
        return VANILLA[name]
    name = name.replace("Aluminum", "Aluminium")
    if name.startswith("ore") and name[3:4].isupper():
        return "ore:" + snake(name[3:])
    for prefix, key in FORMS:
        if name.startswith(prefix) and name[len(prefix):len(prefix) + 1].isupper():
            material = snake(name[len(prefix):])
            if prefix == "block":
                return "ohmworks:" + material + "_block"
            return "ohmworks:" + key + "_" + material
    if name.endswith("@32767") or name.endswith("@*"):
        name = name.rsplit("@", 1)[0]
    if name.endswith("@0"):
        name = name[:-2]
    if ":" not in name:
        return "ohmworks:" + name if not name.startswith("ohmworks_") else "fluid:" + name[len("ohmworks_"):]
    return name


def snake(camel):
    return re.sub(r"(?<!^)(?=[A-Z])", "_", camel).lower()


def fluid(name):
    name = name.replace("ohmworks_", "")
    return "fluid:" + name


def count_of(entry):
    m = re.match(r"(\d+)x (.+)", entry)
    return (int(m.group(1)), m.group(2)) if m else (1, entry)


def load():
    recipes = []  # (output, count, inputs[(item, n)], eu, label)
    for path in glob.glob(os.path.join(ASSETS, "machine_recipes", "*.json")):
        machine = os.path.basename(path)[:-5]
        for r in json.load(open(path, encoding="utf-8"))["recipes"]:
            eu = r["ticks"] * r.get("eut", EUT[machine]) * (0.5 if machine in RU_MAPS else 1)
            ins = [(canon(n), c) for c, n in map(count_of, r["in"])]
            ins += [(fluid(n), c) for c, n in map(count_of, r.get("fluids_in", []))]
            outs = []
            for o in r["out"]:
                if isinstance(o, dict):
                    # A by-product carries half the cost of the run that throws it off now and then.
                    recipes.append((canon(o["item"]), o["chance"] * 2, ins, eu, f"{machine}:{r['id']} (by-product)"))
                    continue
                c, n = count_of(o)
                outs.append((canon(n), c))
            outs += [(fluid(n), c) for c, n in map(count_of, r.get("fluids_out", []))]
            for item, c in outs[:1]:
                recipes.append((item, c, ins, eu, f"{machine}:{r['id']}"))
            # Fluid co-products (hydrogen with oxygen, chlorine with soda) get their own share.
            for item, c in outs[1:]:
                if item.startswith("fluid:"):
                    recipes.append((item, c * len(outs), ins, eu, f"{machine}:{r['id']}"))
    for path in glob.glob(os.path.join(ASSETS, "recipes", "*.json")):
        r = json.load(open(path, encoding="utf-8"))
        res = r.get("result")
        if not res:
            continue
        out = res["item"] + (f"@{res['data']}" if res.get("data") else "")
        ins = {}
        if "pattern" in r:
            for row in r["pattern"]:
                for ch in row:
                    if ch != " ":
                        ins[ch] = ins.get(ch, 0) + 1
            items = [(ing_name(r["key"][ch]), n) for ch, n in ins.items()]
        else:
            items = [(ing_name(i), 1) for i in r["ingredients"]]
        recipes.append((canon(out), res.get("count", 1), [(canon(n), c) for n, c in items], 0,
                        "craft:" + os.path.basename(path)[:-5]))
    # Smelting: ores and crushed/dusts of metals into ingots, at the electric furnace's 390 EU.
    for metal in ["copper", "tin", "lead", "silver", "nickel", "iron", "gold", "uranium"]:
        ingot = VANILLA.get("ingot" + metal.capitalize(), f"ohmworks:ingot_{metal}")
        for src in [f"ore:{metal}", f"ohmworks:crushed_{metal}", f"ohmworks:purified_{metal}", f"ohmworks:dust_{metal}"]:
            recipes.append((ingot, 1, [(src, 1)], 390, "smelt"))
    for alloy in ["bronze", "invar", "electrum", "steel", "wrought_iron", "nichrome", "aluminium", "electrolytic_copper",
                  "silicon_steel", "zirconium", "stainless_steel", "superconductor", "titanium", "chrome", "tungsten"]:
        pass  # dusts of these need their own machines
    for metal in ["bronze", "invar", "electrum", "aluminium", "zirconium"]:
        recipes.append((f"ohmworks:ingot_{metal}", 1, [(f"ohmworks:dust_{metal}", 1)], 390, "smelt"))
    # The cryogenic plant: 1024 EU/t for 10 mB of liquid nitrogen and 4 of oxygen.
    recipes.append(("fluid:liquid_nitrogen", 14, [], 1024, "cryogenic_plant"))
    recipes.append(("fluid:oxygen_cryo", 14, [], 1024, "cryogenic_plant"))
    recipes.append(("minecraft:glass", 1, [("minecraft:sand", 1)], 390, "smelt"))
    recipes.append(("minecraft:stone", 1, [("minecraft:cobblestone", 1)], 390, "smelt"))
    recipes.append(("ohmworks:rubber", 1, [("ohmworks:raw_rubber", 1)], 390, "smelt"))
    recipes.append(("ohmworks:porcelain_insulator", 1, [("ohmworks:porcelain_blend", 1)], 390, "smelt"))
    return [r for r in recipes if r[0] not in RAW]


def ing_name(key):
    if isinstance(key, list):
        key = key[0]
    if key.get("type") == "forge:ore_dict":
        return key["ore"]
    data = key.get("data")
    return key["item"] + (f"@{data}" if data not in (None, 0, 32767) else "")


def raw_price(item):
    if item in FREE or item == "fluid:water":
        return 0
    if item.startswith("ore:"):
        return RAW_PRICE["ore"]
    if item == "lava" or item == "fluid:lava":
        return RAW_PRICE["lava"]
    return RAW_PRICE["default"]


def solve(recipes):
    """cost[item] = (score, eu, raws{}) of the cheapest route; iterates to a fixed point."""
    cost = {}
    makers = {r[0] for r in recipes}
    changed = True
    rounds = 0
    while changed and rounds < 60:
        changed = False
        rounds += 1
        for out, n, ins, eu, label in recipes:
            score, total_eu, raws, ok = eu, eu, {}, True
            for item, c in ins:
                if item == out:
                    ok = False
                    break
                if item in cost:
                    s, e, r, _ = cost[item]
                elif item not in makers:
                    s, e, r = raw_price(item), 0, {item: 1}
                else:
                    ok = False
                    break
                score += s * c
                total_eu += e * c
                for k, v in r.items():
                    raws[k] = raws.get(k, 0) + v * c
            if not ok:
                continue
            unit = (score / n, total_eu / n, {k: v / n for k, v in raws.items()}, label)
            if out not in cost or unit[0] < cost[out][0] - 1e-6:
                cost[out] = unit
                changed = True
    return cost


def fmt_raws(raws, top=6):
    items = sorted(raws.items(), key=lambda kv: -kv[1] * raw_price(kv[0]) - kv[1])
    return ", ".join(f"{v:.3g} {k.split(':', 1)[1]}" for k, v in items[:top] if v > 0.001)


def main():
    recipes = load()
    cost = solve(recipes)
    wanted = sys.argv[1:]
    if wanted:
        for w in wanted:
            key = canon(w)
            s, e, r, label = cost.get(key, (0, 0, {}, "?"))
            print(f"{key}: {e:,.0f} EU via {label}; ores {sum(v for k, v in r.items() if k.startswith('ore:')):.2f}\n   {fmt_raws(r, 20)}")
        return
    blocks = json.load(open(os.path.join(ASSETS, "materials.json"), encoding="utf-8"))
    machines = sorted({os.path.basename(p)[:-5] for p in glob.glob(os.path.join(ASSETS, "blockstates", "*.json"))})
    rows = []
    for m in machines:
        key = "ohmworks:" + m
        if key in cost and cost[key][3].startswith("craft:"):
            s, e, r, label = cost[key]
            ores = sum(v for k, v in r.items() if k.startswith("ore:"))
            rows.append((e, ores, m, r))
    rows.sort()
    print(f"{'block':28s} {'EU':>12s} {'ores':>7s}  main raws")
    for e, ores, m, r in rows:
        print(f"{m:28s} {e:12,.0f} {ores:7.1f}  {fmt_raws(r)}")


if __name__ == "__main__":
    main()
