# Changelog

## [1.21.0] — Ohmworks
- The mod is renamed from Voltworks to Ohmworks: mod id `ohmworks`, file `ohmworks-<version>.jar`, CraftTweaker class `mods.ohmworks.Machines`, settings `config/ohmworks.cfg`, recipe overrides `config/ohmworks/recipes`. Remove the old voltworks jar.
- Worlds saved before still load: blocks and items are remapped, machines keep their contents and tanks, deposits and oil fields keep what was taken; the old settings file and recipe folder are copied over once. Test builds named Gridworks (id `gridworks`) are taken over the same way. Forge may warn that the mod "voltworks" or "gridworks" is missing: continue.
- Author: gamisanm.

## [1.20.0] — Tools
- Electric drills get a 3x3 mode (sneak-right-click in the air): the eight blocks around the one dug, across the face hit, each for its own EU, at half speed; much harder blocks and containers stay.
- Advanced drill: titanium and a tungsten bit, 120 000 EU, faster, obsidian three times as fast, 80 EU a block.
- The chainsaw fells a whole tree, up to 160 logs, 50 EU each; sneaking cuts one log.
- Battery pack (chest slot): 400 000 EU, charges the electric tools you carry, 256 EU/t in all; charged in a machine's charge slot.
- Protective suit: gas mask, jacket, trousers, dielectric boots. Each piece stops a quarter of cable shocks, chemical poisoning and radiation; the whole suit stops all of them.
- Radiation: a working reactor irradiates whoever stands within 5 blocks, spent fuel rods whoever carries them; hunger and weakness, and harm with both. Setting `radiation`.
- Advancement Heavy Duty; the handbook's power plant chapter has a part on tools and protection.

## [1.19.0] — Compatibility
- Applied Energistics 2: storage buses see a machine's outputs and take them, interfaces and export buses fill its inputs from the sides that allow it; fluid storage buses take fluids and gases from output tanks. The crusher grinds certus quartz ore, charged certus ore, certus and fluix crystals into AE2 dusts (only with AE2 installed).
- Mekanism: logistical transporters, mechanical pipes and pressurized tubes connect to the machines and pull from them in pull mode. Every gas of the mod is also a Mekanism gas, so tubes, gas tanks and Mekanism machines take it; hydrogen, oxygen, chlorine, steam and ethylene are the same gas in both mods.
- The ejector upgrade now also empties output tanks into the tanks, pipes and gas tubes beside the machine.
- Hwyla: the tooltip shows energy (or heat and steam), progress, a hold by the controller, a breakdown, the tanks, the most worn part and a solar panel's dust.
- Recipe files may name a `"mod"`; such a recipe loads only when that mod is installed.

## [1.18.0] — Farming
- Ammonia: the chemical reactor joins 2000 mB of hydrogen with nitrogen from the air into 1000 mB.
- Nitrogen fertilizer (chemical reactor: 500 mB ammonia + 250 mB sulfuric acid → 4): right-click a plant to grow it and those around it, 3 by 3, as bone meal does.
- Greenhouse (multiblock): a 7x7 ring of machine casings with glass walls two high and a glass roof over a 5x5 bed. Every plant inside gets a growth step every 4 seconds, at night too, for 16 EU and 2 mB of water; the farmland stays wet; fertilizer doubles the steps. Ripe wheat, carrots, potatoes and beetroot are harvested and replanted, out of an item output hatch.
- Hydroponics (class I, 8 EU/t): grows wheat, carrots, potatoes, beetroot, sugar cane, melons, pumpkins, cactus or oak logs from a seed in 250 mB of water and gives the seed back; about three times the crop with fertilizer.
- Advancement Under Glass; the handbook's substation chapter has a Farming part.

## [1.17.0] — Sun and hydrogen
- Solar panels follow the sun: full output only at noon, less in the morning and evening, none at night; 40% in rain, 15% in a thunderstorm. Dust settles over a few days and takes up to 60% more; rain washes it off, and in dry biomes it settles twice as fast. The panel's window shows the sun, the weather, the dust and the output.
- Panel brush (wool on two sticks, 128 uses): right-click a panel to sweep it and the panels around it, 5 by 5.
- Gas holder: stores 64 000 mB of one gas, filled and emptied by gas pipes and cells.
- Fuel cell (class I): 4 mB of hydrogen a tick give 24 EU/t, 30 EU/t with 2 mB of oxygen. With the electrolyzer it keeps daytime sun for the night: half of the energy comes back, five eighths with the oxygen.
- Advancement Sun by Night; the handbook's shop chapter has a part on the sun and hydrogen.

## [1.16.0] — Controller
- Controller (class I): four rules "if a sensor on one side reads above (or below) a number, stop the machine on another side or send a redstone signal of 15 out of it". Sensors: energy %, fluid %, items, working, redstone, day. Checks twice a second for 2 EU; without energy the rules rest and held machines run again.
- Any machine can now be held by a controller; its window says so. The rules are set by buttons in a panel right of the controller's window.
- Advancement If, Then; the handbook's Logistics part covers the controller.

## [1.15.0] — Logistics
- Conveyor belt (6 from rubber, iron rods and a plate): carries items, mobs and players the way it faces. Items at its end go into the inventory there; a wall stops them; off an open end they fall. Sneaking stands still.
- Conveyor drive (class I): runs up to 32 belts joined to it on one level, 0.5 EU/t each; without energy, or taken away, its belts stop.
- Transfer arm (class I): takes up to 8 items of one kind from behind it (an inventory or a belt) and puts them in front (an inventory, a belt or the ground). A swing a second for 20 EU; speed and efficiency upgrades. Its arm turns on the base while it swings.
- Sorter (class I): holds nothing; what its filter passes goes out of the front, the rest out of the left or right side, then down or up. Into inventories, pipes, other sorters or onto belts. 1 EU an item.
- Filters of ghost slots in the arm's and the sorter's windows, with an Only / Except switch.
- Advancement On the Belt; the handbook's shop chapter has a Logistics part.
- Sounds: every machine sound was remade without the deep bass that small speakers do not play, and brought to one loudness. The conveyor drive rattles, the transfer arm whirs at each swing, the sorter's flap clicks. The setting `machineSoundVolume` (0.6) is replaced by `machineSoundLoudness` (1.0, as loud as the game's own block sounds).
- Machine windows: the energy line shortens itself (15.6k / 25.6k EU, then 15.6k EU) where tanks leave little room, instead of running under them; a light line marks the surface of the fluid in a tank, so dark crude oil and tar show how high they stand.

## [1.14.0] — Plastic products
- Multilayer board (mixer: 2 epoxy boards + a fluoroplastic pellet + 250 mB epoxy resin). The assembler (class II, 64 EU/t) makes 10 microcircuits on it from 4 chip dies, 8 gold and 4 electrolytic copper wires.
- Plastic spare parts, grade 2: plastic drive (2 plastic gears + a steel rod) and fluoroplastic winding. They wear a third as fast as plain parts and take speed upgrades three times better.
- Building blocks: 16 colored plastic panels (the injection molder's new panel mold makes 8 white of 2 polyethylene pellets; 8 panels around a dye recolor them), polycarbonate glass (polymerizer: 1000 mB phenol + 250 mB chloroform → 4, blast resistant), plastic grating (new grate mold, 2 PVC pellets → 6) and plastic ladder (7 tubes → 8).
- Advancement Layer Cake; the handbook has a page on plastic products.

## [1.13.0] — Forming
- Extruder (class II, 32 EU/t) with extrusion dies in its slot: sheet (a polyethylene or PVC pellet → 2 plastic sheets), tube (a PVC pellet → 4 plastic tubes; 6 tubes make 12 fluid or gas pipes) and cable coating (8 bare copper or gold cables, or 8 aluminium wires, + a PVC pellet → 8 insulated cables).
- Injection molder (class II, 48 EU/t) with injection molds: gear (2 polyethylene pellets → a plastic gear, for a machine drive without bronze) and board (a PVC pellet + 2 copper foil → 3 circuit boards).
- Dies and molds are never used up; each machine takes only its own, the caster's molds included. Advancement Squeeze It Out; the handbook covers both machines.

## [1.12.0] — Contamination
- Chemical waste can be let out into the world: from a bucket, through the new waste outlet (takes waste by pipe and pours a pool block below it for each 1000 mB), or spilled from a machine broken with waste in its tanks (a pool per 1000 mB, up to 9).
- A pool of waste poisons whatever wades in (poison and nausea; not the undead) and turns grass and dirt within 3 blocks into poisoned soil, killing the plants. Nothing grows on poisoned soil, and it poisons whoever walks on it now and then. It stays until cleaned.
- Sorbent (mixer: 2 charcoal + ash + 250 mB steam → 4): right-click poisoned soil or a pool to clean one block.
- Remediation station (class II): within 8 blocks sideways and 4 up and down it pumps pools into its tank (1000 mB each) and turns poisoned soil back into dirt, one sorbent for 4 blocks; up to 4 blocks every 10 ticks, 160 EU each.
- Setting `wasteSpreads` turns the spreading off. Advancement Clean Up After Yourself; the handbook covers it.

## [1.11.0] — Polymers
- Polymerizer (class II, substation era): joins monomers into polymers. Most chains leave chemical waste in its output tank; with that tank full the machine stops.
- Polyethylene: 1000 mB ethylene + 50 mB oxygen → 12 pellets; the press makes a plastic sheet of each.
- PVC: the chemical reactor makes vinyl chloride (and hydrochloric acid) from ethylene and chlorine; the polymerizer makes 8 pellets of it with water. The assembler insulates copper, gold and aluminium cable with PVC.
- Epoxy: the cracker reforms naphtha alone into benzene and hydrogen; benzene + oxygen → phenol; refinery gas + chlorine + caustic soda → epichlorohydrin; together → epoxy resin. The mixer makes epoxy boards from it with copper foil and a glass pane: 2 transistor circuits or 4 microcircuits per board.
- Fluoroplastic: fluorite, a new ore (Y 10–48). With sulfuric acid → hydrofluoric acid and gypsum; refinery gas + chlorine → chloroform; both → tetrafluoroethylene; the polymerizer makes fluoroplastic of it. It goes into cryostat casing (8) and superconducting cable (9).
- Chemical waste is neutralized in the chemical reactor with caustic soda (salt and water) or 2 ash (gypsum and water). Gypsum goes into concrete.
- The chemical reactor has a second output tank. Nine new fluids, setting `fluoriteVeins`, advancements Long Chains and Nothing Sticks, handbook chains Plastics and Fluoroplastic and waste.

## [1.10.0] — River power
- River turbine (class II, one block): put it into a river or stream. It counts the water in the ring of 8 blocks at its height and the 9 below: 1.5 EU/t a block in a river biome (any water), 1 EU/t for flowing water elsewhere, 2 EU/t for falling water; at most 24 EU/t, a quarter more in rain. Turbines closer than 4 blocks share the water. Still ponds and lakes do not turn it. Its wheel turns in the water in front of the frame.
- River dam (multiblock, power plant era, class IV): a concrete wall 7 wide, 4 high and 3 deep across a river with three water turbines in it. Each block of water in the reservoir behind (7 × 3 × 6) gives 8 EU/t, up to 1008 EU/t, through an energy output hatch. The water must move: any water in a river biome, only flowing water elsewhere. A turbine with no water at its intake or a blocked outlet stops and takes its third of the water with it. Spray at the outlets while it runs.
- Advancements Run of the River and Holding Back the River; the handbook covers both.

## [1.9.0] — Smoke capture
- Flue scrubber (class II, one block): set on top of the chimney of a blast furnace, crucible, large generator or high-pressure boiler (the chimney still counts as clear). While the machine works it washes the smoke with water and an electric field, 24 EU/t and 1 mB of water a tick, and lets out white vapour instead of black smoke. Without energy or water the smoke goes through as before.
- What it catches depends on the fire: coal and other furnace fuel give more soot, oil and fuel oil (the high-pressure boiler) more sulfur, electric smelting a little of both. It pushes them into a chest or pipe beside it. Parts: winding and electrodes; worn electrodes catch half.
- Soot: mixer, plant oil + soot → 3 raw rubber; chemical reactor, sulfur + soot + ethylene → 6 rubber; mixer, bitumen + soot + 6 gravel → 12 asphalt.
- Sulfur is now available in the shop era: mixer, 2 sulfur + coal dust → 3 gunpowder.
- Advancement Clean Sky; the handbook's shop chapter and machine list cover it.

## [1.8.1] — Machine windows
- Fixed: in machines with many slots and tanks (nuclear reactor, chemical reactor, distillation column, cracker, crucible) the fluid tanks were drawn over the item slots, and the distillation column's tanks over its text. Such windows now lay out in one row: input tanks at the left edge, output tanks at the right, slots and the progress mark between, tanks narrowed when there are many.
- Fixed: "Broken" was drawn over the fourth upgrade slot; it now ends before the upgrades. "The grid sags" is no longer drawn over a circuit slot or output slots and is not shown on a broken machine.
- The text of machines without slots keeps clear of their tanks (steam turbine, heat exchanger, cryogenic plant, pumped storage and others); the quarry's and ore drill's lines wrap beside their slots.
- Two or three outputs stand as a tight column, like the input grid.

## [1.8.0] — Handbook overhaul
- The handbook has three tabs and a search: chapters by era, a page for every machine (64, grouped by era) and processing chains.
- A machine's page: era, class (or "from its energy input" for multiblocks, the output class for generators, rotation or heat for the workshop), parts, description, its crafting grid (or the machine recipe that makes it), the multiblock layer by layer with a tooltip on every cell and the blocks it takes with counts, and the number of its recipes with three examples and their EU and time.
- Chains: ore processing, aluminium, oil and circuits. Each step is drawn from the recipe it names, with chances and fluid amounts, so recipes changed by config or CraftTweaker show as they are.
- Search covers the titles and text of every page, titles first. A click on a machine anywhere in the book opens its page; Back or Backspace returns. The list scrolls with the wheel and follows the open page.
- Fixed: tooltips of the industrial crusher and furnace, steam turbine, dispatcher and speed and efficiency upgrades showed "Format error" because of a percent sign.

## [1.7.0] — Mining
- Quarry (class II): set two survey markers on opposite corners of a rectangle at one height (up to 64 blocks apart) and the quarry beside one of them. It turns the markers and the edge into a steel frame and digs everything inside, layer by layer, down to bedrock: 160 EU a block plus 64 per point of hardness, 5 ticks a block, faster with speed upgrades. It leaves liquids, bedrock and blocks with contents, respects block protection, and pushes what it digs into a chest or pipe beside it without an ejector.
- Ore drill rig (multiblock, class III, 256 EU/t): a steel platform with a drill head and a lattice mast. Over a deposit it bores down to the deposit's middle, then brings up an ore every 16 ticks through its output bus, mostly the main ore and some of the second. Each deposit has a deep reserve (radius² × half-thickness × 3 ores) shared by every rig on it; a spent deposit still gives an ore every 160 ticks. The seismic scanner shows the reserve left.
- Settings `depositReserve` and `quarryMaxSize`. Two advancements: Open Pit and Deep Lode.
- The oil machines from 1.6.0, the quarry and the drill now have sounds too.
- Machines with a store of 4 or more output slots show them as a grid.

## [1.6.0] — Oil
- Crude oil lakes on the surface, three times as often in deserts and dry biomes. Crude oil now has a block and a bucket; an extracting fluid pipe takes it from the lake.
- Oil fields deep underground: one at most in each region of 128 blocks, 1 to 4 million mB each. The seismic scanner lists them with what is left, the distance, direction and depth.
- Oil derrick (multiblock, class II, 48 EU/t): a steel base with a lattice mast over it. Over a field it drills down to the oil, a block a second, then pumps 50 mB/t while the field is over half full, slower after, and 3 mB/t forever from a spent field.
- Distillation column (multiblock, class II, 64 EU/t): 1000 mB of crude oil into 150 gas, 250 naphtha, 250 diesel, 200 fuel oil and 150 tar, each on its own tray; an output hatch on a tray gives only that tray's fraction and pushes it out.
- Cracker (class II): naphtha and steam into ethylene; fuel oil and tar with hydrogen into diesel and lighter fractions.
- Products: plastic from ethylene (4 sheets from 500 mB, twice the old route), synthetic rubber, hydrogen from gas and water, diesel into transformer oil, tar into 4 bitumen. The diesel generator burns diesel at 96 EU/t of class II; the high-pressure boiler takes fuel oil, half as good again as crude.
- Settings `oilFieldChance`, `oilFieldSize`, `oilLakeRarity`. Two advancements: Black Gold and Five Cuts.

## [1.5.0] — Balance pass
Costs were checked end to end with a new report (`tools/balance.py`: the cheapest route to every item in energy and ore). Changes:
- Hydro turbine: only still water (source blocks) counts, so a waterfall from a few sources is no longer a dam; 16 EU/t a block instead of 24 (up to 2304 EU/t). It was free power above a fuelled steam turbine.
- Large generator: coal gives 8000 EU instead of 5000, a smoother step between the small generator (4000) and the thermal plant.
- Electrolytic bath: two alumina dusts and coal now give 2 aluminium ingots (was 1); titanium takes half the time and energy. Turbine blades come 2 to a craft. The steam and hydro turbines cost about 1.4 million EU instead of 3.4, the substation 0.76 million instead of 1.2, the clean room and cryogenics about a third less.
- Induction furnace silicon: 3 silicon from 2 sand and coal at 32 EU/t (was 2 at 64 EU/t, eight times the alloy smelter's energy for the same result).
- Resonance tower: starts at 100 million EU instead of 200 (about 40 minutes from one steam turbine), and needs the same after a collapse.

## [1.4.9] — Machine sounds
- Working machines now sound: a motor whir for the workshop machines, a burner roar for furnaces and boilers, bubbling for the electrolyzers, a 100 Hz hum for transformers and the substation, a whine for generators and turbines, a thump for pumps, a hiss for cryogenics and Geiger clicks for the reactor. Machines that only store energy stay quiet.
- The sound fades in when a machine starts and out when it stops; it carries 16 blocks and the 10 nearest machines play at once. A slight pitch spread keeps a row of equal machines from sounding as one.
- Settings `machineSounds` and `machineSoundVolume`; subtitles in English and Russian. Settings changed in the mod list now take effect at once.

## [1.4.8] — Liquid nitrogen at work
- Cryo cooler: a tank of liquid nitrogen, no energy. Beside a pylon it halves the loss on all its wires (a quarter when both ends of a span are cooled); beside a substation radiator that radiator cools four times better than with water. 1 mB/s for each pylon or radiator; dry, the losses come back.
- Chemical reactor: lava and nitrogen freeze into obsidian, water and nitrogen into packed ice, and a plain drive is hardened into a steel one.

## [1.4.7] — Clean room dust
- Dust seeps into the clean room all the time (three times as much in sandy biomes) and comes in with each load of wafers. Its air filters draw it out, less as they clog. Each die comes out whole with the chance (1 − dust)³: about 93% with new filters, about 78% with filters worn to a quarter; spoiled dies are lost. This goes for resonant circuits as well.
- The filters are a new part of the photolithograph: Clean Room Filters (aluminium plates, wool, plastic; 2 a craft), swapped by hand or by the repair manipulator. Fully clogged, the photolithograph stops. Its window shows the dust and the share of whole dies.

## [1.4.6] — Substation temperature
- The substation now has a temperature instead of the old "oil or no oil" rule. It heats with the square of its load and cools towards the air, which is as warm as the biome. Oil cools four times better than dry cores; each radiator with water against it adds a quarter.
- Over 90 °C it gives less (down to a tenth at 130 °C), over 110 °C the winding wears and the oil ages faster, at 130 °C the protection trips it off until it cools to 70 °C. Its window shows the temperature.
- With oil and no water it holds about 85% of its rating for good; dry, about a quarter, as before.

## [1.4.5] — Roads and insulation
- Asphalt: the mixer makes 8 from bitumen, 4 gravel and 2 sand. Players, mobs and riders go two fifths faster on it (not in water or sneaking). Asphalt with markings: 4 asphalt and white dye, the dashed line runs the way it was placed.
- Coating cable where it lies: right-click a bare copper or gold cable with bitumen or rubber to insulate it and up to 3 joined blocks of it. Also craftable: 4 bare cables and bitumen make 4 insulated.

## [1.4.4] — Vacuum pump and drawing dies
- Vacuum pump (16 EU/t): the assembler now makes an unsealed vacuum tube, the pump pumps the air out and seals it. Tubes already made stay as they are.
- Drawing dies go into the wire mill's circuit slot. Without one an ingot gives 2 wires as before, with a steel die 3, with a diamond die 4. Dies wear out: steel after 256 ingots, diamond after 1536.
- Tungsten, nichrome and superconductor are drawn only through a diamond die (2 wires an ingot); the crank press no longer draws them.

## [1.4.3] — 3D pipes
- Item, fluid and gas pipes are now round 3D models instead of square boxes. Each kind has its own coupling where two pipes meet: a thin ring on the item pipe, a bolted flange on the fluid pipe, a thick bolted flange and a welded band on the sealed gas pipe.
- The deliver (one blue collar) and extract (two orange collars) ends keep their colors. The models open in Blockbench like the cables'.

## [1.4.2] — Tall masts
- Lattice mast sections: stack them under a pylon. Each section adds 8 blocks to the span its wires reach, up to 96 blocks with 8 sections; the lower of the two pylons sets the limit.
- The mast carries the current down like a class IV cable, so cables join it at the foot. The lowest section stands on concrete footings. Masts are climbable.
- Right-clicking a pylon now shows its reach. New advancement: Long Span (a wire over 64 blocks).

## [1.4.1] — Control panel
- The dispatcher's window has a control panel on its right: −/+ set the charge below which priority 3 and priority 2 boards are cut (5% steps; they come back 15% higher).
- It lists the distribution boards within 48 blocks, nearest first, with their coordinates, priority and a lamp: green on, orange cut by the dispatcher, red switched off by hand. Click a board to switch it off or on, click its number to change its priority.
- A board switched off by hand stays off, also over a reload, until switched on again.

## [1.4.0] — Better stations
- Heat exchanger: fill the reactor with liquid sodium (chemical reactor: 4 salt and coal) and it heats the sodium before any water. The exchanger turns hot sodium and water into 1.25 mB of superheated steam per mB, up to 1024 mB/t, and sends the sodium back. A reactor with plain water works as before.
- Cooling tower: steam turbines within 24 blocks make 5 EU per mB instead of 4 and return all their water. The tower evaporates 1 mB of make-up water per 20 mB of steam and condenses up to 2048 mB/t.
- Pumped storage station: 5000 EU per mB of water held, up to 40 million EU, four fifths of what goes in is kept. No nitrogen needed.
- Three new advancements: Sodium Loop, Vacuum, Water Battery.

## [1.3.0] — Deposits
- Ore deposits: rare lenses of two ores that belong together (copper and tin, lead and silver, nickel and copper, wolframite and tin, bauxite, rock salt and oil shale, rutile and monazite, uranium and lead), 20–50 blocks wide. About a third of all 4x4-chunk regions holds one.
- Scattered veins stay, at half the old amount (`oreScatter`); deposit chance is `depositChance`.
- Seismic scanner: 1000 EU a scan, lists deposits within 96 blocks with direction, distance and depth. Deposits missing from already explored chunks are not reported.
- New advancement: Prospector. The battery now charges every electric item, not only tools.

## [1.2.0] — Resonance network
- Resonating towers form one network across dimensions: a tower that holds clearly less draws from the fullest one, up to 8192 EU/t, paying the same loss as a receiver, and never pulls the other below 100 million. An arc joins two towers of the same dimension.
- Where fields overlap, each machine is fed by the nearest tower only.
- Receivers draw from the fullest tower of their own dimension instead of the nearest.
- The tower window shows how many other towers are in the network. New advancement: Resonance Network. Config: `towerNetwork`.

## [1.1.0] — Compatibility
- Power converter: joins the EU grid to Forge Energy machines of other mods. The front is FE, the other sides EU at class II; sneak-right-click with an empty hand switches EU→FE and FE→EU. 1 EU = 4 FE (`feRatio` in the config).
- CraftTweaker: `mods.ohmworks.Machines` adds and removes machine recipes (`add`, `addAdvanced`, `remove`, `removeByOutput`, `removeAll`). Scripts apply after the recipe files in `config/ohmworks/recipes`. CraftTweaker stays optional.

## [1.0.4]
- Cables are rounded tubes instead of square bars, with a coupling where two blocks meet and a flange against a machine.
- Thickness follows the kind: bare cables are thin (4 px), insulated ones 6 px, the superconducting cable 8 px with steel cooling bands. Hitboxes match.
- Bends, branches and dead ends get a rounded node; straight runs stay smooth.
- The cable models open in Blockbench like the other 3D models: `<cable>_core.json`, `<cable>_arm.json` and `<cable>_item.json`.

## [1.0.3]
- The power-line pylon is a 3D steel lattice tower: wide braced legs, a narrow upper section, a crossarm with struts and small insulators at its ends, and a porcelain pin insulator on top.
- Wires now hang from the head of that insulator. The pylon's hitbox is a little wider, to match the tower.
- The model opens in Blockbench like the other 3D models.

## [1.0.2]
- 3D models instead of cubes:
  - the insulator stack is porcelain discs on a steel rod, and stacked blocks run on as one column;
  - the resonator is a glowing orb held by titanium prongs and a ring;
  - the resonance receiver has a dish on a mast, leaning forward, on a machine body.
- The models are plain block models and open in Blockbench as they are. Once saved there, the asset generator leaves them alone.

## [1.0.1]
- Arcs: a resonating tower strikes the machines it feeds with violet arcs from its resonator, a few at a time, and while receivers draw from it, one more arc rises into the sky.

## [1.0.0]
The finale: the resonance tower. The road of the mod is complete.

- The fifth generation of circuits:
  - resonance crystals are grown in the chemical reactor from quartz and rare earths in liquid nitrogen;
  - resonant circuits are printed by the photolithograph at class V.
- New blocks: tower frame, insulator stack, resonance coil, resonator.
- The resonance tower, 11 blocks high:
  - charged with 200 million EU at class V and kept cold with liquid nitrogen, it starts to resonate;
  - it feeds every machine within 64 blocks without cables, at the machine's own class;
  - it feeds resonance receivers in any dimension: 10% extra nearby, 25% to another dimension, plus 1024 EU/t and 5 mB/t of nitrogen;
  - without nitrogen or energy its field collapses: the winding takes a jolt and the tower must be charged again;
  - it keeps its chunk loaded while it resonates.
- The resonance receiver takes up to 8192 EU/t from a tower and gives it at the class of its circuit.
- Three new advancements end the tree: the tower, resonance, and a receiver in another dimension. The handbook's last chapter describes the tower.
- Config: tower range, lightning, chunk loading.

## [0.9.1]
- A formed multiblock reads as one machine: its casings join into one panel, framed only along the outer edge. Controller and hatches stay visible. Breaking the structure turns the casings back into plain blocks.
- The engineer's handbook, given to new players once (or crafted from a book and a copper ingot): the goal of the mod, the basics, and a chapter on each era — why, what to build step by step, and what it opens.
- The Ohmworks advancement tab follows the whole road, from the forge hammer to the superconducting store, with the main build of each era as a goal. The last advancement, the resonance tower, is the final goal and opens in 1.0.

## [0.9.0]
Stage 5 of the roadmap: the grid and class V.

**Changes old recipes and blocks:**
- Programmed circuits 1 to 5 in the substation pick any output class, down as well as up.
- A programmed circuit used on a distribution board sets its priority (1 vital, 2 ordinary, 3 secondary) and stays in hand.
- Steel and bronze shovels are no longer drawn upside down.

- Substations have a power limit. One that gives nearly all it can, or has drained its buffer, makes the grid behind it sag for 2 seconds. Machines on a sagging grid work a quarter slower and say so in their window. A board passes the sag on.
- New ore: monazite. Monazite dust and sulfuric acid make rare earth dust. Rare earths, electrolytic copper and oxygen are mixed into superconductor dust, which melts only in the induction furnace (class IV).
- New fluid: liquid nitrogen.
- The cryogenic plant (class IV, 1024 EU/t) liquefies air into 10 mB/t of liquid nitrogen and 4 mB/t of oxygen.
- The battery array stores 40 million EU. It gives the class of its circuit, class IV by default, up to twice the class per tick.
- The superconducting store holds a billion EU at class V and drinks 1 mB/t of liquid nitrogen. Without it the coils quench: the charge runs off and the winding wears. It never explodes.
- The dispatcher's room:
  - watches the stores and boards within 48 blocks and draws a graph of what flows in and out;
  - below 25% charge it cuts secondary boards, below 10% ordinary ones, and switches them back on at 40% and 25%.
- New blocks:
  - energy input V;
  - superconducting cable (class V, no loss);
  - cryostat casing, cold box, battery module, superconducting coil, dispatch screen.

## [0.8.1]
New art: most textures are now drawn with PixelLab and picked by hand. The sources are kept in `tools/pixellab/`, and `gen_assets.py` uses them in place of the procedural art.

- Every metal form (ingot, nugget, dust, plate, rod, gear, foil, wire, crushed and purified ore, bolt, screw, ring, storage block) is drawn once in grey and tinted to each material.
- New icons for circuits, chips and wafers, tools, spare parts, upgrades, molds, fuses and nuclear fuel.
- New fronts for all machines and multiblock controllers, which glow while working; common sides, top and back for single-block machines.
- New multiblock casings, hatches and energy inputs.
- Ores, cables, pipes and a few blocks keep their procedural textures.

## [0.8.0]
Stage 4 of the roadmap: the power plant and class IV.

**Changes old recipes and blocks:**
- Pylons now carry class IV (2% loss per 100 blocks of line wire).
- Programmed circuit 4 in the substation steps to class IV.
- Bitumen burns as furnace fuel (3200 ticks).

- New ores: uranium (deep) and rutile. The centrifuge washes zircon and a little rutile out of plain sand.
- New materials: titanium (rutile to titanium tetrachloride, then the electrolytic bath), zirconium, uranium, stainless steel, concrete.
  - Titanium, stainless steel and uranium melt only in the induction furnace.
  - Concrete is mixed from sand, gravel, water and either ash or clay.
- New fluids: superheated steam, heavy water (refinery, circuit 4), titanium tetrachloride, photoresist.
- The high-pressure boiler:
  - burns furnace fuel or crude oil and heats up over 50 seconds;
  - turns water into up to 512 mB/t of superheated steam, leaves ash and burns its tubes when dry.
- The steam turbine makes 4 EU of class IV per mB of superheated steam, up to 2048 EU/t, and returns nine tenths of the steam as water.
- The hydro turbine is driven by the water standing over its roof, 24 EU/t per block, up to 3456 EU/t.
- Turbines spin up over 20 seconds and coast down when their buffer is more than half full, so a sudden load is met by the buffer first. Worn blades cap their speed at three quarters.
- The nuclear reactor:
  - fuel rods in heavy water heat its core, which boils water into superheated steam; a redstone signal pulls the control rods in;
  - when the steam cannot leave it overheats: above 1000 °C its vessel wears out and it stops. It never explodes.
- Fuel: uranium pellets, fuel rods with zirconium cladding (20 minutes each); the centrifuge takes spent rods apart.
- The clean room with a photolithograph (class IV) makes chip dies from doped wafers and photoresist; the assembly table makes microcircuits from them, the fourth generation of circuits.
- New parts: turbine blades, reactor vessel.
- New blocks:
  - energy input IV;
  - insulated aluminium cable (4096 EU/t);
  - concrete, boiler tubes, turbine casing and rotor, water turbine, reactor core, clean room panels and filters.

## [0.7.0]
Stage 3 of the roadmap: the substation, class III and the chemistry of insulation.

**Changes old recipes:** the Transformer III/II and the Energy Input III need a transformer core of silicon steel instead of an advanced circuit, so class III comes with this stage.

- New ores: bauxite, rock salt and oil shale.
- New materials: aluminium (also as `ingotAluminum` for other mods), electrolytic copper, silicon steel; bauxite, alumina, salt, sulfur and feldspar dusts.
- New fluids: crude oil, transformer oil, sulfuric and hydrochloric acid, chlorine.
- New machines:
  - the refinery heats oil shale into crude oil, and crude oil into transformer oil, bitumen and sulfur; plant oil gives a natural transformer oil;
  - the chemical reactor makes acids, alumina, PVC plastic and pure silicon, and dopes wafers;
  - the electrolytic bath, the first class III machine, refines copper and reduces alumina to aluminium;
  - the repair manipulator swaps worn parts of the machines next to it for spares from a chest next to it.
- The electrolyzer splits brine into chlorine, hydrogen and caustic soda.
- The substation is a multiblock of transformer cores and oil radiators. It steps any class up or down to the class its programmed circuit picks (III without one), up to four times that class per tick. It burns transformer oil as energy passes; dry, it gives a quarter of one class and its winding burns.
- Power lines:
  - pylons with porcelain insulators;
  - line wire strung between pylons up to 32 blocks apart and drawn sagging;
  - losses grow with length and fall with the class: 50% per 100 blocks at class I, 20% at II, 5% at III.
- Porcelain: clay, quartz and feldspar fired into insulators. Fuse III for the distribution board.
- The third generation of circuits: wafers cut from pure silicon and doped, transistors on plastic, the transistor circuit.
- Of two recipes on the same fluid, the one asking for more items now goes first, so salt water is not taken for plain water.

## [0.6.0]
Stage 2 of the roadmap: the shop, voltage classes I and II.

**Changes old recipes:**
- Class I machines (crusher, press, electric furnace, alloy smelter, wire mill, ore washer, battery box, solar panel) need a relay instead of an electronic circuit.
- The electronic circuit needs a vacuum tube; its silicon recipe moved to the assembly table (class II).
- The centrifuge gives chrome instead of nickel from purified iron.
- Bare cables now look bare and shock whoever touches them under load.

- Circuit generations: relays, and vacuum tubes from a glass bulb and tungsten wire.
- Tungsten (wolframite ore, deep), chrome and nichrome. They do not melt in a furnace.
- Rubber: the mixer turns plant oil and coal into raw rubber, a furnace vulcanizes it. Insulated copper and gold cables lose half as much and are safe to touch.
- New machines:
  - cutting machine;
  - bending machine;
  - mixer;
  - casting machine, whose mold picks the shape;
  - assembly table, the first single-block machine of class II.
- Recipes of class II run only on class II machines; JEI marks them.
- The induction furnace: a multiblock with a ring of induction coils. Multiblock patterns can now name blocks other than the casing.
- The distribution board: a multiblock that passes energy up to the class of its fuse. A higher class burns the fuse instead of the machines, and the board shows its average output.
- Parts:
  - a replaced part comes back worn and is refurbished on the fitter's bench for a bit of material;
  - better parts (insulated winding, steel drive, nichrome heater) wear half as fast and take speed upgrades better.
- New materials forms: steel bolts, screws and rings; copper and tin foil.
- JEI shows the steam engine and crucible structures too; machine windows lay out up to six inputs.

## [0.5.0]
Stage 1 of the roadmap: the workshop. Steam and shafts come before electricity.

**Changes old recipes:** the generator and the wind turbine now need a dynamo.

- Hand tools: the forge hammer makes a plate from two ingots, the mortar makes dust from an ingot. Bronze dust can be mixed by hand.
- The steam boiler burns fuel and boils water. Running dry burns out its fire tubes, a new spare part.
- The steam engine is a bronze multiblock. Steam goes in through an input hatch, rotation comes out through the new shaft output.
- Rotation (RU) is carried by shafts, joined by gearboxes and leather belts. A line shares what it has evenly, so an overloaded line slows every machine on it, and the shafts are drawn turning.
- Shaft-driven machines:
  - the millstone;
  - the crank press, which also squeezes plant oil from seeds;
  - the lathe;
  - the power hammer, which forges the new wrought iron.
- The crucible furnace is a firebrick multiblock that melts steel and bronze on fuel.
- The dynamo turns 2 RU into 1 EU of class I.
- Lubricant: plant oil in a machine with a drive halves the drive's wear.
- JEI shows the cost of each recipe in its own unit: EU, RU or heat.
- Ore dictionary names of materials with two words are written in CamelCase, such as `ingotWroughtIron`.

## [0.4.0]
Stage 0 of the roadmap: the engine the rest of the mod will stand on.

**Breaks old builds:** the blast furnace, industrial crusher and large generator have new shapes. They stop until rebuilt; sneak-click the controller with an empty hand to see what is missing. Machines, tanks, ports and saved worn-out machines carry over.

- Materials come from one registry (`materials.json`): nuggets, small dusts and rods for the metals.
- Machine recipes are JSON with chances, fluids and programmed circuits, and can be changed in `config/ohmworks/recipes`.
- Fluids and gases: machines with several tanks, steam, hydrogen and oxygen, a gas pipe, fluid cells, the electrolyzer. The blast furnace is faster with oxygen.
- Voltage classes I–V instead of plain limits:
  - nothing explodes: a too high class burns a machine's winding or a cable;
  - cables lose energy per block;
  - small and medium transformers;
  - higher-class machines run several low-class operations at once.
- Machines are made of parts:
  - every machine has a winding plus a drive, heater or electrodes;
  - parts wear with work, and faster with speed upgrades;
  - a worn part slows the machine or makes it draw more energy, a broken one stops it;
  - four spare parts replace them, and a "Parts" tab in the machine window shows their state.
- Multiblocks:
  - each has its own shape;
  - new hatches: input/output buses, input/output hatches, energy inputs II and III, an energy output;
  - a chimney;
  - a building hologram;
  - JEI pages with each structure layer by layer.
- The wrench and the side panel explain what each side mode does for the machine.

## [0.3.1]
- New look in the classic industrial style: 16x16 pixel art, light grey riveted casings, flat colors, a window like the game's own.
- The detailed 32x32 textures can still be generated with `gen_assets.py --hd`.

## [0.3.0]
- Sides of machines and multiblocks can be set to input, output, both or off: in the machine's window or with the wrench. Changed sides are marked on the block.
- Battery boxes and energy cells can take and give energy through any side.
- New item pipes and fluid pipes. The wrench sets each side to deliver, extract or off. Fluid pipes also draw from water and lava sources.
- The ejector upgrade uses only sides that allow output, and can push into pipes.
- The wrench also sets up ports and picks up ports, cables and pipes.

## [0.2.1]
- All textures redrawn in 32x32 with relief, light and shadows.
- Working machines are animated. Machines have separate front, back, side and top textures.
- Ores are laid over the game's own stone and follow resource packs.
- New interface art in double resolution, new cable models.

## [0.2.0]
- New ores: silver and nickel.
- Ore processing chain: crusher, ore washer, centrifuge with by-products. The crusher now gives crushed ore instead of dust.
- New materials: steel, invar, electrum, silicon, plates, wires, gears, coils, advanced circuit, metal blocks.
- Machine upgrades: speed, efficiency, capacity, ejector.
- Multiblocks: blast furnace, industrial crusher, industrial furnace, large generator, and a port for cables and pipes.
- Power: geothermal generator, wind turbine, advanced solar panel, energy cell, gold and electrum cables.
- Items: battery, electric drill, electric chainsaw, wrench, bronze and steel tools.
- JEI shows all machine recipes.

## [0.1.0]
- First version: ores, machines, power generation, cables.
