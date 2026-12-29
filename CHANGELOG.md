# Changelog

## [2.4.0] — Minecraft 1.20.1
A graphics update: machines, items and windows have a new look. Nothing changes in how the mod plays, and worlds
from 2.0.x load as they are.

**Machines**
- Machines look different from every side, not only from the front. Each family has its own sides, top and back:
  access doors on mechanical machines, glowing vents on furnaces, fan grilles on generators, pipes and valves on
  chemical machines, insulators on electrical ones, a clean panel with lamps on electronics, and riveted bronze with
  a pressure gauge on steam machines.
- A coloured stripe along the bottom of the sides and back shows the voltage class: I green, II yellow, III orange,
  IV red, V violet. Steam machines have none.
- New, larger front faces for 16 machines that looked alike: centrifuge, cutter, millstone, mixer, press, ore washer,
  alloy smelter, wire mill, bender, caster, assembler, repair manipulator, refinery, both transformers and
  polymerizer.
- 3D models instead of plain cubes for the diesel generator, electrolyzer, gas holder and both transformers. The
  nuclear reactor and steam turbine have 3D models too, but inside an assembled multiblock they look as before.
- The wind turbine has a real rotor: three long blades that turn while it makes power and can be seen from far off.
  The turbine item shows the rotor too.

**Effects**
- The lit parts of working machines' fronts (fire, screens, lamps) glow at night. They give no light themselves.
- Working machines give off particles: fire and smoke at generators, boilers and furnaces, steam over boilers,
  steam engines and turbines, sparks at the cutter, power hammer, electrolysers and induction furnace, splashes over
  the ore washer, exhaust from the diesel generator. Dark smoke over a machine still means a worn part or an
  overload.

**World**
- Power line wires are thicker, keep about the same width on screen when far away, and are drawn up to 256 blocks
  off.
- Ores stand out better: each speck has a dark rim (a pale one on dark minerals) and a stronger colour.

**Items and windows**
- Plates are thin flat sheets, each in its metal's colour.
- Casting molds (fired clay) and injection molds (steel with guide pins) are seen from above, so the cavity's shape
  is easy to tell apart.
- New extrusion dies and upgrade modules.
- Machine windows have the mod's own look: a steel frame with rivets. Nothing inside the windows has moved.

## [2.0.1] — Minecraft 1.20.1
- Fixed: the waste outlet never poured chemical waste, so no poisoned soil appeared and the remediation station had
  nothing to clean.
- Fixed: lakes of crude oil never generated on the surface. They appear in newly generated chunks.
- Fixed: the game could crash ("Rendering Block Entity") when the controller of a resonating resonance tower was
  broken.

## [2.0.0] — Minecraft 1.20.1
- First release for Minecraft 1.20.1 on Forge (47 or newer). Version 1.21.0 for Minecraft 1.12.2 stays available.
  Worlds from 1.12.2 cannot be moved to this version.
- Same machines, multiblocks, power plant, grid, resonance tower, logistics, farming, tools and handbook as 1.21.0.
- Energy is Forge Energy (FE) everywhere.
  - Machines take FE from other mods; generators and batteries give it.
  - Ohmworks cables and power lines feed other mods' machines.
  - Batteries charge and discharge in other mods' chargers; electric tools charge in them.
  - Energy input and output hatches of multiblocks take and give FE.
  - Every number is shown in FE: 4 FE for each EU of 1.21.0, so the amounts look four times larger.
  - Voltage classes I–V still apply on Ohmworks cables.
  - The power converter is gone: it is no longer needed.
- Ores: vanilla copper replaces the mod's own copper ore and ingot. Every other ore has a deepslate variant.
- The furnace smelts ores, crushed and purified ores and metal dusts into ingots. The blast furnace does the same
  twice as fast.
- Every fluid has a bucket and a Forge tag (`forge:<fluid>`).
- Machine recipes are now datapack recipes (`ohmworks:<machine>`). The `config/ohmworks/recipes` folder is replaced
  by datapacks.
- Settings are in `config/ohmworks.toml`.
- Compatibility:
  - JEI: recipes for every machine, multiblock pages, energy in FE.
  - Jade (replaces Hwyla): progress, part condition, voltage class, unformed structures.
  - Mekanism: every gas of the mod is a Mekanism gas. Hydrogen, oxygen, chlorine, steam and ethylene are shared
    with Mekanism.
  - KubeJS and CraftTweaker add and remove machine recipes through their JSON recipe support. The old
    `mods.ohmworks.Machines` CraftTweaker class is gone.
