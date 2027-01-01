# Changelog

## [3.0.0] — Minecraft 1.20.1
Oil comes in grades and travels by tank farm and pipeline, steel is made the real way from coke to rolled coil, the
tokamak burns plasma that has to be held, and the handbook teaches: guides that tick themselves, pages on how things
work and why a machine stands, calculators.

**Oil grades**
- Oil fields now hold one of four grades of crude: plain, light, heavy or sour. The scanner names the grade.
  Fields found in older worlds keep their place and size.
- Light crude gives more gas and naphtha, heavy more fuel oil and tar. Sour crude must go through the hydrotreater
  before the column takes it.
- A derrick pumps only its own field's grade and will not mix grades in its tank.

**New machines**
- Desalter: crude and a little water give the same crude and brine.
- Evaporator: brine into salt and, at times, lithium carbonate (the only source of lithium).
- Hydrotreater (class III): sour crude and hydrogen give clean crude and hydrogen sulfide; it also lightens heavy crude.
- Gas separator: refinery gas into methane and liquefied petroleum gas.
- Coker: tar into petroleum coke and some refinery gas.
- Vacuum distiller (class III): fuel oil into lube oil, tar and paraffin.

**New chains**
- Hydrogen sulfide and oxygen give sulfur in the chemical reactor.
- Methane steam reforming gives more hydrogen than refinery gas does.
- Liquefied gas and steam in the cracker give propylene and butadiene.
- Propylene becomes polypropylene, a second plastic. Butadiene gives twice the rubber that ethylene gives.
- The refinery makes gasoline from naphtha (circuit 5) and kerosene from diesel (circuit 6). It also makes bitumen from heavy crude.
- Petroleum coke burns twice as long as coal. With iron in the blast furnace it gives steel.
- Paraffin insulates cables and makes candles.
- Lube oil lubricates machines three times longer than plant oil.
- The handbook has a new chain, "Oil grades".

**Fuels**
- Petrol generator: burns gasoline, 512 FE/t of class II. Gasoline holds a third more than diesel.
- Gas turbine (class III multiblock, a turbine casing cube around one rotor with a chimney): burns methane,
  liquefied gas, refinery gas or kerosene, up to 2048 FE/t. It is up to speed in five seconds, where the steam turbine
  needs twenty, so it covers sudden loads.
- Each refining step gives a better fuel. Per mB: kerosene 640 FE, gasoline 512, diesel 384, liquefied gas 256,
  methane 192, refinery gas 96.
- Flare stack (a controller, three lattice masts and a chimney): burns any gas, up to 250 mB/t, with no power.
  It takes gas nobody needs, so a column with a full gas tray keeps working. Its flame is seen from afar at night.
- The handbook has a new chain, "Fuels".

**Storage and transport**
- Tank farm: build a hollow box of tank walls, 3 to 9 blocks across and up to 16 high, with a tank valve in a wall.
  It holds 16 buckets for each block of room inside, one fluid at a time. It may have several valves. Polycarbonate
  glass in the walls shows the level. A click on a valve tells its size and contents, or what is wrong. A broken wall
  closes the valves, and the contents wait until it is mended.
- Trunk pipeline: a pumping station takes fluid in from pipes and pumps it down a trunk pipe at its front into
  pipeline terminals, up to 1000 mB/t. Pumping costs power by the length: 1 FE moves 125 mB one block, so a long line
  gives less for the same power. It reaches 128 blocks of trunk; past that, a second station beside a terminal
  takes the fluid further.
- The handbook has a new chain, "Storage and transport".

**Steelworks**
- Coke oven battery (multiblock): coal into coke, tar and coke oven gas. Coke oven gas is a fuel for the gas turbine.
- Large blast furnace (class III multiblock, six high): iron ore and coke into pig iron and slag. Crushed and purified
  ore give more pig iron. Its top gas comes out as blast furnace gas.
- Hot stove: burns blast furnace gas, coke oven gas or methane into hot blast. With hot blast the large blast furnace
  needs half the coke and works faster.
- Oxygen converter (class III multiblock): pig iron and oxygen give four ingots of liquid steel in four seconds. A piece of
  scrap can stand in for one pig.
- Electric arc furnace (class IV multiblock): melts scrap, or scrap with pig iron, into liquid steel. Its pull is never
  steady, so a weak grid sags around it. Its electrodes wear.
- Old iron and steel tools, armour, buckets, minecarts and anvils crush into scrap.
- Slag with sand and gravel makes the cheapest concrete.
- Petroleum coke is pressed into graphite rods, and graphite rods make spare electrodes cheaply.
- Pig iron smelts into an iron ingot in any furnace. The old blast furnace also takes coke.

**Casting and rolling**
- Continuous caster (class III multiblock): casts liquid steel by the circuit into slabs, blooms, billets or plain
  ingots.
- Rolling mill (class III multiblock): slabs into eight steel plates (twice what the press gets from the same steel)
  or a coil; blooms into beams or rails; billets into wire rod.
- Pipe mill (class III): billets into trunk pipe or plain fluid pipe.
- What they give:
  - beams make lattice masts and steel casings eight at a time;
  - a coil cuts into nine plates or bends into eight steel casings;
  - six steel rails and a stick make 48 rails;
  - the wire mill draws four steel rods from wire rod.
- Capacitor bank (class III multiblock, six capacitor cells of polypropylene film and aluminium foil): a
  compensator. It charges from the grid, and while it holds charge it catches a sag that would reach its grid,
  paying 256 FE a tick, so the machines run on. It steadies the grid but does not store energy for it.
- The handbook has a new chain, "Steelworks".

**Fusion**
- Tokamak (class V multiblock, a cryostat cube 5×5×5): a power plant you have to run.
  - To start it needs cold magnets (liquid helium), deuterium and 80M FE in its buffer. A weak grid can still start
    it by filling the buffer first.
  - Past 100 MK the plasma heats itself and keeps climbing; past 200 MK it disrupts. Nothing explodes, but the
    divertor wears hard and the start is lost.
  - A redstone signal into the controller cuts the fuel feed. A controller rule "bar above 80%, signal" holds the
    plasma by itself.
  - Tritium gives four times the power. The breeding blanket makes it from lithium pebbles, a little more than the
    burn uses.
  - Its heat boils water into superheated steam for the steam turbines. The divertor is its wearing part.
  - Assembled, it shows the plasma through windows in its blankets.
- Helium liquefier (class IV): helium into liquid helium.
- New sources:
  - the electrolyzer splits heavy water into deuterium;
  - the gas separator takes helium out of methane;
  - the alloy smelter makes lithium pebbles from lithium carbonate and titanium.
- The resonance tower also runs on liquid helium, using a fifth as much as nitrogen.
- The controller's "Energy" sensor is now called "Bar": it reads the machine's bar, which for the reactor and the
  tokamak is heat.
- JEI shows the structures of the new multiblocks of 3.0.
- The handbook has a new chain, "Fusion".

**Handbook**
- A new tab, Guides: step-by-step walkthroughs whose steps tick themselves by your advancements. Each step says
  what to build, why, and what goes wrong without it; the next step is marked. Guides so far: First Power Plant,
  First Power Line, A Grid Without Sags, Refinery Turnkey, Steelworks, Starting the Tokamak.
- Thirteen new advancements for the content of 3.0: the desalter, the tank farm, the trunk line, the gas turbine,
  the coke oven, the large blast furnace, the arc furnace, the rolling mill, a sag caught by a capacitor bank, the
  helium liquefier, the tokamak, its ignition and a minute of held plasma.
- A new tab, How it works: power classes, cables and losses, power lines, substation heat, fuses, sag and balance,
  wear and repair, controllers and plasma, with the real numbers and small diagrams of what connects to what.
- Why it stands: a page for every reason a machine can stop. Click the line at the bottom of a machine's window
  (the reason, a sag, a broken part or a controller stop) to open its page; closing the book takes you back to the
  machine.
- Calculators in the book: a power budget (a machine, how many, a generator: the draw, the class, how many
  generators, which cable), line losses (a cable or a power line of a class, its length, the power sent: what is lost
  and what arrives, and whether it burns) and steam (boilers or reactors: the steam and what it drives).
- The handbook key, H by default: over an item in any inventory or in JEI it opens that item's page and comes back to
  the screen on close; looking at a block it opens the block's page. Jade names the key under a machine.
- Fixed: the machine pages of the book showed a raw key instead of the machine's description (since 2.4.0).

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
