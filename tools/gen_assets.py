"""Generates textures, models, blockstates, crafting recipes and translations of Ohmworks.

Needs numpy and Pillow:  tools/.venv/Scripts/python tools/gen_assets.py [--force] [--hd]
Hand-drawn textures are safe: an existing PNG is only overwritten with --force.
"""
import json
import os
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

# The classic 16x16 style by default; --hd draws the detailed 32x32 textures instead.
if "--hd" in sys.argv:
    import textures as art
else:
    import pixel as art

MOD = "ohmworks"
ROOT = Path(__file__).resolve().parent.parent / "src/main/resources/assets" / MOD
FORCE = "--force" in sys.argv
PIXELLAB = Path(__file__).resolve().parent / "pixellab"

# Materials and their forms come from materials.json, which the mod reads too.
MATERIALS = json.loads((ROOT / "materials.json").read_text(encoding="utf-8"))["materials"]
having = lambda form: [m["name"] for m in MATERIALS if form in m["forms"]]
registry = lambda form, metal: f"{metal}_block" if form == "block" else f"{form}_{metal}"
# Ore dictionary prefixes, as in Form.java.
ORE_PREFIX = {"dust_small": "dustSmall", "plate_dense": "plateDense", "rod": "stick", "gear_small": "gearSmall",
              "purified": "crushedPurified"}
ore_name = lambda form, metal: ORE_PREFIX.get(form, form) + metal.title().replace("_", "")  # wrought_iron -> WroughtIron
# Texture function in pixel.py and its extra arguments, per form.
FORM_ART = {"ingot": ("ingot",), "nugget": ("nugget",), "dust": ("dust",), "dust_small": ("dust_small",),
            "plate": ("plate",), "plate_dense": ("plate_dense",), "rod": ("rod",), "bolt": ("bolt",),
            "screw": ("screw",), "ring": ("ring_item",), "gear": ("gear_item",), "gear_small": ("gear_small",),
            "foil": ("foil",), "wire": ("wire",), "crushed": ("rocks", False), "purified": ("rocks", True),
            "block": ("metal_block",)}
# English and Russian names per form; {m} {f} {n} are the Russian adjective by gender, {gen} the genitive noun.
FORM_NAMES = {
    "ingot": ("{en} Ingot", "{M} слиток"), "nugget": ("{en} Nugget", "{M} самородок"),
    "dust": ("{en} Dust", "{F} пыль"), "dust_small": ("Small Pile of {en} Dust", "Мелкая {f} пыль"),
    "plate": ("{en} Plate", "{F} пластина"), "plate_dense": ("Dense {en} Plate", "Плотная {f} пластина"),
    "rod": ("{en} Rod", "{M} стержень"), "bolt": ("{en} Bolt", "{M} болт"), "screw": ("{en} Screw", "{M} винт"),
    "ring": ("{en} Ring", "{N} кольцо"), "gear": ("{en} Gear", "{F} шестерня"),
    "gear_small": ("Small {en} Gear", "Малая {f} шестерня"), "foil": ("{en} Foil", "{F} фольга"),
    "wire": ("{en} Wire", "{F} проволока"), "crushed": ("Crushed {en} Ore", "Дроблёная руда {gen}"),
    "purified": ("Purified {en} Ore", "Очищенная руда {gen}"), "block": ("Block of {en}", "Блок {gen}"),
}
# These lists mirror ModContent.java.
ORES = ["copper", "tin", "lead", "silver", "nickel", "tungsten", "uranium"]
MINERALS = {"bauxite": "bauxite", "salt": "rock_salt", "oil_shale": "oil_shale", "rutile": "rutile", "monazite": "monazite", "fluorite": "fluorite"}  # ore block -> color in pixel.py
CABLES = ["copper", "gold", "electrum"]
INSULATED = ["copper", "gold", "aluminium"]
CABLE_NAMES = [f"{m}_cable" for m in CABLES] + [f"insulated_{m}_cable" for m in INSULATED] + ["superconducting_cable"]
UPGRADES = ["base", "speed", "efficiency", "capacity", "ejector"]
TOOLS = ["pickaxe", "axe", "shovel", "sword", "hoe"]
HATCHES = ["input_bus", "output_bus", "input_hatch", "output_hatch", "energy_input_ii", "energy_input_iii", "energy_input_iv", "energy_output",
           "shaft_output", "energy_input_v"]
MACHINES = ["generator", "geothermal_generator", "wind_turbine", "river_turbine", "solar_panel", "advanced_solar_panel", "battery_box",
            "small_transformer", "medium_transformer", "power_converter",
            "energy_cell", "crusher", "ore_washer", "centrifuge", "electric_furnace", "press", "wire_mill",
            "alloy_smelter", "electrolyzer", "blast_furnace", "industrial_crusher", "industrial_furnace", "large_generator", "flue_scrubber",
            "boiler", "steam_engine", "millstone", "crank_press", "lathe", "power_hammer", "crucible", "dynamo",
            "cutter", "bender", "mixer", "caster", "vacuum_pump", "assembler", "induction_furnace", "distribution_board",
            "refinery", "chemical_reactor", "electrolytic_bath", "substation", "repair_manipulator",
            "high_pressure_boiler", "steam_turbine", "hydro_turbine", "river_dam", "nuclear_reactor", "photolithograph",
            "heat_exchanger", "cooling_tower", "pumped_storage",
            "cryogenic_plant", "cryo_cooler", "battery_array", "superconducting_store", "dispatcher",
            "resonance_tower", "resonance_receiver",
            "oil_derrick", "distillation_column", "cracker", "polymerizer", "remediation_station", "extruder", "injection_molder", "diesel_generator", "quarry", "ore_drill",
            "conveyor_drive", "transfer_arm", "item_sorter", "controller", "gas_holder", "fuel_cell", "greenhouse", "hydroponics"]
SOLAR = ("solar_panel", "advanced_solar_panel")
STATIC = SOLAR + ("battery_box", "energy_cell", "small_transformer", "medium_transformer", "power_converter")  # no separate look while working
CASINGS = {"greenhouse": "machine_casing", "blast_furnace": "heat_casing", "industrial_furnace": "heat_casing",
           "industrial_crusher": "steel_casing", "large_generator": "steel_casing",
           "steam_engine": "bronze_casing", "crucible": "firebrick_casing",
           "induction_furnace": "steel_casing", "distribution_board": "machine_casing", "substation": "steel_casing",
           "high_pressure_boiler": "heat_casing", "steam_turbine": "turbine_casing", "hydro_turbine": "concrete", "river_dam": "concrete",
           "nuclear_reactor": "concrete", "photolithograph": "cleanroom_panel",
           "heat_exchanger": "heat_casing", "cooling_tower": "concrete", "pumped_storage": "concrete",
           "cryogenic_plant": "cryostat_casing", "battery_array": "steel_casing", "superconducting_store": "cryostat_casing",
           "dispatcher": "machine_casing", "resonance_tower": "tower_frame",
           "oil_derrick": "steel_casing", "distillation_column": "steel_casing", "ore_drill": "steel_casing"}
WORKSHOP_ITEMS = ["belt", "mortar", "firebrick", "spare_tubes"]
SHOP_ITEMS = ["relay", "glass_bulb", "unsealed_tube", "vacuum_tube", "steel_die", "diamond_die", "raw_rubber", "rubber", "fuse", "heavy_fuse",
              "spare_winding_insulated", "spare_drive_steel", "spare_heater_nichrome"]
MOLDS = ["plate", "rod", "gear", "bulb"]
DIES = ["sheet", "tube", "coating"]  # extrusion dies, numbers 11.. (ItemMold)
INJECTION = ["gear", "board", "panel", "grate"]  # injection molds, numbers 31..
DYES = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "silver", "cyan", "purple", "blue",
        "brown", "green", "red", "black"]
DYE_ORE = {"silver": "LightGray"}  # the ore dictionary name of each dye, where it differs from the camel name
HARD_WIRE = ("tungsten", "nichrome", "superconductor")  # drawn only through a diamond die
STEEL_DIE, DIAMOND_DIE = 21, 22  # their numbers in the circuit slot, as in ItemDie
SUBSTATION_ITEMS = ["caustic_soda", "porcelain_blend", "porcelain_insulator", "plastic_sheet", "bitumen", "pure_silicon",
                    "silicon_wafer", "doped_wafer", "transistor", "plastic_board", "transistor_circuit", "power_fuse",
                    "line_wire"]
PLANT_ITEMS = ["ash", "fuel_pellet", "fuel_rod", "depleted_fuel_rod", "chip_die", "microcircuit", "spare_blades",
               "spare_vessel", "spare_filters", "soot"]
PLASTIC_ITEMS = ["polyethylene_pellets", "pvc_pellets", "fluoroplastic_pellets", "epoxy_board", "sorbent",
                 "plastic_tube", "plastic_gear", "multilayer_board", "spare_drive_plastic", "spare_winding_fluoroplastic"]
PLANT_BLOCKS = ["concrete", "boiler_tubes", "turbine_casing", "turbine_rotor", "water_turbine", "reactor_core",
                "cleanroom_panel", "cleanroom_filter"]
# Casings that join into one panel when their multiblock forms (see tools/connected.py)
CONNECTED = ["machine_casing", "steel_casing", "heat_casing", "bronze_casing", "firebrick_casing", "turbine_casing",
             "concrete", "cleanroom_panel", "cryostat_casing", "tower_frame"]
# Stage 5: drawn only by PixelLab (tools/pixellab/art/blocks)
GRID_BLOCKS = ["cryostat_casing", "cold_box", "battery_module", "superconducting_coil", "dispatch_screen",
               "tower_frame", "insulator_stack", "resonance_coil", "resonator", "drill_head", "quarry_frame", "quarry_marker",
               "contaminated_soil", "waste_outlet", "polycarbonate_glass", "plastic_grating"] \
    + [f"plastic_panel_{d}" for d in DYES]
FINAL_ITEMS = ["resonance_crystal", "resonant_circuit", "fertilizer", "battery_pack", "protective_mask", "protective_jacket",
               "protective_trousers", "protective_boots"]
# Not cubes: modelled in tools/shapes.py, and open in Blockbench as they are
SHAPED = {"insulator_stack", "resonator", "resonance_receiver", "quarry_marker", "river_turbine", "transfer_arm"}


def save_json(data, path):
    target = ROOT / path
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")


# ---------------------------------------------------------------- textures

def draw(job):
    """Runs in a worker process. A list of frames becomes an animated strip."""
    path, frame_ticks, function, args = job
    target = ROOT / "textures" / f"{path}.png"
    if target.exists() and not FORCE:
        return
    target.parent.mkdir(parents=True, exist_ok=True)
    drawn = PIXELLAB / "art" / f"{path}.png"
    if drawn.exists():  # hand-picked PixelLab art wins over the procedural one
        art.Image.open(drawn).convert("RGBA").save(target)
        return
    if function == "pl_copy":
        art.Image.open(PIXELLAB / "art" / f"{args[0]}.png").convert("RGBA").save(target)
        return
    if function == "pl_active":  # the PixelLab front, its lit parts pulsing
        from pixellab_tint import pulse
        frames = pulse(art.Image.open(PIXELLAB / "art" / f"{args[0]}.png").convert("RGBA"))
        strip = art.Image.new("RGBA", (16, 16 * len(frames)))
        for i, frame in enumerate(frames):
            strip.paste(frame, (0, i * 16))
        save_json({"animation": {"frametime": 6, "interpolate": True}}, f"textures/{path}.png.mcmeta")
        strip.save(target)
        return
    if function == "metal_form":
        form, name = args
        import pixel
        from pixellab_tint import tint
        tint(art.Image.open(PIXELLAB / "forms" / f"{form}.png"), pixel.METAL[name]).save(target)
        return
    result = getattr(art, function, None) or getattr(__import__("pixel"), function)
    result = result(*args)
    if isinstance(result, list):
        strip = art.Image.new("RGBA", (result[0].width, result[0].height * len(result)))
        for i, frame in enumerate(result):
            strip.paste(frame, (0, i * frame.height))
        animation = {"frametime": frame_ticks, "interpolate": frame_ticks > 2}
        save_json({"animation": animation}, f"textures/{path}.png.mcmeta")
        result = strip
    result.save(target)


def textures():
    jobs = []
    add = lambda path, function, *args, ticks=2: jobs.append((path, ticks, function, args))
    for metal in ORES:
        add(f"blocks/{metal}_ore", "ore", metal)
    for mineral, color in MINERALS.items():
        add(f"blocks/{mineral}_ore", "ore", color)
    for item in SUBSTATION_ITEMS + PLANT_ITEMS + PLASTIC_ITEMS:
        add(f"items/{item}", item)
    for block in GRID_BLOCKS:
        add(f"blocks/{block}", "pl_copy", f"blocks/{block}")
    add("items/handbook", "pl_copy", "items/handbook")
    add("blocks/plastic_ladder", "pl_copy", "blocks/plastic_ladder")
    add("items/panel_brush", "pl_copy", "items/panel_brush")
    add("items/advanced_drill", "pl_copy", "items/advanced_drill")
    for item in FINAL_ITEMS:
        add(f"items/{item}", "pl_copy", f"items/{item}")
    add("blocks/superconducting_cable", "insulated_cable", "superconductor")
    add("blocks/superconducting_cable_joint", "insulated_joint", "superconductor")
    for block in PLANT_BLOCKS:
        add(f"blocks/{block}", block)
    add("blocks/asphalt", "pl_copy", "blocks/asphalt")
    add("blocks/marked_asphalt", "asphalt_marked")
    for block in ("transformer_core", "radiator", "pylon_post", "porcelain"):
        add(f"blocks/{block}", block)
    add("blocks/line_wire", "line_wire_sprite")
    for material in MATERIALS:
        for form in material["forms"]:
            function, *extra = FORM_ART[form]
            folder = "blocks" if form == "block" else "items"
            if (PIXELLAB / "forms" / f"{form}.png").exists():
                add(f"{folder}/{registry(form, material['name'])}", "metal_form", form, material["name"])
            else:
                add(f"{folder}/{registry(form, material['name'])}", function, material["name"], *extra)
    for metal in CABLES:
        add(f"blocks/{metal}_cable", "cable", metal)
        add(f"blocks/{metal}_cable_joint", "bare_joint", metal)
    for metal in INSULATED:
        add(f"blocks/insulated_{metal}_cable", "insulated_cable", metal)
        add(f"blocks/insulated_{metal}_cable_joint", "insulated_joint", metal)
    for metal in ("bronze", "steel"):
        for kind in TOOLS:
            add(f"items/{metal}_{kind}", "tool", kind, metal)
    for item, function, *args in (
            ("silicon", "silicon"), ("coil", "coil", False), ("heating_coil", "coil", True), ("motor", "motor"),
            ("circuit", "circuit", False), ("advanced_circuit", "circuit", True), ("battery", "battery"),
            ("electric_drill", "drill"), ("chainsaw", "chainsaw"), ("wrench", "wrench"), ("seismic_scanner", "pl_copy", "items/seismic_scanner"),
            ("programmed_circuit", "programmed_circuit"), ("fluid_cell", "fluid_cell"),
            ("fluid_cell_window", "fluid_cell_window"), ("spare_winding", "spare_winding"),
            ("spare_drive", "spare_drive"), ("spare_heater", "spare_heater"), ("spare_electrodes", "spare_electrodes")):
        add(f"items/{item}", function, *args)
    for kind in UPGRADES:
        add(f"items/upgrade_{kind}", "upgrade", kind)

    for casing in ("machine_casing", "steel_casing", "heat_casing", "bronze_casing", "firebrick_casing", "gearbox"):
        add(f"blocks/{casing}", casing)
    add("blocks/shaft", "shaft_sprite")
    add("blocks/belt", "belt_sprite")
    add("blocks/fluid/oil_still", "oil_still", ticks=3)
    add("blocks/fluid/oil_flow", "oil_flow", ticks=2)
    for item in WORKSHOP_ITEMS + ["forge_hammer"] + SHOP_ITEMS:
        add(f"items/{item}", item)
    for shape in MOLDS:
        add(f"items/mold_{shape}", "mold", shape)
    for shape in DIES:
        add(f"items/extrusion_die_{shape}", "extrusion_die", shape)
    for shape in INJECTION:
        add(f"items/injection_mold_{shape}", "injection_mold", shape)
    add("blocks/induction_coil", "induction_coil")
    add("blocks/fitter_bench_top", "fitter_bench_top")
    add("blocks/fitter_bench_side", "fitter_bench_side")
    add("blocks/machine_port", "machine_port", ticks=5)
    for name in HATCHES:
        add(f"blocks/{name}", "hatch", name)
    add("blocks/chimney_side", "chimney_side")
    add("blocks/chimney_top", "chimney_top")
    for machine in MACHINES:
        if machine not in CASINGS:
            for part in ("side", "back") + (() if machine in SOLAR else ("top",)):
                shared = "machine_casing" if part == "side" else f"machine_{part}"
                if machine not in SOLAR and (PIXELLAB / "art" / "blocks" / f"{shared}.png").exists():
                    add(f"blocks/{machine}_{part}", "pl_copy", f"blocks/{shared}")
                else:
                    add(f"blocks/{machine}_{part}", part, machine)
        if machine == "energy_cell":
            add(f"blocks/{machine}_front", "animated_front", machine, ticks=5)
        elif machine not in SOLAR:
            add(f"blocks/{machine}_front", "front", machine, False)
            if machine not in STATIC:
                if (PIXELLAB / "art" / "blocks" / f"{machine}_front.png").exists():
                    add(f"blocks/{machine}_front_active", "pl_active", f"blocks/{machine}_front")
                else:
                    add(f"blocks/{machine}_front_active", "animated_front", machine)
    add("blocks/conveyor_belt", "conveyor_belt", False)
    add("blocks/conveyor_belt_running", "conveyor_belt", True, ticks=1)
    add("blocks/conveyor_belt_side", "conveyor_belt_side")
    add("blocks/transfer_arm_paint", "transfer_arm_paint")
    add("blocks/transfer_arm_base_top", "transfer_arm_base", True)
    add("blocks/transfer_arm_base_side", "transfer_arm_base", False)
    add("blocks/solar_panel_top", "solar_top", False)
    add("blocks/advanced_solar_panel_top", "solar_top", True, ticks=3)
    add("blocks/fluid/gas_still", "gas", ticks=3)
    add("blocks/fluid/gas_flow", "gas_flow", ticks=2)
    for kind in ("item", "fluid", "gas"):
        add(f"blocks/{kind}_pipe", "pipe", kind)
        add(f"blocks/{kind}_pipe_joint", "pipe_joint", kind)
    add("blocks/pipe_insert", "pipe_collar", "input")
    add("blocks/pipe_extract", "pipe_collar", "output")
    for mode in ("both", "input", "output", "off"):
        add(f"blocks/mark_{mode}", "mark", mode)
    add("gui/machine", "gui")

    with ProcessPoolExecutor(max(1, min(8, (os.cpu_count() or 2) // 2))) as pool:
        list(pool.map(draw, jobs))
    # Connected variants of the casings, drawn from the casings themselves (always redrawn: they follow them)
    import connected
    for casing in connected.CASINGS:
        base = art.Image.open(ROOT / "textures" / "blocks" / f"{casing}.png")
        (ROOT / "textures" / "blocks" / "ctm").mkdir(parents=True, exist_ok=True)
        for mask, image in enumerate(connected.variants(base, casing)):
            image.save(ROOT / "textures" / "blocks" / "ctm" / f"{casing}_{mask}.png")


# ---------------------------------------------------------------- models

def models():
    tex = lambda name: f"{MOD}:blocks/{name}"
    for metal in ORES + list(MINERALS):
        # The mineral is laid over the game's own stone, so it follows resource packs.
        cube = lambda texture: {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {
            side: {"texture": texture, "cullface": side} for side in ("down", "up", "north", "south", "west", "east")}}
        save_json({"parent": "block/block", "textures": {
            "particle": "blocks/stone", "stone": "blocks/stone", "mineral": tex(f"{metal}_ore")},
            "elements": [cube("#stone"), cube("#mineral")]}, f"models/block/{metal}_ore.json")
        save_json({"variants": {"normal": {"model": f"{MOD}:{metal}_ore"}}}, f"blockstates/{metal}_ore.json")
        save_json({"parent": f"{MOD}:block/{metal}_ore"}, f"models/item/{metal}_ore.json")

    for block in [f"{m}_block" for m in having("block")] \
            + ["machine_casing", "steel_casing", "heat_casing", "machine_port", "bronze_casing", "firebrick_casing",
               "gearbox", "induction_coil", "transformer_core", "radiator"] + HATCHES + PLANT_BLOCKS + GRID_BLOCKS:
        if block in CONNECTED:  # formed=true is swapped for the connected model in code
            save_json({"variants": {"formed=false": {"model": f"{MOD}:{block}"}, "formed=true": {"model": f"{MOD}:{block}"}}},
                      f"blockstates/{block}.json")
        else:
            save_json({"variants": {"normal": {"model": f"{MOD}:{block}"}}}, f"blockstates/{block}.json")
        if block not in SHAPED:  # those have models of their own, see tools/shapes.py
            save_json({"parent": "block/cube_all", "textures": {"all": tex(block)}}, f"models/block/{block}.json")
        save_json({"parent": f"{MOD}:block/{block}"}, f"models/item/{block}.json")

    # Asphalt: the marked kind turns its line along the way it was laid; the plain one has the same property, unused.
    save_json({"variants": {"axis=x": {"model": f"{MOD}:asphalt"}, "axis=z": {"model": f"{MOD}:asphalt"}}}, "blockstates/asphalt.json")
    save_json({"parent": "block/cube_all", "textures": {"all": tex("asphalt")}}, "models/block/asphalt.json")
    save_json({"parent": f"{MOD}:block/asphalt"}, "models/item/asphalt.json")
    save_json({"variants": {"axis=z": {"model": f"{MOD}:marked_asphalt"}, "axis=x": {"model": f"{MOD}:marked_asphalt", "y": 90}}},
              "blockstates/marked_asphalt.json")
    save_json({"parent": "block/cube_bottom_top", "textures": {"top": tex("marked_asphalt"), "bottom": tex("asphalt"),
                                                               "side": tex("asphalt")}}, "models/block/marked_asphalt.json")
    save_json({"parent": f"{MOD}:block/marked_asphalt"}, "models/item/marked_asphalt.json")

    save_json({"variants": {"normal": {"model": f"{MOD}:chimney"}}}, "blockstates/chimney.json")
    save_json({"forge_marker": 1, "variants": {"fluid": {"model": "forge:fluid", "custom": {"fluid": f"{MOD}_crude_oil"}}}},
              "blockstates/crude_oil.json")
    save_json({"forge_marker": 1, "variants": {"fluid": {"model": "forge:fluid", "custom": {"fluid": f"{MOD}_chemical_waste"}}}},
              "blockstates/chemical_waste.json")
    # The conveyor belt: a strip 2 pixels high, its ribs pointing the way it runs; the running one scrolls
    save_json({"variants": {f"facing={f},running={str(r).lower()}": {"model": f"{MOD}:conveyor_belt" + ("_running" if r else ""),
                                                                     **({"y": a} if a else {})}
                            for f, a in (("north", 0), ("east", 90), ("south", 180), ("west", 270)) for r in (False, True)}},
              "blockstates/conveyor_belt.json")
    for running in (False, True):
        top = tex("conveyor_belt_running" if running else "conveyor_belt")
        side = {"texture": "#side", "uv": [0, 14, 16, 16]}
        save_json({"parent": "block/block", "textures": {"particle": tex("conveyor_belt_side"), "top": top, "side": tex("conveyor_belt_side")},
                   "elements": [{"from": [0, 0, 0], "to": [16, 2, 16], "faces": {
                       "up": {"texture": "#top", "uv": [0, 0, 16, 16]}, "down": {"texture": "#side", "uv": [0, 0, 16, 16], "cullface": "down"},
                       "north": side, "south": side, "east": side, "west": side}}]},
                  f"models/block/conveyor_belt{'_running' if running else ''}.json")
    save_json({"parent": f"{MOD}:block/conveyor_belt"}, "models/item/conveyor_belt.json")
    # The plastic ladder: a flat panel against the wall behind it, as the game's own ladder
    save_json({"variants": {f"facing={f}": {"model": f"{MOD}:plastic_ladder", **({"y": r} if r else {})}
                            for f, r in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}},
              "blockstates/plastic_ladder.json")
    save_json({"ambientocclusion": False, "textures": {"particle": tex("plastic_ladder"), "texture": tex("plastic_ladder")},
               "elements": [{"from": [0, 0, 15.2], "to": [16, 16, 15.2], "shade": False,
                             "faces": {"north": {"uv": [0, 0, 16, 16], "texture": "#texture"},
                                       "south": {"uv": [16, 0, 0, 16], "texture": "#texture"}}}]},
              "models/block/plastic_ladder.json")
    save_json({"parent": "item/generated", "textures": {"layer0": tex("plastic_ladder")}}, "models/item/plastic_ladder.json")
    save_json({"parent": "block/cube_column", "textures": {"end": tex("chimney_top"), "side": tex("chimney_side")}},
              "models/block/chimney.json")
    save_json({"parent": f"{MOD}:block/chimney"}, "models/item/chimney.json")

    save_json({"variants": {"normal": {"model": f"{MOD}:fitter_bench"}}}, "blockstates/fitter_bench.json")
    save_json({"parent": "block/cube_bottom_top", "textures": {"top": tex("fitter_bench_top"), "bottom": "blocks/planks_oak",
               "side": tex("fitter_bench_side")}}, "models/block/fitter_bench.json")
    save_json({"parent": f"{MOD}:block/fitter_bench"}, "models/item/fitter_bench.json")

    # The pylon's model comes from shapes.py; the wires are drawn by LineRenderer.
    save_json({"variants": {"normal": {"model": f"{MOD}:pylon"}}}, "blockstates/pylon.json")
    save_json({"parent": f"{MOD}:block/pylon"}, "models/item/pylon.json")
    save_json({"variants": {"base=false": {"model": f"{MOD}:lattice_mast"}, "base=true": {"model": f"{MOD}:lattice_mast_base"}}},
              "blockstates/lattice_mast.json")
    save_json({"parent": f"{MOD}:block/lattice_mast_base"}, "models/item/lattice_mast.json")

    # The shaft is drawn turning by ShaftRenderer; the block model only gives the breaking particles.
    save_json({"variants": {f"axis={a}": {"model": f"{MOD}:shaft"} for a in "xyz"}}, "blockstates/shaft.json")
    save_json({"textures": {"particle": tex("shaft")}}, "models/block/shaft.json")
    save_json({"parent": "block/block", "textures": {"shaft": tex("shaft"), "particle": tex("shaft")}, "elements": [
        {"from": [6, 0, 6], "to": [10, 16, 10], "faces": {
            side: {"texture": "#shaft", "uv": [6, 0, 10, 16] if side not in ("up", "down") else [6, 6, 10, 10]}
            for side in ("down", "up", "north", "south", "west", "east")}}]}, "models/item/shaft.json")

    for machine in MACHINES:
        variants = {}
        case = CASINGS.get(machine)
        for active in (False, True):
            suffix = "_active" if active and machine not in STATIC else ""
            for facing, angle in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
                variant = {"model": f"{MOD}:{machine}{suffix}"}
                if angle:
                    variant["y"] = angle
                variants[f"active={str(active).lower()},facing={facing}"] = variant
            solar = machine in SOLAR
            base = tex(case or "machine_casing")
            part = lambda name: base if case else tex(f"{machine}_{name}")
            if machine in SHAPED:
                continue
            save_json({"parent": "block/cube", "textures": {
                "particle": base, "down": base, "up": part("top"),
                "north": part("side") if solar else tex(f"{machine}_front{suffix}"),
                "south": part("back"), "east": part("side"), "west": part("side"),
            }}, f"models/block/{machine}{suffix}.json")
        save_json({"variants": variants}, f"blockstates/{machine}.json")
        save_json({"parent": f"{MOD}:block/{machine}" + ("_item" if machine in ("river_turbine", "transfer_arm") else "")}, f"models/item/{machine}.json")

    # The cables' models come from shapes.py: <name>_core, <name>_arm and <name>_item.
    sides = ("down", "up", "north", "south", "west", "east")
    arms = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
    for name in CABLE_NAMES:
        parts = [{"apply": {"model": f"{MOD}:{name}_core"}}]
        for side, rotation in arms.items():
            parts.append({"when": {side: "true"}, "apply": {"model": f"{MOD}:{name}_arm", **rotation}})
        save_json({"multipart": parts}, f"blockstates/{name}.json")
        save_json({"parent": f"{MOD}:block/{name}_item"}, f"models/item/{name}.json")

    # The pipes' models come from shapes.py: <name>_core, _arm, _insert, _extract and _item.
    for name in ("item_pipe", "fluid_pipe", "gas_pipe"):
        parts = [{"apply": {"model": f"{MOD}:{name}_core"}}]
        for side, rotation in arms.items():
            for link, part in (("pipe", "arm"), ("insert", "insert"), ("extract", "extract")):
                parts.append({"when": {side: link}, "apply": {"model": f"{MOD}:{name}_{part}", **rotation}})
        save_json({"multipart": parts}, f"blockstates/{name}.json")
        save_json({"parent": f"{MOD}:block/{name}_item"}, f"models/item/{name}.json")

    handheld = [f"{m}_{k}" for m in ("bronze", "steel") for k in TOOLS] + ["electric_drill", "chainsaw", "wrench", "forge_hammer", "seismic_scanner", "panel_brush", "advanced_drill"]
    flat = [registry(f, m["name"]) for m in MATERIALS for f in m["forms"] if f != "block"] \
        + [f"upgrade_{u}" for u in UPGRADES] \
        + ["silicon", "coil", "heating_coil", "motor", "circuit", "advanced_circuit", "battery", "programmed_circuit",
           "spare_winding", "spare_drive", "spare_heater", "spare_electrodes"] + WORKSHOP_ITEMS + SHOP_ITEMS \
        + [f"mold_{shape}" for shape in MOLDS] + [f"extrusion_die_{shape}" for shape in DIES] \
        + [f"injection_mold_{shape}" for shape in INJECTION] + SUBSTATION_ITEMS + PLANT_ITEMS + PLASTIC_ITEMS + ["handbook"] + FINAL_ITEMS
    cell = lambda *layers: {"parent": "item/generated",
                            "textures": {f"layer{i}": f"{MOD}:items/{t}" for i, t in enumerate(layers)}}
    save_json({**cell("fluid_cell"), "overrides": [{"predicate": {"filled": 1}, "model": f"{MOD}:item/fluid_cell_filled"}]},
              "models/item/fluid_cell.json")
    save_json(cell("fluid_cell", "fluid_cell_window"), "models/item/fluid_cell_filled.json")
    for item in handheld + flat:
        save_json({"parent": "item/handheld" if item in handheld else "item/generated",
                   "textures": {"layer0": f"{MOD}:items/{item}"}}, f"models/item/{item}.json")


# ---------------------------------------------------------------- recipes

def recipes():
    for old in (ROOT / "recipes").glob("*.json"):
        old.unlink()

    def ingredient(name):
        if name.startswith("%"):  # a crafting tool: any damage, given back worn
            return {"item": f"{MOD}:{name[1:]}", "data": 32767}
        if name.startswith("@"):
            return {"item": f"{MOD}:{name[1:]}"}
        if ":" in name:
            item, _, meta = name.partition("@")
            # Items with subtypes (coal, anvil) need their metadata spelled out.
            return {"item": item, "data": int(meta)} if meta else {"item": item}
        return {"type": "forge:ore_dict", "ore": name}

    def result(name, count):
        return {"item": f"{MOD}:{name}", "count": count}

    def shaped(name, rows, count=1, file=None, **keys):
        used = set("".join(rows)) - {" "}
        assert used == set(keys), (name, used, set(keys))
        save_json({"type": "forge:ore_shaped", "pattern": rows, "key": {k: ingredient(v) for k, v in keys.items()},
                   "result": result(name, count)}, f"recipes/{file or name}.json")

    ore = ore_name
    has_ingot = lambda m: "ingot" in m["forms"] or "ingot" in m.get("vanilla", {})

    def shapeless(name, inputs, count=1, file=None):
        save_json({"type": "forge:ore_shapeless", "ingredients": [ingredient(i) for i in inputs],
                   "result": result(name, count)}, f"recipes/{file or name}.json")

    # Materials: storage blocks, nuggets and small dusts go both ways
    for material in MATERIALS:
        metal, forms = material["name"], material["forms"]
        if "block" in forms:
            shaped(f"{metal}_block", ["III", "III", "III"], I=ore("ingot", metal))
        if "ingot" in forms and ("block" in forms or "block" in material.get("vanilla", {})):
            shapeless(f"ingot_{metal}", [ore("block", metal)], 9, f"ingot_{metal}_from_block")
        if "nugget" in forms:
            shapeless(f"nugget_{metal}", [ore("ingot", metal)], 9)
        if "ingot" in forms and ("nugget" in forms or "nugget" in material.get("vanilla", {})):
            shaped(f"ingot_{metal}", ["NNN", "NNN", "NNN"], 1, f"ingot_{metal}_from_nuggets", N=ore("nugget", metal))
        if "dust_small" in forms and "dust" in forms:
            shapeless(f"dust_small_{metal}", [ore("dust", metal)], 4)
            shaped(f"dust_{metal}", ["SS", "SS"], 1, f"dust_{metal}_from_small", S=ore("dust_small", metal))
    for metal in having("rod"):  # by hand two ingots make one rod; the wire mill gets one from each ingot
        shaped(f"rod_{metal}", ["I", "I"], I=ore("ingot", metal))
    for metal in having("gear"):
        shaped(f"gear_{metal}", [" P ", "PIP", " P "], P=ore("plate", metal), I="ingotIron")
    shaped("copper_cable", ["SSS", "CCC", "SSS"], 6, S="minecraft:string", C="ingotCopper")
    for metal in ("copper", "gold", "electrum"):
        shaped(f"{metal}_cable", ["SSS", "WWW", "SSS"], 6, f"{metal}_cable_from_wire",
               S="minecraft:string", W=ore("wire", metal))
    shaped("item_pipe", ["PPP", "GRG", "PPP"], 8, P="plateTin", G="blockGlass", R="dustRedstone")
    shaped("fluid_pipe", ["PPP", "GRG", "PPP"], 8, P="plateCopper", G="blockGlass", R="dustRedstone")
    shaped("gas_pipe", ["PPP", "SRS", "PPP"], 8, P="plateLead", S="slimeball", R="dustRedstone")
    shaped("fluid_cell", [" P ", "PGP", " P "], 4, P="plateTin", G="paneGlass")
    shaped("coil", ["WWW", "WIW", "WWW"], W="wireCopper", I="ingotIron")
    shaped("heating_coil", ["WWW", "WPW", "WWW"], W="wireNickel", P="plateInvar")

    # Components
    shaped("motor", [" W ", "RIR", " W "], W="@copper_cable", R="dustRedstone", I="stickIron")
    shaped("motor", ["PCP", "RIR", "PCP"], 4, "motor_from_coil", P="plateIron", C="@coil", R="dustRedstone", I="ingotIron")
    # Circuits come in generations: relays for class I, vacuum tubes for the electronic circuit.
    shaped("relay", [" W ", "SLS", "PPP"], W="wireCopper", S="stickIron", L="@coil", P="plateIron")
    shaped("circuit", ["RVR", "WPW"], R="dustRedstone", V="@vacuum_tube", W="wireCopper", P="plateTin")
    shaped("advanced_circuit", ["GSG", "WCW", "GSG"], G="dustGlowstone", S="@silicon", W="wireElectrum", C="@circuit")
    shaped("machine_casing", ["III", "I I", "III"], I="ingotIron")
    shaped("steel_casing", ["SIS", "I I", "SIS"], 4, S="plateSteel", I="plateIron")
    shaped("heat_casing", ["BPB", "P P", "BPB"], 4, B="minecraft:brick_block", P="plateInvar")
    shaped("machine_port", ["WHW", "PCP", "WEW"], 2, W="@copper_cable", H="minecraft:hopper", P="plateIron",
           C="@machine_casing", E="@circuit")
    # Hatches: one job each, cheaper than the universal port
    shaped("input_bus", [" H ", "PCP"], H="minecraft:hopper", P="plateIron", C="@machine_casing")
    shaped("output_bus", ["PCP", " H "], H="minecraft:hopper", P="plateIron", C="@machine_casing")
    shaped("input_hatch", [" B ", "PCP"], B="minecraft:bucket", P="plateTin", C="@machine_casing")
    shaped("output_hatch", ["PCP", " B "], B="minecraft:bucket", P="plateTin", C="@machine_casing")
    shaped("energy_input_ii", ["W W", "LCL"], W="@gold_cable", L="@coil", C="@machine_casing")
    shaped("energy_input_iii", ["WKW", "TCT"], W="@electrum_cable", K="@transformer_core", T="@energy_input_ii",
           C="@steel_casing")
    shaped("energy_output", ["LCL", "W W"], W="@gold_cable", L="@coil", C="@machine_casing")
    shaped("chimney", ["P P", "P P", "PCP"], P="plateIron", C="@machine_casing")
    shaped("flue_scrubber", ["PFP", "WMW", "PCP"], P="plateSteel", F="@fluid_pipe", W="@coil", M="@chimney", C="@machine_casing")

    # The workshop: hand tools, shafts and steam, before any electricity
    shaped("forge_hammer", ["III", "III", " S "], I="ingotIron", S="stickWood")
    shaped("mortar", ["  S", "F F", " F "], S="stickWood", F="stone")
    for material in MATERIALS:
        metal = material["name"]
        if "plate" in material["forms"] and has_ingot(material):
            shapeless(f"plate_{metal}", ["%forge_hammer", ore("ingot", metal), ore("ingot", metal)], 1,
                      f"plate_{metal}_by_hammer")
        if "dust" in material["forms"] and has_ingot(material):
            shapeless(f"dust_{metal}", ["%mortar", ore("ingot", metal)], 1, f"dust_{metal}_by_mortar")
    shapeless("dust_coal", ["%mortar", "minecraft:coal@0"], 1, "dust_coal_by_mortar")
    shapeless("dust_bronze", ["dustCopper", "dustCopper", "dustCopper", "dustTin"], 4, "dust_bronze_mix")
    shaped("belt", ["LL", "LL"], 2, L="leather")
    shaped("shaft", ["R", "R", "R"], 4, R="stickIron")
    shaped("gearbox", ["PGP", "GSG", "PGP"], P="plateBronze", G="gearBronze", S="@shaft")
    shaped("bronze_casing", ["P P", " B ", "P P"], 4, P="plateBronze", B="ingotBronze")
    shapeless("firebrick", ["minecraft:brick", "minecraft:brick", "minecraft:clay_ball", "sand"], 2)
    shaped("firebrick_casing", ["FF", "FF"], F="@firebrick")
    shaped("boiler", ["PPP", "P P", "BFB"], P="plateIron", B="minecraft:brick_block", F="minecraft:furnace")
    shaped("steam_engine", ["PGP", "SCS", "PRP"], P="plateIron", G="gearBronze", S="@shaft", C="@bronze_casing",
           R="minecraft:piston")
    shaped("shaft_output", [" S ", "GCG"], S="@shaft", G="gearBronze", C="@bronze_casing")
    shaped("millstone", ["SSS", "GCG", "SSS"], S="stone", G="gearBronze", C="@bronze_casing")
    shaped("crank_press", ["PRP", "GCG", "PBP"], P="plateBronze", R="minecraft:piston", G="gearBronze",
           C="@bronze_casing", B="minecraft:anvil@0")
    shaped("lathe", ["RRR", "GCG", "PPP"], R="stickWroughtIron", G="gearBronze", C="@bronze_casing", P="plateBronze")
    shaped("power_hammer", ["PHP", "GCG", "PBP"], P="plateIron", H="%forge_hammer", G="gearBronze",
           C="@bronze_casing", B="minecraft:anvil@0")
    shaped("crucible", ["F F", "F F", "FCF"], F="@firebrick", C="minecraft:cauldron")
    shaped("dynamo", ["PWP", "SLS", "PWP"], P="plateWroughtIron", W="wireCopper", S="@shaft", L="@coil")
    shaped("spare_tubes", ["PPP"], P="plateCopper")

    # Power: the first electric generators come after the dynamo
    shaped("generator", ["RWR", "ICI", "DFD"], R="dustRedstone", W="@copper_cable", I="ingotIron",
           C="@machine_casing", F="minecraft:furnace", D="@dynamo")
    shaped("geothermal_generator", ["GBG", "GAG", "PWP"], G="blockGlass", B="minecraft:bucket", A="@generator",
           P="plateBronze", W="@coil")
    shaped("wind_turbine", ["PPP", "LML", "DCD"], P="plateIron", L="@coil", M="@motor", C="@machine_casing", D="@dynamo")
    shaped("river_turbine", ["GPG", "LCL", "GDG"], G="gearSteel", P="plateSteel", L="@coil", C="@machine_casing", D="@dynamo")
    shaped("solar_panel", ["GGG", "PEP", "BCB"], G="blockGlass", P="plateCopper", E="@relay", B="plateBronze",
           C="@machine_casing")
    shaped("advanced_solar_panel", ["SSS", "SES", "SSS"], S="@solar_panel", E="@advanced_circuit")
    shaped("battery_box", ["LWL", "TCT", "LEL"], L="plateLead", W="@copper_cable", T="plateTin",
           C="@machine_casing", E="@relay")
    shaped("energy_cell", ["PAP", "ABA", "PEP"], P="plateSteel", A="@battery", B="@battery_box", E="@advanced_circuit")

    # Machines
    shaped("crusher", ["FFF", "MCM", " E "], F="minecraft:flint", M="@motor", C="@machine_casing", E="@relay")
    shaped("electric_furnace", [" E ", "WCW", "RFR"], E="@relay", W="@copper_cable", C="@machine_casing",
           R="dustRedstone", F="minecraft:furnace")
    shaped("press", [" P ", "MCM", " E "], P="minecraft:piston", M="@motor", C="@machine_casing", E="@relay")
    shaped("alloy_smelter", ["PEP", "FCF", "WWW"], P="plateIron", E="@relay", F="minecraft:furnace",
           C="@machine_casing", W="@copper_cable")
    shaped("wire_mill", ["GPG", "MCM", " E "], G="gearBronze", P="plateIron", M="@motor", C="@machine_casing", E="@relay")
    shaped("ore_washer", ["PBP", "MCM", " E "], P="plateTin", B="minecraft:bucket", M="@motor", C="@machine_casing",
           E="@relay")
    shaped("centrifuge", ["GLG", "MCM", "PEP"], G="gearBronze", L="@coil", M="@motor", C="@machine_casing",
           P="plateBronze", E="@circuit")
    shaped("electrolyzer", ["GEG", "WCW", "PBP"], G="blockGlass", E="@circuit", W="wireGold", C="@machine_casing",
           P="plateLead", B="minecraft:bucket")
    shaped("power_converter", ["PRP", "WMW", "PDP"], P="plateTin", R="@relay", W="@gold_cable", M="@machine_casing",
           D="dustRedstone")
    shaped("small_transformer", ["PWP", "CMC", "PWP"], P="plateIron", W="@gold_cable", C="@coil", M="@machine_casing")
    # Class III needs a core of silicon steel: the substation era
    shaped("medium_transformer", ["PWP", "TKT", "PWP"], P="plateSteel", W="@electrum_cable", T="@small_transformer",
           K="@transformer_core")
    # Spare parts: a worn part of a machine is swapped for one of these
    shapeless("spare_winding", ["wireCopper", "wireCopper", "wireCopper", "plateIron", "dustRedstone"])
    shaped("spare_drive", ["SGS"], S="stickIron", G="gearBronze")
    shapeless("spare_heater", ["wireCopper", "wireCopper", "plateIron", "minecraft:brick"])
    shapeless("spare_electrodes", ["stickIron", "stickCopper", "wireGold"])
    shaped("blast_furnace", ["PKP", "KCK", "PEP"], P="plateInvar", K="@heating_coil", C="@machine_casing", E="@circuit")
    shaped("industrial_crusher", ["GEG", "MCM", "GDG"], G="gearSteel", E="@advanced_circuit", M="@motor", C="@crusher",
           D="gemDiamond")
    shaped("industrial_furnace", ["KEK", "KFK", "PPP"], K="@heating_coil", E="@advanced_circuit",
           F="@electric_furnace", P="plateSteel")
    shaped("large_generator", ["PEP", "LGL", "PPP"], P="plateSteel", E="@advanced_circuit", L="@coil", G="@generator")

    # The shop
    for metal in INSULATED[:2]:
        shapeless(f"insulated_{metal}_cable", [f"@{metal}_cable"] * 4 + ["itemRubber"], 4)
        shapeless(f"insulated_{metal}_cable", [f"@{metal}_cable"] * 4 + ["@bitumen"], 4, f"insulated_{metal}_cable_bitumen")
    shapeless("marked_asphalt", ["@asphalt"] * 4 + ["dyeWhite"], 4)
    shaped("induction_coil", ["LPL", "PSP", "LPL"], 2, L="@coil", P="plateCopper", S="@steel_casing")
    shaped("fitter_bench", ["PPP", "WTW", "W W"], P="plateIron", W="plankWood", T="minecraft:crafting_table")
    shaped("cutter", ["PGP", "MCM", " R "], P="plateSteel", G="gearSteel", M="@motor", C="@machine_casing", R="@relay")
    shaped("bender", ["IPI", "MCM", " R "], I="ingotSteel", P="minecraft:piston", M="@motor", C="@machine_casing", R="@relay")
    shaped("mixer", ["GSG", "MCM", "PRP"], G="blockGlass", S="stickSteel", M="@motor", C="@machine_casing", P="plateIron",
           R="@relay")
    shaped("caster", ["PFP", "HCH", "PRP"], P="plateSteel", F="minecraft:cauldron", H="@heating_coil", C="@machine_casing",
           R="@relay")
    shaped("assembler", ["RTR", "MCM", "PRP"], R="@relay", T="minecraft:crafting_table", M="@motor", C="@steel_casing",
           P="plateSteel")
    shaped("induction_furnace", ["KRK", "WCW", "PRP"], K="@induction_coil", R="@relay", W="@insulated_gold_cable",
           C="@steel_casing", P="plateSteel")
    shaped("distribution_board", ["PFP", "RCR", "PWP"], P="plateSteel", F="@fuse", R="@relay", C="@machine_casing",
           W="@insulated_gold_cable")
    shaped("vacuum_pump", ["PBP", "MCM", "PFP"], P="plateSteel", B="@glass_bulb", M="@motor", C="@machine_casing",
           F="@fluid_pipe")
    shaped("steel_die", [" P ", "P P", " P "], P="plateSteel")
    shaped("diamond_die", [" P ", "PDP", " P "], P="plateSteel", D="gemDiamond")
    shaped("fuse", ["G", "W", "G"], 4, G="paneGlass", W="wireCopper")
    shaped("heavy_fuse", ["G", "W", "G"], 4, G="paneGlass", W="wireGold")
    for shape, pattern in (("plate", "plateIron"), ("rod", "stickIron"), ("gear", "gearBronze"), ("bulb", "minecraft:glass_bottle@0")):
        shaped(f"mold_{shape}", [" P ", "PXP", " P "], P="plateSteel", X=pattern)
    shapeless("spare_winding_insulated", ["wireCopper", "wireCopper", "wireCopper", "plateIron", "dustRedstone",
                                          "itemRubber", "itemRubber"])
    shaped("spare_drive_steel", ["SGS"], S="stickSteel", G="gearSteel")
    shapeless("spare_heater_nichrome", ["wireNichrome", "wireNichrome", "plateIron", "@firebrick"])

    # The substation era
    shaped("transformer_core", ["PPP", "LIL", "PPP"], P="plateSiliconSteel", L="@coil", I="ingotSiliconSteel")
    shaped("radiator", ["PFP", "P P", "PFP"], 2, P="plateAluminium", F="@fluid_pipe")
    shaped("lattice_mast", ["S S", "SPS", "S S"], 4, S="stickSteel", P="plateSteel")
    shaped("pylon", [" I ", "SPS", " S "], 2, I="@porcelain_insulator", S="stickSteel", P="plateSteel")
    shaped("line_wire", ["AAA", "ASA", "AAA"], 4, A="wireAluminium", S="stickSteel")
    shapeless("porcelain_blend", ["minecraft:clay_ball", "minecraft:clay_ball", "gemQuartz", "dustFeldspar"], 2)
    shaped("power_fuse", ["C", "W", "C"], 2, C="@porcelain_insulator", W="wireElectrum")
    shaped("refinery", ["PTP", "HMH", "PEP"], P="plateSteel", T="@fluid_pipe", H="@heating_coil", M="@steel_casing",
           E="@circuit")
    shaped("chemical_reactor", ["GEG", "MCM", "LTL"], G="blockGlass", E="@circuit", M="@motor", C="@steel_casing",
           L="plateLead", T="@fluid_pipe")
    shaped("electrolytic_bath", ["WEW", "LCL", "LTL"], W="@electrum_cable", E="@transistor_circuit", L="plateLead",
           C="@steel_casing", T="@fluid_pipe")
    shaped("substation", ["KEK", "RCR", "PEP"], K="@transformer_core", E="@transistor_circuit", R="@radiator",
           C="@steel_casing", P="plateSiliconSteel")
    shaped("repair_manipulator", ["PEP", "GMG", "PHP"], P="plateSteel", E="@circuit", G="gearSteel",
           M="@machine_casing", H="minecraft:hopper")

    # The power plant era
    shaped("insulated_aluminium_cable", ["PPP", "WWW", "PPP"], 6, P="@plastic_sheet", W="wireAluminium")
    shaped("energy_input_iv", ["WKW", "TCT"], W="@insulated_aluminium_cable", K="@transistor_circuit",
           T="@energy_input_iii", C="@turbine_casing")
    shaped("boiler_tubes", ["PFP", "FHF", "PFP"], 2, P="plateStainlessSteel", F="@fluid_pipe", H="@heat_casing")
    shaped("turbine_casing", ["PSP", "S S", "PSP"], 4, P="plateStainlessSteel", S="plateSteel")
    shaped("spare_blades", [" P ", "PRP", " P "], 2, P="plateTitanium", R="stickTitanium")
    shaped("turbine_rotor", [" B ", "BRB", " B "], B="@spare_blades", R="stickStainlessSteel")
    shaped("water_turbine", ["PBP", "BLB", "PBP"], P="plateStainlessSteel", B="@spare_blades", L="@coil")
    shaped("reactor_core", ["ZPZ", "PMP", "ZPZ"], Z="plateZirconium", P="plateStainlessSteel", M="@microcircuit")
    shaped("oil_derrick", ["LML", "PCP", "GEG"], L="@lattice_mast", M="@motor", P="plateSteel", C="@steel_casing",
           G="gearSteel", E="@advanced_circuit")
    shaped("distillation_column", ["PTP", "HCH", "PEP"], P="plateSteel", T="@fluid_pipe", H="@heating_coil",
           C="@steel_casing", E="@advanced_circuit")
    shaped("waste_outlet", ["P P", "PFP", "PBP"], P="plateIron", F="@fluid_pipe", B="minecraft:iron_bars")
    shaped("remediation_station", ["SFS", "CMC", "SPS"], S="plateSteel", F="@fluid_pipe", C="@transistor_circuit",
           M="@machine_casing", P="@motor")
    shaped("extruder", ["PHP", "MCM", "PGP"], P="plateSteel", H="@heating_coil", M="@motor", C="@machine_casing",
           G="gearSteel")
    shaped("injection_molder", ["PHP", "TCT", "PMP"], P="plateSteel", H="@heating_coil", T="minecraft:piston",
           C="@machine_casing", M="@motor")
    for shape, pattern in (("sheet", "@plastic_sheet"), ("tube", "@fluid_pipe"), ("coating", "@insulated_copper_cable")):
        shaped(f"extrusion_die_{shape}", ["IPI", "PXP", "IPI"], I="ingotSteel", P="plateSteel", X=pattern)
    for shape, pattern in (("gear", "gearSteel"), ("board", "@plastic_board"), ("panel", "@plastic_sheet"),
                           ("grate", "minecraft:iron_bars")):
        shaped(f"injection_mold_{shape}", ["PPP", "PXP", "PPP"], P="plateSteel", X=pattern)
    shaped("spare_drive_plastic", ["GSG"], G="@plastic_gear", S="stickSteel")
    shapeless("spare_winding_fluoroplastic", ["wireCopper", "wireCopper", "wireCopper", "plateIron", "dustRedstone",
                                              "@fluoroplastic_pellets", "@fluoroplastic_pellets"])
    shaped("plastic_ladder", ["T T", "TTT", "T T"], 8, T="@plastic_tube")
    # 1.15: logistics
    shaped("conveyor_belt", ["RRR", "SPS"], 6, R="itemRubber", S="stickIron", P="plateIron")
    shaped("conveyor_drive", ["PGP", "MCM", "PRP"], P="plateIron", G="gearBronze", M="@motor", C="@machine_casing", R="@relay")
    shaped("transfer_arm", ["SMS", "GRG", "PCP"], S="stickIron", M="@motor", G="gearBronze", R="@relay", P="plateIron",
           C="@machine_casing")
    shaped("item_sorter", ["PHP", "RCR", "PHP"], P="plateIron", H="minecraft:hopper", R="@relay", C="@machine_casing")
    # 1.16: controller
    shaped("controller", ["PRP", "CMC", "PRP"], P="plateIron", R="@relay", C="@circuit", M="@machine_casing")
    # 1.18: agro
    shaped("greenhouse", ["GLG", "CMC", "PTP"], G="blockGlass", L="minecraft:glowstone", C="@circuit", M="@machine_casing", P="plateIron", T="@fluid_pipe")
    shaped("hydroponics", ["GLG", "TMT", "PCP"], G="blockGlass", L="dustGlowstone", T="@fluid_pipe", M="@machine_casing", P="plateIron", C="@circuit")
    # 1.17: sun and hydrogen
    shaped("panel_brush", ["  W", " S ", "S  "], W="wool", S="stickWood")
    shaped("gas_holder", ["PIP", "I I", "PTP"], P="plateSteel", I="plateIron", T="@gas_pipe")
    shaped("fuel_cell", ["PTP", "CMC", "PWP"], P="plateIron", T="@gas_pipe", C="@circuit", M="@machine_casing", W="wireGold")
    for d in DYES:
        dye = "dye" + DYE_ORE.get(d, "".join(w.capitalize() for w in d.split("_")))
        shaped(f"plastic_panel_{d}", ["PPP", "PDP", "PPP"], 8, file=f"plastic_panel_{d}", P="blockPlasticPanel", D=dye)
    shaped("fluid_pipe", ["TTT", "GRG", "TTT"], 12, file="fluid_pipe_plastic", T="@plastic_tube", G="blockGlass", R="dustRedstone")
    shaped("gas_pipe", ["TTT", "SRS", "TTT"], 12, file="gas_pipe_plastic", T="@plastic_tube", S="slimeball", R="dustRedstone")
    shaped("spare_drive", ["SGS"], file="spare_drive_plastic_gear", S="stickIron", G="@plastic_gear")
    shaped("polymerizer", ["PGP", "TCT", "PHP"], P="plateSteel", G="blockGlass", T="@fluid_pipe", C="@machine_casing",
           H="@heating_coil")
    shaped("cracker", ["PHP", "TCT", "PEP"], P="plateInvar", H="@heating_coil", T="@fluid_pipe", C="@machine_casing",
           E="@advanced_circuit")
    shaped("diesel_generator", ["PTP", "MGM", "PCP"], P="plateSteel", T="@fluid_pipe", M="@motor", G="@generator",
           C="@circuit")
    # 1.7: mining
    shaped("quarry_marker", [" R ", " S ", " S "], 4, R="dustRedstone", S="stickIron")
    shaped("quarry", ["PDP", "MCM", "PEP"], P="plateSteel", D="minecraft:diamond_pickaxe", M="@motor",
           C="@machine_casing", E="@circuit")
    shaped("drill_head", ["SDS", "DTD", "SGS"], S="plateSteel", D="gemDiamond", T="ingotTungsten", G="gearSteel")
    shaped("ore_drill", ["PHP", "MCM", "PEP"], P="plateSteel", H="@drill_head", M="@motor", C="@steel_casing",
           E="@advanced_circuit")
    shaped("cryo_cooler", ["PFP", "FCF", "PRP"], P="plateAluminium", F="@fluid_pipe", C="@cryostat_casing", R="@radiator")
    shaped("spare_filters", ["PWP", "WSW", "PWP"], 2, P="plateAluminium", W="minecraft:wool@32767", S="@plastic_sheet")
    shaped("spare_vessel", ["ZPZ", "P P", "ZPZ"], Z="plateZirconium", P="plateStainlessSteel")
    shaped("cleanroom_panel", ["PPP", "PGP", "PPP"], 4, P="plateAluminium", G="blockGlass")
    shaped("cleanroom_filter", ["WWW", "PMP", "WWW"], 2, W="minecraft:wool@0", P="plateAluminium", M="@motor")
    shaped("high_pressure_boiler", ["PTP", "TFT", "PCP"], P="plateStainlessSteel", T="@boiler_tubes",
           F="minecraft:furnace", C="@transistor_circuit")
    shaped("steam_turbine", ["PRP", "CTC", "PWP"], P="plateStainlessSteel", R="@turbine_rotor", C="@transistor_circuit",
           T="@turbine_casing", W="@insulated_aluminium_cable")
    shaped("river_dam", ["KWK", "CTC", "KWK"], K="@concrete", W="@water_turbine", C="@transistor_circuit", T="@hydro_turbine")
    shaped("hydro_turbine", ["KWK", "CTC", "KEK"], K="@concrete", W="@water_turbine", C="@transistor_circuit",
           T="@turbine_casing", E="@insulated_aluminium_cable")
    shaped("nuclear_reactor", ["ZMZ", "KCK", "ZMZ"], Z="plateZirconium", M="@microcircuit", K="@concrete",
           C="@reactor_core")
    shaped("photolithograph", ["LGL", "MCM", "PTP"], L="dustGlowstone", G="blockGlass", M="@motor",
           C="@cleanroom_panel", P="plateStainlessSteel", T="@transistor_circuit")

    # The grid era
    shaped("superconducting_cable", ["SPS", "WWW", "SPS"], 6, S="plateStainlessSteel", P="@plastic_sheet",
           W="wireSuperconductor")
    shaped("superconducting_cable", ["SPS", "WWW", "SPS"], 9, file="superconducting_cable_fluoroplastic",
           S="plateStainlessSteel", P="@fluoroplastic_pellets", W="wireSuperconductor")
    shaped("cryostat_casing", ["PSP", "S S", "PSP"], 4, P="plateStainlessSteel", S="@plastic_sheet")
    shaped("cryostat_casing", ["PSP", "S S", "PSP"], 8, file="cryostat_casing_fluoroplastic", P="plateStainlessSteel",
           S="@fluoroplastic_pellets")
    shaped("cold_box", ["AFA", "FRF", "AFA"], A="plateAluminium", F="@fluid_pipe", R="@radiator")
    shaped("battery_module", ["BBB", "TCT", "BBB"], B="@battery", T="@transistor_circuit", C="@steel_casing")
    shaped("superconducting_coil", ["WWW", "WCW", "WWW"], W="wireSuperconductor", C="@cryostat_casing")
    shaped("dispatch_screen", ["GGG", "MCM"], 3, G="blockGlass", M="@microcircuit", C="@machine_casing")
    shaped("energy_input_v", ["WKW", "TCT"], W="@superconducting_cable", K="@microcircuit",
           T="@energy_input_iv", C="@cryostat_casing")
    shaped("cryogenic_plant", ["PKP", "MCM", "PTP"], P="plateStainlessSteel", K="@cold_box", M="@motor",
           C="@cryostat_casing", T="@microcircuit")
    shaped("heat_exchanger", ["PTP", "BCB", "PTP"], P="plateStainlessSteel", T="@boiler_tubes", B="@fluid_pipe",
           C="@heat_casing")
    shaped("cooling_tower", ["KFK", "KCK", "KPK"], K="@concrete", F="@fluid_pipe", C="@transistor_circuit", P="plateSteel")
    shaped("pumped_storage", ["KWK", "CTC", "KEK"], K="@concrete", W="@water_turbine", C="@microcircuit",
           T="@transformer_core", E="@insulated_aluminium_cable")
    shaped("battery_array", ["BTB", "KCK", "BEB"], B="@battery_module", T="@microcircuit", K="@transformer_core",
           C="@steel_casing", E="@insulated_aluminium_cable")
    shaped("superconducting_store", ["SMS", "KCK", "SMS"], S="@superconducting_coil", M="@microcircuit",
           K="@cold_box", C="@cryostat_casing")
    # The finale
    shaped("tower_frame", ["TST", "S S", "TST"], 4, T="plateTitanium", S="plateStainlessSteel")
    shaped("insulator_stack", ["P", "S", "P"], 2, P="@porcelain_insulator", S="plateStainlessSteel")
    shaped("resonance_coil", ["SCS", "KXK", "SCS"], S="@superconducting_coil", C="@resonant_circuit",
           K="@resonance_crystal", X="@cryostat_casing")
    shaped("resonator", ["KCK", "CRC", "KCK"], K="@resonance_crystal", C="@resonant_circuit", R="@resonance_coil")
    shaped("resonance_tower", ["CEC", "FMF", "CDC"], C="@resonant_circuit", E="@energy_input_v", F="@tower_frame",
           M="@microcircuit", D="@dispatch_screen")
    shaped("resonance_receiver", ["ICI", "KMK", "ICI"], I="@porcelain_insulator", C="@resonant_circuit",
           K="@resonance_crystal", M="@machine_casing")
    shaped("dispatcher", ["SSS", "MCM", "PRP"], S="@dispatch_screen", M="@microcircuit", C="@machine_casing",
           P="plateAluminium", R="dustRedstone")

    # Upgrades
    shaped("upgrade_base", ["PWP", "WCW", "PWP"], 2, P="plateTin", W="wireCopper", C="@circuit")
    shaped("upgrade_speed", ["RGR", "MBM", "RGR"], R="dustRedstone", G="plateGold", M="@motor", B="@upgrade_base")
    shaped("upgrade_efficiency", ["SWS", "WBW", "SWS"], S="@silicon", W="wireElectrum", B="@upgrade_base")
    shaped("upgrade_capacity", [" A ", "PBP", " A "], A="@battery", P="plateLead", B="@upgrade_base")
    shaped("upgrade_ejector", [" H ", "PBP", " H "], H="minecraft:hopper", P="minecraft:piston", B="@upgrade_base")

    # Items
    shaped("battery", [" W ", "TLT", "TRT"], W="@copper_cable", T="plateTin", L="plateLead", R="dustRedstone")
    shaped("wrench", ["B B", " B ", " B "], B="ingotBronze")
    shapeless("handbook", ["minecraft:book", "ingotCopper"])
    save_json({"type": "forge:ore_shapeless", "ingredients": [ingredient("plateTin"), ingredient("dustRedstone")],
               "result": {"item": f"{MOD}:programmed_circuit", "data": 1}}, "recipes/programmed_circuit.json")
    shaped("seismic_scanner", [" D ", "PCP", "PBP"], D="minecraft:compass", P="plateIron", C="@circuit", B="@battery")
    shaped("electric_drill", [" S ", "SMS", "EA "], S="plateSteel", M="@motor", E="@circuit", A="@battery")
    shaped("chainsaw", [" SS", "SMS", "EA "], S="plateSteel", M="@motor", E="@circuit", A="@battery")
    shaped("advanced_drill", [" W ", "TDT", "MBM"], W="ingotTungsten", T="plateTitanium", D="@electric_drill", M="@microcircuit", B="@battery")
    shaped("battery_pack", ["LCL", "BWB", "L L"], L="leather", C="@advanced_circuit", B="@battery_box", W="@copper_cable")
    shaped("protective_mask", ["RRR", "G G", "RSR"], R="itemRubber", G="paneGlass", S="@sorbent")
    shaped("protective_jacket", ["R R", "PRP", "RRR"], R="itemRubber", P="@pvc_pellets")
    shaped("protective_trousers", ["RPR", "R R", "R R"], R="itemRubber", P="@pvc_pellets")
    shaped("protective_boots", ["P P", "R R"], R="itemRubber", P="@pvc_pellets")
    for metal in ("bronze", "steel"):
        patterns = {"pickaxe": ["III", " S ", " S "], "axe": ["II", "IS", " S"], "shovel": ["I", "S", "S"],
                    "sword": ["I", "I", "S"], "hoe": ["II", " S", " S"]}
        for kind, rows in patterns.items():
            shaped(f"{metal}_{kind}", rows, I=ore("ingot", metal), S="stickWood")


# ---------------------------------------------------------------- translations

def translations():
    blocks = {
        "machine_casing": ("Machine Casing", "Корпус механизма"),
        "steel_casing": ("Steel Casing", "Стальной корпус"),
        "heat_casing": ("Heat-Resistant Casing", "Жаропрочный корпус"),
        "machine_port": ("Multiblock Port", "Порт мультиблока"),
        "input_bus": ("Input Bus", "Входная шина"), "output_bus": ("Output Bus", "Выходная шина"),
        "input_hatch": ("Input Hatch", "Входной люк"), "output_hatch": ("Output Hatch", "Выходной люк"),
        "energy_input_ii": ("Energy Input II", "Энерговвод II"), "energy_input_iii": ("Energy Input III", "Энерговвод III"),
        "energy_output": ("Energy Output", "Энерговывод"), "chimney": ("Chimney", "Дымоход"),
        "copper_cable": ("Copper Cable", "Медный кабель"),
        "gold_cable": ("Gold Cable", "Золотой кабель"),
        "electrum_cable": ("Electrum Cable", "Электрумовый кабель"),
        "item_pipe": ("Item Pipe", "Предметная труба"),
        "fluid_pipe": ("Fluid Pipe", "Жидкостная труба"),
        "gas_pipe": ("Sealed Gas Pipe", "Герметичная газовая труба"),
        "generator": ("Generator", "Генератор"),
        "geothermal_generator": ("Geothermal Generator", "Геотермальный генератор"),
        "wind_turbine": ("Wind Turbine", "Ветрогенератор"),
        "river_turbine": ("River Turbine", "Русловая турбина"),
        "solar_panel": ("Solar Panel", "Солнечная панель"),
        "advanced_solar_panel": ("Advanced Solar Panel", "Улучшенная солнечная панель"),
        "battery_box": ("Battery Box", "Энергохранилище"),
        "power_converter": ("Power Converter", "Преобразователь энергии"),
        "small_transformer": ("Transformer II/I", "Трансформатор II/I"),
        "medium_transformer": ("Transformer III/II", "Трансформатор III/II"),
        "energy_cell": ("Energy Cell", "Большое энергохранилище"),
        "crusher": ("Crusher", "Дробитель"),
        "ore_washer": ("Ore Washer", "Рудомойка"),
        "centrifuge": ("Centrifuge", "Центрифуга"),
        "electric_furnace": ("Electric Furnace", "Электропечь"),
        "press": ("Plate Press", "Пресс"),
        "wire_mill": ("Wire Mill", "Волочильный станок"),
        "alloy_smelter": ("Alloy Smelter", "Сплавная печь"),
        "electrolyzer": ("Electrolyzer", "Электролизёр"),
        "blast_furnace": ("Blast Furnace", "Доменная печь"),
        "industrial_crusher": ("Industrial Crusher", "Промышленный дробитель"),
        "industrial_furnace": ("Industrial Furnace", "Промышленная печь"),
        "large_generator": ("Large Generator", "Большой генератор"),
        "flue_scrubber": ("Flue Scrubber", "Дымоуловитель"),
        "bronze_casing": ("Bronze Casing", "Бронзовый корпус"),
        "firebrick_casing": ("Firebrick Lining", "Шамотная кладка"),
        "shaft": ("Shaft", "Вал"), "gearbox": ("Gearbox", "Редуктор"),
        "shaft_output": ("Shaft Output", "Вал отбора мощности"),
        "boiler": ("Boiler", "Паровой котёл"), "steam_engine": ("Steam Engine", "Паровая машина"),
        "millstone": ("Millstone", "Жернова"), "crank_press": ("Crank Press", "Кривошипный пресс"),
        "lathe": ("Lathe", "Токарный станок"), "power_hammer": ("Power Hammer", "Механический молот"),
        "crucible": ("Crucible Furnace", "Тигельная печь"), "dynamo": ("Dynamo", "Динамо-машина"),
        "tungsten_ore": ("Wolframite Ore", "Вольфрамитовая руда"),
        "insulated_copper_cable": ("Insulated Copper Cable", "Изолированный медный кабель"),
        "insulated_gold_cable": ("Insulated Gold Cable", "Изолированный золотой кабель"),
        "induction_coil": ("Induction Coil", "Индукционная катушка"),
        "fitter_bench": ("Fitter's Bench", "Верстак слесаря"),
        "cutter": ("Cutting Machine", "Режущий станок"), "bender": ("Bending Machine", "Гибочный станок"),
        "mixer": ("Mixer", "Смеситель"), "caster": ("Casting Machine", "Литейная машина"),
        "vacuum_pump": ("Vacuum Pump", "Вакуумный насос"),
        "assembler": ("Assembly Table", "Сборочный стол"), "induction_furnace": ("Induction Furnace", "Индукционная печь"),
        "distribution_board": ("Distribution Board", "Распределительный щит"),
    }
    hint = ("Sneak-click with an empty hand: building preview", "Shift+ПКМ пустой рукой: голограмма постройки")
    multi = lambda en, ru, shape: (f"{en}. Multiblock: {shape[0]}. {hint[0]}", f"{ru}. Мультиблок: {shape[1]}. {hint[1]}")
    tower = ("a 3x3 tower of heat-resistant casings, 4 high, with a hollow core 2 high and a chimney on top",
             "башня 3x3 в 4 блока из жаропрочных корпусов, внутри пустота в 2 блока, сверху дымоход")
    long_ = ("solid, 3 wide, 2 high, 4 deep, of steel casings", "сплошной, 3 в ширину, 2 в высоту, 4 в глубину, из стальных корпусов")
    hollow_heat = ("hollow 3x3x3 cube of heat-resistant casings", "полый куб 3x3x3 из жаропрочных корпусов")
    hollow_steel = ("hollow 3x3x3 cube of steel casings, chimney in the middle of the roof",
                    "полый куб 3x3x3 из стальных корпусов, дымоход в центре крыши")
    engine_shape = ("bronze casings 3 wide, 2 high, 4 deep, hollow 2 blocks behind the controller",
                    "бронзовые корпуса 3 в ширину, 2 в высоту, 4 в глубину, за контроллером пустота в 2 блока")
    crucible_shape = ("firebrick 3x3, 2 high, hollow middle, a chimney above the middle",
                      "шамот 3x3 в 2 блока, середина пустая, над ней дымоход")
    shaft_machine = lambda en, ru, rate: (f"{en}. Driven by a shaft into its back: {rate} RU/t",
                                          f"{ru}. Крутится от вала сзади: {rate} ЕВ/т")
    induction_shape = ("steel floor and roof 3x3, between them a ring of 8 induction coils around an empty core",
                       "стальные пол и крыша 3x3, между ними кольцо из 8 индукционных катушек вокруг пустой середины")
    board_shape = ("a panel of machine casings 3 wide and 2 high, the board in the middle of the bottom row",
                   "панель из корпусов механизма 3 в ширину и 2 в высоту, щит в середине нижнего ряда")
    tile_descriptions = {
        "asphalt": ("Walking and riding on it is about 40% faster. Mixer: bitumen, gravel and sand",
                    "По нему ходят и ездят примерно на 40% быстрее. Смеситель: битум, гравий и песок"),
        "shaft": ("Carries rotation along its length. Right-click with an empty hand: load of the line",
                  "Передаёт вращение вдоль себя. ПКМ пустой рукой: нагрузка линии"),
        "gearbox": ("Joins shafts from all six sides", "Соединяет валы со всех шести сторон"),
        "shaft_output": ("Replaces a casing of the steam engine. A shaft takes the rotation from here",
                         "Ставится вместо корпуса паровой машины. Отсюда вал забирает вращение"),
        "boiler": ("Burns fuel and boils water into steam: 10 mB/t once hot. Never let it run dry",
                   "Сжигает топливо и кипятит воду: 10 mB пара в тик, когда прогреется. Без воды трубы прогорают"),
        "steam_engine": multi("Turns steam into rotation: up to 20 RU/t, 2 mB of steam per RU",
                              "Превращает пар во вращение: до 20 ЕВ/т, 2 mB пара на 1 ЕВ", engine_shape),
        "millstone": shaft_machine("Grinds ore and ingots", "Мелет руду и слитки", 4),
        "crank_press": shaft_machine("Presses plates and wire, squeezes oil from seeds", "Штампует пластины и проволоку, давит масло из семян", 4),
        "lathe": shaft_machine("Turns rods and sticks", "Точит стержни и палки", 3),
        "power_hammer": shaft_machine("Forges wrought iron, breaks stone", "Куёт кованое железо, дробит камень", 6),
        "crucible": multi("Melts steel with fuel heat", "Плавит сталь на жаре топлива", crucible_shape),
        "fitter_bench": ("Right-click with a worn part to refurbish it with a bit of material",
                         "ПКМ изношенной деталью: перебрать её за немного материала"),
        "induction_coil": ("The ring of the induction furnace", "Кольцо индукционной печи"),
        "cutter": ("Cuts rods into bolts, logs into planks, glass into panes. Uses 8 EU/t",
                   "Режет стержни на болты, брёвна на доски, стекло на панели. Расход: 8 EU/т"),
        "bender": ("Bends plates into foil, rods into rings. Uses 8 EU/t",
                   "Гнёт пластины в фольгу, стержни в кольца. Расход: 8 EU/т"),
        "mixer": ("Mixes alloy dusts; plant oil and coal into raw rubber. Uses 6 EU/t",
                  "Смешивает пыль сплавов, из масла и угля делает сырой каучук. Расход: 6 EU/т"),
        "caster": ("Casts metal and glass; the mold in its slot picks the shape. Uses 12 EU/t",
                   "Отливает металл и стекло; форма в слоте задаёт изделие. Расход: 12 EU/т"),
        "vacuum_pump": ("Pumps the air out of vacuum tubes and seals them. Uses 16 EU/t",
                        "Откачивает воздух из электронных ламп и запаивает их. Расход: 16 EU/т"),
        "assembler": ("Puts components together from many parts. Class II: runs class I recipes two at a time",
                      "Собирает детали из многих частей. Класс II: рецепты класса I делает по два сразу"),
        "induction_furnace": multi("Melts tungsten and chrome, alloys nichrome. Class II, 96–120 EU/t",
                                   "Плавит вольфрам и хром, сплавляет нихром. Класс II, 96–120 EU/т", induction_shape),
        "distribution_board": multi("Passes energy from its inputs to its outputs up to the class of the fuse inside. "
                                    "A higher class burns the fuse, not the machines",
                                    "Пропускает энергию со входов на выходы до класса предохранителя внутри. "
                                    "Класс выше сжигает предохранитель, а не машины", board_shape),
        "dynamo": ("Turns rotation into energy: 2 RU into 1 EU, up to 20 RU/t, class I",
                   "Превращает вращение в энергию: 2 ЕВ в 1 EU, до 20 ЕВ/т, класс I"),
        "item_pipe": ("Extracts up to 32 items per second from each side", "Извлекает до 32 предметов в секунду с каждой стороны"),
        "gas_pipe": ("Carries gases only, up to 2000 mB per second from each side",
                     "Переносит только газы, до 2000 mB в секунду с каждой стороны"),
        "electrolyzer": ("Splits water into hydrogen and oxygen. Uses 30 EU/t",
                         "Разлагает воду на водород и кислород. Расход: 30 EU/т"),
        "fluid_pipe": ("Liquids only. Extracts up to 2000 mB per second from each side. Also draws from water and lava sources",
                       "Только жидкости. Извлекает до 2000 mB в секунду с каждой стороны. Качает и из источников воды и лавы"),
        "machine_port": ("Replaces any casing of a multiblock. Passes energy, items and fluids, by the controller's side settings",
                         "Заменяет любой корпус мультиблока. Пропускает энергию, предметы и жидкости по настройкам сторон контроллера"),
        "input_bus": ("Replaces a casing of a multiblock. Takes items into its inputs",
                      "Ставится вместо корпуса мультиблока. Принимает предметы во входные слоты"),
        "output_bus": ("Replaces a casing of a multiblock. Gives out finished items; the ejector pushes them out here",
                       "Ставится вместо корпуса мультиблока. Отдаёт готовые предметы, сюда же выталкивает выгрузчик"),
        "input_hatch": ("Replaces a casing of a multiblock. Takes fluids and gases in",
                        "Ставится вместо корпуса мультиблока. Принимает жидкости и газы"),
        "output_hatch": ("Replaces a casing of a multiblock. Gives out fluids and gases",
                         "Ставится вместо корпуса мультиблока. Отдаёт жидкости и газы"),
        "energy_input_ii": ("Replaces a casing of a multiblock. Takes energy up to class II",
                            "Ставится вместо корпуса мультиблока. Принимает энергию до класса II"),
        "energy_input_iii": ("Takes energy up to class III and raises the multiblock to class III: twice the operations at once",
                             "Принимает энергию до класса III и поднимает мультиблок до класса III: вдвое больше операций сразу"),
        "energy_output": ("Replaces a casing of a generator multiblock. Sends its energy into the grid",
                          "Ставится вместо корпуса мультиблока-генератора. Отдаёт его энергию в сеть"),
        "contaminated_soil": ("Soaked with chemical waste: nothing grows on it, and it poisons whoever walks on it. "
                              "Sorbent or a remediation station makes it dirt again",
                              "Пропитана химическими отходами: на ней ничего не растёт, а кто по ней ходит, отравляется. "
                              "Сорбент или очистная установка снова делают её землёй"),
        "polycarbonate_glass": ("Clear, and holds against explosions like obsidian; comes off whole when broken",
                                "Прозрачное и держит взрывы, как обсидиан; при разрушении выпадает целым"),
        "plastic_grating": ("A floor you see through", "Пол, сквозь который видно"),
        "waste_outlet": ("Takes chemical waste by pipe and pours it out below, 1000 mB a block. Cheap, but the pool poisons "
                         "the soil around it and kills the plants",
                         "Принимает химические отходы по трубе и сливает их под себя, блок на 1000 mB. Дёшево, но лужа "
                         "отравляет землю вокруг и губит растения"),
        "chimney": ("Part of furnaces and generators. Needs open air above it, or a flue scrubber",
                    "Часть печей и генераторов. Над ним должно быть пусто или стоять дымоуловитель"),
        "flue_scrubber": ("Set it on top of a chimney. Washes the smoke with water and an electric field into soot and sulfur, "
                          "more soot from coal, more sulfur from oil. 24 EU/t and 1 mB of water a tick while there is smoke. Class II",
                          "Ставится на дымоход. Промывает дым водой и электрическим полем, выделяя сажу и серу: из угля больше сажи, "
                          "из нефти больше серы. 24 EU/т и 1 mB воды в тик, пока идёт дым. Класс II"),
        "generator": ("Burns furnace fuel: 10 EU/t", "Сжигает печное топливо: 10 EU/т"),
        "geothermal_generator": ("Burns lava: 20 EU/t, 20000 EU per bucket", "Работает на лаве: 20 EU/т, 20000 EU с ведра"),
        "river_turbine": ("Set it in moving water: up to 24 EU/t of class II. Counts the water around it and under it. In a river biome "
                          "all the water moves; elsewhere only flowing water, and a waterfall most. Turbines within 4 blocks share the current",
                          "Ставится в движущуюся воду: до 24 EU/т класса II. Считает воду вокруг и под собой. В речном биоме движется вся вода, "
                          "в другом месте только текущая, а водопад лучше всего. Турбины ближе 4 блоков делят течение"),
        "wind_turbine": ("Up to 6 EU/t, more the higher it stands (from Y=72). Better in rain",
                         "До 6 EU/т, чем выше, тем больше (начиная с Y=72). В дождь сильнее"),
        "solar_panel": ("Up to 1 EU/t at noon under a clear sky; less in the morning, in rain and with dust",
                        "До 1 EU/т в полдень при ясном небе; меньше утром, в дождь и от пыли"),
        "advanced_solar_panel": ("Up to 8 EU/t at noon under a clear sky; less in the morning, in rain and with dust",
                                 "До 8 EU/т в полдень при ясном небе; меньше утром, в дождь и от пыли"),
        "power_converter": ("Joins EU to Forge Energy (FE) of other mods. Front: FE, other sides: EU class II. "
                            "EU comes out at class II, too much for class I machines without a transformer. Sneak-right-click with an empty hand: EU to FE or FE to EU",
                            "Связывает EU с Forge Energy (FE) других модов. Перед: FE, остальные стороны: EU класса II. "
                            "EU выходит классом II: машинам класса I нужен трансформатор. Shift+ПКМ пустой рукой: EU в FE или FE в EU"),
        "battery_box": ("Stores 40000 EU, outputs up to 32 EU/t, at first through the front. Charges items",
                        "Хранит 40000 EU, отдаёт до 32 EU/т, сначала через лицевую сторону. Заряжает предметы"),
        "energy_cell": ("Stores 400000 EU, outputs up to 128 EU/t, at first through the front. Charges items",
                        "Хранит 400000 EU, отдаёт до 128 EU/т, сначала через лицевую сторону. Заряжает предметы"),
        "small_transformer": ("Front: class II, other sides: class I. Sneak-right-click with an empty hand: step up or down",
                              "Перед: класс II, остальные стороны: класс I. Shift+ПКМ пустой рукой: понижать или повышать"),
        "medium_transformer": ("Front: class III, other sides: class II. Sneak-right-click with an empty hand: step up or down",
                               "Перед: класс III, остальные стороны: класс II. Shift+ПКМ пустой рукой: понижать или повышать"),
        "crusher": ("Turns one ore into two crushed ores. Uses 2 EU/t", "Дробит одну руду на две дроблёные. Расход: 2 EU/т"),
        "ore_washer": ("Cleans crushed ore, needs water. Uses 3 EU/t", "Очищает дроблёную руду, нужна вода. Расход: 3 EU/т"),
        "centrifuge": ("Separates purified ore into dust and by-products. Uses 5 EU/t",
                       "Делит очищенную руду на пыль и побочный металл. Расход: 5 EU/т"),
        "electric_furnace": ("Smelts items. Uses 3 EU/t", "Переплавляет предметы. Расход: 3 EU/т"),
        "press": ("Presses ingots into plates. Uses 2 EU/t", "Прессует слитки в пластины. Расход: 2 EU/т"),
        "wire_mill": ("Draws an ingot into two wires (three with a steel die, four with a diamond one), or with circuit #2 "
                      "into a rod. Tungsten, nichrome and superconductor only through a diamond die. Uses 2 EU/t",
                      "Вытягивает слиток в две проволоки (со стальной фильерой в три, с алмазной в четыре), со схемой №2 "
                      "в стержень. Вольфрам, нихром и сверхпроводник только через алмазную фильеру. Расход: 2 EU/т"),
        "alloy_smelter": ("Makes alloys and silicon. Uses 4 EU/t", "Делает сплавы и кремний. Расход: 4 EU/т"),
        "blast_furnace": multi("Makes steel, faster with oxygen. Uses 16 EU/t",
                               "Выплавляет сталь, с кислородом быстрее. Расход: 16 EU/т", tower),
        "industrial_crusher": multi("Crushes 8 items at once, 25% cheaper", "Дробит 8 предметов сразу, на 25% экономнее", long_),
        "industrial_furnace": multi("Smelts 8 items at once, 25% cheaper", "Плавит 8 предметов сразу, на 25% экономнее", hollow_heat),
        "large_generator": multi("Burns furnace fuel: 100 EU/t, twice the energy of the small one",
                                 "Сжигает печное топливо: 100 EU/т, энергии вдвое больше, чем у малого", hollow_steel),
    }
    # English, then Russian: masculine, feminine, genitive
    metals = {m["name"]: (m["en"], m["ru"][0], m["ru"][1], m["ru"][3]) for m in MATERIALS}
    items = {
        "silicon": ("Silicon", "Кремний"), "coil": ("Copper Coil", "Медная катушка"),
        "heating_coil": ("Heating Coil", "Нагревательная катушка"), "motor": ("Electric Motor", "Электромотор"),
        "circuit": ("Electronic Circuit", "Электросхема"), "advanced_circuit": ("Advanced Circuit", "Улучшенная электросхема"),
        "upgrade_base": ("Blank Upgrade", "Заготовка улучшения"), "upgrade_speed": ("Speed Upgrade", "Улучшение: скорость"),
        "upgrade_efficiency": ("Efficiency Upgrade", "Улучшение: экономия"),
        "upgrade_capacity": ("Capacity Upgrade", "Улучшение: ёмкость"),
        "upgrade_ejector": ("Ejector Upgrade", "Улучшение: автовыгрузка"),
        "battery": ("Battery", "Аккумулятор"), "seismic_scanner": ("Seismic Scanner", "Сейсмический сканер"), "programmed_circuit": ("Programmed Circuit", "Программная схема"),
        "fluid_cell": ("Empty Cell", "Пустая капсула"), "spare_winding": ("Spare Winding", "Запасная обмотка"), "spare_drive": ("Spare Drive", "Запасной привод"), "spare_heater": ("Spare Heater", "Запасной нагреватель"), "spare_electrodes": ("Spare Electrodes", "Запасные электроды"), "fluid_cell.filled": ("%s Cell", "Капсула: %s"), "electric_drill": ("Electric Drill", "Электробур"),
        "chainsaw": ("Electric Chainsaw", "Электропила"), "wrench": ("Wrench", "Гаечный ключ"),
        "advanced_drill": ("Advanced Drill", "Улучшенный бур"), "battery_pack": ("Battery Pack", "Аккумуляторный ранец"),
        "protective_mask": ("Gas Mask", "Противогаз"), "protective_jacket": ("Protective Jacket", "Защитная куртка"),
        "protective_trousers": ("Protective Trousers", "Защитные штаны"), "protective_boots": ("Dielectric Boots", "Диэлектрические сапоги"),
        "forge_hammer": ("Forge Hammer", "Кузнечный молот"), "mortar": ("Mortar", "Ступка"),
        "belt": ("Leather Belt", "Кожаный ремень"), "firebrick": ("Firebrick", "Шамотный кирпич"),
        "spare_tubes": ("Spare Fire Tubes", "Запасные жаровые трубы"),
        "relay": ("Relay", "Реле"), "glass_bulb": ("Glass Bulb", "Стеклянная колба"),
        "vacuum_tube": ("Vacuum Tube", "Электронная лампа"),
        "unsealed_tube": ("Unsealed Vacuum Tube", "Незапаянная лампа"),
        "steel_die": ("Steel Drawing Die", "Стальная фильера"), "diamond_die": ("Diamond Drawing Die", "Алмазная фильера"), "raw_rubber": ("Raw Rubber", "Сырой каучук"),
        "rubber": ("Rubber", "Резина"), "fuse": ("Fuse I", "Предохранитель I"), "heavy_fuse": ("Fuse II", "Предохранитель II"),
        "mold_plate": ("Plate Mold", "Форма: пластина"), "mold_rod": ("Rod Mold", "Форма: стержень"),
        "mold_gear": ("Gear Mold", "Форма: шестерня"), "mold_bulb": ("Bulb Mold", "Форма: колба"),
        "extrusion_die_sheet": ("Extrusion Die: Sheet", "Фильера: лист"),
        "extrusion_die_tube": ("Extrusion Die: Tube", "Фильера: трубка"),
        "extrusion_die_coating": ("Extrusion Die: Cable Coating", "Фильера: оболочка кабеля"),
        "injection_mold_gear": ("Injection Mold: Gear", "Пресс-форма: шестерня"),
        "injection_mold_board": ("Injection Mold: Board", "Пресс-форма: плата"),
        "injection_mold_panel": ("Injection Mold: Panel", "Пресс-форма: панель"),
        "injection_mold_grate": ("Injection Mold: Grating", "Пресс-форма: решётка"),
        "spare_winding_insulated": ("Insulated Winding", "Обмотка в изоляции"),
        "spare_drive_steel": ("Steel Drive", "Стальной привод"),
        "spare_heater_nichrome": ("Nichrome Heater", "Нихромовый нагреватель"),
    }
    item_descriptions = {
        "upgrade_speed": ("Works 30% faster, uses 60% more EU/t", "На 30% быстрее, расход EU/т на 60% выше"),
        "upgrade_efficiency": ("Uses 20% less energy", "Расход энергии на 20% ниже"),
        "upgrade_capacity": ("+10000 EU buffer", "Буфер +10000 EU"),
        "upgrade_ejector": ("Moves finished items into neighbouring inventories", "Выгружает готовое в соседние инвентари"),
        "battery": ("Right-click charges the electric tools you carry", "ПКМ заряжает электроинструменты в инвентаре"),
        "seismic_scanner": ("Right-click: lists the ore deposits within 96 blocks, with direction and depth. 1000 EU a scan",
                            "ПКМ: залежи руды в радиусе 96 блоков, с направлением и глубиной. 1000 EU за замер"),
        "spare_winding.desc": ("Every machine has one. Burns from overvoltage and speed upgrades",
                               "Есть у каждой машины. Горит от перегрузки и улучшений скорости"),
        "spare_drive.desc": ("Crushers, presses, mills, washers, centrifuges, generators, wind turbines",
                             "Дробилки, прессы, волочильни, рудомойки, центрифуги, генераторы, ветряки"),
        "spare_heater.desc": ("Furnaces, the alloy smelter, the blast furnace", "Печи, сплавитель, доменная печь"),
        "spare_electrodes.desc": ("The electrolyzer", "Электролизёр"),
        "relay": ("The first generation of circuits: class I machines", "Первое поколение схем: машины класса I"),
        "vacuum_tube": ("The second generation: goes into electronic circuits", "Второе поколение: идёт в электросхемы"),
        "unsealed_tube": ("Still full of air: the vacuum pump pumps it out and seals it",
                          "Внутри ещё воздух: вакуумный насос откачает его и запаяет лампу"),
        "steel_die.desc": ("Goes into the wire mill's circuit slot: three wires from an ingot",
                           "Ставится в слот схемы волочильного станка: три проволоки из слитка"),
        "diamond_die.desc": ("Wire mill: four wires from an ingot; draws tungsten, nichrome and superconductor",
                             "Волочильный станок: четыре проволоки из слитка; тянет вольфрам, нихром и сверхпроводник"),
        "die.uses": ("Ingots left: %s of %s", "Осталось слитков: %s из %s"),
        "mold.desc": ("Goes into the casting machine's mold slot; never used up", "Ставится в слот формы литейной машины; не расходуется"),
        "extrusion_die.desc": ("Goes into the extruder's die slot; never used up", "Ставится в слот фильеры экструдера; не расходуется"),
        "injection_mold.desc": ("Goes into the injection molder's mold slot; never used up",
                                "Ставится в слот пресс-формы термопластавтомата; не расходуется"),
        "fuse.desc": ("Class %s, up to %s EU/t. Goes into a distribution board", "Класс %s, до %s EU/т. Ставится в распределительный щит"),
        "spare.worn": ("Worn: %s%%", "Износ: осталось %s%%"),
        "spare.refurbish": ("Refurbish it on a fitter's bench", "Переберите на верстаке слесаря"),
        "spare.better": ("Better alloy: wears half as fast, takes speed upgrades better",
                         "Лучший сплав: изнашивается вдвое медленнее, легче переносит улучшения скорости"),
        "spare_tubes.desc": ("The boiler. Burn through when it runs dry", "Паровой котёл. Прогорают без воды"),
        "forge_hammer": ("Crafting: two ingots into a plate. Wears out", "В крафте: два слитка в пластину. Изнашивается"),
        "mortar": ("Crafting: an ingot into dust. Wears out", "В крафте: слиток в пыль. Изнашивается"),
        "belt.desc1": ("Right-click two parallel shafts up to 8 blocks apart to link them",
                       "ПКМ по двум параллельным валам до 8 блоков друг от друга: соединить"),
        "belt.desc2": ("Breaking either shaft gives the belt back", "Если сломать вал, ремень вернётся"),
        "spare.desc": ("Right-click a machine to swap its worn part", "ПКМ по машине: заменить изношенную деталь"),
        "fluid_cell.desc": ("Holds 1000 mB of any fluid or gas. Right-click a machine to fill or empty",
                            "Вмещает 1000 mB любой жидкости или газа. ПКМ по машине: наполнить или слить"),
        "programmed_circuit.desc1": ("Goes into a machine's circuit slot and picks the recipe; never used up",
                                     "Ставится в слот схемы машины и выбирает рецепт; не расходуется"),
        "programmed_circuit.desc2": ("Right-click: next number, sneak-right-click: previous",
                                     "ПКМ: следующий номер, Shift+ПКМ: предыдущий"),
        "electric_drill": ("Pickaxe and shovel, 50 EU per block; sneak-right-click: 3x3 mode", "Кирка и лопата, 50 EU за блок; Shift+ПКМ: режим 3x3"),
        "chainsaw": ("Axe, 50 EU per block; fells the whole tree (sneak: one log)", "Топор, 50 EU за блок; валит дерево целиком (крадучись — одно бревно)"),
        "advanced_drill": ("Pickaxe and shovel, 80 EU per block; obsidian three times as fast", "Кирка и лопата, 80 EU за блок; обсидиан втрое быстрее"),
        "battery_pack": ("Worn on the back: charges the electric tools you carry, 256 EU/t", "На спине: заряжает электроинструменты в инвентаре, 256 EU/т"),
        "protective": ("Each piece stops a quarter of radiation, poisoning and shocks; the whole suit, all", "Каждая часть останавливает четверть радиации, отравления и ударов током; весь костюм — всё"),
    }
    tools = {"pickaxe": ("Pickaxe", "кирка", 2), "axe": ("Axe", "топор", 1), "shovel": ("Shovel", "лопата", 2),
             "sword": ("Sword", "меч", 1), "hoe": ("Hoe", "мотыга", 2)}
    lines = [[], []]

    def add(key, texts):
        for target, text in zip(lines, texts):
            target.append(f"{key}={text}")

    add(f"itemGroup.{MOD}", ("Ohmworks", "Ohmworks"))
    for kind, en, ru in (("motor", "Machine whirs", "Работает станок"),
                         ("burner", "Furnace roars", "Гудит печь"),
                         ("bubble", "Electrolyte bubbles", "Бурлит электролит"),
                         ("hum", "Transformer hums", "Гудит трансформатор"),
                         ("turbine", "Turbine whines", "Свистит турбина"),
                         ("pump", "Pump thumps", "Стучит насос"),
                         ("cryo", "Cryogenic hiss", "Шипит криогеника"),
                         ("geiger", "Radiation clicks", "Трещит радиация"),
                         ("belt", "Conveyor rattles", "Стучит конвейер"),
                         ("servo", "Arm swings", "Жужжит перекладчик"),
                         ("click", "Sorter clicks", "Щёлкает сортировщик")):
        add(f"subtitles.{MOD}.machine.{kind}", (en, ru))
    add(f"gui.{MOD}.energy", ("%s / %s EU", "%s / %s EU"))
    add(f"gui.{MOD}.rate", ("%s EU/t", "%s EU/т"))
    add(f"gui.{MOD}.fluid", ("%s: %s / %s mB", "%s: %s / %s mB"))
    add(f"tooltip.{MOD}.cable", ("Carries up to %s EU/t", "Пропускает до %s EU/т"))
    add(f"jei.{MOD}.cost", ("%s EU, %s s", "%s EU, %s с"))
    add(f"jei.{MOD}.chance", ("Chance: %s", "Шанс: %s"))
    add(f"jei.{MOD}.cost_unit", ("%s %s, %s s", "%s %s, %s с"))
    add(f"jei.{MOD}.rate_unit", ("%s %s/t", "%s %s/т"))
    add(f"jei.{MOD}.fuel", ("Needs furnace fuel", "Нужно печное топливо"))
    add(f"jei.{MOD}.tier", ("Class %s", "Класс %s"))
    add(f"gui.{MOD}.board_rate", ("Gives out %s EU/t on average", "Отдаёт в среднем %s EU/т"))
    add(f"tooltip.{MOD}.cable_bare", ("Bare: shocks whoever touches it under load. Right-click with bitumen or rubber to insulate it where it lies",
                                         "Без изоляции: под нагрузкой бьёт током. ПКМ битумом или резиной: заизолировать на месте"))
    add(f"gui.{MOD}.cleanroom_dust", ("Dust %s/l, whole %s%%", "Пыль %s/л, годных %s%%"))
    add(f"gui.{MOD}.substation_temp", ("Heat: %s °C", "Нагрев: %s °C"))
    add(f"gui.{MOD}.substation_temp_cold", ("Heat: %s °C, nitrogen %s", "Нагрев: %s °C, азот %s"))
    add(f"gui.{MOD}.cooler_targets", ("Pylons %s, radiators %s", "Опор %s, радиаторов %s"))
    add(f"gui.{MOD}.dam_water", ("Reservoir: %s blocks moving", "Водохранилище: %s блоков"))
    add(f"gui.{MOD}.dam_turbines", ("Turbines at work: %s of %s", "Работает турбин: %s из %s"))
    add(f"gui.{MOD}.river_flow", ("Moving water: %s blocks", "Движется воды: %s блоков"))
    add(f"gui.{MOD}.river_shared", ("Current shared by %s turbines", "Течение делят %s турбин"))
    add(f"gui.{MOD}.cooler_rate", ("Chilling: %s mB/s", "Охлаждает: %s mB/с"))
    add(f"gui.{MOD}.cooler_idle", ("Nothing beside it to chill", "Рядом нечего охлаждать"))
    add(f"gui.{MOD}.cooler_dry", ("No liquid nitrogen", "Нет жидкого азота"))
    add(f"gui.{MOD}.substation_temp_wet", ("Heat: %s °C, water %s", "Нагрев: %s °C, вода %s"))
    add(f"gui.{MOD}.substation_derated", ("Overheated: gives %s%%", "Перегрев: отдаёт %s%%"))
    add(f"gui.{MOD}.substation_tripped", ("Tripped: cooling to %s °C", "Защита: остывает до %s °C"))
    add(f"tooltip.{MOD}.cable_insulated", ("Insulated: safe to touch", "В изоляции: трогать безопасно"))
    add(f"death.attack.{MOD}.shock", ("%s touched a live cable", "%s схватился за кабель под током"))
    add(f"death.attack.{MOD}.radiation", ("%s took too much radiation", "%s получил смертельную дозу радиации"))
    add(f"msg.{MOD}.radiation", ("§eRadiation!", "§eРадиация!"))
    add(f"msg.{MOD}.drill_wide", ("Mode: 3x3", "Режим: 3x3"))
    add(f"msg.{MOD}.drill_single", ("Mode: one block", "Режим: один блок"))
    add(f"message.{MOD}.part_worn_spare", ("This part is worn: refurbish it on a fitter's bench first",
                                          "Эта деталь изношена: сначала переберите её на верстаке слесаря"))
    add(f"message.{MOD}.bench_hint", ("Hold a worn part and right-click to refurbish it",
                                     "Возьмите изношенную деталь и нажмите ПКМ, чтобы перебрать её"))
    add(f"message.{MOD}.bench_need", ("Refurbishing takes: %s", "Для переборки нужно: %s"))
    add(f"message.{MOD}.bench_done", ("Refurbished: %s", "Перебрано: %s"))
    for unit, texts in {"eu": ("EU", "EU"), "ru": ("RU", "ЕВ"), "heat": ("heat", "жара")}.items():
        add(f"unit.{MOD}.{unit}", texts)
    add(f"gui.{MOD}.rotation", ("Rotation: %s / %s RU", "Вращение: %s / %s ЕВ"))
    add(f"gui.{MOD}.heat_store", ("Heat: %s / %s", "Жар: %s / %s"))
    add(f"gui.{MOD}.rate_ru", ("%s RU/t", "%s ЕВ/т"))
    add(f"gui.{MOD}.rate_heat", ("%s heat/t", "%s жара/т"))
    add(f"gui.{MOD}.boiler_heat", ("Temperature: %s / %s °C", "Температура: %s / %s °C"))
    add(f"gui.{MOD}.rate_steam", ("Steam: %s mB/t", "Пар: %s mB/т"))
    add(f"gui.{MOD}.shaft_out", ("Shaft: %s / %s RU/t", "Вал: %s / %s ЕВ/т"))
    add(f"gui.{MOD}.rate_steam_use", ("Uses %s mB/t of steam", "Тратит %s mB/т пара"))
    add(f"gui.{MOD}.part.oiled", ("Oil: %s / %s mB, wears half as fast", "Масло: %s / %s mB, износ вдвое медленнее"))
    add(f"gui.{MOD}.part.dry", ("No oil: pour plant oil in to halve the wear", "Без масла: залейте растительное масло, износ упадёт вдвое"))
    add(f"message.{MOD}.shaft", ("Shaft line: %s RU/t given, %s RU/t wanted", "Линия валов: даёт %s ЕВ/т, просят %s ЕВ/т"))
    add(f"message.{MOD}.shaft_short", ("Shaft line overloaded: %s RU/t given, %s RU/t wanted, machines slow down",
                                       "Линия перегружена: даёт %s ЕВ/т, просят %s ЕВ/т, машины замедляются"))
    add(f"message.{MOD}.shaft_idle", ("Shaft line at rest", "Линия валов стоит"))
    add(f"message.{MOD}.belt_first", ("Belt: now click the other shaft", "Ремень: теперь кликните второй вал"))
    add(f"message.{MOD}.belt_done", ("Shafts linked by the belt", "Валы соединены ремнём"))
    add(f"message.{MOD}.belt_shafts", ("A belt goes between two shafts", "Ремень натягивается между двумя валами"))
    add(f"message.{MOD}.belt_taken", ("This shaft already has a belt", "На этом валу уже есть ремень"))
    add(f"message.{MOD}.belt_parallel", ("The shafts must lie parallel, side by side", "Валы должны лежать параллельно"))
    add(f"message.{MOD}.belt_far", ("Too far: up to 8 blocks", "Слишком далеко: не больше 8 блоков"))
    add(f"gui.{MOD}.empty", ("Empty", "Пусто"))
    add(f"gui.{MOD}.broken", ("Broken", "Сломано"))
    add(f"gui.{MOD}.parts", ("Parts", "Детали"))
    add(f"gui.{MOD}.parts.title", ("Parts and wear", "Детали и износ"))
    add(f"gui.{MOD}.part.broken", ("Broken: the machine has stopped", "Сломано: машина стоит"))
    add(f"gui.{MOD}.part.worn", ("Worn: works a quarter slower", "Изношено: работает на четверть медленнее"))
    add(f"gui.{MOD}.part.worn_winding", ("Worn: draws a quarter more energy", "Изношена: берёт на четверть больше энергии"))
    add(f"gui.{MOD}.part.spare", ("Replace with: %s", "Замена: %s"))
    add(f"gui.{MOD}.part.wear", ("Wears with work; speed upgrades wear it faster", "Изнашивается в работе; улучшения скорости ускоряют износ"))
    add(f"gui.{MOD}.part.wear_winding", ("Burns from overvoltage and speed upgrades", "Горит от перегрузки и улучшений скорости"))
    for part, texts in {"winding": ("Winding", "Обмотка"), "drive": ("Drive", "Привод"), "heater": ("Heater", "Нагреватель"),
                        "electrodes": ("Electrodes", "Электроды"), "tubes": ("Fire Tubes", "Жаровые трубы")}.items():
        add(f"part.{MOD}.{part}", texts)
    add(f"gui.{MOD}.class", ("Voltage class: %s", "Класс напряжения: %s"))
    add(f"tooltip.{MOD}.cable_class", ("Class %s, loses %s%% per block", "Класс %s, потери %s%% на блок"))
    add(f"tooltip.{MOD}.machine_class", ("Takes voltage class up to %s", "Принимает напряжение до класса %s"))
    add(f"message.{MOD}.part_replaced", ("Replaced: %s", "Заменено: %s"))
    add(f"message.{MOD}.part_intact", ("%s is still new", "%s ещё как новая"))
    add(f"message.{MOD}.part_missing", ("This machine has no such part (%s)", "У этой машины нет такой детали (%s)"))
    add(f"message.{MOD}.broken", ("Broken: %s. Replace it with: %s", "Сломано: %s. Замените: %s"))
    add(f"message.{MOD}.scanner_empty", ("The scanner needs %s EU", "Сканеру нужно %s EU"))
    add(f"message.{MOD}.scanner_none", ("No ore deposits within %s blocks", "Залежей в радиусе %s блоков нет"))
    add(f"message.{MOD}.scanner_head", ("Deposits: %s within %s blocks", "Залежи: %s в радиусе %s блоков"))
    add(f"message.{MOD}.scanner_line", ("%s: %s blocks %s, Y %s to %s", "%s: %s бл. %s, Y от %s до %s"))
    add(f"message.{MOD}.scanner_far", (" (not checked: too far)", " (не проверено: далеко)"))
    add(f"message.{MOD}.scanner_reserve", (", deep reserve %s ore", ", глубинный запас %s руды"))
    for key, en, ru in (("here", "right here", "прямо здесь"), ("n", "north", "на север"), ("ne", "north-east", "на северо-восток"),
                        ("e", "east", "на восток"), ("se", "south-east", "на юго-восток"), ("s", "south", "на юг"),
                        ("sw", "south-west", "на юго-запад"), ("w", "west", "на запад"), ("nw", "north-west", "на северо-запад")):
        add(f"direction.{MOD}.{key}", (en, ru))
    for key, en, ru in (("copper_tin", "Copper and tin", "Медь и олово"), ("lead_silver", "Lead and silver", "Свинец и серебро"),
                        ("nickel_copper", "Nickel and copper", "Никель и медь"), ("tungsten_tin", "Wolframite and tin", "Вольфрамит и олово"),
                        ("bauxite", "Bauxite", "Бокситы"), ("salt_shale", "Rock salt and oil shale", "Каменная соль и горючий сланец"),
                        ("mineral_sands", "Rutile and monazite", "Рутил и монацит"), ("uranium_lead", "Uranium and lead", "Уран и свинец")):
        add(f"deposit.{MOD}.{key}", (en, ru))
    add(f"message.{MOD}.eu_to_fe", ("EU in at the sides, FE out of the front (1 EU = %s FE)", "EU в боковые стороны, FE наружу через перед (1 EU = %s FE)"))
    add(f"message.{MOD}.fe_to_eu", ("FE into the front, EU out at the sides (%s FE = 1 EU)", "FE в перед, EU наружу через боковые стороны (%s FE = 1 EU)"))
    add(f"message.{MOD}.step_up", ("Steps up: low class in, high class out of the front", "Повышает: низкий класс внутрь, высокий наружу через перед"))
    add(f"message.{MOD}.step_down", ("Steps down: high class into the front, low class out", "Понижает: высокий класс в перед, низкий наружу"))
    for c in ("i", "ii", "iii", "iv", "v"):
        add(f"power_class.{MOD}.{c}", (c.upper(), c.upper()))
    add(f"gui.{MOD}.amount", ("%s / %s mB", "%s / %s mB"))
    add(f"gui.{MOD}.tank_in", ("Input tank", "Входной бак"))
    add(f"gui.{MOD}.tank_out", ("Output tank: pipes and cells take from it", "Выходной бак: из него забирают трубы и капсулы"))
    for name, texts in {"steam": ("Steam", "Пар"), "hydrogen": ("Hydrogen", "Водород"), "ammonia": ("Ammonia", "Аммиак"), "oxygen": ("Oxygen", "Кислород"),
                       "plant_oil": ("Plant Oil", "Растительное масло")}.items():
        add(f"fluid.{MOD}.{name}", texts)
    add(f"message.{MOD}.circuit", ("Circuit number: %s", "Номер схемы: %s"))
    add(f"message.{MOD}.incomplete", ("Structure incomplete. At %s %s %s there must be: %s",
                                      "Структура не завершена. На координатах %s %s %s должно быть: %s"))
    add(f"message.{MOD}.air", ("empty space", "пустое место"))
    add(f"message.{MOD}.chimney_blocked", ("open air above the chimney", "пустота над дымоходом"))
    add(f"message.{MOD}.hologram_hint", ("Sneak-click the controller with an empty hand to see what is missing",
                                         "Shift+ПКМ по контроллеру пустой рукой покажет, чего не хватает"))
    add(f"message.{MOD}.hologram_on", ("Building preview on: ghosts are missing blocks, red frames are wrong ones",
                                       "Голограмма включена: призраки — недостающие блоки, красные рамки — лишние"))
    add(f"message.{MOD}.hologram_off", ("Building preview off", "Голограмма выключена"))
    add(f"jei.{MOD}.structure", ("Multiblock Structures", "Схемы мультиблоков"))
    add(f"jei.{MOD}.layer", ("Layer %s", "Слой %s"))
    add(f"jei.{MOD}.front", ("front", "перед"))
    add(f"jei.{MOD}.hatches", ("Any casing marked # can be a hatch or port", "Любой корпус можно заменить люком или портом"))
    add(f"jei.{MOD}.air_cell", ("Empty space", "Пустое место"))
    add(f"jei.{MOD}.class_note", ("Energy Input III raises it to class III", "Энерговвод III поднимает его до класса III"))
    add(f"message.{MOD}.port_idle", ("This port is not part of a complete multiblock",
                                     "Этот порт не входит в собранный мультиблок"))
    for key, texts in {
        f"tooltip.{MOD}.pipe": ("Set each side with a wrench: deliver, extract or off", "Стороны настраиваются ключом: поставлять, извлекать, отключено"),
        f"gui.{MOD}.sides": ("Sides", "Стороны"),
        f"gui.{MOD}.sides.title": ("Side settings", "Настройка сторон"),
        f"gui.{MOD}.sides.hint": ("Click: next, right-click: previous", "ЛКМ: следующий режим, ПКМ: предыдущий"),
        f"side.{MOD}.down": ("Bottom", "Низ"), f"side.{MOD}.up": ("Top", "Верх"),
        f"side.{MOD}.front": ("Front", "Перед"), f"side.{MOD}.back": ("Back", "Зад"),
        f"side.{MOD}.left": ("Left", "Слева"), f"side.{MOD}.right": ("Right", "Справа"),
        f"side.{MOD}.north": ("North", "Север"), f"side.{MOD}.south": ("South", "Юг"),
        f"side.{MOD}.west": ("West", "Запад"), f"side.{MOD}.east": ("East", "Восток"),
        f"side_mode.{MOD}.both": ("Input and output", "Вход и выход"), f"side_mode.{MOD}.input": ("Input only", "Только вход"),
        f"side_mode.{MOD}.output": ("Output only", "Только выход"), f"side_mode.{MOD}.off": ("Off", "Отключено"),
        f"pipe_mode.{MOD}.insert": ("Deliver", "Поставлять"), f"pipe_mode.{MOD}.extract": ("Extract", "Извлекать"),
        f"pipe_mode.{MOD}.off": ("Off", "Отключено"), f"pipe_mode.{MOD}.joined": ("Joined", "Соединено"),
        f"message.{MOD}.side": ("%s: %s", "%s: %s"),
        f"message.{MOD}.side_hint": ("%s: %s (%s)", "%s: %s (%s)"),
        f"side_hint.{MOD}.machine.both": ("items and fluids in and out, energy in", "предметы и жидкости внутрь и наружу, энергия внутрь"),
        f"side_hint.{MOD}.machine.input": ("items and fluids in, energy in", "предметы и жидкости внутрь, энергия внутрь"),
        f"side_hint.{MOD}.machine.output": ("products out, energy in", "готовое наружу, энергия внутрь"),
        f"side_hint.{MOD}.machine.off": ("nothing passes", "ничего не проходит"),
        f"side_hint.{MOD}.source.both": ("fuel in, energy out", "топливо внутрь, энергия наружу"),
        f"side_hint.{MOD}.source.input": ("fuel in only, no energy out here", "только топливо внутрь, энергия здесь не выходит"),
        f"side_hint.{MOD}.source.output": ("energy out only", "только энергия наружу"),
        f"side_hint.{MOD}.source.off": ("nothing passes", "ничего не проходит"),
        f"side_hint.{MOD}.battery.both": ("energy in and out", "энергия внутрь и наружу"),
        f"side_hint.{MOD}.battery.input": ("energy in", "энергия внутрь"),
        f"side_hint.{MOD}.battery.output": ("energy out", "энергия наружу"),
        f"side_hint.{MOD}.battery.off": ("nothing passes", "ничего не проходит"),
        f"message.{MOD}.wrench": ("Wrench mode: %s", "Режим ключа: %s"),
        f"wrench_mode.{MOD}.turn": ("turn machines", "поворот машин"),
        f"wrench_mode.{MOD}.sides": ("set up machine sides", "настройка сторон машин"),
        f"item.{MOD}.wrench.desc1": ("Right-click sets up a side of a pipe or port", "ПКМ настраивает сторону трубы или порта"),
        f"item.{MOD}.wrench.desc2": ("Sneak-right-click in the air changes the mode for machines", "Shift+ПКМ в воздух меняет режим для машин"),
        f"item.{MOD}.wrench.desc3": ("Sneak-right-click on a block picks it up", "Shift+ПКМ по блоку снимает его"),
    }.items():
        add(key, texts)
    substation_shape = ("steel floor and roof 3x3, between them 3 transformer cores down the middle and 6 radiators on the sides",
                        "стальные пол и крыша 3x3, между ними 3 сердечника трансформатора посередине и 6 радиаторов по бокам")
    blocks.update({
        "bauxite_ore": ("Bauxite", "Боксит"), "salt_ore": ("Rock Salt", "Каменная соль"),
        "oil_shale_ore": ("Oil Shale", "Горючий сланец"),
        "fluorite_ore": ("Fluorite", "Флюорит"),
        "transformer_core": ("Transformer Core", "Сердечник трансформатора"), "radiator": ("Oil Radiator", "Масляный радиатор"),
        "pylon": ("Power Line Pylon", "Опора ЛЭП"), "lattice_mast": ("Lattice Mast Section", "Секция решётчатой мачты"), "refinery": ("Refinery", "Нефтеперегонная установка"),
        "chemical_reactor": ("Chemical Reactor", "Химический реактор"),
        "electrolytic_bath": ("Electrolytic Bath", "Электролизная ванна"), "substation": ("Substation", "Подстанция"),
        "repair_manipulator": ("Repair Manipulator", "Ремонтный манипулятор"),
    })
    for name, texts in {
        "transformer_core": ("Silicon steel and copper: the middle of the substation. Also goes into class III transformers",
                             "Трансформаторная сталь и медь: середина подстанции. Идёт и в трансформаторы класса III"),
        "radiator": ("Cools the substation's oil", "Охлаждает масло подстанции"),
        "pylon": ("Carries a power line. Cables join it from the sides and below; line wire joins pylons. "
                  "Right-click with an empty hand: its lines",
                  "Держит линию электропередачи. Кабели подходят сбоку и снизу, провод ЛЭП соединяет опоры. "
                  "ПКМ пустой рукой: линии опоры"),
        "refinery": ("Heats oil shale into crude oil and crude oil into transformer oil, bitumen and sulfur. "
                     "The circuit picks the cut. Class II, 24 EU/t",
                     "Перегоняет горючий сланец в нефть, нефть в трансформаторное масло, битум и серу. "
                     "Схема выбирает фракцию. Класс II, 24 EU/т"),
        "chemical_reactor": ("Acids, alumina, plastic, monomers, pure silicon and the doping of wafers; neutralizes chemical "
                             "waste. Class II, 30 EU/t",
                             "Кислоты, глинозём, пластик, мономеры, чистый кремний, легирование пластин; обезвреживает "
                             "химические отходы. Класс II, 30 EU/т"),
        "electrolytic_bath": ("Refines copper in sulfuric acid and reduces alumina to aluminium. Class III, 64–256 EU/t",
                              "Рафинирует медь в серной кислоте и восстанавливает алюминий из глинозёма. Класс III, 64–256 EU/т"),
        "substation": multi("Steps any class up to III or down, up to four times the class per tick: energy inputs in, energy "
                            "outputs out, the circuit (1–5) picks the output class. Heats with its load: oil and water at the radiators cool it; "
                            "over 90 °C it gives less, at 130 °C it trips until it cools to 70",
                            "Повышает или понижает класс, до четырёх норм класса за тик: вход через энерговводы, выход через "
                            "энерговыводы, схема (1–5) задаёт класс выхода. Греется от нагрузки, охлаждают масло и вода у радиаторов; "
                            "выше 90 °C отдаёт меньше, при 130 °C отключается до 70 °C", substation_shape),
        "repair_manipulator": ("Swaps parts worn to a quarter in the machines beside it for spares from a chest beside it; "
                               "the worn ones go back into the chest. 400 EU per swap",
                               "Меняет детали соседних машин, изношенные до четверти, на запасные из соседнего сундука; "
                               "старые кладёт обратно в сундук. 400 EU за замену"),
    }.items():
        tile_descriptions[name] = texts
    items.update({
        "caustic_soda": ("Caustic Soda", "Едкий натр"), "porcelain_blend": ("Porcelain Blend", "Фарфоровая масса"),
        "porcelain_insulator": ("Porcelain Insulator", "Фарфоровый изолятор"), "plastic_sheet": ("Plastic Sheet", "Лист пластика"),
        "bitumen": ("Bitumen", "Битум"), "pure_silicon": ("Pure Silicon", "Чистый кремний"),
        "silicon_wafer": ("Silicon Wafer", "Кремниевая пластина"), "doped_wafer": ("Doped Wafer", "Легированная пластина"),
        "transistor": ("Transistor", "Транзистор"), "plastic_board": ("Circuit Board", "Печатная плата"),
        "transistor_circuit": ("Transistor Circuit", "Транзисторная схема"), "power_fuse": ("Fuse III", "Предохранитель III"),
        "line_wire": ("Line Wire", "Провод ЛЭП"),
    })
    item_descriptions.update({
        "transistor": ("The third generation: goes into transistor circuits", "Третье поколение: идёт в транзисторные схемы"),
        "porcelain_blend": ("Fire it in a furnace", "Обожгите в печи"),
        "lattice_mast.desc": ("Stack under a pylon: each section lets its wire reach %s blocks further, up to %s. "
                              "Carries the current down to the cables at its foot. Climbable",
                              "Ставится столбом под опору: каждая секция добавляет проводу %s блоков, до %s. "
                              "Проводит ток вниз к кабелям у основания. По ней можно лазить"),
        "line_wire.desc": ("Right-click two pylons up to %s blocks apart; one coil per %s blocks",
                           "ПКМ по двум опорам до %s блоков друг от друга; один моток на %s блоков"),
    })
    for key, texts in {
        f"tooltip.{MOD}.pylon_class": ("Insulated for class %s", "Изоляция до класса %s"),
        f"tooltip.{MOD}.line_loss": ("Class %s: loses %s%% per 100 blocks", "Класс %s: потери %s%% на 100 блоков"),
        f"message.{MOD}.pylon": ("Lines: %s of %s, %s blocks of wire, reach %s. Live: %s", "Линий: %s из %s, провода %s блоков, пролёт до %s. Под током: %s"),
        f"tooltip.{MOD}.line_mast": ("Each mast section under both pylons: +%s blocks, up to %s", "Каждая секция мачты под обеими опорами: +%s блоков, до %s"),
        f"message.{MOD}.pylon_dead": ("no", "нет"),
        f"message.{MOD}.line_first": ("Line wire: now click the other pylon", "Провод: теперь кликните вторую опору"),
        f"message.{MOD}.line_done": ("Pylons joined: %s coils used", "Опоры соединены: ушло мотков: %s"),
        f"message.{MOD}.line_short": ("Not enough wire: this span takes %s coils", "Не хватает провода: на пролёт нужно мотков: %s"),
        f"message.{MOD}.line_pylons": ("Line wire goes between two pylons", "Провод натягивается между двумя опорами"),
        f"message.{MOD}.line_already": ("These pylons are already joined", "Эти опоры уже соединены"),
        f"message.{MOD}.line_full": ("A pylon holds at most 4 wires", "На опоре не больше 4 проводов"),
        f"message.{MOD}.line_far": ("Too far: up to %s blocks", "Слишком далеко: не больше %s блоков"),
        f"gui.{MOD}.manipulator_swaps": ("Parts swapped: %s", "Заменено деталей: %s"),
        f"fluid.{MOD}.crude_oil": ("Crude Oil", "Нефть"), f"fluid.{MOD}.transformer_oil": ("Transformer Oil", "Трансформаторное масло"),
        f"fluid.{MOD}.sulfuric_acid": ("Sulfuric Acid", "Серная кислота"),
        f"fluid.{MOD}.hydrochloric_acid": ("Hydrochloric Acid", "Соляная кислота"), f"fluid.{MOD}.chlorine": ("Chlorine", "Хлор"),
    }.items():
        add(key, texts)
    plant = lambda what, shape: multi(what[0], what[1], shape)
    blocks.update({
        "rutile_ore": ("Rutile", "Рутил"), "uranium_ore": ("Pitchblende", "Урановая смолка"),
        "concrete": ("Concrete", "Бетон"),
        "asphalt": ("Asphalt", "Асфальт"), "marked_asphalt": ("Asphalt with Markings", "Асфальт с разметкой"), "boiler_tubes": ("Boiler Tubes", "Котельные трубы"),
        "turbine_casing": ("Turbine Casing", "Корпус турбины"), "turbine_rotor": ("Turbine Rotor", "Ротор турбины"),
        "water_turbine": ("Water Wheel", "Гидроколесо"), "reactor_core": ("Reactor Core", "Активная зона"),
        "cleanroom_panel": ("Clean Room Panel", "Панель чистой комнаты"), "cleanroom_filter": ("Air Filter", "Воздушный фильтр"),
        "insulated_aluminium_cable": ("Insulated Aluminium Cable", "Изолированный алюминиевый кабель"),
        "energy_input_iv": ("Energy Input IV", "Энерговвод IV"),
        "high_pressure_boiler": ("High-Pressure Boiler", "Котёл высокого давления"), "steam_turbine": ("Steam Turbine", "Паровая турбина"),
        "hydro_turbine": ("Hydro Turbine", "Гидроагрегат"), "river_dam": ("River Dam", "Русловая ГЭС"), "nuclear_reactor": ("Nuclear Reactor", "Атомный реактор"),
        "heat_exchanger": ("Heat Exchanger", "Теплообменник"), "cooling_tower": ("Cooling Tower", "Градирня"),
        "pumped_storage": ("Pumped Storage Station", "Гидроаккумулирующая станция"),
        "photolithograph": ("Photolithograph", "Фотолитограф"),
        "monazite_ore": ("Monazite", "Монацит"),
        "cryostat_casing": ("Cryostat Casing", "Корпус криостата"), "cold_box": ("Cold Box", "Холодильный блок"),
        "battery_module": ("Battery Module", "Батарейный модуль"),
        "superconducting_coil": ("Superconducting Coil", "Сверхпроводящая катушка"),
        "dispatch_screen": ("Dispatch Screen", "Экран диспетчерской"),
        "superconducting_cable": ("Superconducting Cable", "Сверхпроводящий кабель"),
        "energy_input_v": ("Energy Input V", "Энерговвод V"),
        "cryogenic_plant": ("Cryogenic Plant", "Криогенная установка"), "cryo_cooler": ("Cryo Cooler", "Криоохладитель"), "battery_array": ("Battery Array", "Батарейный массив"),
        "superconducting_store": ("Superconducting Store", "Сверхпроводящий накопитель"),
        "dispatcher": ("Dispatcher's Room", "Диспетчерская"),
        "tower_frame": ("Tower Frame", "Каркас башни"), "insulator_stack": ("Insulator Stack", "Изоляторная колонна"),
        "resonance_coil": ("Resonance Coil", "Резонансная катушка"), "resonator": ("Resonator", "Резонатор"),
        "resonance_tower": ("Resonance Tower", "Резонансная башня"),
        "resonance_receiver": ("Resonance Receiver", "Резонансный приёмник"),
    })
    for name, texts in {
        "concrete": ("Casing of the hydro turbine and the reactor", "Корпус гидроагрегата и реактора"),
        "boiler_tubes": ("The core of the high-pressure boiler", "Сердце котла высокого давления"),
        "turbine_casing": ("Casing of the steam turbine", "Корпус паровой турбины"),
        "turbine_rotor": ("Goes inside the steam turbine", "Ставится внутрь паровой турбины"),
        "water_turbine": ("Goes inside the hydro turbine", "Ставится внутрь гидроагрегата"),
        "reactor_core": ("Goes inside the reactor", "Ставится внутрь реактора"),
        "cleanroom_panel": ("Walls of the clean room", "Стены чистой комнаты"),
        "cleanroom_filter": ("Roof of the clean room", "Крыша чистой комнаты"),
        "energy_input_iv": ("Replaces a casing of a multiblock. Takes energy up to class IV and raises the multiblock to class IV",
                            "Ставится вместо корпуса мультиблока. Принимает энергию до класса IV и поднимает мультиблок до класса IV"),
        "high_pressure_boiler": multi("Burns furnace fuel or crude oil and turns water into superheated steam: up to 512 mB/t "
                                      "once hot, pushed out of its output hatches. Ash comes out of its output",
                                      "Сжигает печное топливо или нефть и превращает воду в перегретый пар: до 512 mB/т, когда "
                                      "прогреется; выталкивает его через выходные люки. Зола выходит в выход",
                                      ("heat-resistant casings 3x3, 3 high, a column of 2 boiler tubes behind the controller, a chimney on top",
                                       "жаропрочные корпуса 3x3 в 3 блока, за контроллером столб из 2 котельных труб, сверху дымоход")),
        "steam_turbine": multi("Superheated steam into class IV energy, up to 2048 EU/t, 4 EU per mB; 90% comes back as water. "
                               "Spins up in 20 s while the grid wants energy, coasts down when it does not",
                               "Перегретый пар в энергию класса IV, до 2048 EU/т, 4 EU на mB; 90% возвращается водой. "
                               "Раскручивается 20 с, пока сеть берёт энергию, и замедляется, когда не берёт",
                               ("turbine casings 3 wide, 3 high, 4 deep, 2 rotors behind the controller",
                                "корпуса турбины 3 в ширину, 3 в высоту, 4 в глубину, за контроллером 2 ротора")),
        "river_dam": multi("Builds across a river, its front downstream. The moving water of the reservoir behind it, 6 blocks back, 7 wide "
                           "and 3 high, drives three turbines: 8 EU/t a block, up to 1008 EU/t of class IV. In a river biome all the water moves, "
                           "elsewhere only flowing water. A turbine with a dry intake or a blocked outlet stands still",
                           "Строится поперёк реки, лицом вниз по течению. Движущаяся вода водохранилища за ней (6 блоков назад, 7 в ширину, 3 в высоту) "
                           "крутит три турбины: 8 EU/т за блок, до 1008 EU/т класса IV. В речном биоме движется вся вода, в другом месте только текущая. "
                           "Турбина с сухим водозабором или заложенным выходом стоит",
                           ("a concrete wall 7 wide, 3 deep, 4 high; three water turbines inside, intakes open at the back, outlets at the front",
                            "бетонная стена 7 в ширину, 3 в глубину, 4 в высоту; внутри три гидроколеса, водозаборы открыты сзади, выходы спереди")),
        "hydro_turbine": multi("The water standing over its roof drives it: 16 EU/t per still water block in the 3x3 columns above, up to 16 high. "
                               "Class IV, spins up like a turbine",
                               "Его крутит вода над крышей: 16 EU/т за каждый блок стоячей воды в столбах 3x3 над ним, до 16 в высоту. "
                               "Класс IV, раскручивается как турбина",
                               ("a concrete cube 3x3x3 with a water wheel in the middle", "бетонный куб 3x3x3 с гидроколесом в центре")),
        "nuclear_reactor": multi("Fuel rods boil water into superheated steam, 128 mB/t each; heavy water moderates them. Above "
                                 "1000 °C the vessel wears out; a redstone signal stops the reaction. Never explodes",
                                 "Топливные стержни кипятят воду в перегретый пар, по 128 mB/т каждый; тяжёлая вода — замедлитель. "
                                 "Выше 1000 °C изнашивается корпус; сигнал красного камня глушит реакцию. Не взрывается",
                                 ("a concrete cube 3x3x3 with the reactor core in the middle", "бетонный куб 3x3x3 с активной зоной в центре")),
        "heat_exchanger": multi("Hot sodium from the reactor boils water into superheated steam: 1.25 mB of steam per mB of "
                                "sodium, up to 1024 mB/t; the sodium goes back cooled. A quarter more steam than the reactor alone",
                                "Раскалённый натрий из реактора кипятит воду в перегретый пар: 1,25 mB пара на mB натрия, до "
                                "1024 mB/т; натрий возвращается остывшим. На четверть больше пара, чем у одного реактора",
                                ("heat-resistant casings 3 wide, 3 high, 4 deep, 2 boiler tubes in a row behind the controller",
                                 "жаропрочные корпуса 3 в ширину, 3 в высоту, 4 в глубину, за контроллером 2 котельные трубы в ряд")),
        "cooling_tower": multi("A condenser for the steam turbines within 24 blocks: they make 5 EU per mB instead of 4 and get all "
                               "their water back. Condenses up to 2048 mB/t and loses 1 mB of water to every 20 to evaporation",
                               "Конденсатор для паровых турбин в радиусе 24 блоков: они дают 5 EU на mB вместо 4 и возвращают "
                               "всю воду. Конденсирует до 2048 mB/т, на каждые 20 mB испаряется 1 mB воды",
                               ("a hollow concrete shaft 3x3, 6 high, the controller in the second layer",
                                "полая бетонная шахта 3x3 высотой 6, контроллер во втором слое")),
        "pumped_storage": multi("Pumps water up when the grid has energy and lets it down through its wheels when the grid needs it. "
                                "5000 EU per mB of water in it, 40 million with a full tank; a fifth is lost on the way. "
                                "Energy inputs in, energy outputs out at the class of the circuit (IV without one)",
                                "Качает воду наверх, когда в сети избыток, и спускает её через колёса, когда сети нужна энергия. "
                                "5000 EU на mB воды внутри, 40 млн с полным баком; пятая часть теряется. Вход через "
                                "энерговводы, выход через энерговыводы в классе схемы (без схемы IV)",
                                ("concrete 3 wide, 3 high, 4 deep, 2 water wheels in a row behind the controller",
                                 "бетон 3 в ширину, 3 в высоту, 4 в глубину, за контроллером 2 гидроколеса в ряд")),
        "photolithograph": multi("Prints chips on doped wafers with photoresist. Class IV: needs Energy Input IV. "
                                 "Dust spoils dies; keep its air filters fresh",
                                 "Печатает кристаллы микросхем на легированных пластинах фоторезистом. Класс IV: нужен энерговвод IV. "
                                 "Пыль портит кристаллы: меняйте воздушные фильтры вовремя",
                                 ("clean room panels 3x3 with an empty middle, a roof of 9 air filters",
                                  "панели чистой комнаты 3x3, середина пустая, крыша из 9 воздушных фильтров")),
        "cryostat_casing": ("Casing of the cryogenic plant and the superconducting store",
                            "Корпус криогенной установки и сверхпроводящего накопителя"),
        "cold_box": ("Goes inside the cryogenic plant", "Ставится внутрь криогенной установки"),
        "battery_module": ("Goes inside the battery array: 10 million EU each", "Ставится внутрь батарейного массива: 10 млн EU каждый"),
        "superconducting_coil": ("Goes inside the superconducting store", "Ставится внутрь сверхпроводящего накопителя"),
        "dispatch_screen": ("The screens of the dispatcher's room", "Экраны диспетчерской"),
        "superconducting_cable": ("Class V, up to 32768 EU/t, loses nothing", "Класс V, до 32768 EU/т, без потерь"),
        "energy_input_v": ("Replaces a casing of a multiblock. Takes energy up to class V and raises the multiblock to class V",
                           "Ставится вместо корпуса мультиблока. Принимает энергию до класса V и поднимает мультиблок до класса V"),
        "cryo_cooler": ("Fill it with liquid nitrogen and set it beside a pylon (its wires lose half, a quarter if cooled at both "
                        "ends) or a substation radiator (it cools four times better than water). 1 mB/s for each, no energy",
                        "Залей жидкий азот и поставь рядом с опорой ЛЭП (потери на её проводах вдвое меньше, вчетверо, если "
                        "охлаждены оба конца) или с радиатором подстанции (охлаждает вчетверо лучше воды). 1 mB/с на каждый, без энергии"),
        "cryogenic_plant": multi("Liquefies air: 10 mB/t of liquid nitrogen and 4 mB/t of oxygen for 1024 EU/t, pushed out of "
                                 "its output hatches. Class IV: needs Energy Input IV",
                                 "Сжижает воздух: 10 mB/т жидкого азота и 4 mB/т кислорода за 1024 EU/т, выталкивает их через "
                                 "выходные люки. Класс IV: нужен энерговвод IV",
                                 ("cryostat casings 3x3, 4 high, a cold box 2 high in the middle",
                                  "корпуса криостата 3x3 в 4 блока, в середине холодильный блок высотой 2")),
        "battery_array": multi("Stores 40 million EU: energy inputs in, energy outputs out at the class of the circuit (1–5, "
                               "IV without one), up to twice the class per tick",
                               "Хранит 40 млн EU: вход через энерговводы, выход через энерговыводы в классе схемы (1–5, без "
                               "схемы IV), до двух норм класса за тик",
                               ("steel casings 3 wide, 4 high, 4 deep, 4 battery modules inside",
                                "стальные корпуса 3 в ширину, 4 в высоту, 4 в глубину, внутри 4 батарейных модуля")),
        "superconducting_store": multi("Stores a billion EU, class V out (or the circuit's). Drinks 1 mB/t of liquid nitrogen; "
                                       "warm, its coils quench: the charge runs off and the winding wears. Never explodes",
                                       "Хранит миллиард EU, выход класса V (или класса схемы). Пьёт 1 mB/т жидкого азота; "
                                       "без него катушки теряют сверхпроводимость: заряд уходит, обмотка изнашивается. Не взрывается",
                                       ("cryostat casings 5x5, 3 high, a ring of 8 superconducting coils round an empty middle",
                                        "корпуса криостата 5x5 в 3 блока, кольцо из 8 сверхпроводящих катушек вокруг пустой середины")),
        "dispatcher": multi("Watches the stores and boards within 48 blocks and draws what flows in and out. When the stores "
                            "run low it cuts secondary boards (below 25%), then ordinary ones (below 10%). Click a board with "
                            "programmed circuit 1, 2 or 3 to set its priority",
                            "Следит за накопителями и щитами в радиусе 48 блоков и рисует график приёма и отдачи. Когда "
                            "накопители пустеют, отключает второстепенные щиты (ниже 25%), затем обычные (ниже 10%). "
                            "Приоритет щита задаётся кликом программной схемой 1, 2 или 3",
                            ("a desk of 3 machine casings with the controller, 3 screens on top",
                             "стол из 3 корпусов механизма с контроллером, сверху 3 экрана")),
        "tower_frame": ("The frame of the resonance tower", "Каркас резонансной башни"),
        "insulator_stack": ("Stands between the frame corners of the tower's column", "Ставится между углами каркаса в колонне башни"),
        "resonance_coil": ("The heart of the tower's column", "Сердцевина колонны башни"),
        "resonator": ("Crowns the resonance tower", "Венчает резонансную башню"),
        "resonance_tower": multi("Charge it with 200 million EU at class V and give it liquid nitrogen (5 mB/t): it starts to "
                                 "resonate. Then it feeds every machine within 64 blocks without cables, at the machine's own "
                                 "class, and every resonance receiver, here or in another dimension. Sending costs a tenth more "
                                 "nearby, a quarter more to another dimension, plus 1024 EU/t. Without nitrogen or energy the "
                                 "field collapses and the tower must be charged again",
                                 "Зарядить 200 млн EU класса V и дать жидкий азот (5 mB/т): башня входит в резонанс. Тогда она "
                                 "питает все машины в радиусе 64 блоков без кабелей, в их собственном классе, и все резонансные "
                                 "приёмники, здесь и в других измерениях. Передача стоит на десятую больше рядом, на четверть "
                                 "больше в другое измерение, плюс 1024 EU/т. Без азота или энергии поле срывается, и башню "
                                 "надо заряжать заново",
                                 ("a concrete foundation 5x5, two rings of tower frame, a column 6 high of frame corners and "
                                  "insulator stacks round a resonance coil, a cap of frame round a coil, the resonator on top",
                                  "бетонный фундамент 5x5, два кольца каркаса, колонна высотой 6 из углов каркаса и изоляторных "
                                  "колонн вокруг резонансной катушки, шапка из каркаса вокруг катушки, сверху резонатор")),
        "resonance_receiver": ("Takes energy from a resonating tower through the air, from any dimension, up to 8192 EU/t, "
                               "and gives it to its cables at the class of its circuit (III without one)",
                               "Берёт энергию от резонирующей башни по воздуху, из любого измерения, до 8192 EU/т, и отдаёт "
                               "в свои кабели в классе схемы (без схемы III)"),
    }.items():
        tile_descriptions[name] = texts
    # 1.6: oil
    blocks.update({
        "oil_derrick": ("Oil Derrick", "Буровая вышка"),
        "distillation_column": ("Distillation Column", "Ректификационная колонна"),
        "cracker": ("Cracker", "Крекинг-установка"),
        "polymerizer": ("Polymerizer", "Реактор полимеризации"),
        "extruder": ("Extruder", "Экструдер"),
        "injection_molder": ("Injection Molder", "Термопластавтомат"),
        "remediation_station": ("Remediation Station", "Очистная установка"),
        "diesel_generator": ("Diesel Generator", "Дизель-генератор"),
    })
    tile_descriptions["oil_derrick"] = multi(
        "Over an oil field found by the seismic scanner it drills down to the oil, then pumps crude oil out of its output "
        "hatches: 50 mB/t while the field is over half full, slower as it empties, 3 mB/t from a spent field. "
        "Class II, 48 EU/t",
        "Над нефтяным пластом, найденным сейсморазведкой, бурит скважину до нефти, потом качает нефть через "
        "выходные люки: 50 mB/т, пока пласт заполнен больше чем наполовину, дальше медленнее, из выработанного 3 mB/т. "
        "Класс II, 48 EU/т",
        ("a steel base 3x3 with the controller in front, a lattice mast 4 high over its middle",
         "стальное основание 3x3 с контроллером спереди, над его серединой решётчатая мачта в 4 секции"))
    tile_descriptions["distillation_column"] = multi(
        "Splits crude oil into five fractions, one per tray: tar at the bottom, fuel oil, diesel, naphtha, gas at the top. "
        "An output hatch on a tray gives only that tray's fraction. Class II, 64 EU/t",
        "Делит нефть на пять фракций, по одной на ярус: гудрон внизу, мазут, дизель, нафта, газ наверху. "
        "Выходной люк на ярусе отдаёт только его фракцию. Класс II, 64 EU/т",
        ("a steel foot 3x3 with the controller, five hollow trays 3x3 above it",
         "стальное основание 3x3 с контроллером, над ним пять полых ярусов 3x3"))
    tile_descriptions["extruder"] = (
        "Melts pellets and pushes them through the die in its slot: sheets, plastic tubes, or a coating on bare cable "
        "(8 cables to one PVC pellet). Class II, 32 EU/t",
        "Плавит гранулы и продавливает через фильеру в слоте: листы, пластиковые трубки или оболочку голого кабеля "
        "(8 кабелей на гранулу ПВХ). Класс II, 32 EU/т")
    tile_descriptions["injection_molder"] = (
        "Melts pellets and presses them into the mold in its slot: plastic gears, circuit boards. Class II, 48 EU/t",
        "Плавит гранулы и впрыскивает в пресс-форму в слоте: пластиковые шестерни, печатные платы. Класс II, 48 EU/т")
    tile_descriptions["remediation_station"] = (
        "Cleans the land within 8 blocks sideways and 4 up and down: pumps pools of chemical waste into its tank and "
        "turns poisoned soil back into dirt, one sorbent for every 4 blocks. 160 EU a block. Class II",
        "Очищает землю на 8 блоков в стороны и 4 вверх и вниз: откачивает лужи химических отходов в свой бак и "
        "превращает отравленную землю обратно в обычную, один сорбент на 4 блока. 160 EU за блок. Класс II")
    tile_descriptions["polymerizer"] = (
        "Joins monomers into polymers: ethylene into polyethylene, vinyl chloride into PVC, tetrafluoroethylene into "
        "fluoroplastic, phenol and epichlorohydrin into epoxy resin. Most leave chemical waste: with its tank full it stops. "
        "Class II, 48–120 EU/t",
        "Сшивает мономеры в полимеры: этилен в полиэтилен, винилхлорид в ПВХ, тетрафторэтилен во фторопласт, фенол и "
        "эпихлоргидрин в эпоксидную смолу. Почти всё оставляет химические отходы: когда их бак полон, реактор встаёт. "
        "Класс II, 48–120 EU/т")
    tile_descriptions["cracker"] = (
        "Breaks heavy fractions into light ones: naphtha with steam into ethylene, fuel oil and tar with hydrogen into "
        "diesel; reforms naphtha alone into benzene and hydrogen. Class II, 48–64 EU/t",
        "Расщепляет тяжёлые фракции на лёгкие: нафту с паром в этилен, мазут и гудрон с водородом в дизель; без пара "
        "риформит нафту в бензол и водород. Класс II, 48–64 EU/т")
    # 1.7: mining
    blocks.update({
        "quarry": ("Quarry", "Карьер"),
        "quarry_marker": ("Survey Marker", "Межевая вешка"),
        "quarry_frame": ("Quarry Frame", "Рама карьера"),
        "ore_drill": ("Ore Drill Rig", "Рудная буровая установка"),
        "drill_head": ("Drill Head", "Буровая головка"),
        "polycarbonate_glass": ("Polycarbonate Glass", "Поликарбонатное стекло"),
        "plastic_grating": ("Plastic Grating", "Пластиковая решётка"),
        "plastic_ladder": ("Plastic Ladder", "Пластиковая лестница"),
        "plastic_panel_white": ("White Plastic Panel", "Белая пластиковая панель"),
        "plastic_panel_orange": ("Orange Plastic Panel", "Оранжевая пластиковая панель"),
        "plastic_panel_magenta": ("Magenta Plastic Panel", "Пурпурная пластиковая панель"),
        "plastic_panel_light_blue": ("Light Blue Plastic Panel", "Голубая пластиковая панель"),
        "plastic_panel_yellow": ("Yellow Plastic Panel", "Жёлтая пластиковая панель"),
        "plastic_panel_lime": ("Lime Plastic Panel", "Лаймовая пластиковая панель"),
        "plastic_panel_pink": ("Pink Plastic Panel", "Розовая пластиковая панель"),
        "plastic_panel_gray": ("Gray Plastic Panel", "Серая пластиковая панель"),
        "plastic_panel_silver": ("Light Gray Plastic Panel", "Светло-серая пластиковая панель"),
        "plastic_panel_cyan": ("Cyan Plastic Panel", "Бирюзовая пластиковая панель"),
        "plastic_panel_purple": ("Purple Plastic Panel", "Фиолетовая пластиковая панель"),
        "plastic_panel_blue": ("Blue Plastic Panel", "Синяя пластиковая панель"),
        "plastic_panel_brown": ("Brown Plastic Panel", "Коричневая пластиковая панель"),
        "plastic_panel_green": ("Green Plastic Panel", "Зелёная пластиковая панель"),
        "plastic_panel_red": ("Red Plastic Panel", "Красная пластиковая панель"),
        "plastic_panel_black": ("Black Plastic Panel", "Чёрная пластиковая панель"),
        "contaminated_soil": ("Poisoned Soil", "Отравленная земля"),
        "waste_outlet": ("Waste Outlet", "Сливной клапан"),
        "conveyor_belt": ("Conveyor Belt", "Конвейерная лента"),
        "conveyor_drive": ("Conveyor Drive", "Привод конвейера"),
        "transfer_arm": ("Transfer Arm", "Перекладчик"),
        "item_sorter": ("Sorter", "Сортировщик"),
        "controller": ("Controller", "Контроллер"),
        "greenhouse": ("Greenhouse", "Теплица"),
        "hydroponics": ("Hydroponics", "Гидропоника"),
        "gas_holder": ("Gas Holder", "Газгольдер"),
        "fuel_cell": ("Fuel Cell", "Топливный элемент"),
    })
    tile_descriptions["quarry"] = (
        "Set two survey markers on opposite corners, at one height, and the quarry beside one of them: it frames the "
        "rectangle (up to %d blocks) and digs everything inside down to bedrock, leaving liquids and containers. "
        "Products go into a chest or pipe beside it. Class II, 160 EU a block plus 64 per point of hardness" % 64,
        "Поставьте две межевые вешки на противоположные углы на одной высоте и карьер рядом с одной из них: он обнесёт "
        "прямоугольник рамой (до %d блоков) и выкопает всё внутри до бедрока, обходя жидкости и контейнеры. "
        "Добытое уходит в сундук или трубу рядом. Класс II, 160 EU за блок плюс 64 за единицу твёрдости" % 64)
    tile_descriptions["quarry_marker"] = ("Two of them mark out a quarry; the quarry turns them into its frame",
                                          "Две вешки размечают карьер; карьер превращает их в раму")
    tile_descriptions["quarry_frame"] = ("Put up by a quarry around its pit; drops nothing",
                                         "Ставится карьером вокруг котлована; ничего не роняет")
    tile_descriptions["drill_head"] = ("The middle of an ore drill's platform", "Середина платформы рудной буровой")
    tile_descriptions["ore_drill"] = multi(
        "Over a deposit found by the scanner it bores down to the deposit's heart, then brings up an ore every 16 ticks "
        "through its output buses: mostly the main ore, some of the second. The deep reserve runs out in time; then an "
        "ore every 160 ticks. Class III, 256 EU/t",
        "Над залежью, найденной сканером, бурит до её середины, потом каждые 16 тиков поднимает руду через выходные "
        "шины: в основном главную, часть второй. Глубинный запас со временем кончается, дальше по руде в 160 тиков. "
        "Класс III, 256 EU/т",
        ("a steel platform 3x3 with the controller in front and a drill head in the middle, a lattice mast 3 high over the head",
         "стальная платформа 3x3 с контроллером спереди и буровой головкой в середине, над головкой решётчатая мачта в 3 секции"))
    tile_descriptions["conveyor_belt"] = (
        "Carries items, mobs and players the way it faces while a conveyor drive runs it. Items at its end go into the "
        "inventory there; a wall stops them, and off an open end they fall. Sneak to stand still on it",
        "Везёт предметы, мобов и игроков туда, куда смотрит, пока её крутит привод конвейера. Предметы в конце ленты "
        "уходят в инвентарь перед ней; стена их останавливает, с открытого края они падают. Присядь, чтобы стоять на месте")
    tile_descriptions["conveyor_drive"] = (
        "Runs up to 32 conveyor belts joined to it, side by side on one level, half an EU per tick each. Without enough "
        "energy all its belts stop. Class I",
        "Крутит до 32 конвейерных лент, примыкающих к нему и друг к другу на одном уровне, по половине EU/т на ленту. "
        "Без энергии все его ленты встают. Класс I")
    tile_descriptions["transfer_arm"] = (
        "Takes up to 8 items of one kind from behind it, from an inventory or off a belt, and puts them in front: into an "
        "inventory, onto a belt or the ground. A swing a second for 20 EU; speed upgrades swing faster. The filter picks "
        "what it takes. Class I",
        "Берёт сзади до 8 предметов одного вида, из инвентаря или с ленты, и кладёт вперёд: в инвентарь, на ленту или на "
        "землю. Взмах в секунду за 20 EU, улучшения скорости ускоряют. Фильтр выбирает, что брать. Класс I")
    tile_descriptions["item_sorter"] = (
        "Holds nothing: what comes in through any side but the front goes on at once. What the filter passes goes out of "
        "the front, the rest out of the left or right side, then down or up. Into inventories, pipes, other sorters or "
        "onto belts. 1 EU an item. Class I",
        "Ничего не хранит: что пришло с любой стороны, кроме лицевой, сразу идёт дальше. Что пропускает фильтр, выходит "
        "спереди, остальное слева или справа, потом снизу или сверху. В инвентари, трубы, другие сортировщики или на "
        "ленты. 1 EU за предмет. Класс I")
    tile_descriptions["greenhouse"] = (
        "Multiblock: a 7x7 ring of machine casings, glass walls two high and a glass roof over a 5x5 bed. Lamps and drip lines grow every plant inside day and night, "
        "16 EU and 2 mB of water a step; fertilizer doubles it. Ripe wheat, carrots, potatoes and beetroot are harvested "
        "and replanted",
        "Мультиблок: кольцо машинных корпусов 7x7, стеклянные стены в два блока и стеклянная крыша над грядкой 5x5. Лампы и капельный полив растят всё внутри днём и "
        "ночью, 16 EU и 2 mB воды за шаг; удобрение удваивает. Спелые пшеница, морковь, картофель и свёкла сами "
        "собираются и пересаживаются")
    tile_descriptions["hydroponics"] = (
        "Grows crops from a seed in water under lamps and gives the seed back: wheat, carrots, potatoes, beetroot, cane, "
        "melons, pumpkins, cactus, oak. With fertilizer three times the crop, faster. 8 EU/t. Class I",
        "Растит урожай из семени в воде под лампами и возвращает семя: пшеница, морковь, картофель, свёкла, тростник, "
        "арбузы, тыквы, кактусы, дуб. С удобрением втрое больше и быстрее. 8 EU/т. Класс I")
    tile_descriptions["gas_holder"] = (
        "Stores 64 000 mB of one gas. Gas pipes and cells fill and empty it from any side the side panel allows. No energy",
        "Хранит 64 000 mB одного газа. Газовые трубы и капсулы наполняют и опустошают его с любой стороны, где это "
        "разрешено. Энергии не берёт")
    tile_descriptions["fuel_cell"] = (
        "Hydrogen into electricity: 4 mB a tick give 24 EU/t, 30 EU/t with 2 mB of oxygen as well. No moving parts. Class I",
        "Водород в электричество: 4 mB в такт дают 24 EU/т, с 2 mB кислорода — 30 EU/т. Без движущихся частей. Класс I")
    tile_descriptions["controller"] = (
        "Four rules: if a sensor on one side reads above or below a number, stop the machine on another side or send "
        "redstone out of it. Sensors: energy, fluid, items, working, redstone, day. Looks twice a second for 2 EU. Class I",
        "Четыре правила: если датчик с одной стороны показывает больше или меньше порога, остановить машину с другой "
        "стороны или подать туда редстоун. Датчики: энергия, жидкость, предметы, работает, редстоун, день. Смотрит дважды "
        "в секунду за 2 EU. Класс I")
    tile_descriptions["diesel_generator"] = ("Burns diesel: 96 EU/t at class II, 96 EU per mB",
                                              "Сжигает дизельное топливо: 96 EU/т класса II, 96 EU с mB")
    for key, texts in {
        f"tile.{MOD}.crude_oil.name": ("Crude Oil", "Нефть"),
        f"tile.{MOD}.chemical_waste.name": ("Chemical Waste", "Химические отходы"),
        f"gui.{MOD}.remediation_cleaned": ("Cleaned: %s blocks", "Очищено: %s бл."),
        f"gui.{MOD}.filter_only": ("Only", "Только"),
        f"gui.{MOD}.filter_except": ("Except", "Кроме"),
        f"gui.{MOD}.filter_only.hint": ("Takes only the items set", "Берёт только заданные предметы"),
        f"gui.{MOD}.filter_except.hint": ("Takes everything but the items set", "Берёт всё, кроме заданных"),
        f"gui.{MOD}.filter.hint": ("Click a slot with an item to set it, empty-handed to clear. An empty filter takes everything",
                                   "Щёлкни по ячейке предметом, чтобы задать, пустой рукой, чтобы очистить. Пустой фильтр берёт всё"),
        f"gui.{MOD}.arm_moved": ("Swings:", "Взмахов:"),
        f"gui.{MOD}.ctrl.side.down": ("Down", "Низ"),
        f"gui.{MOD}.ctrl.side.up": ("Up", "Верх"),
        f"gui.{MOD}.ctrl.side.front": ("Front", "Перед"),
        f"gui.{MOD}.ctrl.side.back": ("Back", "Зад"),
        f"gui.{MOD}.ctrl.side.left": ("Left", "Лево"),
        f"gui.{MOD}.ctrl.side.right": ("Right", "Право"),
        f"gui.{MOD}.ctrl.sensor.none": ("Off", "Выкл"),
        f"gui.{MOD}.ctrl.sensor.none.hint": ("The rule rests", "Правило не работает"),
        f"gui.{MOD}.ctrl.sensor.energy": ("Energy", "Энергия"),
        f"gui.{MOD}.ctrl.sensor.energy.hint": ("How full the machine on that side is with energy, in percent", "Сколько энергии в машине с той стороны, в процентах"),
        f"gui.{MOD}.ctrl.sensor.fluid": ("Fluid", "Жидкость"),
        f"gui.{MOD}.ctrl.sensor.fluid.hint": ("How full the tanks on that side are, in percent", "Насколько полны баки с той стороны, в процентах"),
        f"gui.{MOD}.ctrl.sensor.items": ("Items", "Предметы"),
        f"gui.{MOD}.ctrl.sensor.items.hint": ("How many items the inventory on that side holds", "Сколько предметов в инвентаре с той стороны"),
        f"gui.{MOD}.ctrl.sensor.working": ("Working", "Работает"),
        f"gui.{MOD}.ctrl.sensor.working.hint": ("Whether the machine on that side is working", "Работает ли машина с той стороны"),
        f"gui.{MOD}.ctrl.sensor.redstone": ("Redstone", "Редстоун"),
        f"gui.{MOD}.ctrl.sensor.redstone.hint": ("The redstone signal coming from that side, 0 to 15", "Редстоун-сигнал с той стороны, от 0 до 15"),
        f"gui.{MOD}.ctrl.sensor.daylight": ("Day", "День"),
        f"gui.{MOD}.ctrl.sensor.daylight.hint": ("Whether it is day", "День ли сейчас"),
        f"gui.{MOD}.held": ("Stopped by a controller", "Остановлен контроллером"),
        f"gui.{MOD}.ctrl.title": ("Rules", "Правила"),
        f"gui.{MOD}.ctrl.if": ("If", "Если"),
        f"gui.{MOD}.ctrl.then": ("then", "то"),
        f"gui.{MOD}.ctrl.now": ("now %s", "сейчас %s"),
        f"gui.{MOD}.ctrl.yes": ("yes", "да"),
        f"gui.{MOD}.ctrl.no": ("no", "нет"),
        f"gui.{MOD}.ctrl.action.stop": ("Stop", "Стоп"),
        f"gui.{MOD}.ctrl.action.signal": ("Signal", "Сигнал"),
        f"gui.{MOD}.ctrl.field0": ("What to watch", "Что смотреть"),
        f"gui.{MOD}.ctrl.field1": ("Which side to watch", "С какой стороны смотреть"),
        f"gui.{MOD}.ctrl.field2": ("Above or below", "Больше или меньше"),
        f"gui.{MOD}.ctrl.field3": ("The number", "Порог"),
        f"gui.{MOD}.ctrl.field5": ("What to do: stop the machine there, or send redstone out", "Что делать: остановить машину там или подать редстоун"),
        f"gui.{MOD}.ctrl.field6": ("Towards which side", "В какую сторону"),
        f"gui.{MOD}.ctrl.hint": ("Left click: next, right click: back", "ЛКМ — дальше, ПКМ — назад"),
        f"gui.{MOD}.ctrl.hint_value": ("Left click: more, right click: less, Shift: bigger steps", "ЛКМ — больше, ПКМ — меньше, Shift — крупный шаг"),
        f"gui.{MOD}.ctrl.status": ("Rules set: %s, holding: %s", "Правил: %s, сработало: %s"),
        f"gui.{MOD}.ctrl.side_hint": ("Sides are seen from the front", "Стороны — глядя на лицевую"),
        f"gui.{MOD}.solar_sun": ("Sun: %s%%, %s", "Солнце: %s%%, %s"),
        f"gui.{MOD}.solar_clear": ("clear", "ясно"),
        f"gui.{MOD}.solar_rain": ("rain", "дождь"),
        f"gui.{MOD}.solar_storm": ("thunderstorm", "гроза"),
        f"gui.{MOD}.solar_no_sky": ("no sky above", "нет неба"),
        f"gui.{MOD}.solar_dust": ("Dust: %s%%", "Пыль: %s%%"),
        f"gui.{MOD}.solar_output": ("Making %s EU/t", "Выдаёт %s EU/т"),
        f"gui.{MOD}.gas_holder_bar": ("%s / %s mB", "%s / %s mB"),
        f"gui.{MOD}.greenhouse_plants": ("Plants: %s, harvested: %s", "Растений: %s, собрано: %s"),
        f"gui.{MOD}.greenhouse_fertilizer": ("Fertilizer: %s steps", "Удобрения: %s шагов"),
        f"hwyla.{MOD}.progress": ("Progress: %s%%", "Прогресс: %s%%"),
        f"gui.{MOD}.sorter_hint": ("Matching goes ahead", "Совпавшее — вперёд"),
        f"gui.{MOD}.sorter_sorted": ("Sorted: %s", "Отсортировано: %s"),
        f"gui.{MOD}.drive_belts": ("Belts running: %s of %s", "Лент в работе: %s из %s"),
        f"gui.{MOD}.drive_stopped": ("Stopped, belts: %s of %s", "Стоит, лент: %s из %s"),
        f"gui.{MOD}.remediation_left": ("Poisoned near: %s", "Заражено: %s бл."),
        f"fluid.{MOD}.refinery_gas": ("Refinery Gas", "Нефтяной газ"),
        f"fluid.{MOD}.naphtha": ("Naphtha", "Нафта"),
        f"fluid.{MOD}.diesel": ("Diesel", "Дизельное топливо"),
        f"fluid.{MOD}.fuel_oil": ("Fuel Oil", "Мазут"),
        f"fluid.{MOD}.tar": ("Tar", "Гудрон"),
        f"fluid.{MOD}.ethylene": ("Ethylene", "Этилен"),
        f"fluid.{MOD}.vinyl_chloride": ("Vinyl Chloride", "Винилхлорид"),
        f"fluid.{MOD}.benzene": ("Benzene", "Бензол"),
        f"fluid.{MOD}.phenol": ("Phenol", "Фенол"),
        f"fluid.{MOD}.epichlorohydrin": ("Epichlorohydrin", "Эпихлоргидрин"),
        f"fluid.{MOD}.epoxy_resin": ("Epoxy Resin", "Эпоксидная смола"),
        f"fluid.{MOD}.hydrofluoric_acid": ("Hydrofluoric Acid", "Плавиковая кислота"),
        f"fluid.{MOD}.chloroform": ("Chloroform", "Хлороформ"),
        f"fluid.{MOD}.tetrafluoroethylene": ("Tetrafluoroethylene", "Тетрафторэтилен"),
        f"fluid.{MOD}.chemical_waste": ("Chemical Waste", "Химические отходы"),
        f"gui.{MOD}.rate_oil": ("Oil: %s mB/t", "Нефть: %s mB/т"),
        f"gui.{MOD}.derrick_no_field": ("No oil field below", "Под вышкой нет пласта"),
        f"gui.{MOD}.derrick_drilling": ("Drilling: %s / %s blocks", "Бурение: %s / %s бл."),
        f"gui.{MOD}.derrick_left": ("Left in the field: %sk mB", "В пласте: %s тыс. mB"),
        f"gui.{MOD}.quarry_no_markers": ("No markers found", "Нет разметки"),
        f"gui.{MOD}.quarry_hint": ("Set 2 markers", "Поставьте 2 вешки"),
        f"gui.{MOD}.quarry_layer": ("Layer Y: %s", "Слой Y: %s"),
        f"gui.{MOD}.quarry_done": ("Done at Y %s", "Готово, Y %s"),
        f"gui.{MOD}.quarry_mined": ("Mined: %s", "Добыто: %s"),
        f"gui.{MOD}.ore_drill_no_deposit": ("No deposit below", "Под буром нет залежи"),
        f"gui.{MOD}.ore_drill_drilling": ("Boring: %s/%s", "Бурение: %s/%s"),
        f"gui.{MOD}.ore_drill_brought": ("Ore: %s", "Руда: %s"),
        f"gui.{MOD}.ore_drill_left": ("Reserve: %s", "Запас: %s"),
        f"gui.{MOD}.ore_drill_spent": ("Reserve spent", "Запас выбран"),
        f"message.{MOD}.scanner_oil": ("Oil field: %sk mB, %s blocks %s, at Y %s", "Нефтяной пласт: %s тыс. mB, %s бл. %s, на Y %s"),
    }.items():
        add(key, texts)
    items.update({
        "resonance_crystal": ("Resonance Crystal", "Резонансный кристалл"),
        "resonant_circuit": ("Resonant Circuit", "Резонансный контур"),
        "ash": ("Ash", "Зола"), "fuel_pellet": ("Uranium Fuel Pellet", "Урановая таблетка"), "fuel_rod": ("Fuel Rod", "Топливный стержень"),
        "depleted_fuel_rod": ("Depleted Fuel Rod", "Отработанный стержень"), "chip_die": ("Chip Die", "Кристалл микросхемы"),
        "microcircuit": ("Microcircuit", "Микросхема"), "spare_blades": ("Turbine Blades", "Лопатки турбины"),
        "spare_vessel": ("Reactor Vessel Lining", "Облицовка корпуса реактора"),
        "spare_filters": ("Clean Room Filters", "Фильтры чистой комнаты"),
        "soot": ("Soot", "Сажа"),
        "polyethylene_pellets": ("Polyethylene Pellets", "Гранулы полиэтилена"),
        "pvc_pellets": ("PVC Pellets", "Гранулы ПВХ"),
        "fluoroplastic_pellets": ("Fluoroplastic Pellets", "Гранулы фторопласта"),
        "epoxy_board": ("Epoxy Circuit Board", "Эпоксидная плата"),
        "sorbent": ("Sorbent", "Сорбент"),
        "panel_brush": ("Panel Brush", "Щётка для панелей"),
        "fertilizer": ("Nitrogen Fertilizer", "Азотное удобрение"),
        "plastic_tube": ("Plastic Tube", "Пластиковая трубка"),
        "plastic_gear": ("Plastic Gear", "Пластиковая шестерня"),
        "multilayer_board": ("Multilayer Board", "Многослойная плата"),
        "spare_drive_plastic": ("Plastic Drive", "Пластиковый привод"),
        "spare_winding_fluoroplastic": ("Fluoroplastic Winding", "Обмотка во фторопласте"),
    })
    item_descriptions.update({
        "fuel_rod.desc": ("Burns in a reactor for %s more minutes", "Будет гореть в реакторе ещё %s мин."),
        "microcircuit": ("The fourth generation of circuits", "Четвёртое поколение схем"),
        "ash": ("Goes into concrete", "Идёт в бетон"),
        "soot": ("From a flue scrubber. Goes into rubber and asphalt", "Из дымоуловителя. Идёт в резину и асфальт"),
        "polyethylene_pellets": ("The press makes plastic sheets of them, one each", "Пресс делает из них листы пластика, по листу из гранулы"),
        "pvc_pellets": ("Insulates cable in the assembler", "Изолирует кабель в сборочном столе"),
        "fluoroplastic_pellets": ("Holds against acid, cold and heat: cryostat casing and superconducting cable",
                                  "Не боится кислоты, холода и жара: корпус криостата и сверхпроводящий кабель"),
        "epoxy_board": ("Two circuits on one board instead of one", "Две схемы на одной плате вместо одной"),
        "plastic_tube": ("Fluid and gas pipes, half as many again", "Трубы для жидкостей и газов, в полтора раза больше"),
        "plastic_gear": ("A machine drive without bronze, or a plastic one that wears a third as fast",
                         "Привод машины без бронзы или пластиковый, который изнашивается втрое медленнее"),
        "multilayer_board": ("10 microcircuits from 4 chip dies instead of 8", "10 микросхем из 4 кристаллов вместо 8"),
        "spare.plastic": ("Plastic: wears a third as fast, takes speed upgrades best", "Пластиковая: изнашивается втрое медленнее, легче всех переносит ускорители"),
        "fertilizer": ("Right-click a plant: it and the plants around it, 3 by 3, grow as from bone meal. Doubles growth in a greenhouse and hydroponics",
                       "ПКМ по растению: оно и растения вокруг, 3 на 3, растут как от костной муки. Удваивает рост в теплице и гидропонике"),
        "panel_brush": ("Right-click a solar panel to sweep the dust off it and the panels around it, 5 by 5",
                        "ПКМ по солнечной панели сметает пыль с неё и с панелей вокруг, 5 на 5"),
        "sorbent": ("Right-click poisoned soil or a pool of chemical waste to clean it; the remediation station uses it too",
                    "ПКМ по отравленной земле или луже химических отходов очищает её; расходует и очистная установка"),
        "spare_blades.desc": ("Steam and hydro turbines", "Паровые турбины и гидроагрегаты"),
        "spare_filters.desc": ("The photolithograph's clean room. Clog with work; clogged, they let dust in and spoil chips",
                               "Чистая комната фотолитографа. Забиваются в работе; забитые пропускают пыль, и кристаллы портятся"),
        "spare_vessel.desc": ("The nuclear reactor. Wears only from overheating", "Атомный реактор. Изнашивается только от перегрева"),
    })
    for key, texts in {
        f"part.{MOD}.blades": ("Blades", "Лопатки"), f"part.{MOD}.vessel": ("Vessel", "Корпус реактора"),
        f"part.{MOD}.filters": ("Air Filters", "Воздушные фильтры"),
        f"gui.{MOD}.turbine_speed": ("Rotor speed: %s%%", "Обороты ротора: %s%%"),
        f"gui.{MOD}.reactor_heat": ("Core: %s / %s °C", "Активная зона: %s / %s °C"),
        f"fluid.{MOD}.superheated_steam": ("Superheated Steam", "Перегретый пар"),
        f"fluid.{MOD}.heavy_water": ("Heavy Water", "Тяжёлая вода"),
        f"fluid.{MOD}.titanium_tetrachloride": ("Titanium Tetrachloride", "Тетрахлорид титана"),
        f"fluid.{MOD}.photoresist": ("Photoresist", "Фоторезист"),
        f"fluid.{MOD}.liquid_nitrogen": ("Liquid Nitrogen", "Жидкий азот"),
        f"fluid.{MOD}.liquid_sodium": ("Liquid Sodium", "Жидкий натрий"),
        f"fluid.{MOD}.hot_sodium": ("Hot Sodium", "Раскалённый натрий"),
        f"gui.{MOD}.rate_condensed": ("Condensing: %s mB/t", "Конденсирует: %s mB/т"),
        f"gui.{MOD}.rate_nitrogen": ("Nitrogen: %s mB/t", "Азот: %s mB/т"),
        f"gui.{MOD}.grid_charge": ("Charge of the stores: %s / %s", "Заряд накопителей: %s / %s"),
        f"gui.{MOD}.grid_cut": ("Boards cut: %s", "Отключено щитов: %s"),
        f"gui.{MOD}.panel": ("Control panel", "Пульт"),
        f"gui.{MOD}.panel.cut_below": ("Cut when charge below:", "Отключать ниже:"),
        f"gui.{MOD}.panel.queue": ("Priority %s", "Очередь %s"),
        f"gui.{MOD}.panel.boards": ("Boards: %s", "Щиты: %s"),
        f"gui.{MOD}.panel.none": ("No distribution boards within 48 blocks", "Нет распределительных щитов в радиусе 48 блоков"),
        f"gui.{MOD}.panel.board": ("Board at %s %s %s", "Щит: %s %s %s"),
        f"gui.{MOD}.panel.priority1": ("Priority 1: vital, never cut", "Очередь 1: жизненно важные, не отключаются"),
        f"gui.{MOD}.panel.priority2": ("Priority 2: ordinary", "Очередь 2: обычные"),
        f"gui.{MOD}.panel.priority3": ("Priority 3: secondary, cut first", "Очередь 3: второстепенные, отключаются первыми"),
        f"gui.{MOD}.panel.cut_hint": ("Cut below %s of the stores' charge, back at %s", "Отключаются ниже %s заряда накопителей, возвращаются при %s"),
        f"gui.{MOD}.panel.on": ("On", "Включён"),
        f"gui.{MOD}.panel.shed": ("Cut by the dispatcher: the stores are low", "Отключён диспетчером: мало заряда"),
        f"gui.{MOD}.panel.manual": ("Switched off by hand", "Выключен вручную"),
        f"gui.{MOD}.panel.gives": ("Gives %s EU/t", "Выдаёт %s EU/т"),
        f"gui.{MOD}.panel.row_hint": ("Click: switch off or on. Click the number: priority", "Клик: выключить или включить. Клик по цифре: очередь"),
        f"gui.{MOD}.grid_flow": ("In %s, out %s EU/t", "Вход %s, выход %s EU/т"),
        f"gui.{MOD}.grid_counts": ("Stores %s, boards %s, cut %s", "Накоп. %s, щитов %s, откл. %s"),
        f"gui.{MOD}.sag": ("The grid sags: slower", "Просадка сети: медленнее"),
        f"gui.{MOD}.tower_on": ("Resonating", "Резонанс"),
        f"gui.{MOD}.tower_charging": ("Charging: %s%% of the start", "Заряд: %s%% до запуска"),
        f"gui.{MOD}.tower_counts": ("Machines %s, receivers %s", "Машин %s, приёмников %s"),
        f"gui.{MOD}.tower_linked": ("Network: %s more towers", "Сеть: ещё башен %s"),
        f"gui.{MOD}.tower_rate": ("Through the air: %s EU/t", "По воздуху: %s EU/т"),
        f"gui.{MOD}.receiver_rate": ("Received: %s EU/t", "Принято: %s EU/т"),
        f"message.{MOD}.priority": ("Board priority: %s", "Приоритет щита: %s"),
        f"priority.{MOD}.1": ("1, vital: never cut", "1, важный: не отключается"),
        f"priority.{MOD}.2": ("2, ordinary", "2, обычный"),
        f"priority.{MOD}.3": ("3, secondary: cut first", "3, второстепенный: отключается первым"),
    }.items():
        add(key, texts)
    for metal in ORES:
        en, _, feminine, _ = metals[metal]
        add(f"tile.{MOD}.{metal}_ore.name", (f"{en} Ore", f"{feminine} руда"))
    for material in MATERIALS:
        m, f, n, gen = material["ru"]
        words = {"en": material["en"], "M": m, "F": f, "N": n, "m": m.lower(), "f": f.lower(), "n": n.lower(), "gen": gen}
        for form in material["forms"]:
            en, ru = FORM_NAMES[form]
            kind = "tile" if form == "block" else "item"
            add(f"{kind}.{MOD}.{registry(form, material['name'])}.name", (en.format(**words), ru.format(**words)))
    for name, texts in blocks.items():
        add(f"tile.{MOD}.{name}.name", texts)
    # Tooltips and the handbook format these, so a lone percent sign must be doubled
    lone_percent = lambda text: __import__("re").sub(r"(?<!%)%(?![sd%]|\d+\$)", "%%", text)
    for name, texts in tile_descriptions.items():
        add(f"tile.{MOD}.{name}.desc", tuple(lone_percent(t) for t in texts))
    for name, texts in items.items():
        add(f"item.{MOD}.{name}.name", texts)
    for name, texts in item_descriptions.items():
        add(f"item.{MOD}.{name}" + ("" if "." in name else ".desc"), tuple(lone_percent(t) for t in texts))
    for metal in ("bronze", "steel"):
        for kind, (en, ru, gender) in tools.items():
            add(f"item.{MOD}.{metal}_{kind}.name", (f"{metals[metal][0]} {en}", f"{metals[metal][gender]} {ru}"))
    # What leads the player
    add(f"item.{MOD}.handbook.name", ("Engineer's Handbook", "Справочник инженера"))
    for key, texts in {
        "tab_chapters": ("Chapters", "Главы"), "tab_machines": ("Machines", "Машины"), "tab_chains": ("Chains", "Цепочки"),
        "search": ("Search...", "Поиск..."), "found": ("Found: %s", "Найдено: %s"), "nothing": ("Nothing found", "Ничего не найдено"),
        "back": ("< Back", "< Назад"), "era": ("Era: %s", "Эпоха: %s"), "class": ("Class: %s", "Класс: %s"),
        "class_hatch": ("Class: from its energy input", "Класс: по энергетическому входу"),
        "class_out": ("Gives class %s", "Отдаёт класс %s"),
        "runs_on": ("Runs on: %s", "Работает от: %s"),
        "parts": ("Parts: %s", "Детали: %s"), "craft": ("Crafting", "Крафт"), "made_in": ("Made in", "Делается в"),
        "no_craft": ("Not crafted", "Не крафтится"),
        "layers": ("Layers, from the bottom up; the front row is at the bottom", "Слои снизу вверх; передний ряд внизу"),
        "layer": ("Layer %s of %s", "Слой %s из %s"),
        "blocks": ("Blocks", "Блоки"),
        "hatch_note": ("Hatches and ports go in place of any casing marked #", "Люки и порты ставятся на место любого корпуса"),
        "recipes": ("Recipes: %s", "Рецептов: %s"), "more_jei": ("All of them in JEI: U over the machine",
                                                                 "Все — в JEI: U над машиной"),
        "open": ("Click: open its page", "Клик: открыть страницу"),
        "chance": ("Chance %s%%", "Шанс %s%%"),
        "step_missing": ("(recipe removed)", "(рецепт убран)"),
        "unit_ru": ("rotation (RU)", "вращения (RU)"), "unit_heat": ("heat", "тепла"),
        "rate": ("%s %s/t, %s s", "%s %s/т, %s с"),
    }.items():
        add(f"gui.{MOD}.handbook.{key}", texts)
    add(f"item.{MOD}.handbook.desc", ("Eras, a page for every machine, processing chains and search",
                                       "Эпохи, страница на каждую машину, цепочки переработки и поиск"))
    add(f"message.{MOD}.welcome", ("Ohmworks: the engineer's handbook is in your bag. The goals of every era are in the "
                                   "advancements (L), tab Ohmworks",
                                   "Ohmworks: справочник инженера у тебя в инвентаре. Цели каждой эпохи — в достижениях (L), "
                                   "вкладка Ohmworks"))
    import guide_content
    for name, parent, icon, criterion, frame, en, ru in guide_content.ADVANCEMENTS:
        add(f"advancement.{MOD}.{name}.title", (en[0], ru[0]))
        add(f"advancement.{MOD}.{name}.desc", (en[1], ru[1]))
    (ROOT / "lang").mkdir(parents=True, exist_ok=True)
    for code, content in zip(("en_us", "ru_ru"), lines):
        (ROOT / f"lang/{code}.lang").write_text("\n".join(content) + "\n", encoding="utf-8", newline="\n")


# ---------------------------------------------------------------- machine recipes

def machine_recipes():
    """Default recipes of every machine, read by recipe/RecipeLoader.java. A pack changes them in
    config/ohmworks/recipes. Items: ore dictionary names or modid:item[@meta]; "2x " in front sets the count."""
    maps = {}

    def add(machine, id, inputs, outputs, ticks, **extra):
        recipe = {"id": id, "in": inputs, "out": outputs, "ticks": ticks, **extra}
        assert id not in {r["id"] for r in maps.setdefault(machine, [])}, (machine, id)
        maps[machine].append(recipe)

    chance = lambda item, value: {"item": item, "chance": value}
    has_ingot = lambda m: "ingot" in m["forms"] or "ingot" in m.get("vanilla", {})
    water = {"fluids_in": ["500x water"]}

    # Crusher: ore doubles, ingots back to dust, and the usual vanilla grinding
    for metal in having("crushed"):
        add("crusher", f"ore_{metal}", [ore_name("ore", metal)], [f"2x {ore_name('crushed', metal)}"], 300)
    for m in MATERIALS:
        if "dust" in m["forms"] and has_ingot(m):
            add("crusher", f"ingot_{m['name']}", [ore_name("ingot", m["name"])], [ore_name("dust", m["name"])], 200)
    add("crusher", "coal", ["minecraft:coal@*"], ["dustCoal"], 150)
    for id, source, result, ticks in (
            ("cobblestone", "cobblestone", "minecraft:gravel", 200), ("stone", "stone", "minecraft:cobblestone", 200),
            ("gravel", "gravel", "minecraft:sand", 200), ("sandstone", "sandstone", "4x minecraft:sand", 200),
            ("glowstone", "glowstone", "4x minecraft:glowstone_dust", 200),
            ("ore_redstone", "oreRedstone", "8x minecraft:redstone", 300), ("ore_coal", "oreCoal", "2x minecraft:coal", 300),
            ("ore_diamond", "oreDiamond", "2x minecraft:diamond", 400), ("ore_emerald", "oreEmerald", "2x minecraft:emerald", 400),
            ("ore_quartz", "oreQuartz", "3x minecraft:quartz", 300), ("ore_lapis", "oreLapis", "10x minecraft:dye@4", 300),
            ("blaze_rod", "minecraft:blaze_rod", "4x minecraft:blaze_powder", 200),
            ("bone", "minecraft:bone", "5x minecraft:dye@15", 150)):
        add("crusher", id, [source], [result], ticks)

    # Ore washer: crushed ore comes out clean, now and then with a second piece
    for metal in having("purified"):
        purified = ore_name("purified", metal)
        add("ore_washer", f"crushed_{metal}", [ore_name("crushed", metal)], [purified, chance(purified, 0.15)], 200, **water)
    add("ore_washer", "gravel", ["gravel"], ["minecraft:flint", chance("minecraft:clay_ball", 0.25)], 100, **water)

    # Centrifuge: clean ore into dust and the metal that is often found with it
    for metal, bonus in (("copper", "gold"), ("tin", "iron"), ("lead", "silver"), ("silver", "lead"),
                         ("nickel", "iron"), ("iron", "chrome"), ("gold", "silver"),
                         ("tungsten", "iron")):
        add("centrifuge", f"purified_{metal}", [ore_name("purified", metal)],
            [ore_name("dust", metal), chance(ore_name("dust", bonus), 0.25)], 300)
    add("centrifuge", "magma_cream", ["minecraft:magma_cream"], ["minecraft:blaze_powder", "minecraft:slime_ball"], 200)
    add("centrifuge", "soul_sand", ["minecraft:soul_sand"], ["minecraft:sand", chance("minecraft:quartz", 0.2)], 200)

    for metal in having("plate"):
        add("press", f"plate_{metal}", [ore_name("ingot", metal)], [ore_name("plate", metal)], 200)
    # Drawing dies: a steel one gets three wires out of an ingot, a diamond one four; the hard metals need the diamond.
    for metal in having("wire"):
        wire = lambda n: [f"{n}x {ore_name('wire', metal)}"]
        if metal in HARD_WIRE:
            add("wire_mill", f"wire_{metal}", [ore_name("ingot", metal)], wire(2), 200, circuit=DIAMOND_DIE)
            continue
        add("wire_mill", f"wire_{metal}", [ore_name("ingot", metal)], wire(2), 150)
        add("wire_mill", f"wire_{metal}_steel_die", [ore_name("ingot", metal)], wire(3), 150, circuit=STEEL_DIE)
        add("wire_mill", f"wire_{metal}_diamond_die", [ore_name("ingot", metal)], wire(4), 150, circuit=DIAMOND_DIE)
    for metal in having("rod"):
        add("wire_mill", f"rod_{metal}", [ore_name("ingot", metal)], [ore_name("rod", metal)], 150, circuit=2)

    for form in ("ingot", "dust"):
        for alloy, (a, na), (b, nb), count in (("bronze", ("copper", 3), ("tin", 1), 4), ("invar", ("iron", 2), ("nickel", 1), 3),
                                               ("electrum", ("gold", 1), ("silver", 1), 2)):
            add("alloy_smelter", f"{alloy}_from_{form}", [f"{na}x {ore_name(form, a)}", f"{nb}x {ore_name(form, b)}"],
                [f"{count}x ingot{alloy.capitalize()}"], 300)
        add("blast_furnace", f"steel_from_{form}", [ore_name(form, "iron"), "2x dustCoal"], ["ingotSteel"], 400)
    add("alloy_smelter", "silicon", ["2x sand", "dustCoal"], [f"2x {MOD}:silicon"], 300)
    # Blowing oxygen through the melt burns the carbon off far faster and needs less coal.
    add("blast_furnace", "steel_with_oxygen", ["ingotIron", "dustCoal"], ["ingotSteel"], 160,
        fluids_in=["250x oxygen"])
    # Electrolysis: water splits into twice as much hydrogen as oxygen; sugar leaves carbon behind.
    add("electrolyzer", "water", [], [], 400, eut=30, fluids_in=["1000x water"], fluids_out=["1000x hydrogen", "500x oxygen"])
    add("electrolyzer", "sugar", ["4x minecraft:sugar"], ["dustCoal"], 200, eut=30,
        fluids_out=["500x hydrogen", "250x oxygen"])
    # Clean ore skips the separate smelting step and makes better use of the heat.
    add("blast_furnace", "steel_from_purified", ["3x crushedPurifiedIron", "4x dustCoal"], ["4x ingotSteel"], 900)

    # The workshop: shaft-driven machines are slower than the electric ones, the crucible burns fuel
    for metal in having("crushed"):
        crushed = ore_name("crushed", metal)
        add("millstone", f"ore_{metal}", [ore_name("ore", metal)], [crushed, chance(crushed, 0.5)], 200)
    for material in MATERIALS:
        metal = material["name"]
        if "dust" in material["forms"] and has_ingot(material):
            add("millstone", f"ingot_{metal}", [ore_name("ingot", metal)], [ore_name("dust", metal)], 120)
    add("millstone", "wheat", ["minecraft:wheat"], ["minecraft:wheat_seeds", chance("minecraft:wheat_seeds", 0.5)], 60)
    add("millstone", "bone", ["minecraft:bone"], ["4x minecraft:dye@15", chance("minecraft:dye@15", 0.5)], 80)
    for metal in having("plate"):
        if has_ingot(next(m for m in MATERIALS if m["name"] == metal)):
            add("crank_press", f"plate_{metal}", [ore_name("ingot", metal)], [ore_name("plate", metal)], 240)
    for metal in [m for m in having("wire") if m not in HARD_WIRE]:
        add("crank_press", f"wire_{metal}", [ore_name("ingot", metal)], [f"2x {ore_name('wire', metal)}"], 200, circuit=2)
    for seed in ("wheat_seeds", "pumpkin_seeds", "melon_seeds", "beetroot_seeds"):
        add("crank_press", f"oil_{seed}", [f"minecraft:{seed}"], [], 80, fluids_out=["100x ohmworks_plant_oil"])
    for metal in having("rod"):
        material = next(m for m in MATERIALS if m["name"] == metal)
        extra = [chance(ore_name("dust_small", metal), 0.5)] if "dust_small" in material["forms"] else []
        add("lathe", f"rod_{metal}", [ore_name("ingot", metal)], [ore_name("rod", metal)] + extra, 160)
    add("lathe", "sticks", ["plankWood"], ["4x minecraft:stick"], 40)
    add("power_hammer", "wrought_iron", ["ingotIron"], ["ingotWroughtIron"], 300)
    add("power_hammer", "gravel", ["cobblestone"], ["minecraft:gravel"], 100)
    add("power_hammer", "sand", ["gravel"], ["minecraft:sand"], 100)
    add("crucible", "steel_from_wrought", ["2x ingotWroughtIron", "dustCoal"], ["2x ingotSteel"], 1200)
    add("crucible", "steel_from_iron", ["3x ingotIron", "dustCoal"], ["ingotSteel"], 2400)
    add("crucible", "bronze", ["3x ingotCopper", "ingotTin"], ["4x ingotBronze"], 600)

    # The shop
    by_name = {m["name"]: m for m in MATERIALS}
    meltable = lambda m: has_ingot(m) and m.get("melting", 0) <= 2000
    add("cutter", "planks", ["logWood"], ["6x minecraft:planks"], 100)
    add("cutter", "glass_panes", ["blockGlass"], ["3x minecraft:glass_pane"], 80)
    add("cutter", "stone_slabs", ["stone"], ["2x minecraft:stone_slab"], 80)
    for metal in having("bolt"):
        add("cutter", f"bolt_{metal}", [ore_name("rod", metal)], [f"4x {ore_name('bolt', metal)}"], 120)
    for metal in having("foil"):
        add("bender", f"foil_{metal}", [ore_name("plate", metal)], [f"2x {ore_name('foil', metal)}"], 100)
    for metal in having("ring"):
        add("bender", f"ring_{metal}", [ore_name("rod", metal)], [ore_name("ring", metal)], 100)
    add("bender", "bucket", ["3x plateIron"], ["minecraft:bucket"], 120)
    for metal in having("screw"):
        add("lathe", f"screw_{metal}", [ore_name("bolt", metal)], [ore_name("screw", metal)], 80)
    add("mixer", "asphalt", [f"{MOD}:bitumen", "4x gravel", "2x sand"], [f"8x {MOD}:asphalt"], 200)
    add("mixer", "bronze", ["3x dustCopper", "dustTin"], ["4x dustBronze"], 100)
    add("mixer", "invar", ["2x dustIron", "dustNickel"], ["3x dustInvar"], 100)
    add("mixer", "electrum", ["dustGold", "dustSilver"], ["2x dustElectrum"], 100)
    add("mixer", "nichrome", ["4x dustNickel", "dustChrome"], ["5x dustNichrome"], 160)
    add("mixer", "raw_rubber", ["dustCoal"], [f"2x {MOD}:raw_rubber"], 200, fluids_in=["250x ohmworks_plant_oil"])
    # Soot and sulfur from the flue scrubber
    add("mixer", "raw_rubber_soot", [f"{MOD}:soot"], [f"3x {MOD}:raw_rubber"], 200, fluids_in=["250x ohmworks_plant_oil"])
    add("mixer", "asphalt_soot", [f"{MOD}:bitumen", f"{MOD}:soot", "6x gravel"], [f"12x {MOD}:asphalt"], 200)
    add("mixer", "gunpowder", ["2x dustSulfur", "dustCoal"], ["3x minecraft:gunpowder"], 100)
    for metal, material in by_name.items():
        if not meltable(material):
            continue
        if "plate" in material["forms"]:
            add("caster", f"plate_{metal}", [ore_name("ingot", metal)], [ore_name("plate", metal)], 80, circuit=1)
        if "rod" in material["forms"]:
            add("caster", f"rod_{metal}", [ore_name("ingot", metal)], [ore_name("rod", metal)], 80, circuit=2)
        if "gear" in material["forms"]:
            add("caster", f"gear_{metal}", [f"4x {ore_name('ingot', metal)}"], [ore_name("gear", metal)], 200, circuit=3)
    add("caster", "glass_bulb", ["blockGlass"], [f"2x {MOD}:glass_bulb"], 100, circuit=4)
    add("assembler", "relay", [f"{MOD}:coil", "2x stickIron", "plateIron", "wireCopper"], [f"2x {MOD}:relay"], 200)
    add("assembler", "vacuum_tube", [f"{MOD}:glass_bulb", "wireTungsten", "2x wireNickel"], [f"{MOD}:unsealed_tube"], 200, eut=32)
    add("vacuum_pump", "vacuum_tube", [f"{MOD}:unsealed_tube"], [f"{MOD}:vacuum_tube"], 160)
    add("assembler", "circuit", [f"{MOD}:vacuum_tube", "2x wireCopper", "plateTin", "2x dustRedstone"], [f"2x {MOD}:circuit"], 200)
    add("assembler", "circuit_from_silicon", ["2x itemSilicon", "2x wireCopper", "plateTin", "dustRedstone"],
        [f"4x {MOD}:circuit"], 200, eut=64, tier=2)
    add("assembler", "motor", ["2x wireCopper", "stickIron", "2x plateIron", "dustRedstone"], [f"2x {MOD}:motor"], 200)
    add("assembler", "coil", ["8x wireCopper", "ingotIron"], [f"2x {MOD}:coil"], 160)
    induction = {"eut": 120, "tier": 2}
    for form, ticks in (("dust", 400), ("crushed", 300), ("purified", 300)):
        add("induction_furnace", f"tungsten_from_{form}", [ore_name(form, "tungsten")], ["ingotTungsten"], ticks, **induction)
    add("induction_furnace", "chrome", ["dustChrome"], ["ingotChrome"], 300, eut=96, tier=2)
    add("induction_furnace", "nichrome_from_dust", ["5x dustNichrome"], ["5x ingotNichrome"], 300, eut=96, tier=2)
    add("induction_furnace", "nichrome", ["4x ingotNickel", "ingotChrome"], ["5x ingotNichrome"], 400, eut=96, tier=2)
    add("induction_furnace", "steel", ["ingotIron", "dustCoal"], ["ingotSteel"], 100, eut=64, tier=2)
    add("induction_furnace", "silicon", ["2x sand", "dustCoal"], [f"3x {MOD}:silicon"], 160, eut=32, tier=2)

    # The power plant era: titanium, zirconium, uranium, stainless steel, concrete, chips
    add("crusher", "ore_rutile", ["oreRutile"], ["2x dustRutile"], 300)
    add("centrifuge", "mineral_sand", ["8x sand"], ["dustZircon", chance("dustRutile", 0.2)], 400)
    add("centrifuge", "purified_uranium", ["crushedPurifiedUranium"], ["dustUranium", chance("dustLead", 0.25)], 300)
    add("centrifuge", "depleted_fuel_rod", [f"{MOD}:depleted_fuel_rod"], [chance("dustUranium", 0.5), "stickZirconium"], 600)
    add("chemical_reactor", "titanium_tetrachloride", ["dustRutile", "dustCoal"], [], 300,
        fluids_in=["1000x chlorine"], fluids_out=["1000x ohmworks_titanium_tetrachloride"])
    add("chemical_reactor", "sodium", ["4x dustSalt", "dustCoal"], [], 300, eut=256, tier=3,
        fluids_out=["500x ohmworks_liquid_sodium"])
    add("chemical_reactor", "photoresist", [], [], 200, fluids_in=["250x ohmworks_crude_oil", "100x ohmworks_sulfuric_acid"],
        fluids_out=["250x ohmworks_photoresist"])
    add("electrolytic_bath", "titanium", [], ["dustTitanium"], 200, eut=256, tier=3,
        fluids_in=["1000x ohmworks_titanium_tetrachloride"])
    add("electrolytic_bath", "zirconium", ["2x dustZircon", "dustCoal"], ["ingotZirconium"], 400, eut=256, tier=3)
    for metal in ("titanium", "stainless_steel", "uranium"):
        add("induction_furnace", f"{metal}_from_dust", [ore_name("dust", metal)], [ore_name("ingot", metal)], 300, eut=120, tier=2)
    add("mixer", "stainless_steel", ["6x dustSteel", "dustChrome", "dustNickel"], ["8x dustStainlessSteel"], 200)
    add("mixer", "concrete_ash", ["2x sand", "gravel", f"{MOD}:ash"], [f"4x {MOD}:concrete"], 160, fluids_in=["500x water"])
    add("mixer", "concrete_clay", ["2x sand", "gravel", "minecraft:clay_ball"], [f"2x {MOD}:concrete"], 160,
        fluids_in=["500x water"])
    add("press", "fuel_pellet", ["2x dustUranium"], [f"{MOD}:fuel_pellet"], 200)
    add("assembler", "fuel_rod", [f"4x {MOD}:fuel_pellet", "2x plateZirconium", "stickZirconium"], [f"{MOD}:fuel_rod"], 400,
        eut=64, tier=2)
    add("refinery", "heavy_water", [], [], 400, circuit=4, fluids_in=["2000x water"], fluids_out=["20x ohmworks_heavy_water"])
    add("photolithograph", "chip_die", [f"{MOD}:doped_wafer"], [f"4x {MOD}:chip_die"], 400, eut=1024, tier=4,
        fluids_in=["100x ohmworks_photoresist"])
    add("assembler", "microcircuit", [f"{MOD}:chip_die", f"{MOD}:plastic_board", "2x wireGold", "wireElectrolyticCopper"],
        [f"2x {MOD}:microcircuit"], 300, eut=64, tier=2)
    add("assembler", "microcircuit_epoxy", [f"2x {MOD}:chip_die", f"{MOD}:epoxy_board", "4x wireGold", "2x wireElectrolyticCopper"],
        [f"4x {MOD}:microcircuit"], 400, eut=64, tier=2)

    # The grid era: rare earths from monazite, the superconducting alloy
    add("crusher", "ore_monazite", ["oreMonazite"], ["2x dustMonazite"], 300)
    add("chemical_reactor", "rare_earth", ["2x dustMonazite"], ["dustRareEarth"], 400,
        fluids_in=["500x ohmworks_sulfuric_acid"])
    add("mixer", "superconductor", ["2x dustRareEarth", "3x dustElectrolyticCopper"], ["4x dustSuperconductor"], 300,
        fluids_in=["1000x oxygen"])
    # The finale: resonance crystals grown cold, resonant circuits printed at class V
    add("chemical_reactor", "resonance_crystal", ["4x gemQuartz", "dustRareEarth"], [f"{MOD}:resonance_crystal"], 400,
        fluids_in=["250x ohmworks_liquid_nitrogen"])
    # Liquid nitrogen in the chemical reactor: lava frozen to obsidian, water to packed ice, a drive hardened in the cold
    add("chemical_reactor", "obsidian", [], ["minecraft:obsidian"], 100, fluids_in=["1000x lava", "100x ohmworks_liquid_nitrogen"])
    add("chemical_reactor", "packed_ice", [], ["minecraft:packed_ice"], 60, fluids_in=["1000x water", "50x ohmworks_liquid_nitrogen"])
    add("chemical_reactor", "cryo_drive", [f"{MOD}:spare_drive"], [f"{MOD}:spare_drive_steel"], 300,
        fluids_in=["250x ohmworks_liquid_nitrogen"])
    add("photolithograph", "resonant_circuit", [f"{MOD}:microcircuit", f"{MOD}:resonance_crystal"],
        [f"{MOD}:resonant_circuit"], 600, eut=4096, tier=5, fluids_in=["250x ohmworks_liquid_nitrogen"])
    add("induction_furnace", "superconductor_from_dust", ["dustSuperconductor"], ["ingotSuperconductor"], 400, eut=512, tier=4)

    # The substation era: minerals, oil, chemistry, electrolysis, the third generation of circuits
    add("crusher", "ore_bauxite", ["oreBauxite"], ["2x dustBauxite"], 300)
    add("crusher", "ore_salt", ["oreSalt"], ["3x dustSalt"], 200)
    add("crusher", "diorite", ["minecraft:stone@3"], ["2x dustFeldspar"], 200)
    add("mixer", "porcelain", ["2x minecraft:clay_ball", "gemQuartz", "dustFeldspar"], [f"4x {MOD}:porcelain_blend"], 160)
    crude, plant = "ohmworks_crude_oil", "ohmworks_plant_oil"
    add("refinery", "oil_shale", ["oreOilShale"], ["minecraft:gravel"], 300, fluids_out=[f"500x {crude}"])
    add("refinery", "transformer_oil", [], ["dustSulfur"], 400, circuit=1, fluids_in=[f"1000x {crude}"],
        fluids_out=["500x ohmworks_transformer_oil"])
    add("refinery", "bitumen", [], [f"2x {MOD}:bitumen", chance("dustSulfur", 0.5)], 300, circuit=2,
        fluids_in=[f"1000x {crude}"])
    # Plant oil makes a transformer oil too, a natural one, but much of it boils away.
    add("refinery", "plant_transformer_oil", [], [], 600, circuit=3, fluids_in=[f"1000x {plant}"],
        fluids_out=["250x ohmworks_transformer_oil"])
    # 1.6: refining in stages
    add("distillation_column", "crude", [], [], 200, eut=64, tier=2, fluids_in=[f"1000x {crude}"],
        fluids_out=["150x refinery_gas", "250x ohmworks_naphtha", "250x ohmworks_diesel", "200x ohmworks_fuel_oil",
                    "150x ohmworks_tar"])
    add("cracker", "steam_cracking", [], [], 200, fluids_in=["1000x ohmworks_naphtha", "1000x steam"],
        fluids_out=["600x ethylene", "300x refinery_gas"])
    add("cracker", "hydrocracking", [], [], 300, fluids_in=["1000x ohmworks_fuel_oil", "500x hydrogen"],
        fluids_out=["600x ohmworks_diesel", "300x ohmworks_naphtha"])
    add("cracker", "tar_cracking", [], [], 400, eut=64, fluids_in=["1000x ohmworks_tar", "1000x hydrogen"],
        fluids_out=["500x ohmworks_fuel_oil", "300x ohmworks_diesel"])
    add("refinery", "bitumen_tar", [], [f"4x {MOD}:bitumen", chance("dustSulfur", 0.5)], 300, circuit=2,
        fluids_in=["1000x ohmworks_tar"])
    add("refinery", "transformer_oil_diesel", [], [], 300, circuit=1, fluids_in=["1000x ohmworks_diesel"],
        fluids_out=["900x ohmworks_transformer_oil"])
    add("chemical_reactor", "plastic_ethylene", [], [f"4x {MOD}:plastic_sheet"], 200, fluids_in=["500x ethylene"])
    add("chemical_reactor", "synthetic_rubber", ["dustSulfur"], [f"4x {MOD}:rubber"], 200, fluids_in=["500x ethylene"])
    add("chemical_reactor", "synthetic_rubber_soot", ["dustSulfur", f"{MOD}:soot"], [f"6x {MOD}:rubber"], 200, fluids_in=["500x ethylene"])
    add("chemical_reactor", "steam_reforming", [], [], 200, fluids_in=["500x refinery_gas", "1000x water"],
        fluids_out=["1500x hydrogen"])
    add("electrolyzer", "brine", ["2x dustSalt"], [f"{MOD}:caustic_soda"], 400, eut=30, fluids_in=["1000x water"],
        fluids_out=["500x chlorine", "500x hydrogen"])
    add("chemical_reactor", "sulfuric_acid", ["dustSulfur"], [], 200, fluids_in=["1000x water", "1000x oxygen"],
        fluids_out=["1000x ohmworks_sulfuric_acid"])
    # 1.19: Applied Energistics 2, only when it is installed
    ae2 = {"mod": "appliedenergistics2"}
    add("crusher", "ae2_certus_ore", ["oreCertusQuartz"], ["2x dustCertusQuartz"], 300, **ae2)
    add("crusher", "ae2_charged_certus_ore", ["oreChargedCertusQuartz"], ["2x dustCertusQuartz"], 300, **ae2)
    add("crusher", "ae2_certus", ["crystalCertusQuartz"], ["dustCertusQuartz"], 150, **ae2)
    add("crusher", "ae2_fluix", ["crystalFluix"], ["dustFluix"], 150, **ae2)
    # 1.18: agro
    add("chemical_reactor", "ammonia", [], [], 200, eut=48, fluids_in=["2000x hydrogen"], fluids_out=["1000x ammonia"])
    add("chemical_reactor", "fertilizer", [], [f"4x {MOD}:fertilizer"], 200, fluids_in=["500x ammonia", "250x ohmworks_sulfuric_acid"])
    add("hydroponics", "wheat", ["minecraft:wheat_seeds"], ["minecraft:wheat", "minecraft:wheat_seeds"], 600, fluids_in=["250x water"])
    add("hydroponics", "wheat_fertilized", ["minecraft:wheat_seeds", f"{MOD}:fertilizer"], ["3x minecraft:wheat", "2x minecraft:wheat_seeds"], 400, fluids_in=["250x water"])
    add("hydroponics", "carrot", ["minecraft:carrot"], ["2x minecraft:carrot"], 600, fluids_in=["250x water"])
    add("hydroponics", "carrot_fertilized", ["minecraft:carrot", f"{MOD}:fertilizer"], ["5x minecraft:carrot"], 400, fluids_in=["250x water"])
    add("hydroponics", "potato", ["minecraft:potato"], ["2x minecraft:potato"], 600, fluids_in=["250x water"])
    add("hydroponics", "potato_fertilized", ["minecraft:potato", f"{MOD}:fertilizer"], ["5x minecraft:potato"], 400, fluids_in=["250x water"])
    add("hydroponics", "beetroot", ["minecraft:beetroot_seeds"], ["minecraft:beetroot", "minecraft:beetroot_seeds"], 600, fluids_in=["250x water"])
    add("hydroponics", "beetroot_fertilized", ["minecraft:beetroot_seeds", f"{MOD}:fertilizer"], ["3x minecraft:beetroot", "2x minecraft:beetroot_seeds"], 400, fluids_in=["250x water"])
    add("hydroponics", "sugar_cane", ["minecraft:reeds"], ["2x minecraft:reeds"], 600, fluids_in=["250x water"])
    add("hydroponics", "sugar_cane_fertilized", ["minecraft:reeds", f"{MOD}:fertilizer"], ["5x minecraft:reeds"], 400, fluids_in=["250x water"])
    add("hydroponics", "melon", ["minecraft:melon_seeds"], ["3x minecraft:melon", "minecraft:melon_seeds"], 600, fluids_in=["250x water"])
    add("hydroponics", "melon_fertilized", ["minecraft:melon_seeds", f"{MOD}:fertilizer"], ["9x minecraft:melon", "minecraft:melon_seeds"], 400, fluids_in=["250x water"])
    add("hydroponics", "pumpkin", ["minecraft:pumpkin_seeds"], ["minecraft:pumpkin", "minecraft:pumpkin_seeds"], 600, fluids_in=["250x water"])
    add("hydroponics", "pumpkin_fertilized", ["minecraft:pumpkin_seeds", f"{MOD}:fertilizer"], ["3x minecraft:pumpkin", "minecraft:pumpkin_seeds"], 400, fluids_in=["250x water"])
    add("hydroponics", "cactus", ["minecraft:cactus"], ["2x minecraft:cactus"], 600, fluids_in=["250x water"])
    add("hydroponics", "cactus_fertilized", ["minecraft:cactus", f"{MOD}:fertilizer"], ["5x minecraft:cactus"], 400, fluids_in=["250x water"])
    add("hydroponics", "oak", ["minecraft:sapling@0"], ["2x minecraft:log@0", "minecraft:sapling@0"], 600, fluids_in=["250x water"])
    add("hydroponics", "oak_fertilized", ["minecraft:sapling@0", f"{MOD}:fertilizer"], ["6x minecraft:log@0", "minecraft:sapling@0", "minecraft:apple"], 400, fluids_in=["250x water"])
    add("chemical_reactor", "hydrochloric_acid", [], [], 200, fluids_in=["1000x hydrogen", "1000x chlorine"],
        fluids_out=["1000x ohmworks_hydrochloric_acid"])
    add("chemical_reactor", "alumina", ["2x dustBauxite", f"{MOD}:caustic_soda"], ["dustAlumina", chance("dustIron", 0.3)],
        300, fluids_in=["1000x water"])
    add("chemical_reactor", "plastic", [], [f"2x {MOD}:plastic_sheet"], 300, fluids_in=[f"500x {crude}", "250x chlorine"])
    # 1.11: polymers. Monomers in the chemical reactor and the cracker, polymers in the polymerizer.
    add("polymerizer", "polyethylene", [], [f"12x {MOD}:polyethylene_pellets"], 200, fluids_in=["1000x ethylene", "50x oxygen"])
    add("press", "plastic_sheet_polyethylene", [f"{MOD}:polyethylene_pellets"], [f"{MOD}:plastic_sheet"], 100)
    add("chemical_reactor", "vinyl_chloride", [], [], 200, fluids_in=["500x ethylene", "1000x chlorine"],
        fluids_out=["500x vinyl_chloride", "500x ohmworks_hydrochloric_acid"])
    add("polymerizer", "pvc", [], [f"8x {MOD}:pvc_pellets"], 300, fluids_in=["1000x vinyl_chloride", "1000x water"],
        fluids_out=["250x ohmworks_chemical_waste"])
    add("cracker", "reforming", [], [], 300, eut=64, fluids_in=["1000x ohmworks_naphtha"],
        fluids_out=["400x ohmworks_benzene", "400x hydrogen"])
    add("chemical_reactor", "phenol", [], [], 200, fluids_in=["500x ohmworks_benzene", "500x oxygen"],
        fluids_out=["500x ohmworks_phenol"])
    add("chemical_reactor", "epichlorohydrin", [f"{MOD}:caustic_soda"], ["dustSalt"], 300,
        fluids_in=["500x refinery_gas", "1000x chlorine"],
        fluids_out=["500x ohmworks_epichlorohydrin", "250x ohmworks_chemical_waste"])
    add("polymerizer", "epoxy_resin", [], [], 300, eut=64,
        fluids_in=["500x ohmworks_phenol", "500x ohmworks_epichlorohydrin"],
        fluids_out=["1000x ohmworks_epoxy_resin", "250x ohmworks_chemical_waste"])
    add("mixer", "epoxy_board", ["2x foilCopper", "minecraft:glass_pane"], [f"2x {MOD}:epoxy_board"], 200,
        fluids_in=["250x ohmworks_epoxy_resin"])
    add("crusher", "ore_fluorite", ["oreFluorite"], ["3x dustFluorite"], 200)
    add("chemical_reactor", "hydrofluoric_acid", ["dustFluorite"], ["dustGypsum"], 200,
        fluids_in=["1000x ohmworks_sulfuric_acid"], fluids_out=["1000x ohmworks_hydrofluoric_acid"])
    add("chemical_reactor", "chloroform", [], [], 200, fluids_in=["500x refinery_gas", "1500x chlorine"],
        fluids_out=["500x ohmworks_chloroform", "1000x ohmworks_hydrochloric_acid"])
    add("chemical_reactor", "tetrafluoroethylene", [], [], 300, eut=120, tier=2,
        fluids_in=["1000x ohmworks_hydrofluoric_acid", "500x ohmworks_chloroform"],
        fluids_out=["500x tetrafluoroethylene", "500x ohmworks_chemical_waste"])
    add("polymerizer", "fluoroplastic", [], [f"4x {MOD}:fluoroplastic_pellets"], 400, eut=120, tier=2,
        fluids_in=["1000x tetrafluoroethylene", "1000x water"])
    # Waste: caustic soda or wood ash takes the acid out of it
    add("chemical_reactor", "neutralize_soda", [f"{MOD}:caustic_soda"], ["dustSalt"], 200,
        fluids_in=["1000x ohmworks_chemical_waste"], fluids_out=["500x water"])
    add("chemical_reactor", "neutralize_ash", [f"2x {MOD}:ash"], ["dustGypsum"], 200,
        fluids_in=["1000x ohmworks_chemical_waste"], fluids_out=["500x water"])
    add("mixer", "sorbent", ["2x minecraft:coal@1", f"{MOD}:ash"], [f"4x {MOD}:sorbent"], 160, fluids_in=["250x steam"])
    add("mixer", "concrete_gypsum", ["2x sand", "gravel", "dustGypsum"], [f"4x {MOD}:concrete"], 160, fluids_in=["500x water"])
    # 1.13: forming. The number is the die (11..) or mold (31..) in the slot.
    pe, pvc = f"{MOD}:polyethylene_pellets", f"{MOD}:pvc_pellets"
    add("extruder", "sheet_polyethylene", [pe], [f"2x {MOD}:plastic_sheet"], 100, circuit=11)
    add("extruder", "sheet_pvc", [pvc], [f"2x {MOD}:plastic_sheet"], 100, circuit=11)
    add("extruder", "tube", [pvc], [f"4x {MOD}:plastic_tube"], 100, circuit=12)
    add("extruder", "coat_copper", [f"8x {MOD}:copper_cable", pvc], [f"8x {MOD}:insulated_copper_cable"], 160, circuit=13)
    add("extruder", "coat_gold", [f"8x {MOD}:gold_cable", pvc], [f"8x {MOD}:insulated_gold_cable"], 160, circuit=13)
    add("extruder", "coat_aluminium", ["8x wireAluminium", pvc], [f"8x {MOD}:insulated_aluminium_cable"], 160, circuit=13)
    add("injection_molder", "gear", [f"2x {pe}"], [f"{MOD}:plastic_gear"], 120, circuit=31)
    add("injection_molder", "board", [pvc, "2x foilCopper"], [f"3x {MOD}:plastic_board"], 160, circuit=32)
    # 1.14: products
    add("injection_molder", "panel", [f"2x {pe}"], [f"8x {MOD}:plastic_panel_white"], 120, circuit=33)
    add("injection_molder", "grate", [f"2x {pvc}"], [f"6x {MOD}:plastic_grating"], 120, circuit=34)
    add("polymerizer", "polycarbonate", [], [f"4x {MOD}:polycarbonate_glass"], 300, eut=64,
        fluids_in=["1000x ohmworks_phenol", "250x ohmworks_chloroform"], fluids_out=["250x ohmworks_chemical_waste"])
    add("mixer", "multilayer_board", [f"2x {MOD}:epoxy_board", f"{MOD}:fluoroplastic_pellets"], [f"{MOD}:multilayer_board"], 300,
        fluids_in=["250x ohmworks_epoxy_resin"])
    add("assembler", "microcircuit_multilayer", [f"4x {MOD}:chip_die", f"{MOD}:multilayer_board", "8x wireGold",
                                                 "4x wireElectrolyticCopper"], [f"10x {MOD}:microcircuit"], 600, eut=64, tier=2)
    # The slow ways, before the extruder
    add("assembler", "insulated_aluminium_cable_pvc", ["3x wireAluminium", f"{MOD}:pvc_pellets"],
        [f"3x {MOD}:insulated_aluminium_cable"], 100)
    add("assembler", "insulated_copper_cable_pvc", [f"4x {MOD}:copper_cable", f"{MOD}:pvc_pellets"],
        [f"4x {MOD}:insulated_copper_cable"], 100)
    add("assembler", "insulated_gold_cable_pvc", [f"4x {MOD}:gold_cable", f"{MOD}:pvc_pellets"],
        [f"4x {MOD}:insulated_gold_cable"], 100)
    add("assembler", "transistor_circuit_epoxy", [f"{MOD}:epoxy_board", f"8x {MOD}:transistor", "4x wireCopper", "2x dustRedstone"],
        [f"2x {MOD}:transistor_circuit"], 400, eut=48, tier=2)
    add("chemical_reactor", "pure_silicon", ["itemSilicon"], [f"{MOD}:pure_silicon"], 300,
        fluids_in=["250x ohmworks_hydrochloric_acid"])
    add("chemical_reactor", "doped_wafer", [f"{MOD}:silicon_wafer", "dustRedstone"], [f"{MOD}:doped_wafer"], 200)
    add("cutter", "silicon_wafer", [f"{MOD}:pure_silicon"], [f"4x {MOD}:silicon_wafer"], 200)
    add("assembler", "transistor", [f"{MOD}:doped_wafer", "2x foilCopper", f"{MOD}:plastic_sheet"], [f"4x {MOD}:transistor"],
        200, eut=32, tier=2)
    add("assembler", "plastic_board", [f"{MOD}:plastic_sheet", "2x foilCopper"], [f"2x {MOD}:plastic_board"], 160)
    add("assembler", "transistor_circuit", [f"{MOD}:plastic_board", f"4x {MOD}:transistor", "2x wireCopper", "dustRedstone"],
        [f"{MOD}:transistor_circuit"], 300, eut=48, tier=2)
    add("assembler", "transistor_circuit_refined",
        [f"{MOD}:plastic_board", f"4x {MOD}:transistor", "2x wireElectrolyticCopper", "dustRedstone"],
        [f"2x {MOD}:transistor_circuit"], 300, eut=48, tier=2)
    add("induction_furnace", "silicon_steel", ["3x ingotSteel", "itemSilicon"], ["3x ingotSiliconSteel"], 300, eut=96, tier=2)
    add("electrolytic_bath", "copper", ["ingotCopper"], ["ingotElectrolyticCopper"], 200, eut=64, tier=2,
        fluids_in=["50x ohmworks_sulfuric_acid"])
    add("electrolytic_bath", "copper_purified", ["crushedPurifiedCopper"], ["ingotElectrolyticCopper"], 300, eut=64, tier=2,
        fluids_in=["100x ohmworks_sulfuric_acid"])
    add("electrolytic_bath", "aluminium", ["2x dustAlumina", "dustCoal"], ["2x ingotAluminium"], 400, eut=256, tier=3)

    for old in (ROOT / "machine_recipes").glob("*.json"):
        old.unlink()
    for machine, recipes in maps.items():
        save_json({"_comment": "Written by tools/gen_assets.py. Change recipes in config/ohmworks/recipes instead.",
                   "recipes": recipes}, f"machine_recipes/{machine}.json")


def guide():
    """The advancement tree and the handbook chapters, from tools/guide_content.py."""
    import guide_content
    folder = ROOT / "advancements"
    if folder.exists():
        for old in folder.glob("*.json"):
            old.unlink()
    for name, parent, icon, criterion, frame, en, ru in guide_content.ADVANCEMENTS:
        if criterion == "tick":
            test = {"trigger": "minecraft:tick"}
        elif criterion == "impossible":
            test = {"trigger": "minecraft:impossible"}
        else:
            kind, _, target = criterion.partition(":")
            test = {"trigger": f"{MOD}:multiblock_formed", "conditions": {"controller": f"{MOD}:{target}"}} if kind == "formed" \
                else {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"item": f"{MOD}:{target}"}]}}
        display = {"icon": {"item": f"{MOD}:{icon}"},
                   "title": {"translate": f"advancement.{MOD}.{name}.title"},
                   "description": {"translate": f"advancement.{MOD}.{name}.desc"},
                   "frame": frame, "show_toast": parent is not None, "announce_to_chat": parent is not None, "hidden": False}
        advancement = {"display": display, "criteria": {"done": test}}
        if parent is None:
            display["background"] = f"{MOD}:textures/blocks/ctm/machine_casing_15.png"
        else:
            advancement["parent"] = f"{MOD}:{parent}"
        save_json(advancement, f"advancements/{name}.json")
    grouped = [m for _, names in guide_content.MACHINE_GROUPS for m in names]
    assert sorted(grouped) == sorted(MACHINES), (set(MACHINES) ^ set(grouped))
    for index, code in ((2, "en_us"), (3, "ru_ru")):
        chapters = [{"title": entry[index][0], "icon": f"{MOD}:{entry[0]}", "items": [f"{MOD}:{i}" for i in entry[1]],
                     "text": entry[index][1]} for entry in guide_content.HANDBOOK]
        groups = [{"title": guide_content.HANDBOOK[chapter][index][0], "machines": names}
                  for chapter, names in guide_content.MACHINE_GROUPS]
        lang = index - 2
        chains = [{"id": cid, "icon": f"{MOD}:{icon}", "title": (en, ru)[lang][0], "text": (en, ru)[lang][1],
                   "steps": [{"step": step, "note": note[lang]} for step, note in steps]}
                  for cid, icon, en, ru, steps in guide_content.CHAINS]
        save_json({"chapters": chapters, "machines": groups, "chains": chains}, f"handbook/{code}.json")


if __name__ == "__main__":
    guide()
    textures()
    models()
    import shapes
    kept = shapes.write(ROOT)
    if kept:
        print("kept hand-made models:", ", ".join(kept))
    recipes()
    machine_recipes()
    translations()
    print("assets written to", ROOT)
