# Changelog

## [2.5.0] — Minecraft 1.20.1
Shafts and belts get a real look, machines say why they stand still, assembled turbines and reactors show
their insides, and a round of fixes found while playing.

**Note for existing worlds:** the resonance tower now has a pane of polycarbonate glass in front of each insulator
stack (24 blocks in all). A tower built before this version stops being formed until the glass is added.

**Shafts and belts**
- Shafts are round, with a keyway that shows them turning, a joint where two shafts meet and a collar at each end.
- A shaft linked by a belt carries a spoked pulley, and the belt is a leather band that wraps both pulleys and
  runs while they turn.

**Windows and JEI**
- Clicking the progress arrow of a machine opens its recipes in JEI (furnace recipes for the electric and
  industrial furnaces, fuels for the generators).
- Hovering the class of a recipe in JEI explains it: only a machine of that class or higher makes it, a multiblock
  takes its class from its best energy input hatch, and each class above the recipe doubles how many it makes at
  once.
- Clicking the arrow of a multiblock without recipes of its own (a turbine, a battery array and the like) opens
  its structure page in JEI.
- Pointing at a fluid in a machine's tank and pressing R or U looks it up in JEI, as for an item.
- A machine that stands still says why under its progress bar: no power, nothing to work on, a recipe that needs a
  higher class, a full output, which fluid it lacks, no rotation, no wind, not formed and so on.
- The structure page of a multiblock in JEI has a "Show hologram" button: it closes JEI and shows the structure as
  a ghost where you look, turned to face you; placing the controller there switches to the usual hologram, which
  then shows what is still missing.
- Layer labels on JEI structure pages no longer overlap on narrow structures.
- The rules panel of the controller can be folded away and opened again; it stays as you left it.
- Text no longer runs over energy bars, tanks or other text: lines that do not fit between them are narrowed to the
  room there is (the controller's hint, the remediation station, long part names in the parts panel), and lines
  wider than the window (such as the average output of the distribution board and the substation) no longer run
  past its border.

**Sounds**
- The hum of a working machine follows its load: a little higher and louder while it makes several things at once
  or runs on speed upgrades, lower and dragging while the grid sags or one of its parts is worn.
- A part that breaks snaps audibly, as well as hissing and smoking as before.

**Models**
- An assembled steam turbine has sight glasses along both sides, where the blade rows stream past, and a porthole
  at the back with the rotor turning in it; the rotor spins up and coasts down with the turbine.
- An assembled nuclear reactor has portholes on the top, the sides and the back of the core, which glow and breathe
  blue while it runs.
- The transfer arm's boom and gripper stay inside its own block instead of reaching into the next one.
- The gas holder's top no longer flickers when you move.

**Fixes**
- Fixed an error in the client log when a multiblock port received an empty update.
- Deepslate ores had no names (`block.ohmworks.deepslate_..._ore`); all twelve are named now, in English and Russian.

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
